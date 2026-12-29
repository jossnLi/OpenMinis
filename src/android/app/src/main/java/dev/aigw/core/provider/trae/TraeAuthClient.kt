package dev.aigw.core.provider.trae

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.aigw.core.util.long
import dev.aigw.core.util.objOrNull
import dev.aigw.core.util.str
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/**
 * 凭证刷新与账号信息。
 *
 * 对齐 magpie-plugins/packages/trae/index.mjs：
 *  1. 优先走设备绑定刷新（`/trae/api/v3/oauth/ExchangeToken` + P-256 ECDSA DeviceProof），
 *     把 JWT 绑定到当前设备密钥（解决无设备绑定时签到 9074 等拒绝）；
 *  2. 绑定端点不可用或被拒时，兜底 `/cloudide/api/v3/trae/oauth/ExchangeToken`；
 *  3. 同时保留生成的 devicePublicKey / devicePrivateKey，避免后续刷新更换密钥。
 */
class TraeAuthClient(private val version: TraeVersion) {

    private val random = SecureRandom()

    /**
     * 鉴权 host：凭证自带的 apiHost 优先，缺省时按区域取该区域的 OAuth host。
     * 兼容修掉旧凭证里的 `api.trae.com.cn` 与跨区域错配。
     */
    internal fun authHost(account: TraeAccount): String {
        val region = TraeRegion.infer(account.domain, account.apiHost)
        val raw = account.apiHost.trim().removeSuffix("/")
        val host = when {
            raw.isEmpty() -> region.oauthHost
            region == TraeRegion.CN && raw == "https://api.trae.com.cn" -> region.oauthHost
            region == TraeRegion.INTL && (raw == TraeRegion.CN.oauthHost || raw == "https://api.trae.com.cn") -> region.oauthHost
            else -> raw
        }
        return host
    }

    /** refreshToken → 新 accessToken，优先进行设备绑定刷新，失败则兜底 cloudide ExchangeToken。 */
    fun exchangeToken(account: TraeAccount): TraeAccount {
        if (account.refreshToken.isBlank()) {
            throw TraeHttpException(0, TraeErrorKind.SESSION_DEAD, "缺少 refreshToken，需要重新登录")
        }
        val withKeys = ensureDeviceKeys(account)
        val bound = runCatching { boundExchange(withKeys) }.getOrNull()
        if (bound != null) return bound
        return legacyExchange(withKeys)
    }

    /** 仅在已有 accessToken + refreshToken 时尝试绑定设备（如浏览器登录回调后）。 */
    fun tryBindDevice(account: TraeAccount): TraeAccount {
        val withKeys = ensureDeviceKeys(account)
        if (withKeys.refreshToken.isBlank()) return withKeys
        return runCatching { boundExchange(withKeys) }.getOrElse { withKeys }
    }

    private fun ensureDeviceKeys(account: TraeAccount): TraeAccount {
        if (account.devicePublicKey.isNotEmpty() && account.devicePrivateKey.isNotEmpty()) return account
        val pair = generateDeviceKeyPair()
        return account.copy(
            devicePublicKey = pair.first,
            devicePrivateKey = pair.second,
        )
    }

    private data class DeviceClientSpec(
        val clientId: String,
        val platform: String,
        val version: String,
    )

