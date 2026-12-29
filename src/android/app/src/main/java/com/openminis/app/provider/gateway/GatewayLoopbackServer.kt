package com.openminis.app.provider.gateway

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets

/**
 * 轻量级一次性本地环回 HTTP 回调监听（用于 Trae / 小浣熊 / Kiro 等本地回调授权），
 * 使用标准库 ServerSocket，无需额外引入嵌入式 Web 服务器依赖。
 */
class GatewayLoopbackServer(
    private val port: Int,
    private val expectedPath: String,
) : AutoCloseable {

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var closed = false

    val listeningPort: Int
        get() = serverSocket?.localPort ?: port

    /**
     * 预先绑定本地 127.0.0.1 监听端口（优先使用指定端口，若被占用则回退系统空闲端口），
     * 确保在打开授权页之前服务端已就绪并返回实际监听端口。
     */
    @Synchronized
    fun bind(timeoutMs: Int = 180_000, fallbackToEphemeral: Boolean = true): Int {
        serverSocket?.let { if (!it.isClosed) return it.localPort }
        val ss = try {
            ServerSocket(port, 8, InetAddress.getByName("127.0.0.1"))
        } catch (e: IOException) {
            if (!fallbackToEphemeral || port == 0) throw e
            ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        }.apply {
            reuseAddress = true
            soTimeout = timeoutMs
        }
        serverSocket = ss
        return ss.localPort
    }

    fun awaitCallbackUrl(timeoutMs: Int = 180_000): String {
        val actualPort = bind(timeoutMs = timeoutMs)
        val ss = serverSocket ?: throw IllegalStateException("本地回调监听未启动")
        val normalizedExpected = expectedPath.trimEnd('/').ifEmpty { "/" }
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

                val pathOnly = rawTarget.substringBefore("?").trimEnd('/').ifEmpty { "/" }
                val matched = pathOnly == normalizedExpected
                val html = if (matched) {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>授权成功</h2><p>可以关闭此页面并返回 OpenMinis。</p></body></html>"
                } else {
                    "<html><body>Not Found</body></html>"
                }
                val bytes = html.toByteArray(StandardCharsets.UTF_8)
                val statusLine = if (matched) "200 OK" else "404 Not Found"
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

                if (matched) {
                    return "http://127.0.0.1:$actualPort$rawTarget"
                }
            }
        }
        throw IllegalStateException("本地回调监听已取消")
    }

    override fun close() {
        closed = true
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
