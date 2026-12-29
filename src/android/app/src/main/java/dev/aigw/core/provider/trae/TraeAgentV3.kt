package dev.aigw.core.provider.trae

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.aigw.core.util.long
import dev.aigw.core.util.objOrNull
import dev.aigw.core.util.randomHex
import dev.aigw.core.util.str
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Trae Agent v3 通道（`POST /api/agent/v3/create_agent_task`）。
 * 移植自 magpie-plugins/packages/trae/agentv3.mjs。
 */
object TraeAgentV3 {

    private val random = SecureRandom()

    private val BASE_KEY = byteArrayOf(
        0x61, 0x95.toByte(), 0xf2.toByte(), 0x4c, 0xa4.toByte(), 0xd4.toByte(), 0x30, 0xf8.toByte(),
        0xa4.toByte(), 0x83.toByte(), 0x3d, 0xe7.toByte(), 0xdb.toByte(), 0x8d.toByte(), 0xac.toByte(), 0x37,
        0xd1.toByte(), 0x48, 0xa0.toByte(), 0x84.toByte(), 0xe7.toByte(), 0x46, 0x4a, 0x35,
        0x1f, 0xfa.toByte(), 0x68, 0x58, 0x5c, 0x16, 0xb9.toByte(), 0x55,
    )

    data class SealedBody(
        val bodyBase64: String,
        val pinHex: String,
        val atSeconds: String,
    )

    /** AES-256-GCM 密封请求体，返回 Base64(nonce + ciphertext + tag)、pin 和时间戳。 */
    fun seal(plainJson: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): SealedBody {
        val salt = ByteArray(8).also { random.nextBytes(it) }
        val nonce = ByteArray(12).also { random.nextBytes(it) }
        val key = BASE_KEY.copyOf()
        for (i in 0 until 8) {
            key[i] = (key[i].toInt() xor salt[i].toInt()).toByte()
        }
        val atStr = nowSeconds.toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(atStr.toByteArray(Charsets.US_ASCII))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(nonce.size + encrypted.size)
        System.arraycopy(nonce, 0, combined, 0, nonce.size)
        System.arraycopy(encrypted, 0, combined, nonce.size, encrypted.size)
        return SealedBody(
            bodyBase64 = Base64.getEncoder().encodeToString(combined),
            pinHex = salt.joinToString("") { "%02x".format(it) },
            atSeconds = atStr,
        )
    }

