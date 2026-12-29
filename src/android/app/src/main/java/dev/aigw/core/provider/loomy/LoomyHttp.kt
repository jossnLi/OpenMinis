package dev.aigw.core.provider.loomy

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.aigw.core.util.HttpSupport
import dev.aigw.core.util.randomHex
import dev.aigw.core.util.str
import java.io.InputStream
import java.net.HttpURLConnection

/** 上游 HTTP 的小工具：只用到 Android 上同样存在的 `HttpURLConnection`。 */
internal object LoomyHttp {

    const val CONNECT_TIMEOUT_MS = 30_000
    const val READ_TIMEOUT_MS = 120_000

    /** 响应体读取上限，防止上游异常时撑爆内存。 */
    const val MAX_BODY_BYTES = HttpSupport.MAX_BODY_BYTES

    fun open(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
        connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int = READ_TIMEOUT_MS,
    ): HttpURLConnection =
        HttpSupport.open(url, method, headers, body, connectTimeoutMs, readTimeoutMs)

    /** 读取响应体（非 2xx 时自动落到 errorStream）。 */
    fun readBody(conn: HttpURLConnection, limit: Int = MAX_BODY_BYTES): String =
        HttpSupport.readBody(conn, limit)
}

/**
 * 一次普通 JSON 请求的结果。
 *
 * 网络层失败（连不上/超时）也会被包成 [LoomyApiException]（kind = NETWORK），
 * 让上层只需要处理一种异常类型。
 */
internal fun httpJson(
    url: String,
    method: String,
    headers: Map<String, String>,
    body: String? = null,
    connectTimeoutMs: Int = LoomyHttp.CONNECT_TIMEOUT_MS,
    readTimeoutMs: Int = LoomyHttp.READ_TIMEOUT_MS,
): Pair<Int, String> {
    val conn = try {
        LoomyHttp.open(url, method, headers, body, connectTimeoutMs, readTimeoutMs)
    } catch (e: Exception) {
        throw LoomyApiException(0, LoomyErrorKind.NETWORK, e.message.orEmpty(), cause = e)
    }
    return try {
        val status = conn.responseCode
        status to LoomyHttp.readBody(conn)
    } catch (e: Exception) {
        throw LoomyApiException(0, LoomyErrorKind.NETWORK, e.message.orEmpty(), cause = e)
    } finally {
        conn.disconnect()
    }
}

/**
 * 一次流式请求的连接。
 *
 * `status` 非 2xx 时 `stream` 为 null，错误体在 [errorBody] 里。
 * [contentType] 用来识别「HTTP 200 但其实是业务错误 JSON」的情况：
 * 上游对鉴权失败就是 200 + `{"code":"100002"}`，不是 4xx。
 */
class LoomyStreamCall internal constructor(
    val status: Int,
    val errorBody: String,
    val stream: InputStream?,
    val contentType: String,
    private val connection: HttpURLConnection,
) {
    /** 是否是真正的 SSE 流。 */
    val isEventStream: Boolean get() = contentType.contains("text/event-stream", ignoreCase = true)

    fun close() {
        runCatching { stream?.close() }
        runCatching { connection.disconnect() }
    }
}

internal fun openStreamCall(
    url: String,
    headers: Map<String, String>,
    body: String,
    connectTimeoutMs: Int = LoomyHttp.CONNECT_TIMEOUT_MS,
    readTimeoutMs: Int = LoomyHttp.READ_TIMEOUT_MS,
): LoomyStreamCall {
    val conn = try {
        LoomyHttp.open(url, "POST", headers, body, connectTimeoutMs, readTimeoutMs)
    } catch (e: Exception) {
        throw LoomyApiException(0, LoomyErrorKind.NETWORK, e.message.orEmpty(), cause = e)
    }
    val status = try {
        conn.responseCode
    } catch (e: Exception) {
        conn.disconnect()
        throw LoomyApiException(0, LoomyErrorKind.NETWORK, e.message.orEmpty(), cause = e)
    }
    val contentType = conn.contentType.orEmpty()
    if (status !in 200..299) {
        val errorBody = runCatching { LoomyHttp.readBody(conn) }.getOrDefault("")
        conn.disconnect()
        return LoomyStreamCall(status, errorBody, null, contentType, conn)
    }
    return LoomyStreamCall(status, "", conn.inputStream, contentType, conn)
}

/**
 * W3C Trace Context 的 `traceparent`。
 *
 * 上游模型服务对缺少该头的请求会一直挂着直到超时，所以每个请求都必须带。
 */
object LoomyTrace {
    fun newTraceparent(): String = "00-${randomHex(16)}-${randomHex(8)}-01"

    /** 会话/消息 id 用；与官方客户端的 `chat-<uuid>`、`msg-<uuid>` 形状一致。 */
    fun newUuid(): String = java.util.UUID.randomUUID().toString()
}

/** 确保流式请求带 `stream_options.include_usage = true`。 */
internal fun withIncludeUsage(body: String): String {
    val obj = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull() ?: return body
    val existing = obj.get("stream_options") as? JsonObject
    if (existing != null && existing.get("include_usage") != null) return body
    val options = existing ?: JsonObject().also { obj.add("stream_options", it) }
    options.addProperty("include_usage", true)
    return obj.toString()
}

/** 解析上游的统一响应壳 `{code, desc, data, trace_id}`，业务码非 `000000` 时抛 [LoomyApiException]。 */
internal fun decodeEnvelope(status: Int, body: String): JsonObject {
    val obj = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
        ?: throw LoomyApiException(status, LoomyErrors.fromStatus(status, body), body)
    val code = obj.str("code")
    if (code.isNotEmpty() && code != LoomyConstants.CODE_OK) {
        throw LoomyApiException(status, LoomyErrors.fromStatus(status, body), body, code)
    }
    return obj
}
