package dev.aigw.core.provider.kiro

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.aigw.core.provider.CreditInfo
import dev.aigw.core.provider.CreditUnit
import dev.aigw.core.provider.ProviderAccount
import dev.aigw.core.provider.QuotaPack
import dev.aigw.core.util.HttpSupport
import dev.aigw.core.util.arrayOrNull
import dev.aigw.core.util.asObjectOrNull
import dev.aigw.core.util.boolOrNull
import dev.aigw.core.util.firstString
import dev.aigw.core.util.longOrNull
import dev.aigw.core.util.objOrNull
import dev.aigw.core.util.stringOrNull
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Base64
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

/**
 * Kiro（`kiro.dev`）的认证、Token 刷新、凭证导入与额度查询辅助。
 *
 * 参考 `magpie-community/plugins/packages/kiro/index.mjs` 实现：
 * - 支持 AWS Builder ID（PKCE + OIDC `/client/register` + `/authorize` + `/token`）浏览器登录；
 * - 支持粘贴 `ksk_...` API Key 或 `kiro-auth-token.json`（Google / Github / BuilderId / Enterprise）导入；
 * - 支持 `social`（`prod.{region}.auth.desktop.kiro.dev/refreshToken`）与 `idc`（`oidc.{region}.amazonaws.com/token`）刷新。
 */
internal object KiroAuth {

    const val DEFAULT_REGION = "us-east-1"
    const val CALLBACK_PORT = 3128
    val CALLBACK_PORTS = listOf(3128, 4649, 6588, 8008, 9091, 49153, 50153, 51153, 52153, 53153)
    const val CALLBACK_PATH = "/oauth/callback"
    const val SIGNIN_CALLBACK_PATH = "/signin/callback"
    const val PORTAL_BASE = "https://app.kiro.dev"
    const val AUTH_SERVICE_BASE = "https://prod.us-east-1.auth.desktop.kiro.dev"
    const val BUILDER_ID_START_URL = "https://view.awsapps.com/start"
    const val BUILDER_ID_PROFILE_ARN = "arn:aws:codewhisperer:us-east-1:638616132270:profile/AAAACCCCXXXX"
    const val DESKTOP_USER_AGENT = "Kiro-Desktop/0.2.13 (darwin; arm64)"

    enum class LoginMethod {
        PORTAL,
        BUILDER_ID,
        ENTERPRISE,
    }

    val CREDIT_REGIONS = listOf("us-east-1", "eu-central-1")
    private val AWS_REGION_REGEX = Regex("^[a-z]{2}(?:-[a-z]+)+-\\d{1,2}$")
    private val PROFILE_ARN_REGEX = Regex("^arn:aws:codewhisperer:[a-z]{2}(?:-[a-z]+)+-\\d{1,2}:\\d{12}:profile/[A-Za-z0-9_-]+$")
    private val SCOPES = listOf(
        "codewhisperer:completions",
        "codewhisperer:analysis",
        "codewhisperer:conversations",
        "codewhisperer:transformations",
        "codewhisperer:taskassist",
    )

    private val BONUS_GONE = setOf("EXPIRED", "REVOKED", "CANCELLED", "CANCELED")

    fun runtimeBase(region: String): String = "https://runtime.${validRegion(region)}.kiro.dev"
    fun managementBase(region: String): String = "https://management.${validRegion(region)}.kiro.dev"
    fun oidcBase(region: String): String = "https://oidc.${validRegion(region)}.amazonaws.com"
    fun refreshUrl(region: String): String = "https://prod.${validRegion(region)}.auth.desktop.kiro.dev/refreshToken"

    fun validRegion(region: String): String {
        val trimmed = region.trim().ifEmpty { DEFAULT_REGION }
        return if (AWS_REGION_REGEX.matches(trimmed)) trimmed else DEFAULT_REGION
    }

    fun apiRegionOf(profileArn: String, authRegion: String): String {
        val parts = profileArn.split(":")
        if (parts.size > 4 && parts[3] in CREDIT_REGIONS) return parts[3]
        return if (authRegion.startsWith("eu-")) "eu-central-1" else DEFAULT_REGION
    }

    fun isValidProfileArn(arn: String): Boolean = PROFILE_ARN_REGEX.matches(arn.trim())