    fun applyHeaders(
        c: HttpURLConnection,
        account: TraeAccount,
        region: TraeRegion,
        sealed: SealedBody,
        version: TraeVersion,
    ) {
        val trace = randomHex(16)
        val span = randomHex(8)
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "text/event-stream")
        c.setRequestProperty("User-Agent", "TraeClient/TTNet")
        c.setRequestProperty("Authorization", "Cloud-IDE-JWT ${account.accessToken}")
        c.setRequestProperty("X-Cloudide-Token", account.accessToken)
        c.setRequestProperty("X-Ide-Token", account.accessToken)
        if (account.uid.isNotEmpty()) c.setRequestProperty("X-Uid", account.uid)
        c.setRequestProperty("X-App-Id", TraeConstants.APP_ID)
        c.setRequestProperty("App-Version", TraeConstants.V3_CLIENT_VERSION)
        c.setRequestProperty("X-App-Version", TraeConstants.V3_CLIENT_VERSION)
        c.setRequestProperty("X-Ide-Version", TraeConstants.V3_CLIENT_VERSION)
        c.setRequestProperty("X-Ide-Version-Code", TraeConstants.V3_CLIENT_VERSION_CODE)
        c.setRequestProperty("X-App-Version-Code", TraeConstants.V3_CLIENT_VERSION_CODE)
        c.setRequestProperty("X-Ide-Version-Type", "stable")
        c.setRequestProperty("X-Plugin-Channel", if (region == TraeRegion.INTL) "stable" else "stable_cn")
        c.setRequestProperty("Package-Type", if (region == TraeRegion.INTL) "stable" else "stable_cn")
        c.setRequestProperty("X-Device-Id", account.deviceId)
        c.setRequestProperty("X-Machine-Id", account.machineId)
        c.setRequestProperty("X-Device-Type", "windows")
        c.setRequestProperty("X-Device-Cpu", "Intel")
        c.setRequestProperty("X-OS-Version", "Windows 11 Pro")
        c.setRequestProperty(
            "X-Device-Brand",
            URLEncoder.encode(version.deviceBrand.ifEmpty { "All Series" }, "UTF-8").replace("+", "%20"),
        )
        c.setRequestProperty("Request-Traffic-Type", "prod")
        c.setRequestProperty("X-User-Region", if (region == TraeRegion.INTL) "US" else "CN")
        c.setRequestProperty("X-Harness", "1")
        c.setRequestProperty("X-Bridge-Transport", "aha")
        c.setRequestProperty("X-Agent-Host-Type", "0")
        c.setRequestProperty("X-Lgw-Req-Sdk-Type", "3")
        c.setRequestProperty("X-Custom-Trace-Id", trace)
        c.setRequestProperty("Traceparent", "00-$trace-$span-01")
        c.setRequestProperty("X-Flow-Traceparent", "04-$trace-$span-01")
        c.setRequestProperty("X-Request-Id", "req_${UUID.randomUUID()}")
        c.setRequestProperty("X-Trae-Request-Id", UUID.randomUUID().toString())
        c.setRequestProperty("X-Request-Pin", sealed.pinHex)
        c.setRequestProperty("X-Requested-At", sealed.atSeconds)
        c.setRequestProperty("X-Requested-At-Ms", System.currentTimeMillis().toString())
    }

    /** 把 OpenAI 请求体转换为 Agent v3 `create_agent_task` 明文 JSON。 */
    fun buildPlainBody(openAiBody: String, account: TraeAccount, region: TraeRegion): String {
        val req = runCatching { JsonParser.parseString(openAiBody).asJsonObject }.getOrElse { JsonObject() }
        val model = req.str("model").trim().ifEmpty { TraeConstants.DEFAULT_CONFIG_NAME }
        val messages = req.get("messages") as? JsonArray ?: JsonArray()

        val systemParts = mutableListOf<String>()
        val conversationBlocks = mutableListOf<String>()
        val toolCallNames = mutableMapOf<String, String>()

        for (el in messages) {
            val m = el as? JsonObject ?: continue
            if (m.str("role").equals("assistant", ignoreCase = true)) {
                val calls = m.get("tool_calls") as? JsonArray
                if (calls != null) {
                    for (cEl in calls) {
                        val c = cEl as? JsonObject ?: continue
                        val cid = c.str("id")
                        val fnName = c.objOrNull("function")?.str("name").orEmpty().ifEmpty { c.str("name") }
                        if (cid.isNotEmpty() && fnName.isNotEmpty()) toolCallNames[cid] = fnName
                    }
                }
            }
        }

        for (el in messages) {
            val m = el as? JsonObject ?: continue
            val role = m.str("role").lowercase()
            val text = extractText(m.get("content"))
            when (role) {
                "system", "developer" -> if (text.isNotEmpty()) systemParts.add(text)
                "user" -> conversationBlocks.add("User: $text")
                "assistant" -> {
                    val sb = StringBuilder(if (text.isNotEmpty()) "Assistant: $text" else "Assistant:")
                    val calls = m.get("tool_calls") as? JsonArray
                    if (calls != null) {
                        for (cEl in calls) {
                            val c = cEl as? JsonObject ?: continue
                            val fn = c.objOrNull("function")
                            val name = fn?.str("name")?.trim().orEmpty().ifEmpty { c.str("name").trim() }
                            val argsEl = fn?.get("arguments") ?: c.get("arguments")
                            val args = when {
                                argsEl == null || argsEl.isJsonNull -> ""
                                argsEl.isJsonPrimitive -> argsEl.asString
                                else -> argsEl.toString()
                            }
                            sb.append("\n[Assistant called tool ").append(name)
                                .append(" (call_id=").append(c.str("id"))
                                .append(") with arguments: ").append(args).append(']')
                        }
                    }
                    conversationBlocks.add(sb.toString())
                }
                "tool", "function" -> {
                    val cid = m.str("tool_call_id")
                    val name = m.str("name").trim().ifEmpty { toolCallNames[cid].orEmpty() }
                    val label = if (name.isNotEmpty()) ", name=$name" else ""
                    conversationBlocks.add("Tool result (call_id=$cid$label):\n$text")
                }
                else -> if (text.isNotEmpty()) conversationBlocks.add("$role: $text")
            }
        }

        val systemText = systemParts.joinToString("\n\n")
        val promptText = conversationBlocks.joinToString("\n\n")
        val fullPrompt = if (systemText.isNotEmpty()) "$systemText\n\n$promptText" else promptText

        val queryArr = JsonArray().apply {
            add(JsonObject().apply {
                addProperty("type", "text")
                add("data", JsonObject().apply { addProperty("content", fullPrompt) })
            })
        }
        val queryStr = queryArr.toString()

        val toolsInfo = buildMcpTools(req)
        val variables = buildVariables(account, model, fullPrompt, systemText)

        val body = JsonObject().apply {
            add("agent_id", com.google.gson.JsonNull.INSTANCE)
            add("tunnel_id", com.google.gson.JsonNull.INSTANCE)
            addProperty("is_custom_model", false)
            addProperty("provider", "")
            addProperty("conversation_id", UUID.randomUUID().toString())
            addProperty("session_id", randomHex(12))
            addProperty("user_id", account.uid)
            addProperty("device_id", account.deviceId)
            addProperty("ide_version", TraeConstants.V3_CLIENT_VERSION)
            addProperty("plugin_channel", if (region == TraeRegion.INTL) "stable" else "stable_cn")
            addProperty("agent_type", "solo_agent")
            addProperty("function", "solo_agent")
            addProperty("config_name", model)
            addProperty("model_name", model)
            addProperty("config_source", 1)
            addProperty("agent_version", "v3")
            addProperty("mode_type", 2)
            addProperty("is_solo_mode", true)
            addProperty("session_type", "side_chat")
            addProperty("permission_profile_id", "auto_approval")
            add("extra", JsonObject().apply {
                addProperty("auth_token", account.accessToken)
                addProperty("user_scope", "marscode")
            })
            addProperty("query", queryStr)
            add("user_input", JsonObject().apply {
                addProperty("id", randomHex(12))
                add("messages", JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("type", "text")
                        addProperty("text_content", fullPrompt)
                    })
                })
                addProperty("query", queryStr)
            })
            add("history_id_list", JsonArray())
            add("missing_history", com.google.gson.JsonNull.INSTANCE)
            add("available_tool_list", JsonArray())
            add("mcp_tool_list", toolsInfo.first)
            add("mcp_tool_name", toolsInfo.second)
            add("render_context", JsonObject().apply {
                addProperty("variables", variables.toString())
                add("references", JsonObject())
            })
            addProperty("request_seq", 1)
            add("queue_id", com.google.gson.JsonNull.INSTANCE)
            add("custom_agent_list", JsonArray())
            add("custom_subagent_info", JsonObject())
            add("extra_config", JsonObject().apply {
                addProperty("disable_parallel_agent", true)
                addProperty("enable_todo_list", true)
                addProperty("enable_core_memory", false)
                addProperty("enable_ask_user_question_tool_user_config", true)
                addProperty("enable_init_command_user_config", false)
                addProperty("enable_chat_memory_user_config", false)
                addProperty("enable_cloud_memory_client_config", false)
                addProperty("disable_exit_plan_mode_tool", true)
                add("visible_session_ids", com.google.gson.JsonNull.INSTANCE)
                addProperty("hooks_configured", false)
            })
            add("skill_list", JsonArray())
            addProperty("skill_list_changed", false)
            addProperty("access_type", 0)
            addProperty("is_remote_req", false)
            addProperty("mcp_folder_base_path", "")
            addProperty("enable_decouple_model_extra_config", true)
            addProperty("history_message_limit", 600)
            add("raw_rules", JsonArray())
        }
        val effort = req.str("reasoning_effort").trim()
        if (effort.isNotEmpty()) {
            body.addProperty("reasoning_effort_level", effort)
        }
        return body.toString()
    }

    private fun extractText(content: JsonElement?): String = extractMessageText(content, "[image]")

    internal fun extractMessageText(content: JsonElement?, imagePlaceholder: String): String {
        if (content == null || content.isJsonNull) return ""
        if (content.isJsonPrimitive) return content.asString
        if (content.isJsonArray) {
            return content.asJsonArray.mapNotNull { part ->
                when {
                    part.isJsonPrimitive -> part.asString
                    part.isJsonObject -> {
                        val obj = part.asJsonObject
                        val type = obj.str("type")
                        when {
                            type in listOf("text", "input_text", "output_text", "") && obj.has("text") ->
                                obj.str("text").ifEmpty { obj.str("content") }
                            type in listOf("image_url", "image", "input_image") || obj.has("image_url") ->
                                imagePlaceholder
                            else -> null
                        }
                    }
                    else -> null
                }
            }.filter { it.isNotEmpty() }.joinToString("\n").trim()
        }
        return ""
    }

    private val DISPATCH_TOOLS = setOf(
        "ToolSearch", "DeferExecuteTool", "Agent", "SendMessage", "new_context", "run_mcp",
    )

    private fun buildMcpTools(req: JsonObject): Pair<JsonArray, JsonObject> {
        val choice = req.get("tool_choice")
        if (choice != null && choice.isJsonPrimitive && choice.asString == "none") {
            return JsonArray() to JsonObject()
        }
        val toolsArr = req.get("tools") as? JsonArray ?: return JsonArray() to JsonObject()
        val declared = LinkedHashMap<String, JsonObject>()
        for (el in toolsArr) {
            val t = el as? JsonObject ?: continue
            val fn = t.objOrNull("function") ?: t
            val name = fn.str("name").trim()
            if (name.isEmpty() || declared.containsKey(name)) continue
            declared[name] = fn
        }
        if (declared.isEmpty()) return JsonArray() to JsonObject()

        val declaredNames = declared.keys
        val mcpTools = JsonArray()
        val nameList = JsonArray()
        for ((name, fn) in declared) {
            var label = name
            if (name in DISPATCH_TOOLS) {
                while (label in declaredNames) label = "client_$label"
            }
            val schemaEl = fn.get("parameters")
            val schemaStr = when {
                schemaEl == null || schemaEl.isJsonNull -> """{"type":"object","properties":{}}"""
                schemaEl.isJsonPrimitive -> schemaEl.asString
                else -> schemaEl.toString()
            }
            mcpTools.add(JsonObject().apply {
                addProperty("name", name)
                addProperty("full_label", label)
                addProperty("description", fn.str("description"))
                addProperty("input_schema", schemaStr)
            })
            nameList.add(name)
        }

        val list = JsonArray().apply {
            add(JsonObject().apply {
                addProperty("server_name", "client")
                addProperty("defer_loading_server_name", "client")
                add("tools", mcpTools)
            })
        }
        val namesObj = JsonObject().apply { add("client", nameList) }
        return list to namesObj
    }

    private fun buildVariables(
        account: TraeAccount,
        model: String,
        prompt: String,
        system: String,
    ): JsonObject {
        val tz = TimeZone.getTimeZone("Asia/Shanghai")
        val now = Date()
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(now)
        val stampStr = SimpleDateFormat("yyyyMMdd 00:00:00, EEEE", Locale.US).apply { timeZone = tz }.format(now)

        return JsonObject().apply {
            addProperty("agent_name", "Agent")
            addProperty("agent_type", "solo_agent")
            addProperty("is_solo_mode", true)
            addProperty("is_in_chat_mode", false)
            addProperty("is_in_plan_v2", true)
            addProperty("finish_tool_name", "finish")
            addProperty("response_can_be_text", true)
            addProperty("native_function_call", true)
            addProperty("is_auto_mode", false)
            addProperty("powered_by", model)
            addProperty("date", dateStr)
            addProperty("current_time", stampStr)
            addProperty("user_timezone", "Asia/Shanghai")
            addProperty("workspace_folder", "")
            addProperty("workspace_folders", "")
            addProperty("workspace_rule", "")
            addProperty("global_rule", "")
            add("left_turns", com.google.gson.JsonNull.INSTANCE)
            addProperty("enable_multi_agent_reader", false)
            add("sub_agents", com.google.gson.JsonNull.INSTANCE)
            add("parent_agent_instruction", com.google.gson.JsonNull.INSTANCE)
            add("user_auto_run_prompt", com.google.gson.JsonNull.INSTANCE)
            if (system.isNotEmpty()) addProperty("custom_agent_prompt", system) else add("custom_agent_prompt", com.google.gson.JsonNull.INSTANCE)
            addProperty("system_type", "Windows")
            addProperty("locale", "zh-cn")
            addProperty("language_settings", "zh-cn")
            addProperty("environment_context", "")
            addProperty("os_version", "Windows 11 Pro")
            add("available_commands", com.google.gson.JsonNull.INSTANCE)
            addProperty("actived_environments", "")
            addProperty("supported_environments", "")
            addProperty("init_env_enabled", "true")
            addProperty("has_terminal_info", true)
            addProperty("max_terminals_count", 5)
            addProperty("available_terminals_count", 0)
            addProperty(
                "available_terminals",
                "<available_terminal>\nNo available terminals. Running command will automatically create a new terminal.\n</available_terminal>",
            )
            addProperty("terminal_shell_type", "powershell7+")
            add("memory_info", com.google.gson.JsonNull.INSTANCE)
            addProperty("project_chat_memory_folder", "")
            addProperty("chat_memory_folder", "")
            addProperty("project_id_for_chat_memory", "")
            addProperty("enable_chat_memory_with_history", false)
            addProperty("enable_todo_list", true)
            addProperty("empty_todo_list", true)
            addProperty("current_filename", "")
            addProperty("brand", "Trae")
            addProperty("hash_workspace", false)
            addProperty("hash_code", 0)
            addProperty("hash_file", 0)
            addProperty("hash_folder", 0)
            addProperty("is_command", false)
            addProperty("identifier", "")
            addProperty("is_inline_chat", false)
            addProperty("badge_clickable", true)
            addProperty("workspace_path", "")
            add("file_path", com.google.gson.JsonNull.INSTANCE)
            addProperty("is_workspace_folder_changed", false)
            addProperty("is_worktree", false)
            addProperty("home_dir", "")
            addProperty("unique_user_id", account.deviceId.ifEmpty { account.uid })
            addProperty("workspace_id", "")
            addProperty("user_data_dir", "")
            add("skills_dir", com.google.gson.JsonNull.INSTANCE)
            add("vm_session_base_dir", com.google.gson.JsonNull.INSTANCE)
            add("work_dir", com.google.gson.JsonNull.INSTANCE)
            add("upload_dir", com.google.gson.JsonNull.INSTANCE)
            add("design_libraries_dir", com.google.gson.JsonNull.INSTANCE)
            add("enable_terminal_tool", com.google.gson.JsonNull.INSTANCE)
            add("enable_plan_mode", com.google.gson.JsonNull.INSTANCE)
            addProperty("language", "")
            addProperty("raw_input", prompt)
            addProperty("input", prompt)
            addProperty("doc_type", "")
            addProperty("sandbox_mode_enabled", "true")
            addProperty("sandbox_filesystem_config", "")
            add("sandbox_network_config", com.google.gson.JsonNull.INSTANCE)
            add("ralph_loop_context", com.google.gson.JsonNull.INSTANCE)
            add("is_scheduled_task", com.google.gson.JsonNull.INSTANCE)
        }
    }
}

