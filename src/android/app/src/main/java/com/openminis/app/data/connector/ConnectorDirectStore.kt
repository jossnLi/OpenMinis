package com.openminis.app.data.connector

import android.content.Context
import android.content.SharedPreferences

/**
 * 直连型连接器（钉钉 Webhook、Gmail、Outlook）的本地凭据存储。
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

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    fun isConnected(context: Context, providerId: String): Boolean = when (providerId) {
        ID_DINGTALK -> getDingTalkConfig(context) != null
        ID_GMAIL, ID_OUTLOOK -> getMailConfig(context, providerId) != null
        else -> false
    }

    fun disconnect(context: Context, providerId: String) {
        val editor = prefs(context).edit()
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
