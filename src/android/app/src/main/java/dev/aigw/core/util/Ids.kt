package dev.aigw.core.util

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

/** 生成 OpenAI 风格的 completion id：`chatcmpl-` + 24 位无横线 UUID。 */
fun newCompletionId(): String = "chatcmpl-" + UUID.randomUUID().toString().replace("-", "").take(24)

/** 进程内共用的强随机源（SecureRandom 初始化昂贵，避免每次新建）。 */
private val secureRandom = SecureRandom()

/** 生成 [byteCount] 字节随机数据的小写十六进制串（如设备指纹、state、trace id）。 */
fun randomHex(byteCount: Int): String {
    val bytes = ByteArray(byteCount)
    secureRandom.nextBytes(bytes)
    return bytes.toHex()
}

/** 字节数组转小写十六进制字符串。 */
fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** 计算 UTF-8 字符串的 SHA-256 小写十六进制摘要。 */
fun sha256Hex(input: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(StandardCharsets.UTF_8))
        .toHex()

/** 计算 UTF-8 字符串的 SHA-256 无填充 URL-safe Base64 摘要（PKCE challenge 等用途）。 */
fun sha256UrlSafe(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(input.toByteArray(StandardCharsets.UTF_8))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
}
