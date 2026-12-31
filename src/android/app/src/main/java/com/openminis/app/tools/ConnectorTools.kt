package com.openminis.app.tools

import android.content.Context
import android.util.Base64
import com.openminis.app.data.connector.ConnectorDirectStore
import com.openminis.app.data.connector.ConnectorOAuthManager
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.AgentToolParam
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * 内置直连连接器工具：支持直接通过钉钉群 Webhook 发通知，以及直连 Gmail / Outlook 收发邮件。
 */
object ConnectorTools {

    const val TOOL_CONNECTOR_ACTION = "connector_action"

    fun definition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_CONNECTOR_ACTION,
        description = "Interact directly with configured built-in connectors (DingTalk Webhook, Gmail, Outlook). " +
            "Use action='status' to inspect which connectors are configured before sending or reading.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise 4-8 word summary shown to the user (e.g. '发送钉钉通知' or '查看 Gmail 收件箱')."),
            "action" to AgentToolParam(
                "string",
                "Action to perform.",
                enumValues = listOf("status", "dingtalk_send", "mail_send", "mail_list"),
            ),
            "provider" to AgentToolParam(
                "string",
                "Mail provider for mail_send / mail_list: 'gmail' or 'outlook'.",
                enumValues = listOf("gmail", "outlook"),
            ),
            "title" to AgentToolParam("string", "Message title (for dingtalk_send markdown mode)."),
            "content" to AgentToolParam("string", "Message body text (for dingtalk_send or mail_send)."),
            "msg_type" to AgentToolParam("string", "DingTalk message type: 'text' or 'markdown' (default 'text').", enumValues = listOf("text", "markdown")),
            "to" to AgentToolParam("string", "Recipient email address (for mail_send)."),
            "subject" to AgentToolParam("string", "Email subject (for mail_send)."),
            "limit" to AgentToolParam("integer", "Maximum recent emails to list (1-15, default 5)."),
        ),
        required = listOf("tool_title", "action"),
        propertyOrdering = listOf("tool_title", "action", "provider", "title", "content", "msg_type", "to", "subject", "limit"),
    )

    fun execute(context: Context, argsJson: String): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val action = obj.optString("action", "").trim().lowercase()
            val toolTitle = obj.optString("tool_title", "连接器操作").ifBlank { "连接器操作" }

            when (action) {
                "status" -> {
                    fun descMail(id: String, name: String): String {
                        val oauth = ConnectorDirectStore.getOAuthConfig(context, id)
                        if (oauth?.hasValidToken == true) {
                            val acct = oauth.accountLabel.ifBlank { "已授权" }
                            return "- $name: 已通过 OAuth 2.0 连接 ($acct)"
                        }
                        val mail = ConnectorDirectStore.getMailConfig(context, id)
                        return if (mail != null) "- $name: 已通过账号密码连接 (${mail.email})" else "- $name: 未配置"
                    }
                    val dingActiveToken = ConnectorOAuthManager.ensureValidAccessToken(context, ConnectorDirectStore.ID_DINGTALK)
                    val dingOauth = ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)
                    val dingWebhook = ConnectorDirectStore.getDingTalkConfig(context)
                    val dingDesc = when {
                        !dingActiveToken.isNullOrBlank() || dingOauth?.hasValidToken == true ->
                            "- 钉钉: 已通过 OAuth 2.0 连接 (${dingOauth?.accountLabel?.ifBlank { "已授权" } ?: "已授权"})"
                        dingWebhook != null -> "- 钉钉: 已连接群机器人 Webhook"
                        else -> "- 钉钉: 未配置"
                    }
                    val msg = buildString {
                        append("连接器状态：\n")
                        append(descMail(ConnectorDirectStore.ID_GMAIL, "Gmail")).append('\n')
                        append(descMail(ConnectorDirectStore.ID_OUTLOOK, "Outlook")).append('\n')
                        append(dingDesc)
                    }
                    ToolExecutionResult(msg, true, toolTitle = toolTitle)
                }

                "dingtalk_send" -> {
                    val cfg = ConnectorDirectStore.getDingTalkConfig(context)
                        ?: run {
                            val hasOAuth = ConnectorDirectStore.getOAuthConfig(context, ConnectorDirectStore.ID_DINGTALK)?.hasValidToken == true
                            val tip = if (hasOAuth) {
                                "Error: 当前钉钉已通过个人 OAuth 连接；发送群消息需在「设置 → 连接器 → 钉钉」高级选项中绑定群机器人 Webhook。"
                            } else {
                                "Error: 钉钉连接器未配置，请前往「设置 → 连接器 → 钉钉」完成授权或绑定 Webhook。"
                            }
                            return ToolExecutionResult(tip, false, toolTitle = toolTitle)
                        }
                    val content = obj.optString("content", "").trim()
                    if (content.isEmpty()) {
                        return ToolExecutionResult("Error: content is required for dingtalk_send", false, toolTitle = toolTitle)
                    }
                    val msgType = obj.optString("msg_type", "text").lowercase()
                    val title = obj.optString("title", "OpenMinis 通知").ifBlank { "OpenMinis 通知" }
                    val resp = sendDingTalkWebhook(cfg, msgType, title, content)
                    ToolExecutionResult("钉钉消息已发送：$resp", true, toolTitle = toolTitle)
                }

                "mail_send" -> {
                    val provider = obj.optString("provider", "gmail").trim().lowercase()
                    val to = obj.optString("to", "").trim()
                    val subject = obj.optString("subject", "").trim()
                    val content = obj.optString("content", "").trim()
                    if (to.isEmpty() || subject.isEmpty() || content.isEmpty()) {
                        return ToolExecutionResult("Error: to, subject, and content are required for mail_send", false, toolTitle = toolTitle)
                    }
                    val oauthToken = ConnectorOAuthManager.ensureValidAccessToken(context, provider)
                    if (oauthToken != null) {
                        if (provider == ConnectorDirectStore.ID_GMAIL) {
                            sendGmailViaRest(oauthToken, to, subject, content)
                        } else {
                            sendOutlookViaGraph(oauthToken, to, subject, content)
                        }
                        ToolExecutionResult("邮件已通过 $provider OAuth API 发送至 $to。", true, toolTitle = toolTitle)
                    } else {
                        val cfg = ConnectorDirectStore.getMailConfig(context, provider)
                            ?: return ToolExecutionResult("Error: $provider 未授权，请前往「设置 → 连接器」完成 OAuth 登录。", false, toolTitle = toolTitle)
                        sendSmtpMail(cfg, to, subject, content)
                        ToolExecutionResult("邮件已通过 ${cfg.email} 发送至 $to。", true, toolTitle = toolTitle)
                    }
                }

                "mail_list" -> {
                    val provider = obj.optString("provider", "gmail").trim().lowercase()
                    val limit = obj.optInt("limit", 5).coerceIn(1, 15)
                    val oauthToken = ConnectorOAuthManager.ensureValidAccessToken(context, provider)
                    val mails = if (oauthToken != null) {
                        if (provider == ConnectorDirectStore.ID_GMAIL) {
                            listGmailViaRest(oauthToken, limit)
                        } else {
                            listOutlookViaGraph(oauthToken, limit)
                        }
                    } else {
                        val cfg = ConnectorDirectStore.getMailConfig(context, provider)
                            ?: return ToolExecutionResult("Error: $provider 未授权，请前往「设置 → 连接器」完成 OAuth 登录。", false, toolTitle = toolTitle)
                        listRecentImapMails(cfg, limit)
                    }
                    ToolExecutionResult(mails, true, toolTitle = toolTitle)
                }

                else -> ToolExecutionResult("Error: Unknown connector_action '$action'", false, toolTitle = toolTitle)
            }
        } catch (e: Exception) {
            ToolExecutionResult("Error executing connector_action: ${e.message}", false)
        }
    }

    private fun sendDingTalkWebhook(
        cfg: ConnectorDirectStore.DingTalkConfig,
        msgType: String,
        title: String,
        content: String,
    ): String {
        var targetUrl = cfg.webhookUrl
        if (cfg.secret.isNotBlank()) {
            val timestamp = System.currentTimeMillis()
            val stringToSign = "$timestamp\n${cfg.secret}"
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(cfg.secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            val signData = mac.doFinal(stringToSign.toByteArray(Charsets.UTF_8))
            val sign = URLEncoder.encode(Base64.encodeToString(signData, Base64.NO_WRAP), "UTF-8")
            val sep = if (targetUrl.contains("?")) "&" else "?"
            targetUrl = "$targetUrl${sep}timestamp=$timestamp&sign=$sign"
        }

        val payload = JSONObject().apply {
            if (msgType == "markdown") {
                put("msgtype", "markdown")
                put("markdown", JSONObject().apply {
                    put("title", title)
                    put("text", content)
                })
            } else {
                put("msgtype", "text")
                put("text", JSONObject().apply {
                    put("content", content)
                })
            }
        }

        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        conn.outputStream.use { os ->
            os.write(payload.toString().toByteArray(Charsets.UTF_8))
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: $body")
        }
        return body.ifBlank { "OK" }
    }

    private fun sendSmtpMail(
        cfg: ConnectorDirectStore.MailConfig,
        to: String,
        subject: String,
        body: String,
    ) {
        val isGmail = cfg.providerId == ConnectorDirectStore.ID_GMAIL
        val host = if (isGmail) "smtp.gmail.com" else "smtp-mail.outlook.com"
        val socketFactory = SSLSocketFactory.getDefault() as SSLSocketFactory

        val socket: Socket = if (isGmail) {
            (socketFactory.createSocket(host, 465) as SSLSocket).apply { soTimeout = 20000 }
        } else {
            Socket(host, 587).apply { soTimeout = 20000 }
        }

        var activeSocket = socket
        try {
            var reader = BufferedReader(InputStreamReader(activeSocket.getInputStream(), Charsets.UTF_8))
            var writer = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), Charsets.UTF_8))

            fun readResp(): String {
                val sb = StringBuilder()
                while (true) {
                    val line = reader.readLine() ?: break
                    sb.append(line).append('\n')
                    if (line.length >= 4 && line[3] == ' ') break
                    if (line.length < 4) break
                }
                val res = sb.toString()
                if (res.startsWith("4") || res.startsWith("5")) {
                    throw IllegalStateException("SMTP Error: ${res.trim()}")
                }
                return res
            }

            fun sendCmd(cmd: String): String {
                writer.write(cmd)
                writer.write("\r\n")
                writer.flush()
                return readResp()
            }

            readResp()
            sendCmd("EHLO openminis.local")
            if (!isGmail) {
                sendCmd("STARTTLS")
                activeSocket = (socketFactory.createSocket(activeSocket, host, 587, true) as SSLSocket).apply {
                    soTimeout = 20000
                }
                reader = BufferedReader(InputStreamReader(activeSocket.getInputStream(), Charsets.UTF_8))
                writer = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), Charsets.UTF_8))
                sendCmd("EHLO openminis.local")
            }

            sendCmd("AUTH LOGIN")
            sendCmd(Base64.encodeToString(cfg.email.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            sendCmd(Base64.encodeToString(cfg.secretOrPassword.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
            sendCmd("MAIL FROM:<${cfg.email}>")
            sendCmd("RCPT TO:<$to>")
            sendCmd("DATA")

            val encodedSubject = "=?UTF-8?B?${Base64.encodeToString(subject.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}?="
            val encodedBody = Base64.encodeToString(body.toByteArray(Charsets.UTF_8), Base64.DEFAULT)
            val mime = buildString {
                append("From: <${cfg.email}>\r\n")
                append("To: <$to>\r\n")
                append("Subject: $encodedSubject\r\n")
                append("MIME-Version: 1.0\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n")
                append("Content-Transfer-Encoding: base64\r\n\r\n")
                append(encodedBody)
                append("\r\n.")
            }
            sendCmd(mime)
            sendCmd("QUIT")
        } finally {
            runCatching { activeSocket.close() }
        }
    }

    private fun listRecentImapMails(
        cfg: ConnectorDirectStore.MailConfig,
        limit: Int,
    ): String {
        val host = if (cfg.providerId == ConnectorDirectStore.ID_GMAIL) "imap.gmail.com" else "outlook.office365.com"
        val socket = (SSLSocketFactory.getDefault().createSocket(host, 993) as SSLSocket).apply {
            soTimeout = 20000
        }
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            var tagNum = 1

            fun readUntilTag(tag: String): List<String> {
                val lines = mutableListOf<String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    lines.add(line)
                    if (line.startsWith("$tag ")) break
                }
                val last = lines.lastOrNull().orEmpty()
                if (!last.startsWith("$tag OK")) {
                    throw IllegalStateException("IMAP Error: $last")
                }
                return lines
            }

            fun cmd(command: String): List<String> {
                val tag = "A${tagNum++}"
                writer.write("$tag $command\r\n")
                writer.flush()
                return readUntilTag(tag)
            }

            reader.readLine() // greeting
            val escapedUser = cfg.email.replace("\"", "\\\"")
            val escapedPass = cfg.secretOrPassword.replace("\"", "\\\"")
            cmd("LOGIN \"$escapedUser\" \"$escapedPass\"")
            val selectLines = cmd("SELECT INBOX")
            var exists = 0
            for (line in selectLines) {
                val m = Regex("^\\*\\s+(\\d+)\\s+EXISTS", RegexOption.IGNORE_CASE).find(line)
                if (m != null) exists = m.groupValues[1].toIntOrNull() ?: 0
            }
            if (exists <= 0) {
                runCatching { cmd("LOGOUT") }
                return "收件箱为空。"
            }
            val start = (exists - limit + 1).coerceAtLeast(1)
            val fetchLines = cmd("FETCH $start:$exists (BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)])")
            runCatching { cmd("LOGOUT") }

            val sb = StringBuilder("最近 ${exists - start + 1} 封邮件（共 $exists 封）：\n")
            var seq = 0
            for (line in fetchLines) {
                when {
                    line.startsWith("* ") && line.contains("FETCH", ignoreCase = true) -> {
                        seq++
                        sb.append("\n[$seq] ")
                    }
                    line.startsWith("From:", ignoreCase = true) ||
                        line.startsWith("Subject:", ignoreCase = true) ||
                        line.startsWith("Date:", ignoreCase = true) -> {
                        sb.append(line.trim()).append(" | ")
                    }
                }
            }
            return sb.toString().trim()
        } finally {
            runCatching { socket.close() }
        }
    }

    // ------------------------------------------------------------------ OAuth REST API (Gmail / Microsoft Graph)

    private fun listGmailViaRest(accessToken: String, limit: Int): String {
        val listJson = httpGetJson("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=$limit", accessToken)
        val arr = listJson.optJSONArray("messages") ?: return "Gmail 收件箱为空。"
        if (arr.length() == 0) return "Gmail 收件箱为空。"

        val sb = StringBuilder("Gmail 最近 ${arr.length()} 封邮件：\n")
        for (i in 0 until arr.length()) {
            val id = arr.getJSONObject(i).getString("id")
            val msg = httpGetJson(
                "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date",
                accessToken,
            )
            val headers = msg.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
            var from = ""
            var subject = "(无主题)"
            var date = ""
            for (j in 0 until headers.length()) {
                val h = headers.getJSONObject(j)
                when (h.optString("name")) {
                    "From" -> from = h.optString("value")
                    "Subject" -> subject = h.optString("value").ifBlank { "(无主题)" }
                    "Date" -> date = h.optString("value")
                }
            }
            val snippet = msg.optString("snippet", "")
            sb.append("\n[${i + 1}] 主题：$subject\n发件人：$from | 时间：$date\n摘要：$snippet\n")
        }
        return sb.toString().trim()
    }

    private fun sendGmailViaRest(accessToken: String, to: String, subject: String, body: String) {
        val encodedSubject = "=?UTF-8?B?${Base64.encodeToString(subject.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)}?="
        val mime = buildString {
            append("To: $to\r\n")
            append("Subject: $encodedSubject\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
            append(body)
        }
        val raw = Base64.encodeToString(
            mime.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        val payload = JSONObject().put("raw", raw)
        httpPostJson("https://gmail.googleapis.com/gmail/v1/users/me/messages/send", accessToken, payload)
    }

    private fun listOutlookViaGraph(accessToken: String, limit: Int): String {
        val url = "https://graph.microsoft.com/v1.0/me/messages?\$top=$limit&\$select=subject,from,receivedDateTime,bodyPreview"
        val json = httpGetJson(url, accessToken)
        val arr = json.optJSONArray("value") ?: return "Outlook 收件箱为空。"
        if (arr.length() == 0) return "Outlook 收件箱为空。"

        val sb = StringBuilder("Outlook 最近 ${arr.length()} 封邮件：\n")
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val subject = item.optString("subject", "(无主题)").ifBlank { "(无主题)" }
            val fromAddr = item.optJSONObject("from")?.optJSONObject("emailAddress")?.optString("address").orEmpty()
            val time = item.optString("receivedDateTime", "")
            val preview = item.optString("bodyPreview", "")
            sb.append("\n[${i + 1}] 主题：$subject\n发件人：$fromAddr | 时间：$time\n摘要：$preview\n")
        }
        return sb.toString().trim()
    }

    private fun sendOutlookViaGraph(accessToken: String, to: String, subject: String, body: String) {
        val payload = JSONObject().apply {
            put("message", JSONObject().apply {
                put("subject", subject)
                put("body", JSONObject().apply {
                    put("contentType", "Text")
                    put("content", body)
                })
                put("toRecipients", JSONArray().apply {
                    put(JSONObject().apply {
                        put("emailAddress", JSONObject().put("address", to))
                    })
                })
            })
            put("saveToSentItems", true)
        }
        httpPostJson("https://graph.microsoft.com/v1.0/me/sendMail", accessToken, payload)
    }

    private fun httpGetJson(url: String, bearerToken: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Authorization", "Bearer $bearerToken")
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) throw IllegalStateException("HTTP $code: $text")
        return JSONObject(text)
    }

    private fun httpPostJson(url: String, bearerToken: String, body: JSONObject) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            throw IllegalStateException("HTTP $code: $err")
        }
    }
}