    data class KiroCredential(
        val accessToken: String,
        val refreshToken: String = "",
        val expiresAtMillis: Long = 0L,
        val method: String = METHOD_IDC,
        val loginProvider: String = "BuilderId",
        val region: String = DEFAULT_REGION,
        val profileArn: String = "",
        val clientId: String = "",
        val clientSecret: String = "",
        val builderId: Boolean = false,
        val email: String = "",
    ) {
        val isApiKey: Boolean get() = method == METHOD_API_KEY

        fun tokenTypeHeader(): String = when (method) {
            METHOD_API_KEY -> "API_KEY"
            METHOD_IDC -> "SSO_OIDC"
            else -> ""
        }

        fun isFresh(skewSeconds: Long, nowMillis: Long): Boolean {
            if (isApiKey || expiresAtMillis <= 0L) return accessToken.isNotBlank()
            return accessToken.isNotBlank() && expiresAtMillis - nowMillis > skewSeconds * 1000L
        }

        fun toSecretJson(): String = JsonObject().apply {
            addProperty("accessToken", accessToken)
            if (refreshToken.isNotBlank()) addProperty("refreshToken", refreshToken)
            if (expiresAtMillis > 0L) addProperty("expiresAtMillis", expiresAtMillis)
            addProperty("method", method)
            if (loginProvider.isNotBlank()) addProperty("loginProvider", loginProvider)
            addProperty("region", validRegion(region))
            if (profileArn.isNotBlank()) addProperty("profileArn", profileArn)
            if (clientId.isNotBlank()) addProperty("clientId", clientId)
            if (clientSecret.isNotBlank()) addProperty("clientSecret", clientSecret)
            if (builderId) addProperty("builderId", true)
            if (email.isNotBlank()) addProperty("email", email)
        }.toString()

        companion object {
            const val METHOD_SOCIAL = "social"
            const val METHOD_IDC = "idc"
            const val METHOD_API_KEY = "apikey"
        }
    }

    data class PendingOAuth(
        val state: String,
        val verifier: String,
        val clientId: String,
        val clientSecret: String,
        val region: String,
        val redirectUri: String,
        val loginProvider: String = "BuilderId",
    )

    class OAuthSession(
        val id: String,
        val port: Int,
        val method: LoginMethod,
        val portalState: String,
        val portalVerifier: String,
        val portalRedirectBase: String,
        var stage: String,
        var awsPending: PendingOAuth? = null,
        var onToAwsUrl: String = "",
        var portalAskedKey: String = "",
    )

    sealed interface CallbackStep {
        data class Done(val credential: KiroCredential) : CallbackStep
        data class Redirect(val location: String) : CallbackStep
        data object Ignore : CallbackStep
    }

    private val PORTAL_WAYS = setOf("google", "github", "builderid", "awsidc", "internal", "external_idp")

    fun parseCredential(account: ProviderAccount): KiroCredential? {
        val raw = account.secret.trim()
        if (raw.isEmpty()) return null
        if (raw.startsWith("ksk_")) {
            return KiroCredential(
                accessToken = raw,
                method = KiroCredential.METHOD_API_KEY,
                loginProvider = "ApiKey",
                region = DEFAULT_REGION,
            )
        }
        val obj = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull() ?: return null
        val access = obj.firstString("accessToken", "access_token", "access").orEmpty()
        val refresh = obj.firstString("refreshToken", "refresh_token", "refresh").orEmpty()
        if (access.isBlank() && refresh.isBlank()) return null
        val method = obj.firstString("method").orEmpty().ifEmpty {
            if (obj.firstString("clientId", "client_id").orEmpty().isNotBlank()) {
                KiroCredential.METHOD_IDC
            } else {
                KiroCredential.METHOD_SOCIAL
            }
        }
        val loginProvider = obj.firstString("loginProvider", "provider").orEmpty()
        val builderId = obj.boolOrNull("builderId") == true ||
            loginProvider.equals("BuilderId", ignoreCase = true)
        val region = validRegion(obj.firstString("region", "idcRegion").orEmpty())
        val expiresAtMillis = obj.longOrNull("expiresAtMillis")
            ?: parseExpiresAt(obj.get("expiresAt") ?: obj.get("expires_at"))
        return KiroCredential(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = expiresAtMillis,
            method = method,
            loginProvider = loginProvider,
            region = region,
            profileArn = obj.firstString("profileArn", "profile_arn").orEmpty(),
            clientId = obj.firstString("clientId", "client_id").orEmpty(),
            clientSecret = obj.firstString("clientSecret", "client_secret").orEmpty(),
            builderId = builderId,
            email = obj.firstString("email").orEmpty(),
        )
    }