/**
 * 将 `create_agent_task` 返回的 SSE 事件流归一化为 [SoloEvent]，
 * 复用现有 [OpenAiSseTranslator] 和 [OpenAiAggregator]。
 */
class AgentV3SseParser {
    private var event = ""
    private val data = StringBuilder()

    private val traeOwnTools = setOf("ToolSearch", "DeferExecuteTool", "Agent", "SendMessage", "new_context")
    private val pendingToolCalls = LinkedHashMap<String, PendingCall>()

    private data class PendingCall(
        val id: String,
        var name: String,
        val pieces: MutableList<String> = mutableListOf(),
    )

    fun feed(rawLine: String): SoloEvent? {
        val line = rawLine.trimEnd('\r', '\n')
        if (line.isEmpty()) {
            if (event.isEmpty() && data.isEmpty()) return null
            val name = event
            val payload = data.toString()
            event = ""
            data.setLength(0)
            return parse(name, payload)
        }
        return when {
            line.startsWith("event:") -> {
                event = line.removePrefix("event:").trim()
                null
            }
            line.startsWith("data:") -> {
                data.append(line.removePrefix("data:").trimStart())
                null
            }
            else -> null
        }
    }

    private fun parse(name: String, payload: String): SoloEvent? {
        if (payload.isEmpty()) return SoloEvent.Named(name)
        val raw = runCatching { JsonParser.parseString(payload).asJsonObject }.getOrNull() ?: return null
        if (raw.str("parent_agent_run_id").isNotEmpty()) return SoloEvent.Named(name)

        return when (name) {
            "error" -> {
                val errObj = raw.objOrNull("error")
                val code = when {
                    raw.has("code") -> raw.long("code")
                    errObj != null && errObj.has("code") -> errObj.long("code")
                    else -> 0L
                }
                val msg = raw.str("message").ifEmpty { raw.str("msg") }
                    .ifEmpty { errObj?.str("message").orEmpty() }
                    .ifEmpty { "Trae Agent v3 返回错误" }
                SoloEvent.Failure(code, msg)
            }
            "thought", "output", "message" -> {
                val reasoning = raw.str("reasoning_content")
                val content = if (name == "thought") raw.str("thought") else raw.str("response").ifEmpty { raw.str("content") }
                if (content.isEmpty() && reasoning.isEmpty()) SoloEvent.Named(name)
                else SoloEvent.Output(response = content, reasoning = reasoning, toolCalls = null)
            }
            "tool_call" -> {
                val reqLocal = raw.get("require_local_execution")
                if (reqLocal != null && reqLocal.isJsonPrimitive && !reqLocal.asBoolean) {
                    return SoloEvent.Named(name)
                }
                val id = raw.str("toolcall_id").ifEmpty { raw.str("tool_call_id") }.ifEmpty { raw.str("toolCallId") }
                val toolName = raw.str("tool_name").ifEmpty { raw.str("name") }
                if (id.isEmpty() && toolName.isEmpty()) return SoloEvent.Named(name)
                val key = id.ifEmpty { "name:$toolName" }
                val pending = pendingToolCalls.getOrPut(key) {
                    PendingCall(id = id.ifEmpty { "call_${UUID.randomUUID().toString().replace("-", "").take(16)}" }, name = toolName)
                }
                if (toolName.isNotEmpty()) pending.name = toolName
                val argsEl = raw.get("arguments") ?: raw.get("args")
                if (argsEl != null && !argsEl.isJsonNull) {
                    pending.pieces.add(if (argsEl.isJsonPrimitive) argsEl.asString else argsEl.toString())
                }
                SoloEvent.Named(name)
            }
            "token_usage" -> {
                val usage = raw.objOrNull("usage") ?: raw
                SoloEvent.Usage(usage)
            }
            "turn_completion", "done", "chat_done" -> {
                val emittedCalls = buildEmittedToolCalls()
                val rawFinish = raw.str("finish_reason").ifEmpty { raw.str("stop_reason") }.lowercase()
                val finish = when (rawFinish) {
                    "end_turn", "stop" -> if (emittedCalls.size() > 0) "tool_calls" else "stop"
                    "tool_use", "tool_calls" -> "tool_calls"
                    "max_tokens", "length" -> "length"
                    "content_filter" -> "content_filter"
                    else -> if (emittedCalls.size() > 0) "tool_calls" else "stop"
                }
                if (emittedCalls.size() > 0) {
                    // 先通过 Output 把解包后的 toolCalls 发给 Translator，Done 事件留在后面
                    // 注：OpenAiSseTranslator.translate(Done) 会根据之前是否收到 tool_calls 决定 finish_reason
                    pendingDoneFinish = finish
                    SoloEvent.Output(response = "", reasoning = "", toolCalls = emittedCalls)
                } else {
                    SoloEvent.Done(finish)
                }
            }
            else -> SoloEvent.Named(name)
        }
    }

