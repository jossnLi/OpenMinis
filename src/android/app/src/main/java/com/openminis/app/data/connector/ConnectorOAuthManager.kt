package com.openminis.app.data.connector

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.openminis.app.util.HashUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.UUID

/**
 * Gmail、Outlook 与钉钉的端侧 OAuth 2.0 + PKCE 授权与 Token 刷新管理器。
 */
object ConnectorOAuthManager {

    private const val DEFAULT_GMAIL_PORT = 18921
    private const val DEFAULT_OUTLOOK_PORT = 18922
    private const val DEFAULT_DINGTALK_PORT = 18923

    private const val DINGTALK_MCP_BASE = "https://mcp.dingtalk.com"

    data class DingTalkDevicePrompt(
        val clientId: String,
        val deviceCode: String,
        val userCode: String,
        val verificationUri: String,
        val flowId: String = "",
        val intervalSec: Long,
        val expiresInSec: Long,
    )

    /**
     * 钉钉设备授权（第一步）：若未提供自建应用 Client ID，则自动向钉钉官方 CLI
     * 接口拉取公共 Client ID，再请求设备码与用户确认链接（无需 AppSecret）。
     */
    suspend fun requestDingTalkDeviceCode(
        clientId: String = "",
        scope: String = "openid corpid",
    ): Result<DingTalkDevicePrompt> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedClientId = clientId.trim().ifEmpty { fetchPublicDingTalkClientId() }
            val json = postForm(
                "https://login.dingtalk.com/oauth2/device/code.json",
                mapOf("client_id" to resolvedClientId, "scope" to scope),
            )
            assertDingTalkSuccess(json, "获取钉钉设备授权码失败")
            val body = json.optJSONObject("result") ?: json.optJSONObject("serviceResult") ?: json
            val deviceCode = body.optString("deviceCode").ifBlank { body.optString("device_code") }
            val userCode = body.optString("userCode").ifBlank { body.optString("user_code") }
            val flowId = body.optString("flowId").ifBlank { body.optString("flow_id") }
            val verificationUri = body.optString("verificationUriComplete")
                .ifBlank { body.optString("verificationUri") }
                .ifBlank { body.optString("verification_uri") }
                .ifBlank { "https://login.dingtalk.com/oauth2/device" }
            require(deviceCode.isNotBlank() && userCode.isNotBlank()) {
                "获取钉钉设备授权码失败：${json.optString("error_description", json.toString())}"
            }
            DingTalkDevicePrompt(
                clientId = resolvedClientId,
                deviceCode = deviceCode,
                userCode = userCode,
                verificationUri = verificationUri,
                flowId = flowId,
                intervalSec = body.optLong("interval", 5L).coerceIn(2L, 15L),
                expiresInSec = body.optLong("expiresIn", body.optLong("expires_in", 300L)).coerceAtLeast(60L),
            )
        }
    }

    /**
     * 钉钉设备授权（第二步）：轮询等待用户在浏览器/钉钉确认并兑换 User AccessToken。
     * 当使用公共 CLI 客户端时无需提供 [clientSecret]。
     */
    suspend fun pollDingTalkDeviceToken(
        context: Context,
        clientId: String = "",
        clientSecret: String = "",
        prompt: DingTalkDevicePrompt,
        onStatus: (String) -> Unit = {},
    ): Result<ConnectorDirectStore.OAuthConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim().ifEmpty { prompt.clientId }
            val cleanSecret = clientSecret.trim()
            require(cleanId.isNotEmpty()) { "钉钉设备授权缺少 Client ID" }
            ConnectorDirectStore.saveOAuthClientMeta(context, ConnectorDirectStore.ID_DINGTALK, cleanId, cleanSecret, "")

            var intervalMs = prompt.intervalSec * 1000L
            val deadline = System.currentTimeMillis() + prompt.expiresInSec * 1000L
            while (System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(intervalMs)
                if (prompt.flowId.isNotBlank()) {
                    val pollUrl = "$DINGTALK_MCP_BASE/cli/oauth/device/poll?flowId=${URLEncoder.encode(prompt.flowId, "UTF-8")}"
                    val pollRes = runCatching { getJsonUnauthenticated(pollUrl) }.getOrNull() ?: continue
                    val payload = pollRes.optJSONObject("data")?.takeIf { it.has("status") }
                        ?: pollRes.optJSONObject("result")
                        ?: pollRes
                    when (parseDingTalkDevicePollStatus(pollRes)) {
                        DingTalkPollState.Approved -> {
                            val authCode = payload.optString("authCode").ifBlank { payload.optString("code") }
                            if (authCode.isNotBlank()) {
                                withContext(Dispatchers.Main) { onStatus("已确认授权，正在换取钉钉令牌…") }
                                exchangeCodeForTokens(
                                    context = context,
                                    providerId = ConnectorDirectStore.ID_DINGTALK,
                                    clientId = cleanId,
                                    clientSecret = cleanSecret,
                                    redirectUri = "",
                                    code = authCode,
                                    codeVerifier = "",
                                )
                                return@runCatching ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)
                                    ?: error("保存钉钉令牌失败")
                            }
                        }
                        DingTalkPollState.Denied -> error("已在钉钉中拒绝或取消本次授权。")
                        DingTalkPollState.Expired -> error("设备授权码已过期，请重新获取。")
                        DingTalkPollState.SlowDown -> intervalMs = (intervalMs + 5000L).coerceAtMost(20_000L)
                        DingTalkPollState.Pending -> Unit
                    }
                    continue
                }

                val formParams = linkedMapOf(
                    "client_id" to cleanId,
                    "device_code" to prompt.deviceCode,
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                )
                if (cleanSecret.isNotEmpty()) formParams["client_secret"] = cleanSecret

                val pollRes = runCatching {
                    postForm("https://login.dingtalk.com/oauth2/device/token.json", formParams)
                }.getOrNull() ?: continue

                val err = pollRes.optString("error").ifBlank { pollRes.optString("errorCode") }
                when (err.lowercase()) {
                    "access_denied", "rejected", "cancelled" -> error("已在钉钉中拒绝或取消本次授权。")
                    "expired_token", "expired" -> error("设备授权码已过期，请重新获取。")
                    "slow_down" -> {
                        intervalMs = (intervalMs + 5000L).coerceAtMost(20_000L)
                        continue
                    }
                }

                val result = pollRes.optJSONObject("result")
                    ?: pollRes.optJSONObject("serviceResult")
                    ?: pollRes
                val authCode = result.optString("authCode").ifBlank { result.optString("code") }
                if (authCode.isNotBlank()) {
                    withContext(Dispatchers.Main) { onStatus("已确认授权，正在换取钉钉令牌…") }
                    exchangeCodeForTokens(
                        context = context,
                        providerId = ConnectorDirectStore.ID_DINGTALK,
                        clientId = cleanId,
                        clientSecret = cleanSecret,
                        redirectUri = "",
                        code = authCode,
                        codeVerifier = "",
                    )
                    return@runCatching ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)
                        ?: error("保存钉钉令牌失败")
                }

                val directAccess = result.optString("accessToken").ifBlank { result.optString("access_token") }
                if (directAccess.isNotBlank()) {
                    val refresh = result.optString("refreshToken").ifBlank { result.optString("refresh_token") }.ifBlank { null }
                    val expires = result.optLong("expireIn", result.optLong("expires_in", 7200L))
                    ConnectorDirectStore.saveOAuthTokens(
                        context = context,
                        providerId = ConnectorDirectStore.ID_DINGTALK,
                        accessToken = directAccess,
                        refreshToken = refresh,
                        expiresInSec = expires,
                        accountLabel = "钉钉已授权",
                    )
                    return@runCatching ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)!!
                }
            }
            error("设备授权超时，请重新获取设备码。")
        }
    }

    /**
     * 钉钉授权码直接兑换：通过用户拿到的 authCode 直接换取 userAccessToken。
     */
    suspend fun exchangeDingTalkAuthCode(
        context: Context,
        clientId: String,
        clientSecret: String,
        authCode: String,
    ): Result<ConnectorDirectStore.OAuthConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = clientId.trim()
            val cleanSecret = clientSecret.trim()
            val cleanCode = authCode.trim()
            require(cleanId.isNotEmpty() && cleanSecret.isNotEmpty() && cleanCode.isNotEmpty()) {
                "请填写钉钉 Client ID、Client Secret 与授权码 (authCode)"
            }
            ConnectorDirectStore.saveOAuthClientMeta(context, ConnectorDirectStore.ID_DINGTALK, cleanId, cleanSecret, "")
            exchangeCodeForTokens(
                context = context,
                providerId = ConnectorDirectStore.ID_DINGTALK,
                clientId = cleanId,
                clientSecret = cleanSecret,
                redirectUri = "",
                code = cleanCode,
                codeVerifier = "",
            )
            ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)
                ?: error("钉钉授权码兑换失败")
        }
    }

    fun defaultRedirectUri(providerId: String): String = when (providerId) {
        ConnectorDirectStore.ID_GMAIL -> "http://127.0.0.1:$DEFAULT_GMAIL_PORT/callback"
        ConnectorDirectStore.ID_OUTLOOK -> "http://127.0.0.1:$DEFAULT_OUTLOOK_PORT/callback"
        ConnectorDirectStore.ID_DINGTALK -> "http://127.0.0.1:$DEFAULT_DINGTALK_PORT/callback"
        else -> "http://127.0.0.1:18920/callback"
    }

    /**
     * 发起完整的 OAuth 2.0 授权流程：启动本地 Loopback 监听 -> 拉起系统浏览器 -> 等待回调 -> 换取并保存 Token。
     */
    suspend fun authorize(
        context: Context,
        providerId: String,
        clientId: String,
        clientSecret: String = "",
        customRedirectUri: String = "",
        onStatus: (String) -> Unit = {},
    ): Result<ConnectorDirectStore.OAuthConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanClientId = clientId.trim()
            val cleanSecret = clientSecret.trim()
            require(cleanClientId.isNotEmpty()) { "Client ID 不能为空" }
            if (providerId == ConnectorDirectStore.ID_DINGTALK) {
                require(cleanSecret.isNotEmpty()) { "钉钉 OAuth 需同时填写 Client Secret (AppSecret)" }
            }

            val redirectUri = customRedirectUri.trim().ifEmpty { defaultRedirectUri(providerId) }
            val port = parsePortFromRedirectUri(redirectUri, providerId)
            val state = UUID.randomUUID().toString().replace("-", "")
            val codeVerifier = generateCodeVerifier()
            val codeChallenge = generateCodeChallenge(codeVerifier)

            ConnectorDirectStore.saveOAuthClientMeta(
                context = context,
                providerId = providerId,
                clientId = cleanClientId,
                clientSecret = cleanSecret,
                redirectUri = redirectUri,
            )

            val authUrl = buildAuthorizeUrl(
                providerId = providerId,
                clientId = cleanClientId,
                redirectUri = redirectUri,
                state = state,
                codeChallenge = codeChallenge,
            )

            ServerSocket(port).use { serverSocket ->
                serverSocket.soTimeout = 180_000
                withContext(Dispatchers.Main) {
                    onStatus("正在打开浏览器进行 OAuth 授权…")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }

                onStatus("等待浏览器完成授权并回调…")
                val authCode = awaitLoopbackCode(serverSocket, state)

                onStatus("正在换取访问令牌…")
                exchangeCodeForTokens(
                    context = context,
                    providerId = providerId,
                    clientId = cleanClientId,
                    clientSecret = cleanSecret,
                    redirectUri = redirectUri,
                    code = authCode,
                    codeVerifier = codeVerifier,
                )
            }

            ConnectorDirectStore.getOAuthConfig(context, providerId)
                ?: error("未能保存 OAuth 授权令牌")
        }
    }

    /**
     * 获取可用的 Access Token；若即将过期且存在 Refresh Token，自动静默刷新。
     */
    fun ensureValidAccessToken(context: Context, providerId: String): String? {
        val cfg = ConnectorDirectStore.getOAuthConfig(context, providerId) ?: return null
        if (cfg.accessToken.isBlank()) return null
        if (!cfg.isExpiredSoon || cfg.refreshToken.isBlank() || cfg.clientId.isBlank()) {
            return cfg.accessToken
        }
        return runCatching {
            refreshAccessToken(context, cfg)
        }.getOrElse {
            cfg.accessToken
        }
    }

    private fun buildAuthorizeUrl(
        providerId: String,
        clientId: String,
        redirectUri: String,
        state: String,
        codeChallenge: String,
    ): String {
        fun enc(v: String) = URLEncoder.encode(v, "UTF-8")
        return when (providerId) {
            ConnectorDirectStore.ID_GMAIL -> buildString {
                append("https://accounts.google.com/o/oauth2/v2/auth")
                append("?client_id=").append(enc(clientId))
                append("&redirect_uri=").append(enc(redirectUri))
                append("&response_type=code")
                append("&scope=").append(enc("https://www.googleapis.com/auth/gmail.modify https://www.googleapis.com/auth/userinfo.email"))
                append("&access_type=offline")
                append("&prompt=consent")
                append("&state=").append(enc(state))
                append("&code_challenge=").append(enc(codeChallenge))
                append("&code_challenge_method=S256")
            }
            ConnectorDirectStore.ID_OUTLOOK -> buildString {
                append("https://login.microsoftonline.com/common/oauth2/v2.0/authorize")
                append("?client_id=").append(enc(clientId))
                append("&redirect_uri=").append(enc(redirectUri))
                append("&response_type=code")
                append("&scope=").append(enc("offline_access User.Read Mail.ReadWrite Mail.Send"))
                append("&prompt=select_account")
                append("&state=").append(enc(state))
                append("&code_challenge=").append(enc(codeChallenge))
                append("&code_challenge_method=S256")
            }
            ConnectorDirectStore.ID_DINGTALK -> buildString {
                append("https://login.dingtalk.com/oauth2/auth")
                append("?client_id=").append(enc(clientId))
                append("&redirect_uri=").append(enc(redirectUri))
                append("&response_type=code")
                append("&scope=").append(enc("openid corpid"))
                append("&prompt=consent")
                append("&state=").append(enc(state))
            }
            else -> error("不支持的 OAuth 平台: $providerId")
        }
    }

    private fun awaitLoopbackCode(serverSocket: ServerSocket, expectedState: String): String {
        while (true) {
            val client = serverSocket.accept()
            client.use { sock ->
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                val parts = requestLine.split(" ")
                val pathAndQuery = if (parts.size >= 2) parts[1] else "/"

                if (pathAndQuery.startsWith("/favicon")) {
                    sock.getOutputStream().write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    return@use
                }

                val params = parseQueryParams(pathAndQuery)
                val error = params["error"]
                if (!error.isNullOrBlank()) {
                    val desc = params["error_description"] ?: error
                    sendHtmlResponse(sock, 400, "授权失败", desc)
                    error("OAuth 授权被拒绝：$desc")
                }

                // 兼容标准 OAuth `code` 与钉钉新版 `authCode`
                val code = params["code"]?.takeIf { it.isNotBlank() }
                    ?: params["authCode"]?.takeIf { it.isNotBlank() }
                val returnedState = params["state"]
                if (code != null) {
                    if (!returnedState.isNullOrBlank() && returnedState != expectedState) {
                        sendHtmlResponse(sock, 400, "校验失败", "OAuth state 不匹配")
                        error("OAuth state 校验失败")
                    }
                    sendHtmlResponse(sock, 200, "授权成功", "已获取授权凭据，请返回 OpenMinis 继续。")
                    return code
                }
                sendHtmlResponse(sock, 400, "参数缺失", "未检测到有效的授权码。")
            }
        }
    }

    private fun exchangeCodeForTokens(
        context: Context,
        providerId: String,
        clientId: String,
        clientSecret: String,
        redirectUri: String,
        code: String,
        codeVerifier: String,
    ) {
        when (providerId) {
            ConnectorDirectStore.ID_GMAIL -> {
                val form = linkedMapOf(
                    "client_id" to clientId,
                    "code" to code,
                    "code_verifier" to codeVerifier,
                    "grant_type" to "authorization_code",
                    "redirect_uri" to redirectUri,
                )
                if (clientSecret.isNotEmpty()) form["client_secret"] = clientSecret
                val json = postForm("https://oauth2.googleapis.com/token", form)
                val accessToken = json.getString("access_token")
                val refreshToken = json.optString("refresh_token", "").ifBlank { null }
                val expiresIn = json.optLong("expires_in", 3600L)
                val email = runCatching {
                    getJson("https://www.googleapis.com/oauth2/v2/userinfo", accessToken)
                        .optString("email", "")
                }.getOrDefault("")
                ConnectorDirectStore.saveOAuthTokens(context, providerId, accessToken, refreshToken, expiresIn, email)
            }

            ConnectorDirectStore.ID_OUTLOOK -> {
                val form = linkedMapOf(
                    "client_id" to clientId,
                    "code" to code,
                    "code_verifier" to codeVerifier,
                    "grant_type" to "authorization_code",
                    "redirect_uri" to redirectUri,
                    "scope" to "offline_access User.Read Mail.ReadWrite Mail.Send",
                )
                if (clientSecret.isNotEmpty()) form["client_secret"] = clientSecret
                val json = postForm("https://login.microsoftonline.com/common/oauth2/v2.0/token", form)
                val accessToken = json.getString("access_token")
                val refreshToken = json.optString("refresh_token", "").ifBlank { null }
                val expiresIn = json.optLong("expires_in", 3600L)
                val email = runCatching {
                    val me = getJson("https://graph.microsoft.com/v1.0/me", accessToken)
                    me.optString("mail").ifBlank { me.optString("userPrincipalName", "") }
                }.getOrDefault("")
                ConnectorDirectStore.saveOAuthTokens(context, providerId, accessToken, refreshToken, expiresIn, email)
            }

            ConnectorDirectStore.ID_DINGTALK -> {
                val json = if (clientSecret.isNotEmpty()) {
                    postJson(
                        "https://api.dingtalk.com/v1.0/oauth2/userAccessToken",
                        JSONObject().apply {
                            put("clientId", clientId)
                            put("clientSecret", clientSecret)
                            put("code", code)
                            put("grantType", "authorization_code")
                        },
                    )
                } else {
                    postJson(
                        "$DINGTALK_MCP_BASE/oauth2/getToken",
                        JSONObject().apply {
                            put("clientId", clientId)
                            put("authCode", code)
                            put("grantType", "authorization_code")
                        },
                    )
                }
                assertDingTalkSuccess(json, "换取钉钉令牌失败")
                val payload = json.optJSONObject("result") ?: json.optJSONObject("data") ?: json
                val accessToken = payload.getString("accessToken")
                val refreshToken = payload.optString("refreshToken", "").ifBlank { null }
                val expiresIn = payload.optLong("expireIn", payload.optLong("expiresIn", 7200L))
                val label = payload.optString("userName")
                    .ifBlank { payload.optString("corpName") }
                    .ifBlank {
                        runCatching {
                            getJson(
                                url = "https://api.dingtalk.com/v1.0/contact/users/me",
                                accessToken = accessToken,
                                customHeaderName = "x-acs-dingtalk-access-token",
                            ).optString("nick", "")
                        }.getOrDefault("")
                    }
                    .ifBlank { "钉钉已授权" }
                ConnectorDirectStore.saveOAuthTokens(context, providerId, accessToken, refreshToken, expiresIn, label)
            }
        }
    }

    private fun refreshAccessToken(
        context: Context,
        cfg: ConnectorDirectStore.OAuthConfig,
    ): String {
        return when (cfg.providerId) {
            ConnectorDirectStore.ID_GMAIL -> {
                val form = linkedMapOf(
                    "client_id" to cfg.clientId,
                    "refresh_token" to cfg.refreshToken,
                    "grant_type" to "refresh_token",
                )
                if (cfg.clientSecret.isNotEmpty()) form["client_secret"] = cfg.clientSecret
                val json = postForm("https://oauth2.googleapis.com/token", form)
                val newAccess = json.getString("access_token")
                ConnectorDirectStore.saveOAuthTokens(
                    context,
                    cfg.providerId,
                    newAccess,
                    json.optString("refresh_token", "").ifBlank { cfg.refreshToken },
                    json.optLong("expires_in", 3600L),
                    cfg.accountLabel,
                )
                newAccess
            }

            ConnectorDirectStore.ID_OUTLOOK -> {
                val form = linkedMapOf(
                    "client_id" to cfg.clientId,
                    "refresh_token" to cfg.refreshToken,
                    "grant_type" to "refresh_token",
                    "scope" to "offline_access User.Read Mail.ReadWrite Mail.Send",
                )
                if (cfg.clientSecret.isNotEmpty()) form["client_secret"] = cfg.clientSecret
                val json = postForm("https://login.microsoftonline.com/common/oauth2/v2.0/token", form)
                val newAccess = json.getString("access_token")
                ConnectorDirectStore.saveOAuthTokens(
                    context,
                    cfg.providerId,
                    newAccess,
                    json.optString("refresh_token", "").ifBlank { cfg.refreshToken },
                    json.optLong("expires_in", 3600L),
                    cfg.accountLabel,
                )
                newAccess
            }

            ConnectorDirectStore.ID_DINGTALK -> {
                val json = if (cfg.clientSecret.isNotEmpty()) {
                    postJson(
                        "https://api.dingtalk.com/v1.0/oauth2/userAccessToken",
                        JSONObject().apply {
                            put("clientId", cfg.clientId)
                            put("clientSecret", cfg.clientSecret)
                            put("refreshToken", cfg.refreshToken)
                            put("grantType", "refresh_token")
                        },
                    )
                } else {
                    postJson(
                        "$DINGTALK_MCP_BASE/oauth2/refreshToken",
                        JSONObject().apply {
                            put("clientId", cfg.clientId)
                            put("refreshToken", cfg.refreshToken)
                            put("grantType", "refresh_token")
                        },
                    )
                }
                assertDingTalkSuccess(json, "刷新钉钉令牌失败")
                val payload = json.optJSONObject("result") ?: json.optJSONObject("data") ?: json
                val newAccess = payload.getString("accessToken")
                ConnectorDirectStore.saveOAuthTokens(
                    context,
                    cfg.providerId,
                    newAccess,
                    payload.optString("refreshToken", "").ifBlank { cfg.refreshToken },
                    payload.optLong("expireIn", payload.optLong("expiresIn", 7200L)),
                    cfg.accountLabel,
                )
                newAccess
            }

            else -> cfg.accessToken
        }
    }

    // ------------------------------------------------------------------ HTTP / PKCE 工具

    private fun parsePortFromRedirectUri(uriStr: String, providerId: String): Int {
        val parsed = runCatching { URI(uriStr) }.getOrNull()
        if (parsed != null && parsed.port in 1024..65535) return parsed.port
        return when (providerId) {
            ConnectorDirectStore.ID_GMAIL -> DEFAULT_GMAIL_PORT
            ConnectorDirectStore.ID_OUTLOOK -> DEFAULT_OUTLOOK_PORT
            ConnectorDirectStore.ID_DINGTALK -> DEFAULT_DINGTALK_PORT
            else -> 18920
        }
    }

    private fun parseQueryParams(pathAndQuery: String): Map<String, String> {
        val rawQuery = pathAndQuery.substringAfter('?', "")
        if (rawQuery.isEmpty()) return emptyMap()
        return rawQuery.split('&')
            .filter { it.contains('=') }
            .associate { pair ->
                val idx = pair.indexOf('=')
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
    }

    private fun sendHtmlResponse(socket: java.net.Socket, code: Int, title: String, msg: String) {
        val statusText = if (code == 200) "OK" else "Bad Request"
        val html = """
            <!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8"/>
            <meta name="viewport" content="width=device-width,initial-scale=1"/>
            <title>$title</title></head>
            <body style="font-family:sans-serif;text-align:center;padding:48px 24px;background:#f7f6f1;color:#1d1c18;">
            <h2>$title</h2><p style="color:#666;margin-top:12px;">$msg</p>
            </body></html>
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $code $statusText\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().write(headers.toByteArray(Charsets.UTF_8))
        socket.getOutputStream().write(html)
        socket.getOutputStream().flush()
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String =
        HashUtils.sha256UrlSafeBase64(verifier)

    private fun postForm(url: String, params: Map<String, String>): JSONObject {
        val encoded = params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        }
        conn.outputStream.use { it.write(encoded.toByteArray(Charsets.UTF_8)) }
        return readJsonResponse(conn)
    }

    private fun postJson(url: String, body: JSONObject): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        return readJsonResponse(conn)
    }

    internal enum class DingTalkPollState {
        Pending,
        SlowDown,
        Approved,
        Denied,
        Expired,
    }

    internal fun parsePublicDingTalkClientId(json: JSONObject): String {
        assertDingTalkSuccess(json, "获取钉钉公共客户端标识失败")
        val id = json.optString("result").trim()
        require(id.isNotEmpty()) { "钉钉未返回有效的公共 Client ID" }
        return id
    }

    internal fun parseDingTalkDevicePollStatus(pollRes: JSONObject): DingTalkPollState {
        val payload = pollRes.optJSONObject("data")?.takeIf { it.has("status") }
            ?: pollRes.optJSONObject("result")
            ?: pollRes
        return when (payload.optString("status").uppercase()) {
            "APPROVED" -> if (pollRes.optBoolean("success", true)) DingTalkPollState.Approved else DingTalkPollState.Pending
            "REJECTED", "CANCELLED", "ACCESS_DENIED" -> DingTalkPollState.Denied
            "EXPIRED", "EXPIRED_TOKEN" -> DingTalkPollState.Expired
            "SLOW_DOWN" -> DingTalkPollState.SlowDown
            else -> DingTalkPollState.Pending
        }
    }

    private fun fetchPublicDingTalkClientId(): String =
        parsePublicDingTalkClientId(getJsonUnauthenticated("$DINGTALK_MCP_BASE/cli/clientId"))

    private fun assertDingTalkSuccess(json: JSONObject, fallbackMessage: String) {
        if (json.has("success") && !json.optBoolean("success", true)) {
            val msg = json.optString("errorMsg")
                .ifBlank { json.optString("errorCode") }
                .ifBlank { fallbackMessage }
            error(msg)
        }
        val errCode = json.optString("errorCode").ifBlank { json.optString("error") }
        val errMsg = json.optString("errorMsg").ifBlank { json.optString("error_description") }
        // 设备码等待状态交由轮询分支细化处理，此处仅拦截明确失败的业务错误
        if (errCode.isNotBlank() && errCode != "0" && errCode !in setOf("authorization_pending", "slow_down", "PENDING")) {
            error(errMsg.ifBlank { "$fallbackMessage ($errCode)" })
        }
    }

    private fun getJsonUnauthenticated(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
        }
        return readJsonResponse(conn)
    }

    private fun getJson(
        url: String,
        accessToken: String,
        customHeaderName: String? = null,
    ): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            if (customHeaderName != null) {
                setRequestProperty(customHeaderName, accessToken)
            } else {
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
        }
        return readJsonResponse(conn)
    }

    private fun readJsonResponse(conn: HttpURLConnection): JSONObject {
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw IllegalStateException("OAuth HTTP $code: $text")
        }
        return JSONObject(text)
    }
}