    fun startOAuthSession(
        port: Int = CALLBACK_PORT,
        method: LoginMethod = LoginMethod.BUILDER_ID,
        region: String = DEFAULT_REGION,
        startUrl: String = "",
    ): Pair<String, OAuthSession> {
        val targetRegion = validRegion(region)
        val portalState = randomUrlSafe(24)
        val portalVerifier = randomUrlSafe(48)
        val portalRedirect = "http://localhost:$port"
        val sessionId = randomUrlSafe(16)

        if (method == LoginMethod.BUILDER_ID || method == LoginMethod.ENTERPRISE) {
            val issuer = if (method == LoginMethod.ENTERPRISE) startUrl.trim() else BUILDER_ID_START_URL
            require(issuer.startsWith("https://", ignoreCase = true)) { "请输入正确的 HTTPS Start URL" }
            val loginProvider = if (method == LoginMethod.ENTERPRISE) "Enterprise" else "BuilderId"
            val (awsUrl, awsPending) = startAwsOidc(
                port = port,
                issuerUrl = issuer,
                region = targetRegion,
                loginProvider = loginProvider,
            )
            val session = OAuthSession(
                id = sessionId,
                port = port,
                method = method,
                portalState = portalState,
                portalVerifier = portalVerifier,
                portalRedirectBase = portalRedirect,
                stage = "aws",
                awsPending = awsPending,
                onToAwsUrl = awsUrl,
            )
            return awsUrl to session
        }

        val challenge = sha256UrlSafe(portalVerifier)
        val query = listOf(
            "state" to portalState,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "redirect_uri" to portalRedirect,
            "redirect_from" to "KiroIDE",
        ).joinToString("&") { (k, v) -> "$k=${urlEncode(v)}" }
        val url = "$PORTAL_BASE/signin?$query"
        val session = OAuthSession(
            id = sessionId,
            port = port,
            method = LoginMethod.PORTAL,
            portalState = portalState,
            portalVerifier = portalVerifier,
            portalRedirectBase = portalRedirect,
            stage = "portal",
        )
        return url to session
    }

    fun startBuilderIdOAuth(region: String = DEFAULT_REGION, port: Int = CALLBACK_PORT): Pair<String, PendingOAuth> =
        startAwsOidc(port = port, issuerUrl = BUILDER_ID_START_URL, region = region, loginProvider = "BuilderId")

    private fun startAwsOidc(
        port: Int,
        issuerUrl: String,
        region: String,
        loginProvider: String,
    ): Pair<String, PendingOAuth> {
        val targetRegion = validRegion(region)
        val regBody = JsonObject().apply {
            addProperty("clientName", "Kiro IDE")
            addProperty("clientType", "public")
            add("scopes", com.google.gson.JsonArray().apply { SCOPES.forEach { add(it) } })
            add("grantTypes", com.google.gson.JsonArray().apply {
                add("authorization_code")
                add("refresh_token")
            })
            add("redirectUris", com.google.gson.JsonArray().apply {
                add("http://127.0.0.1/oauth/callback")
            })
            addProperty("issuerUrl", issuerUrl)
        }
        val regResp = postJson("${oidcBase(targetRegion)}/client/register", regBody.toString())
        val clientId = regResp.stringOrNull("clientId")
            ?: throw IllegalStateException("AWS OIDC 未返回 clientId")
        val clientSecret = regResp.stringOrNull("clientSecret").orEmpty()
        val state = randomUrlSafe(24)
        val verifier = randomUrlSafe(48)
        val challenge = sha256UrlSafe(verifier)
        val redirectUri = "http://127.0.0.1:$port$CALLBACK_PATH"
        val query = listOf(
            "response_type" to "code",
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "scopes" to SCOPES.joinToString(","),
            "state" to state,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
        ).joinToString("&") { (k, v) -> "$k=${urlEncode(v)}" }
        val url = "${oidcBase(targetRegion)}/authorize?$query"
        return url to PendingOAuth(state, verifier, clientId, clientSecret, targetRegion, redirectUri, loginProvider)
    }

