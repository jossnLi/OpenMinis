package dev.aigw.core.provider.trae

import java.io.InputStream

/** 一次对话调用的上游响应：2xx 时 [stream] 或 [v5Session] 非空，否则 [errorBody] 非空。 */
class TraeChatCall(
    val status: Int,
    val stream: InputStream?,
    val errorBody: String,
    /** 是否走 Agent v3 (`create_agent_task`) 通道。 */
    val isAgentV3: Boolean = false,
    /** 若走 Agent v5 (`v5/generate`)，此处持有可跨 ToolSearch / THINK_ON 续接的会话读取器。 */
    val v5Session: TraeAgentV5.SessionReader? = null,
    /** 非流式响应（错误体 / 非 SSE 200）持有的连接，关闭时一并断开，避免 socket 泄漏。 */
    private val conn: java.net.HttpURLConnection? = null,
) : AutoCloseable {
    override fun close() {
        runCatching { v5Session?.close() }
        runCatching { stream?.close() }
        runCatching { conn?.disconnect() }
    }
}

/** Trae 对话通道客户端。国内版优先走 Agent v5 (`v5/generate`)，必要时按区域与版本回退。 */
class TraeChatClient(
    private val version: TraeVersion,
    private val host: String,
    private val idleTimeoutMs: Int = TraeHttp.STREAM_IDLE_TIMEOUT_MS,
) {

    fun openStream(
        account: TraeAccount,
        openAiBody: String,
        region: TraeRegion = TraeRegion.CN,
        preferredFunction: String = "",
        resolvedModel: String = "",
    ): TraeChatCall {
        if (region == TraeRegion.CN && region.billingHost.isNotEmpty()) {
            val fnOrder = buildList {
                if (preferredFunction.isNotEmpty()) add(preferredFunction)
                add("solo_agent")
                for (fn in TraeConstants.FUNCTIONS) {
                    if (fn !in this) add(fn)
                }
            }
            var lastCall: TraeChatCall? = null
            for (fn in fnOrder) {
                val v5Call = openAgentV5Stream(account, openAiBody, region, fn, resolvedModel)
                if (v5Call.status in 200..299 && v5Call.v5Session != null) {
                    return v5Call
                }
                val code = TraeErrors.extractCode(v5Call.errorBody)
                val retryAnotherFn = (v5Call.status == 500 && code == 5900000L) ||
                    (v5Call.status == 400 && (code == 4001L || code == 4023L || code == 1005L))
                if (retryAnotherFn) {
                    lastCall?.close()
                    lastCall = v5Call
                    continue
                }
                if (v5Call.status == 404) {
                    v5Call.close()
                    lastCall?.close()
                    lastCall = null
                    break
                }
                lastCall?.close()
                return v5Call
            }
            if (lastCall != null) return lastCall
        }

        if (region == TraeRegion.INTL) {
            return openLegacySoloStream(account, openAiBody)
        }
        val v3Call = openAgentV3Stream(account, openAiBody, region)
        if (v3Call.status in 200..299 && v3Call.stream != null) {
            return v3Call
        }
        if (v3Call.status == 404) {
            v3Call.close()
            return openLegacySoloStream(account, openAiBody)
        }
        return v3Call
    }

    private fun openAgentV5Stream(
        account: TraeAccount,
        openAiBody: String,
        region: TraeRegion,
        functionName: String,
        resolvedModel: String,
    ): TraeChatCall {
        val prepared = TraeAgentV5.buildRequest(
            openAiBody = openAiBody,
            account = account,
            region = region,
            functionName = functionName,
            resolvedModel = resolvedModel,
        ) ?: return TraeChatCall(400, null, "无效的 Trae 对话请求体")

        val conn = TraeHttp.post(
            url = prepared.url,
            body = prepared.sealed.bodyBase64,
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = idleTimeoutMs,
        ) { TraeAgentV5.applyHeaders(it, account, region, prepared.sealed, version) }

        val status = conn.responseCode
        if (status >= 400) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(status, null, raw, conn = conn)
        }
        val contentType = conn.contentType.orEmpty()
        if (!contentType.contains("event-stream", ignoreCase = true)) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(
                status,
                null,
                "上游未返回 SSE 流（Content-Type: ${contentType.ifEmpty { "—" }}）：${raw.trim().take(200).ifEmpty { "<空响应>" }}",
                conn = conn,
            )
        }
        val session = TraeAgentV5.SessionReader(
            firstConn = conn,
            firstStream = conn.inputStream,
            account = account,
            region = region,
            version = version,
            prepared = prepared,
            idleTimeoutMs = idleTimeoutMs,
        )
        return TraeChatCall(status, null, "", v5Session = session, conn = conn)
    }

    private fun openAgentV3Stream(
        account: TraeAccount,
        openAiBody: String,
        region: TraeRegion,
    ): TraeChatCall {
        val plain = TraeAgentV3.buildPlainBody(openAiBody, account, region)
        val sealed = TraeAgentV3.seal(plain)
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_AGENT_V3_CHAT,
            body = sealed.bodyBase64,
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = idleTimeoutMs,
        ) { TraeAgentV3.applyHeaders(it, account, region, sealed, version) }

        val status = conn.responseCode
        if (status >= 400) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(status, null, raw, isAgentV3 = true, conn = conn)
        }
        val contentType = conn.contentType.orEmpty()
        if (!contentType.contains("event-stream", ignoreCase = true)) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(
                status,
                null,
                "上游未返回 SSE 流（Content-Type: ${contentType.ifEmpty { "—" }}）：${raw.trim().take(200).ifEmpty { "<空响应>" }}",
                isAgentV3 = true,
                conn = conn,
            )
        }
        return TraeChatCall(status, conn.inputStream, "", isAgentV3 = true, conn = conn)
    }

    private fun openLegacySoloStream(account: TraeAccount, openAiBody: String): TraeChatCall {
        val payload = TraePayload.prepare(openAiBody)
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_CHAT,
            body = payload,
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = idleTimeoutMs,
        ) { TraeHeaders.solo(it, account, version, stream = true) }

        val status = conn.responseCode
        if (status >= 400) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(status, null, raw, isAgentV3 = false, conn = conn)
        }
        val contentType = conn.contentType.orEmpty()
        if (!contentType.contains("event-stream", ignoreCase = true)) {
            val raw = TraeHttp.readBody(conn)
            return TraeChatCall(
                status,
                null,
                "上游未返回 SSE 流（Content-Type: ${contentType.ifEmpty { "—" }}）：${raw.trim().take(200).ifEmpty { "<空响应>" }}",
                isAgentV3 = false,
                conn = conn,
            )
        }
        return TraeChatCall(status, conn.inputStream, "", isAgentV3 = false, conn = conn)
    }

    /** 拉取模型目录：优先使用 batch_get_detail_param 覆盖全量 function，并合并 IDE 3.4.x 补充列表，失败时回退单次 get_detail_param。 */
    fun fetchModels(account: TraeAccount): List<TraeModel> {
        val merged = LinkedHashMap<String, TraeModel>()
        val batchError = runCatching {
            val primary = fetchBatchModels(account, version)
            for (m in primary) merged.putIfAbsent(m.id, m)
            runCatching {
                val ideVer = version.copy(
                    ideVersion = TraeConstants.IDE_CATALOG_VERSION,
                    ideVersionCode = TraeConstants.IDE_CATALOG_VERSION_CODE,
                )
                for (m in fetchBatchModels(account, ideVer)) merged.putIfAbsent(m.id, m)
            }
        }.exceptionOrNull()

        if (merged.isNotEmpty()) return merged.values.toList()
        if (batchError is TraeHttpException && batchError.kind == TraeErrorKind.SESSION_DEAD) {
            throw batchError
        }

        val body = TraePayloadModels.requestBody()
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_MODELS,
            body = body,
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = TraeHttp.READ_TIMEOUT_MS,
        ) { TraeHeaders.solo(it, account, version, stream = false) }

        val status = conn.responseCode
        val raw = try {
            TraeHttp.readBody(conn)
        } finally {
            conn.disconnect()
        }
        if (status >= 400) {
            throw TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
        }
        return TraePayloadModels.parse(raw, TraeConstants.FUNCTION)
    }

    private fun fetchBatchModels(account: TraeAccount, ver: TraeVersion): List<TraeModel> {
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_BATCH_MODELS,
            body = TraePayloadModels.batchRequestBody(),
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = TraeHttp.READ_TIMEOUT_MS,
        ) { TraeHeaders.solo(it, account, ver, stream = false) }

        val status = conn.responseCode
        val raw = try {
            TraeHttp.readBody(conn)
        } finally {
            conn.disconnect()
        }
        if (status >= 400) {
            throw TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
        }
        return TraePayloadModels.parseBatch(raw)
    }
}
