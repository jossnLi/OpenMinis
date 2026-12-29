package com.openminis.app.util

import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64

internal object HashUtils {

    fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun encodeHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    fun sha256Hex(bytes: ByteArray): String =
        encodeHex(sha256(bytes))

    fun sha256Hex(text: String, charset: Charset = StandardCharsets.UTF_8): String =
        sha256Hex(text.toByteArray(charset))

    fun sha256UrlSafeBase64(text: String, charset: Charset = StandardCharsets.US_ASCII): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(sha256(text.toByteArray(charset)))
}