    fun processOAuthCallback(session: OAuthSession, callbackUrl: String, nowMillis: Long): CallbackStep {
        val path = callbackUrl.substringAfter("://", callbackUrl).let { afterScheme ->
            val slashIdx = afterScheme.indexOf('/')
            if (slashIdx >= 0) afterScheme.substring(slashIdx).substringBefore('?') else "/"
        }.trimEnd('/').ifEmpty { "/" }
        val err = dev.aigw.core.provider.queryParam(callbackUrl, "error")
        if (!err.isNullOrBlank()) {
            val desc = dev.aigw.core.provider.queryParam(callbackUrl, "error_description").orEmpty()
            throw IllegalStateException(desc.ifEmpty { err })
        }
        val state = dev.aigw.core.provider.queryParam(callbackUrl, "state").orEmpty()
        val aws = session.awsPending
        val fromAws = session.stage == "aws" && aws != null && state == aws.state
        val fromPortal = state == session.portalState
        if (!fromAws && !fromPortal) return CallbackStep.Ignore

        if (fromAws && aws != null) {
            val code = dev.aigw.core.provider.queryParam(callbackUrl, "code")
                ?: throw IllegalStateException("AWS 回调缺少 code 参数")
            val cred = exchangeBuilderIdCode(aws, code, nowMillis)
            session.stage = "over"
            return CallbackStep.Done(cred)
        }

        val opt = dev.aigw.core.provider.queryParam(callbackUrl, "login_option").orEmpty()
        val issuer = dev.aigw.core.provider.queryParam(callbackUrl, "issuer_url").orEmpty()
        val idcRegion = dev.aigw.core.provider.queryParam(callbackUrl, "idc_region").orEmpty()
        val askedKey = "$opt|$issuer|$idcRegion"

        if (session.stage == "aws") {
            if (session.onToAwsUrl.isNotEmpty() && askedKey == session.portalAskedKey) {
                return CallbackStep.Redirect(session.onToAwsUrl)
            }
            if (opt !in PORTAL_WAYS) return CallbackStep.Ignore
            session.stage = "portal"
            session.awsPending = null
            session.onToAwsUrl = ""
            session.portalAskedKey = ""
        }

        return when (opt) {
            "google", "github" -> {
                val code = dev.aigw.core.provider.queryParam(callbackUrl, "code")
                    ?: throw IllegalStateException("Kiro 回调缺少 code 参数")
                val callbackPath = if (path == SIGNIN_CALLBACK_PATH || path == CALLBACK_PATH) path else SIGNIN_CALLBACK_PATH
                val socialRedirect = "${session.portalRedirectBase}$callbackPath?login_option=$opt"
                val reqBody = JsonObject().apply {
                    addProperty("code", code)
                    addProperty("code_verifier", session.portalVerifier)
                    addProperty("redirect_uri", socialRedirect)
                }
                val resp = postJson(
                    url = "$AUTH_SERVICE_BASE/oauth/token",
                    body = reqBody.toString(),
                    extraHeaders = mapOf("User-Agent" to "KiroIDE-1.1.70-${sha256Hex("openminis:kiro")}"),
                )
                val access = resp.stringOrNull("accessToken")
                    ?: throw IllegalStateException("Kiro 未返回 accessToken")
                val refresh = resp.stringOrNull("refreshToken").orEmpty()
                val expiresIn = resp.longOrNull("expiresIn") ?: 3600L
                val loginProvider = if (opt == "google") "Google" else "Github"
                session.stage = "over"
                CallbackStep.Done(
                    KiroCredential(
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtMillis = nowMillis + expiresIn.coerceAtLeast(60L) * 1000L,
                        method = KiroCredential.METHOD_SOCIAL,
                        loginProvider = loginProvider,
                        region = DEFAULT_REGION,
                        profileArn = resp.stringOrNull("profileArn").orEmpty(),
                    ),
                )
            }
            "builderid", "awsidc", "internal" -> {
                require(issuer.startsWith("https://", ignoreCase = true) && idcRegion.isNotBlank()) {
                    "Kiro 未返回有效的 AWS 登录信息"
                }
                val loginProvider = when (opt) {
                    "awsidc" -> "Enterprise"
                    "internal" -> "Internal"
                    else -> "BuilderId"
                }
                val (awsUrl, nextAws) = startAwsOidc(
                    port = session.port,
                    issuerUrl = issuer,
                    region = idcRegion,
                    loginProvider = loginProvider,
                )
                session.awsPending = nextAws
                session.onToAwsUrl = awsUrl
                session.portalAskedKey = askedKey
                session.stage = "aws"
                CallbackStep.Redirect(awsUrl)
            }
            "external_idp" -> throw IllegalStateException("企业外部 IdP 暂不支持网页授权，请使用 JSON / Token 导入")
            else -> {
                // 若 Portal 回调直接带了 code 但没给 login_option
                val code = dev.aigw.core.provider.queryParam(callbackUrl, "code")
                if (!code.isNullOrBlank()) {
                    throw IllegalStateException("Kiro 回调未说明登录方式 (login_option)")
                }
                throw IllegalStateException("不支持的 Kiro 登录方式：${opt.ifEmpty { "未知" }}")
            }
        }
    }

    fun exchangeBuilderIdCode(pending: PendingOAuth, code: String, nowMillis: Long): KiroCredential {
        val body = JsonObject().apply {
            addProperty("clientId", pending.clientId)
            addProperty("clientSecret", pending.clientSecret)
            addProperty("grantType", "authorization_code")
            addProperty("redirectUri", pending.redirectUri)
            addProperty("code", code)
            addProperty("codeVerifier", pending.verifier)
        }
        val resp = postJson("${oidcBase(pending.region)}/token", body.toString())
        val access = resp.stringOrNull("accessToken")
            ?: throw IllegalStateException("AWS OIDC 未返回 accessToken")
        val refresh = resp.stringOrNull("refreshToken").orEmpty()
        val expiresIn = resp.longOrNull("expiresIn") ?: 3600L
        val lp = pending.loginProvider.ifEmpty { "BuilderId" }
        val isBuilder = lp.equals("BuilderId", ignoreCase = true)
        return KiroCredential(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = nowMillis + expiresIn.coerceAtLeast(60L) * 1000L,
            method = KiroCredential.METHOD_IDC,
            loginProvider = lp,
            region = pending.region,
            profileArn = if (isBuilder) BUILDER_ID_PROFILE_ARN else "",
            clientId = pending.clientId,
            clientSecret = pending.clientSecret,
            builderId = isBuilder,
        )
    }

