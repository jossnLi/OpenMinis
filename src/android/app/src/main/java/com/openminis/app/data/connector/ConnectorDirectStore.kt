package com.openminis.app.data.connector

import android.content.Context
import android.content.SharedPreferences

/**
 * 直连型连接器（Gmail、Outlook、钉钉）的本地凭据与 OAuth 2.0 Token 存储。
 */
object ConnectorDirectStore {
    private const val PREFS_NAME = "openminis_connector_direct"

    const val ID_GMAIL = "gmail"
    const val ID_OUTLOOK = "outlook"
    const val ID_DINGTALK = "dingtalk"

    data class DingTalkConfig(
        val webhookUrl: String,
        val secret: String = "",
    )

    data class MailConfig(
        val providerId: String,
        val email: String,
        val secretOrPassword: String,
    )

    data class OAuthConfig(
        val providerId: String,
        val clientId: String,
        val clientSecret: String = "",
        val redirectUri: String = "",
        val accessToken: String = "",
        val refreshToken: String = "",
        val expiresAtMs: Long = 0L,
        val accountLabel: String = "",
    ) {
        val hasValidToken: Boolean get() = accessToken.isNotBlank()
        val isExpiredSoon: Boolean
            get() = expiresAtMs > 0L && System.currentTimeMillis() >= (expiresAtMs - 60_000L)
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ------------------------------------------------------------------ OAuth 2.0 凭据

    fun saveOAuthClientMeta(
        context: Context,
        providerId: String,
        clientId: String,
        clientSecret: String = "",
        redirectUri: String = "",
    ) {
        prefs(context).edit()
            .putString("$providerId.oauth.clientId", clientId.trim())
            .putString("$providerId.oauth.clientSecret", clientSecret.trim())
            .putString("$providerId.oauth.redirectUri", redirectUri.trim())
            .apply()
    }

    fun saveOAuthTokens(
        context: Context,
        providerId: String,
        accessToken: String,
        refreshToken: String?,
        expiresInSec: Long,
        accountLabel: String? = null,
    ) {
        val expiresAt = if (expiresInSec > 0) System.currentTimeMillis() + expiresInSec * 1000L else 0L
        val editor = prefs(context).edit()
            .putString("$providerId.oauth.accessToken", accessToken.trim())
            .putLong("$providerId.oauth.expiresAtMs", expiresAt)
        if (!refreshToken.isNullOrBlank()) {
            editor.putString("$providerId.oauth.refreshToken", refreshToken.trim())
        }
        if (!accountLabel.isNullOrBlank()) {
            editor.putString("$providerId.oauth.accountLabel", accountLabel.trim())
        }
        editor.apply()
    }

    fun getOAuthConfig(context: Context, providerId: String): OAuthConfig? {
        val p = prefs(context)
        val clientId = p.getString("$providerId.oauth.clientId", null)?.trim().orEmpty()
        val accessToken = p.getString("$providerId.oauth.accessToken", null)?.trim().orEmpty()
        if (clientId.isEmpty() && accessToken.isEmpty()) return null
        return OAuthConfig(
            providerId = providerId,
            clientId = clientId,
            clientSecret = p.getString("$providerId.oauth.clientSecret", null)?.trim().orEmpty(),
            redirectUri = p.getString("$providerId.oauth.redirectUri", null)?.trim().orEmpty(),
            accessToken = accessToken,
            refreshToken = p.getString("$providerId.oauth.refreshToken", null)?.trim().orEmpty(),
            expiresAtMs = p.getLong("$providerId.oauth.expiresAtMs", 0L),
            accountLabel = p.getString("$providerId.oauth.accountLabel", null)?.trim().orEmpty(),
        )
    }

    // ------------------------------------------------------------------ Webhook / 传统直连兜底

    fun saveDingTalk(context: Context, webhookUrl: String, secret: String = "") {
        prefs(context).edit()
            .putString("dingtalk.webhook", webhookUrl.trim())
            .putString("dingtalk.secret", secret.trim())
            .apply()
    }

    fun getDingTalkConfig(context: Context): DingTalkConfig? {
        val url = prefs(context).getString("dingtalk.webhook", null)?.trim().orEmpty()
        if (url.isEmpty()) return null
        val secret = prefs(context).getString("dingtalk.secret", null)?.trim().orEmpty()
        return DingTalkConfig(webhookUrl = url, secret = secret)
    }

    fun saveMail(context: Context, providerId: String, email: String, secretOrPassword: String) {
        prefs(context).edit()
            .putString("$providerId.email", email.trim())
            .putString("$providerId.secret", secretOrPassword.trim())
            .apply()
    }

    fun getMailConfig(context: Context, providerId: String): MailConfig? {
        val email = prefs(context).getString("$providerId.email", null)?.trim().orEmpty()
        val secret = prefs(context).getString("$providerId.secret", null)?.trim().orEmpty()
        if (email.isEmpty() || secret.isEmpty()) return null
        return MailConfig(providerId = providerId, email = email, secretOrPassword = secret)
    }

    fun isConnected(context: Context, providerId: String): Boolean {
        if (getOAuthConfig(context, providerId)?.hasValidToken == true) return true
        return when (providerId) {
            ID_DINGTALK -> getDingTalkConfig(context) != null
            ID_GMAIL, ID_OUTLOOK -> getMailConfig(context, providerId) != null
            else -> false
        }
    }

    fun disconnect(context: Context, providerId: String) {
        val editor = prefs(context).edit()
        editor.remove("$providerId.oauth.accessToken")
        editor.remove("$providerId.oauth.refreshToken")
        editor.remove("$providerId.oauth.expiresAtMs")
        editor.remove("$providerId.oauth.accountLabel")
        when (providerId) {
            ID_DINGTALK -> {
                editor.remove("dingtalk.webhook")
                editor.remove("dingtalk.secret")
            }
            ID_GMAIL, ID_OUTLOOK -> {
                editor.remove("$providerId.email")
                editor.remove("$providerId.secret")
            }
        }
        editor.apply()
    }
}