    var pendingDoneFinish: String? = null
        private set

    fun consumePendingDone(): SoloEvent.Done? {
        val f = pendingDoneFinish ?: return null
        pendingDoneFinish = null
        return SoloEvent.Done(f)
    }

    private fun buildEmittedToolCalls(): JsonArray {
        val arr = JsonArray()
        for ((idx, call) in pendingToolCalls.values.withIndex()) {
            if (call.name in traeOwnTools) continue
            val mergedArgs = mergePieces(call.pieces)
            val unwrapped = unwrapRunMcp(call.name, mergedArgs) ?: continue
            val finalName = if (unwrapped.first.startsWith("client_")) unwrapped.first.removePrefix("client_") else unwrapped.first
            arr.add(JsonObject().apply {
                addProperty("index", idx)
                addProperty("id", call.id)
                addProperty("type", "function")
                add("function", JsonObject().apply {
                    addProperty("name", finalName)
                    addProperty("arguments", unwrapped.second.toString())
                })
            })
        }
        pendingToolCalls.clear()
        return arr
    }

    private fun mergePieces(pieces: List<String>): JsonObject {
        val keys = LinkedHashMap<String, Any?>()
        val strBuilder = LinkedHashMap<String, String>()
        for (p in pieces) {
            val obj = runCatching { JsonParser.parseString(p).asJsonObject }.getOrNull() ?: continue
            for ((k, v) in obj.entrySet()) {
                if (v.isJsonPrimitive && v.asJsonPrimitive.isString) {
                    val s = v.asString
                    if (s.isEmpty()) continue
                    val prev = strBuilder[k].orEmpty()
                    strBuilder[k] = if (prev.isNotEmpty() && s.startsWith(prev)) s else prev + s
                } else {
                    keys[k] = v
                }
            }
        }
        val out = JsonObject()
        for ((k, v) in strBuilder) out.addProperty(k, v)
        for ((k, v) in keys) {
            if (!out.has(k) && v is JsonElement) out.add(k, v)
        }
        return out
    }

    private fun unwrapRunMcp(name: String, args: JsonObject): Pair<String, JsonObject>? {
        if (name != "run_mcp") return name to args
        val serverName = args.str("server_name")
        if (serverName.isNotEmpty() && serverName != "client") return null
        val innerName = args.str("tool_name").ifEmpty { args.str("name") }.trim()
        if (innerName.isEmpty()) return null
        val innerArgsEl = args.get("args") ?: args.get("arguments")
        val innerArgs = when {
            innerArgsEl == null || innerArgsEl.isJsonNull -> JsonObject()
            innerArgsEl.isJsonObject -> innerArgsEl.asJsonObject
            innerArgsEl.isJsonPrimitive -> runCatching { JsonParser.parseString(innerArgsEl.asString).asJsonObject }
                .getOrElse { JsonObject().apply { addProperty("arguments", innerArgsEl.asString) } }
            else -> JsonObject()
        }
        return innerName to innerArgs
    }
}