    fun buildProviderAccount(cred: KiroCredential): ProviderAccount {
        var finalized = resolveProfileArn(cred)
        if (finalized.email.isBlank()) {
            val usage = runCatching { fetchUsageLimits(finalized) }.getOrNull()
            val email = usage?.objOrNull("userInfo")?.stringOrNull("email").orEmpty()
            if (email.isNotBlank()) finalized = finalized.copy(email = email)
        }
        val wayKey = finalized.loginProvider.lowercase(Locale.US).ifEmpty { "kiro" }
        val displayWay = when (wayKey) {
            "google" -> "Google"
            "github" -> "GitHub"
            "builderid" -> "Builder ID"
            "enterprise" -> "IAM Identity Center"
            "internal" -> "Internal"
            else -> finalized.loginProvider.ifEmpty { "Kiro" }
        }
        val tokenTag = sha256Hex(finalized.refreshToken.ifEmpty { finalized.accessToken }).take(8)
        val uid = if (finalized.isApiKey) {
            "apikey:${sha256Hex(finalized.accessToken).take(8)}"
        } else {
            "${finalized.email.ifEmpty { tokenTag }}:$wayKey"
        }
        val nickname = when {
            finalized.isApiKey -> "Kiro Key (${sha256Hex(finalized.accessToken).take(8)})"
            finalized.email.isNotBlank() -> "${finalized.email} ($displayWay)"
            else -> "Kiro $displayWay ($tokenTag)"
        }
        return ProviderAccount(
            providerId = KiroProvider.ID,
            uid = uid,
            nickname = nickname,
            secret = finalized.toSecretJson(),
        )
    }

    fun refreshCredential(credential: KiroCredential, nowMillis: Long): KiroCredential {
        if (credential.isApiKey) return credential
        if (credential.refreshToken.isBlank()) {
            throw IllegalStateException("Kiro 凭证缺少 refreshToken，无法刷新")
        }
        return when (credential.method) {
            KiroCredential.METHOD_SOCIAL -> {
                val body = JsonObject().apply { addProperty("refreshToken", credential.refreshToken) }
                val resp = postJson(
                    url = refreshUrl(credential.region),
                    body = body.toString(),
                    extraHeaders = mapOf("User-Agent" to DESKTOP_USER_AGENT),
                )
                val access = resp.stringOrNull("accessToken")
                    ?: throw IllegalStateException("Kiro 刷新未返回 accessToken")
                val expiresIn = resp.longOrNull("expiresIn") ?: 3600L
                val profileArn = resp.stringOrNull("profileArn").orEmpty().ifEmpty { credential.profileArn }
                credential.copy(
                    accessToken = access,
                    refreshToken = resp.stringOrNull("refreshToken").orEmpty().ifEmpty { credential.refreshToken },
                    expiresAtMillis = nowMillis + expiresIn.coerceAtLeast(60L) * 1000L,
                    profileArn = profileArn,
                )
            }
            KiroCredential.METHOD_IDC -> {
                if (credential.clientId.isBlank() || credential.clientSecret.isBlank()) {
                    throw IllegalStateException("AWS Builder ID / IAM Identity Center 刷新缺少 clientId 或 clientSecret")
                }
                val body = JsonObject().apply {
                    addProperty("clientId", credential.clientId)
                    addProperty("clientSecret", credential.clientSecret)
                    addProperty("refreshToken", credential.refreshToken)
                    addProperty("grantType", "refresh_token")
                }
                val resp = postJson("${oidcBase(credential.region)}/token", body.toString())
                val access = resp.stringOrNull("accessToken")
                    ?: throw IllegalStateException("AWS OIDC 刷新未返回 accessToken")
                val expiresIn = resp.longOrNull("expiresIn") ?: 3600L
                credential.copy(
                    accessToken = access,
                    refreshToken = resp.stringOrNull("refreshToken").orEmpty().ifEmpty { credential.refreshToken },
                    expiresAtMillis = nowMillis + expiresIn.coerceAtLeast(60L) * 1000L,
                )
            }
            else -> throw IllegalStateException("不支持的 Kiro 登录方式：${credential.method}")
        }
    }

    fun resolveProfileArn(credential: KiroCredential): KiroCredential {
        if (credential.isApiKey) {
            for (region in CREDIT_REGIONS) {
                val resp = runCatching {
                    controlCall(
                        region = region,
                        credential = credential,
                        target = "AmazonCodeWhispererService.GetProfile",
                        body = "{}",
                    )
                }.getOrNull()
                val arn = resp?.objOrNull("profile")?.stringOrNull("arn").orEmpty()
                if (arn.isNotBlank()) return credential.copy(profileArn = arn, region = region)
            }
            return credential
        }
        if (isValidProfileArn(credential.profileArn)) return credential
        if (credential.builderId) return credential.copy(profileArn = BUILDER_ID_PROFILE_ARN)
        for (region in CREDIT_REGIONS) {
            val resp = runCatching {
                managementCall(region, credential, "List-Available-Profiles", emptyMap(), "{}")
            }.getOrNull()
            val profiles = resp?.arrayOrNull("profiles") ?: continue
            for (item in profiles) {
                val arn = item.asObjectOrNull()?.stringOrNull("arn").orEmpty()
                if (arn.isNotBlank()) return credential.copy(profileArn = arn)
            }
        }
        return credential.copy(profileArn = BUILDER_ID_PROFILE_ARN, builderId = true)
    }

