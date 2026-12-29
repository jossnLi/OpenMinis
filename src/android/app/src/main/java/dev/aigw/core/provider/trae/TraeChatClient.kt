package dev.aigw.core.provider.trae

import java.io.InputStream

/** 一次对话调用的上游响应：2xx 时 [stream] 非空，否则 [errorBody] 非空。 */
class TraeChatCall(
    val status: Int,
    val stream: InputStream?,
    val errorBody: String,
    /** 是否走 Agent v3 (`create_agent_task`) 通道。 */
    val isAgentV3: Boolean = false,
    /** 非流式响应（错误体 / 非 SSE 200）持有的连接，关闭时一并断开，避免 socket 泄漏。 */
    private val conn: java.net.HttpURLConnection? = null,
) : AutoCloseable {
    override fun close() {
        stream?.close()
        conn?.disconnect()
    }
}

/** Trae 对话通道客户端。优先走 magpie-plugins 的 Agent v3 加密通道，必要时回退 llm_utils_chat。 */
class TraeChatClient(
    private val version: TraeVersion,
    private val host: String,
    private val idleTimeoutMs: Int = TraeHttp.STREAM_IDLE_TIMEOUT_MS,
) {

    fun openStream(
        account: TraeAccount,
        openAiBody: String,
        region: TraeRegion = TraeRegion.CN,
    ): TraeChatCall {
        val v3Call = openAgentV3Stream(account, openAiBody, region)
        if (v3Call.status in 200..299 && v3Call.stream != null) {
            return v3Call
        }
        // 若 create_agent_task 路径不存在（404），回退旧 llm_utils_chat
        if (v3Call.status == 404) {
            v3Call.close()
            return openLegacySoloStream(account, openAiBody)
        }
        return v3Call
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

    /** 拉取模型目录（`get_detail_param`）。 */
    fun fetchModels(account: TraeAccount): List<TraeModel> {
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
            // 目录是非流式请求：读完就断开，异常路径也不能漏
            conn.disconnect()
        }
        if (status >= 400) {
            throw TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
        }
        return TraePayloadModels.parse(raw)
    }
}