    private fun boundExchange(account: TraeAccount): TraeAccount {
        val host = authHost(account)
        val specs = listOf(
            DeviceClientSpec(TraeConstants.SOLO_CLIENT_ID, "SOLO_PC", "0.1.64"),
            DeviceClientSpec(TraeConstants.CLIENT_ID, "IDE_PC", "3.3.99"),
        )
        var lastError: Throwable? = null
        for (spec in specs) {
            try {
                val at = nowSeconds()
                val nonceBytes = ByteArray(16).also { random.nextBytes(it) }
                val nonce = nonceBytes.joinToString("") { "%02x".format(it) }
                val proof = signDeviceProof(
                    path = TraeConstants.EP_DEVICE_EXCHANGE,
                    clientId = spec.clientId,
                    refreshToken = account.refreshToken,
                    privateKeyB64 = account.devicePrivateKey,
                    atSeconds = at,
                    nonce = nonce,
                )
                val deviceInfo = JsonObject().apply {
                    addProperty("DeviceID", account.deviceId)
                    addProperty("MachineID", account.machineId)
                    addProperty("PlatformCode", spec.platform)
                    addProperty("DeviceType", "PC")
                    addProperty("DeviceName", "")
                    addProperty("DeviceModel", "")
                    addProperty("ClientVersion", spec.version)
                    addProperty("DevicePublicKey", account.devicePublicKey)
                    addProperty("DeviceBrand", version.deviceBrand)
                    addProperty("DeviceCPU", "AMD")
                    addProperty("OSInfo", "Windows")
                    addProperty("OSVersion", "10.0.22631")
                }
                val body = JsonObject().apply {
                    addProperty("ClientID", spec.clientId)
                    addProperty("ClientSecret", "")
                    addProperty("RefreshToken", account.refreshToken)
                    add("DeviceInfo", deviceInfo)
                    add("DeviceProof", proof)
                    addProperty("IDEVersion", spec.version)
                }
                val conn = TraeHttp.post(
                    url = host + TraeConstants.EP_DEVICE_EXCHANGE,
                    body = body.toString(),
                    connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
                    readTimeoutMs = TraeHttp.READ_TIMEOUT_MS,
                ) {
                    TraeHeaders.oauth(it, version)
                    if (account.accessToken.isNotEmpty()) {
                        it.setRequestProperty("Authorization", "Cloud-IDE-JWT ${account.accessToken}")
                    }
                }
                val status = conn.responseCode
                val raw = TraeHttp.readBody(conn)
                if (status >= 400) {
                    lastError = TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
                    continue
                }
                val result = runCatching { JsonParser.parseString(raw).asJsonObject.objOrNull("Result") }.getOrNull()
                    ?: run {
                        lastError = TraeHttpException(status, TraeErrorKind.SERVER, "DeviceExchange 响应无法解析")
                        continue
                    }
                val token = result.str("Token")
                if (token.isEmpty()) {
                    lastError = TraeHttpException(status, TraeErrorKind.SESSION_DEAD, "DeviceExchange 未返回 Token")
                    continue
                }
                return account.withTokens(
                    accessToken = token,
                    refreshToken = result.str("RefreshToken").ifEmpty { account.refreshToken },
                    expiresAt = expiresAtOf(result.long("TokenExpireAt"), result.long("TokenExpireDuration"), nowSeconds()),
                )
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw lastError ?: TraeHttpException(0, TraeErrorKind.SERVER, "DeviceExchange 失败")
    }

    private fun legacyExchange(account: TraeAccount): TraeAccount {
        val host = authHost(account)
        val body = JsonObject().apply {
            addProperty("ClientID", TraeConstants.CLIENT_ID)
            addProperty("RefreshToken", account.refreshToken)
            addProperty("ClientSecret", "-")
            addProperty("UserID", "")
        }
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_EXCHANGE,
            body = body.toString(),
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = TraeHttp.READ_TIMEOUT_MS,
        ) { TraeHeaders.oauth(it, version) }

        val status = conn.responseCode
        val raw = TraeHttp.readBody(conn)
        if (status >= 400) {
            throw TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
        }

        val result = runCatching { JsonParser.parseString(raw).asJsonObject.objOrNull("Result") }.getOrNull()
            ?: throw TraeHttpException(status, TraeErrorKind.SERVER, "ExchangeToken 响应无法解析: ${raw.take(200)}")
        val token = result.str("Token")
        if (token.isEmpty()) {
            throw TraeHttpException(status, TraeErrorKind.SESSION_DEAD, "ExchangeToken 未返回 Token，需要重新登录")
        }

        return account.withTokens(
            accessToken = token,
            refreshToken = result.str("RefreshToken").ifEmpty { account.refreshToken },
            expiresAt = expiresAtOf(result.long("TokenExpireAt"), result.long("TokenExpireDuration"), nowSeconds()),
        )
    }

    /** 补全 / 刷新账号身份信息。 */
    fun getUserInfo(account: TraeAccount): TraeAccount {
        val host = authHost(account)
        val body = JsonObject().apply {
            addProperty("ReqSource", "IDE")
            addProperty("IDEVersion", version.ideVersion)
        }
        val conn = TraeHttp.post(
            url = host + TraeConstants.EP_USER_INFO,
            body = body.toString(),
            connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
            readTimeoutMs = TraeHttp.READ_TIMEOUT_MS,
        ) {
            TraeHeaders.oauth(it, version)
            it.setRequestProperty("X-Cloudide-Token", account.accessToken)
        }

        val status = conn.responseCode
        val raw = TraeHttp.readBody(conn)
        if (status >= 400) {
            throw TraeHttpException(status, TraeErrors.fromStatus(status, raw), raw, TraeErrors.extractCode(raw))
        }

        val result = runCatching { JsonParser.parseString(raw).asJsonObject.objOrNull("Result") }.getOrNull()
            ?: throw TraeHttpException(status, TraeErrorKind.SERVER, "GetUserInfo 响应无法解析: ${raw.take(200)}")

        return account.withIdentity(
            uid = result.str("UserID"),
            nickname = result.str("ScreenName"),
            enterpriseId = result.str("EnterpriseID"),
        )
    }

    /** 仅当 token 在 [withinSeconds] 内将过期（或已过期）时才刷新；返回 null 表示无需刷新。 */
    fun refreshIfNeeded(account: TraeAccount, withinSeconds: Long): TraeAccount? {
        if (!account.needsRefresh(withinSeconds, nowSeconds())) return null
        return exchangeToken(account)
    }

    companion object {
        /** 生成 P-256 设备密钥对：(SPKI PEM 公钥, PKCS8 Base64 私钥)。 */
        fun generateDeviceKeyPair(): Pair<String, String> {
            val kpg = KeyPairGenerator.getInstance("EC")
            kpg.initialize(ECGenParameterSpec("secp256r1"))
            val kp = kpg.generateKeyPair()
            val pubB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
            val pubPem = buildString {
                append("-----BEGIN PUBLIC KEY-----\n")
                pubB64.chunked(64).forEach { append(it).append('\n') }
                append("-----END PUBLIC KEY-----\n")
            }
            val privB64 = Base64.getEncoder().encodeToString(kp.private.encoded)
            return pubPem to privB64
        }

        internal fun signDeviceProof(
            path: String,
            clientId: String,
            refreshToken: String,
            privateKeyB64: String,
            atSeconds: Long,
            nonce: String,
        ): JsonObject {
            val keyBytes = Base64.getDecoder().decode(privateKeyB64)
            val privKey: PrivateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(keyBytes))
            val payload = listOf("POST", path, clientId, refreshToken, atSeconds.toString(), nonce).joinToString("\n")
            val sig = Signature.getInstance("SHA256withECDSA").run {
                initSign(privKey)
                update(payload.toByteArray(Charsets.UTF_8))
                sign()
            }
            return JsonObject().apply {
                addProperty("Signature", Base64.getEncoder().encodeToString(sig))
                addProperty("Timestamp", atSeconds)
                addProperty("Nonce", nonce)
            }
        }

        /** 优先用 TokenExpireAt，其次 now + TokenExpireDuration，都没有则 0（视为未知）。 */
        fun expiresAtOf(tokenExpireAt: Long, tokenExpireDuration: Long, now: Long): Long = when {
            tokenExpireAt > 0L -> normalizeExpireAt(tokenExpireAt)
            tokenExpireDuration > 0L -> now + tokenExpireDuration
            else -> 0L
        }
    }
}