    fun fetchUsageLimits(credential: KiroCredential): JsonObject {
        val resolved = resolveProfileArn(credential)
        if (resolved.isApiKey) {
            return controlCall(
                region = resolved.region,
                credential = resolved,
                target = "AmazonCodeWhispererService.GetUsageLimits",
                body = """{"origin":"KIRO_CLI"}""",
                query = mapOf("origin" to "KIRO_CLI"),
            )
        }
        val apiRegion = apiRegionOf(resolved.profileArn, resolved.region)
        val query = linkedMapOf(
            "origin" to "KIRO_CLI",
            "profileArn" to resolved.profileArn,
            "resourceType" to "CREDIT",
            "isEmailRequired" to "true",
        )
        return managementCall(apiRegion, resolved, "Get-Usage-Limits", query, null)
    }

    fun summarizeCredits(usageJson: JsonObject, nowMillis: Long): Pair<CreditInfo, List<QuotaPack>> {
        val packs = mutableListOf<QuotaPack>()
        var mainRemain = 0L
        var mainLimit = 0L
        val breakdownList = usageJson.arrayOrNull("usageBreakdownList") ?: com.google.gson.JsonArray()
        for (el in breakdownList) {
            val item = el.asObjectOrNull() ?: continue
            val trial = item.objOrNull("freeTrialInfo")
            if (trial != null && trial.stringOrNull("freeTrialStatus")?.uppercase(Locale.US) == "ACTIVE") {
                val limit = (trial.doubleOrNull("usageLimitWithPrecision") ?: 0.0).roundToLong()
                val used = (trial.doubleOrNull("currentUsageWithPrecision") ?: 0.0).roundToLong()
                if (limit > 0) {
                    val remain = (limit - used).coerceAtLeast(0L)
                    packs += QuotaPack(
                        name = "Free Trial",
                        limit = limit,
                        used = used,
                        remain = remain,
                        expireAt = trial.longOrNull("freeTrialExpiry") ?: 0L,
                    )
                }
            }
            val bonuses = item.arrayOrNull("bonuses") ?: com.google.gson.JsonArray()
            for (bEl in bonuses) {
                val b = bEl.asObjectOrNull() ?: continue
                val status = b.stringOrNull("status")?.uppercase(Locale.US).orEmpty()
                if (status in BONUS_GONE) continue
                val limit = (b.doubleOrNull("usageLimit") ?: 0.0).roundToLong()
                val used = (b.doubleOrNull("currentUsage") ?: 0.0).roundToLong()
                val expires = b.longOrNull("expiresAt") ?: 0L
                if (limit <= 0 || (expires > 0 && expires * 1000L <= nowMillis)) continue
                packs += QuotaPack(
                    name = b.stringOrNull("displayName") ?: "Bonus credits",
                    limit = limit,
                    used = used,
                    remain = (limit - used).coerceAtLeast(0L),
                    expireAt = expires,
                )
            }
            val used = (item.doubleOrNull("currentUsageWithPrecision") ?: 0.0).roundToLong()
            val limit = (item.doubleOrNull("usageLimitWithPrecision") ?: 0.0).roundToLong()
            val reset = item.longOrNull("nextDateReset") ?: usageJson.longOrNull("nextDateReset") ?: 0L
            val name = item.firstString("displayNamePlural", "displayName").ifEmpty { "Credits" }
            if (limit > 0) {
                val remain = (limit - used).coerceAtLeast(0L)
                packs += QuotaPack(
                    name = name,
                    limit = limit,
                    used = used,
                    remain = remain,
                    expireAt = reset,
                )
                mainRemain += remain
                mainLimit += limit
            }
        }
        val activeTrial = packs.firstOrNull { it.name == "Free Trial" && it.remain > 0 }
        val effectiveRemain = if (mainLimit > 0) mainRemain else activeTrial?.remain ?: 0L
        val effectiveLimit = if (mainLimit > 0) mainLimit else activeTrial?.limit ?: 0L
        val percent = if (effectiveLimit > 0) {
            ((effectiveRemain * 100.0) / effectiveLimit).roundToLong().coerceIn(0L, 100L)
        } else {
            0L
        }
        return CreditInfo(
            balance = percent,
            known = true,
            unit = CreditUnit.PERCENT,
        ) to packs
    }

    fun importAccount(raw: String, nowMillis: Long): ProviderAccount? =
        importAccounts(raw, nowMillis).firstOrNull()

