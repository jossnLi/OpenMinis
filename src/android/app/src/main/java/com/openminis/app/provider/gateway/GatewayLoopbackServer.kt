package com.openminis.app.provider.gateway

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets

/**
 * 轻量级本地环回 HTTP 回调监听（用于 Trae / 小浣熊 / Kiro 等本地回调授权）。
 *
 * 注意：必须在 bind() **之前**设置 `reuseAddress = true`，否则在 Android 上连续
 * 添加第二个同一端口供应商时会因前次连接的 TIME_WAIT 触发 BindException 并误切随机端口。
 */
class GatewayLoopbackServer(
    private val port: Int,
    private val expectedPath: String,
    private val extraAcceptedPaths: Set<String> = emptySet(),
) : AutoCloseable {

    sealed interface CallbackDecision {
        /** 授权已完成，返回 200 HTML 并结束等待。 */
        data object Complete : CallbackDecision

        /** 需要浏览器继续跳转（例如 Kiro Portal -> AWS OIDC），回写 302 后继续等待下一次请求。 */
        data class Redirect302(val location: String) : CallbackDecision

        /** 请求不属于当前会话（如浏览器提前预加载或 stale 状态），返回 404 但继续等待。 */
        data class Ignore(val html: String = "<html><body>Not Found</body></html>") : CallbackDecision
    }

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var closed = false

    val listeningPort: Int
        get() = serverSocket?.localPort ?: port

    /**
     * 按候选端口列表依次绑定 127.0.0.1（必须先设置 reuseAddress 再 bind）。
     * 若所有固定端口均不可用且 [fallbackToEphemeral] 为 true，则回退系统空闲端口。
     */
    @Synchronized
    fun bind(
        timeoutMs: Int = 180_000,
        fallbackToEphemeral: Boolean = true,
        candidatePorts: List<Int> = listOf(port),
    ): Int {
        serverSocket?.let { if (!it.isClosed) return it.localPort }
        val localhost = InetAddress.getByName("127.0.0.1")
        var bound: ServerSocket? = null
        var lastError: IOException? = null
        for (candidate in candidatePorts.distinct()) {
            val ss = ServerSocket()
            try {
                ss.reuseAddress = true
                ss.soTimeout = timeoutMs
                ss.bind(InetSocketAddress(localhost, candidate), 8)
                bound = ss
                break
            } catch (e: IOException) {
                lastError = e
                runCatching { ss.close() }
            }
        }
        if (bound == null) {
            if (!fallbackToEphemeral) throw (lastError ?: IOException("无法绑定本地回调端口"))
            val ss = ServerSocket()
            ss.reuseAddress = true
            ss.soTimeout = timeoutMs
            ss.bind(InetSocketAddress(localhost, 0), 8)
            bound = ss
        }
        serverSocket = bound
        return bound.localPort
    }

    fun awaitCallbackUrl(
        timeoutMs: Int = 180_000,
        onCallbackTarget: ((fullCallbackUrl: String) -> CallbackDecision)? = null,
    ): String {
        val actualPort = bind(timeoutMs = timeoutMs)
        val ss = serverSocket ?: throw IllegalStateException("本地回调监听未启动")
        val normalizedTargets = buildSet {
            add(normalizePath(expectedPath))
            extraAcceptedPaths.forEach { add(normalizePath(it)) }
        }
        while (!closed) {
            val client = ss.accept()
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                if (requestLine.isBlank()) return@use
                val parts = requestLine.split(" ")
                val method = parts.getOrNull(0).orEmpty().uppercase()
                val rawTarget = parts.getOrNull(1).orEmpty()

                var contentLength = 0
                while (true) {
                    val header = reader.readLine() ?: break
                    if (header.isEmpty()) break
                    if (header.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = header.substringAfter(':').trim().toIntOrNull() ?: 0
                    }
                }
                if (contentLength in 1..65_536) {
                    val buf = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = reader.read(buf, read, contentLength - read)
                        if (n <= 0) break
                        read += n
                    }
                }

                if (method == "OPTIONS") {
                    val preflight = buildString {
                        append("HTTP/1.1 204 No Content\r\n")
                        append("Access-Control-Allow-Origin: *\r\n")
                        append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
                        append("Access-Control-Allow-Headers: *\r\n")
                        append("Access-Control-Allow-Private-Network: true\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    sock.getOutputStream().write(preflight.toByteArray(StandardCharsets.UTF_8))
                    sock.getOutputStream().flush()
                    return@use
                }

                val pathOnly = normalizePath(rawTarget.substringBefore("?"))
                val matchedPath = pathOnly in normalizedTargets
                val fullUrl = "http://127.0.0.1:$actualPort$rawTarget"
                val decision = when {
                    !matchedPath -> CallbackDecision.Ignore()
                    onCallbackTarget != null -> onCallbackTarget(fullUrl)
                    else -> CallbackDecision.Complete
                }

                when (decision) {
                    is CallbackDecision.Redirect302 -> {
                        val resp = buildString {
                            append("HTTP/1.1 302 Found\r\n")
                            append("Location: ${decision.location}\r\n")
                            append("Connection: close\r\n\r\n")
                        }
                        sock.getOutputStream().write(resp.toByteArray(StandardCharsets.UTF_8))
                        sock.getOutputStream().flush()
                    }
                    is CallbackDecision.Ignore -> {
                        writeHtml(sock, "404 Not Found", decision.html)
                    }
                    CallbackDecision.Complete -> {
                        val html = "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>授权成功</h2><p>可以关闭此页面并返回 OpenMinis。</p></body></html>"
                        writeHtml(sock, "200 OK", html)
                        return fullUrl
                    }
                }
            }
        }
        throw IllegalStateException("本地回调监听已取消")
    }

    private fun writeHtml(sock: java.net.Socket, statusLine: String, html: String) {
        val bytes = html.toByteArray(StandardCharsets.UTF_8)
        val resp = buildString {
            append("HTTP/1.1 $statusLine\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Private-Network: true\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        sock.getOutputStream().write(resp.toByteArray(StandardCharsets.UTF_8))
        sock.getOutputStream().write(bytes)
        sock.getOutputStream().flush()
    }

    private fun normalizePath(path: String): String =
        path.trimEnd('/').ifEmpty { "/" }

    override fun close() {
        closed = true
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
