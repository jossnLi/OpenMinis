package com.openminis.app.provider.gateway

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets

/**
 * 轻量级一次性本地环回 HTTP 回调监听（主要用于 Kiro AWS Builder ID OAuth PKCE 回调），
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

    fun awaitCallbackUrl(timeoutMs: Int = 180_000): String {
        val ss = ServerSocket(port, 4, InetAddress.getByName("127.0.0.1")).apply {
            reuseAddress = true
            soTimeout = timeoutMs
        }
        serverSocket = ss
        while (!closed) {
            val client = ss.accept()
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                val rawTarget = requestLine.split(" ").getOrNull(1).orEmpty()
                val pathOnly = rawTarget.substringBefore("?")
                val html = if (pathOnly == expectedPath) {
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px'><h2>授权成功</h2><p>可以关闭此页面并返回 OpenMinis。</p></body></html>"
                } else {
                    "<html><body>OK</body></html>"
                }
                val bytes = html.toByteArray(StandardCharsets.UTF_8)
                val resp = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: text/html; charset=utf-8\r\n")
                    append("Content-Length: ${bytes.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                sock.getOutputStream().write(resp.toByteArray(StandardCharsets.UTF_8))
                sock.getOutputStream().write(bytes)
                sock.getOutputStream().flush()

                if (pathOnly == expectedPath) {
                    return "http://127.0.0.1:$port$rawTarget"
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