    fun importAccounts(raw: String, nowMillis: Long): List<ProviderAccount> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("ksk_")) {
            val baseCred = KiroCredential(
                accessToken = trimmed,
                method = KiroCredential.METHOD_API_KEY,
                loginProvider = "ApiKey",
                region = DEFAULT_REGION,
            )
            return listOf(buildProviderAccount(baseCred))
        }
        val parsed = runCatching { JsonParser.parseString(trimmed) }.getOrNull() ?: return emptyList()
        val regs = mutableListOf<Pair<String, String>>()
        val candidates = extractAllCredentialObjects(parsed, regs)
        if (candidates.isEmpty()) return emptyList()

        val seenTokens = HashSet<String>()
        val results = mutableListOf<ProviderAccount>()
        var lastError: Throwable? = null
        for (obj in candidates) {
            val parsedOne = runCatching {
                val access = obj.firstString("accessToken", "access_token", "access").orEmpty()
                val refresh = obj.firstString("refreshToken", "refresh_token", "refresh").orEmpty()
                if (access.isBlank() && refresh.isBlank()) return@runCatching null
                val dedupeKey = refresh.ifEmpty { access }
                if (!seenTokens.add(dedupeKey)) return@runCatching null

                val rawProvider = obj.firstString("provider", "loginProvider", "idp", "loginMethod", "login_option").orEmpty()
                val authMethod = obj.firstString("authMethod", "auth_method", "auth", "method").orEmpty()
                var clientId = obj.firstString("clientId", "client_id").orEmpty()
                var clientSecret = obj.firstString("clientSecret", "client_secret").orEmpty()
                val startUrl = obj.firstString("startUrl", "start_url", "issuerUrl", "issuer_url").orEmpty()
                val isAws = authMethod.equals("idc", true) || authMethod.equals("builderid", true) ||
                    rawProvider.equals("BuilderId", true) || rawProvider.equals("awsbuilderid", true) ||
                    rawProvider.equals("Enterprise", true) || rawProvider.equals("awsidc", true) ||
                    rawProvider.equals("iamidentitycenter", true) || rawProvider.equals("identitycenter", true) ||
                    clientId.isNotBlank() || startUrl.isNotBlank()
                if (isAws && (clientId.isBlank() || clientSecret.isBlank()) && regs.size == 1) {
                    clientId = regs[0].first
                    clientSecret = regs[0].second
                }
                val method = if (isAws) KiroCredential.METHOD_IDC else KiroCredential.METHOD_SOCIAL
                val normProvider = rawProvider.lowercase(Locale.US).replace(Regex("[^a-z]"), "")
                val loginProvider = when (normProvider) {
                    "google" -> "Google"
                    "github" -> "Github"
                    "builderid", "awsbuilderid" -> "BuilderId"
                    "enterprise", "idc", "awsidc", "identitycenter", "iamidentitycenter" -> "Enterprise"
                    "internal" -> "Internal"
                    else -> when {
                        startUrl == BUILDER_ID_START_URL -> "BuilderId"
                        startUrl.isNotBlank() -> "Enterprise"
                        isAws -> "BuilderId"
                        else -> "Google"
                    }
                }
                val builderId = loginProvider == "BuilderId"
                val region = if (method == KiroCredential.METHOD_SOCIAL) {
                    DEFAULT_REGION
                } else {
                    validRegion(obj.firstString("idcRegion", "idc_region", "authRegion", "region").orEmpty())
                }
                var cred = KiroCredential(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMillis = parseExpiresAt(obj.get("expiresAt") ?: obj.get("expires_at") ?: obj.get("expires")),
                    method = method,
                    loginProvider = loginProvider,
                    region = region,
                    profileArn = obj.firstString("profileArn", "profile_arn").orEmpty(),
                    clientId = clientId,
                    clientSecret = clientSecret,
                    builderId = builderId,
                    email = obj.firstString("email", "accountId").orEmpty(),
                )
                if (!cred.isFresh(120L, nowMillis) && cred.refreshToken.isNotBlank()) {
                    cred = refreshCredential(cred, nowMillis)
                }
                buildProviderAccount(cred)
            }.onFailure { lastError = it }.getOrNull()
            if (parsedOne != null) results += parsedOne
        }
        if (results.isEmpty() && lastError != null) throw lastError!!
        return results
    }

    private fun extractAllCredentialObjects(
        el: JsonElement,
        regs: MutableList<Pair<String, String>>,
        depth: Int = 0,
    ): List<JsonObject> {
        if (depth > 4) return emptyList()
        val out = mutableListOf<JsonObject>()
        if (el.isJsonArray) {
            for (item in el.asJsonArray) {
                out += extractAllCredentialObjects(item, regs, depth + 1)
            }
            return out
        }
        if (!el.isJsonObject) return out
        val obj = el.asJsonObject
        val nestedCreds = obj.objOrNull("credentials")
        val target = if (nestedCreds != null) {
            obj.deepCopy().apply { for ((k, v) in nestedCreds.entrySet()) add(k, v) }
        } else {
            obj
        }
        if (target.firstString("refreshToken", "refresh_token", "refresh", "accessToken", "access_token", "access").isNotEmpty()) {
            out += target
            return out
        }
        val regCid = target.firstString("clientId", "client_id")
        val regSecret = target.firstString("clientSecret", "client_secret")
        if (regCid.isNotEmpty() && regSecret.isNotEmpty()) {
            regs += regCid to regSecret
            return out
        }
        for ((k, child) in obj.entrySet()) {
            if (child.isJsonObject) {
                val cObj = child.asJsonObject
                val t = cObj.stringOrNull("type").orEmpty()
                if ((t == "oauth" || t == "api") && !k.equals("kiro", true) && !k.startsWith("kiro#", true)) {
                    continue
                }
            }
            out += extractAllCredentialObjects(child, regs, depth + 1)
        }
        return out
    }

    fun managementCall(
        region: String,
        credential: KiroCredential,
        method: String,
        query: Map<String, String>,
        body: String?,
    ): JsonObject {
        val qs = if (body == null && query.isNotEmpty()) {
            "?" + query.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
        } else {
            ""
        }
        val url = "${managementBase(region)}/$method$qs"
        val headers = linkedMapOf(
            "Authorization" to "Bearer ${credential.accessToken}",
            "Accept" to "application/json",
        )
        val tokenType = credential.tokenTypeHeader()
        if (tokenType.isNotEmpty()) headers["tokentype"] = tokenType
        if (body != null) headers["Content-Type"] = "application/json"
        val conn = HttpSupport.open(
            url = url,
            method = if (body != null) "POST" else "GET",
            headers = headers,
            body = body,
            connectTimeoutMs = 15_000,
            readTimeoutMs = 20_000,
        )
        try {
            val status = conn.responseCode
            val text = HttpSupport.readBody(conn)
            if (status !in 200..299) {
                throw KiroHttpException(status, text)
            }
            return JsonParser.parseString(text).asJsonObject
        } finally {
            conn.disconnect()
        }
    }

    fun controlCall(
        region: String,
        credential: KiroCredential,
        target: String,
        body: String,
        query: Map<String, String> = emptyMap(),
    ): JsonObject {
        val qs = if (query.isNotEmpty()) {
            "?" + query.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
        } else {
            ""
        }
        val url = "${managementBase(region)}/$qs"
        val headers = linkedMapOf(
            "Authorization" to "Bearer ${credential.accessToken}",
            "Content-Type" to "application/x-amz-json-1.0",
            "X-Amz-Target" to target,
            "x-amzn-codewhisperer-optout" to "false",
        )
        val tokenType = credential.tokenTypeHeader()
        if (tokenType.isNotEmpty()) headers["tokentype"] = tokenType
        val conn = HttpSupport.open(
            url = url,
            method = "POST",
            headers = headers,
            body = body,
            connectTimeoutMs = 15_000,
            readTimeoutMs = 20_000,
        )
        try {
            val status = conn.responseCode
            val text = HttpSupport.readBody(conn)
            if (status !in 200..299) {
                throw KiroHttpException(status, text)
            }
            return JsonParser.parseString(text).asJsonObject
        } finally {
            conn.disconnect()
        }
    }

    private fun postJson(
        url: String,
        body: String,
        extraHeaders: Map<String, String> = emptyMap(),
    ): JsonObject {
        val headers = linkedMapOf(
            "Content-Type" to "application/json",
            "Accept" to "application/json",
        )
        headers.putAll(extraHeaders)
        val conn: HttpURLConnection = HttpSupport.open(
            url = url,
            method = "POST",
            headers = headers,
            body = body,
            connectTimeoutMs = 15_000,
            readTimeoutMs = 30_000,
        )
        try {
            val status = conn.responseCode
            val text = HttpSupport.readBody(conn)
            if (status !in 200..299) {
                throw KiroHttpException(status, text)
            }
            return JsonParser.parseString(text).asJsonObject
        } finally {
            conn.disconnect()
        }
    }

    private fun parseExpiresAt(el: JsonElement?): Long {
        if (el == null || el.isJsonNull) return 0L
        if (el.isJsonPrimitive && el.asJsonPrimitive.isNumber) {
            val n = el.asLong
            return if (n < 100_000_000_000L) n * 1000L else n
        }
        val text = el.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        if (text.isEmpty()) return 0L
        return runCatching { Instant.parse(text).toEpochMilli() }
            .getOrElse { runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrDefault(0L) }
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun randomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256UrlSafe(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun JsonObject.doubleOrNull(name: String): Double? =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asDouble }.getOrNull() }
}

internal class KiroHttpException(val status: Int, val body: String) :
    RuntimeException("Kiro HTTP $status: ${body.take(240)}")
