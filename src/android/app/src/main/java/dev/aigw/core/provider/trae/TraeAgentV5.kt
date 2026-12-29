package dev.aigw.core.provider.trae

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import dev.aigw.core.util.firstString
import dev.aigw.core.util.long
import dev.aigw.core.util.objOrNull
import dev.aigw.core.util.str
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.LinkedList
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Trae CN Agent v5 通道（`POST /api/agent/v5/generate`）。
 *
 * 自 2026-12-26 起，Trae CN 上游对旧 v3 端点（`llm_utils_chat` / `create_agent_task`）
 * 一律返回 4011 `access_rejected [U002]`，官方 3.4.44 客户端统一走本通道。
 * 移植并精简自 `magpie-plugins/packages/trae/v5bridge.mjs` 与 `v5template.json`。
 */
object TraeAgentV5 {

    private val random = SecureRandom()

    private val V5_ALIAS = mapOf(
        "Doubao_1_6" to "Doubao-Seed-Code",
        "doubao-for-auto" to "Doubao-Seed-Code",
    )

    private const val INPUT_TOKENS_BUDGET = 180_000
    private const val OMITTED_MSG = "[Earlier messages were omitted.]"
    private const val CUT_START = "[The start of this message was omitted.]\n"

    private const val BLACKLIST_COMMANDS =
        "rm, unlink, shred, del, erase, rd, rmdir, ri, Remove-Item, " +
            "/find\\s.*(-delete|(-exec|-execdir|-ok)\\s+(rm|rmdir|unlink|shred|del))\\b/i, " +
            "/\\[System\\.IO\\.\\w+\\]::Delete\\(.*\\)/i, " +
            "/git\\s.*(-f|--hard|--fd|--force|-D|-d|--delete)\\b/i, " +
            "/git\\s.*(filter-branch|filter-repo|rebase|restore|checkout|clean|stash\\s+(drop|clear))\\b/i, " +
            "/(mysql[_\\-A-Za-z0-9]*|mariadb[_\\-A-Za-z0-9]*|psql|pg_[_\\-A-Za-z0-9]*|sqlplus|sqlcmd|mssql-cli|mongo[_\\-A-Za-z0-9]*|redis-cli|hbase|cqlsh)\\s+.*(alter|delete|drop|truncate|remove|del|destroy|purge|clear|flush|unlink|flushdb|flushall|hdel|srem|zrem).*/i, " +
            "dd, truncate, mv, copy, xcopy, cpi, copy-item, mi, move, move-item, Set-Content, Out-File, kill, chmod, " +
            "/mkfs\\.\\w+\\b/, /curl\\s.*\\|\\s*(bash|sh|zsh)/i, /wget\\s.*\\|\\s*(bash|sh|zsh)/i, " +
            "/sudo\\s+(rm|chmod|chown|mkfs|dd|shred)/i, killall, pkill, chown"

    data class DeclaredTool(
        val name: String,
        val description: String,
        val parametersJson: String,
    )

    data class PreparedRequest(
        val url: String,
        val plainObj: JsonObject,
        val sealed: TraeAgentV3.SealedBody,
        val modelConfig: String,
        val tools: Map<String, DeclaredTool>,
    )

    fun seal(plainJson: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): TraeAgentV3.SealedBody =
        TraeAgentV3.seal(plainJson, nowSeconds)

    fun applyHeaders(
        c: HttpURLConnection,
        account: TraeAccount,
        region: TraeRegion,
        sealed: TraeAgentV3.SealedBody,
        version: TraeVersion,
    ) {
        val trace = randomHex(16)
        val span = randomHex(8)
        val ver = TraeConstants.V5_CLIENT_VERSION
        val code = TraeConstants.V5_CLIENT_VERSION_CODE
        val brand = version.deviceBrand.ifEmpty { TraeConstants.DEFAULT_DEVICE_BRAND }
            .replace("\r", "")
            .replace("\n", "")
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("Accept", "*/*")
        c.setRequestProperty("User-Agent", "TraeClient/TTNet")
        c.setRequestProperty("Authorization", "Cloud-IDE-JWT ${account.accessToken}")
        c.setRequestProperty("x-ide-token", account.accessToken)
        c.setRequestProperty("app-version", ver)
        c.setRequestProperty("package-type", if (region == TraeRegion.INTL) "stable" else "stable_cn")
        c.setRequestProperty("x-app-id", TraeConstants.APP_ID)
        c.setRequestProperty("x-app-version", ver)
        c.setRequestProperty("x-app-version-code", code)
        c.setRequestProperty("x-ide-version", ver)
        c.setRequestProperty("x-ide-version-code", code)
        c.setRequestProperty("x-ide-version-type", "stable")
        c.setRequestProperty("x-device-id", account.deviceId)
        c.setRequestProperty("x-device-brand", brand)
        c.setRequestProperty("x-device-cpu", "Intel")
        c.setRequestProperty("x-device-type", "windows")
        c.setRequestProperty("x-machine-id", account.machineId)
        c.setRequestProperty("x-os-version", "Windows 11 Pro")
        c.setRequestProperty("x-user-region", if (region == TraeRegion.INTL) "US" else "CN")
        c.setRequestProperty("x-harness", "1")
        c.setRequestProperty("x-bridge-transport", "aha")
        c.setRequestProperty("x-agent-host-type", "0")
        c.setRequestProperty("x-lgw-req-sdk-type", "3")
        c.setRequestProperty("x-trae-exec-review-capability", "exec_review_v1")
        c.setRequestProperty("x-custom-trace-id", trace)
        c.setRequestProperty("traceparent", "00-$trace-$span-01")
        c.setRequestProperty("x-flow-traceparent", "04-$trace-$span-01")
        c.setRequestProperty("x-request-id", "req_${UUID.randomUUID()}")
        c.setRequestProperty("x-trae-request-id", "req_${randomHex(12)}")
        c.setRequestProperty("x-lscbd-aid", "787976")
        c.setRequestProperty("x-ss-dp", "787976")
        c.setRequestProperty("x-lscbd-platform", "windows")
        c.setRequestProperty("x-ahanet-timeout", "86400")
        c.setRequestProperty("x-tt-trace-id", "00-$trace$span-$trace${span.take(6)}-01")
        c.setRequestProperty("referer", "https://trae-api-cn.mchost.guru/api/agent/v5/generate")
        c.setRequestProperty("x-request-pin", sealed.pinHex)
        c.setRequestProperty("x-requested-at", sealed.atSeconds)
        c.setRequestProperty("x-requested-at-ms", System.currentTimeMillis().toString())
    }

    /** 构造首轮 v5/generate 请求。 */
    fun buildRequest(
        openAiBody: String,
        account: TraeAccount,
        region: TraeRegion,
        functionName: String = "",
        resolvedModel: String = "",
    ): PreparedRequest? {
        val req = runCatching { JsonParser.parseString(openAiBody).asJsonObject }.getOrElse { JsonObject() }
        val rawModel = resolvedModel.ifEmpty { req.str("model") }
            .trim()
            .replace(Regex("^trae-cn/", RegexOption.IGNORE_CASE), "")
            .substringBefore("__")
            .ifEmpty { TraeConstants.DEFAULT_CONFIG_NAME }
        val cfg = V5_ALIAS[rawModel] ?: rawModel
        if (cfg.isEmpty()) return null

        val tools = parseDeclaredTools(req)
        val messages = req.get("messages") as? JsonArray ?: JsonArray()
        val prompt = buildBoundedPrompt(messages, tools)
        if (prompt.isBlank()) return null

        val finalPrompt = if (tools.isNotEmpty()) prompt + buildToolRule(tools) else prompt
        val umid = randomHex(12)
        val fn = functionName.trim().ifEmpty { "solo_agent" }
        val agentName = if (fn == "solo_agent") "Agent" else fn
        val effort = mapReasoningLevel(req.firstString("reasoning_effort", "reasoningEffort"))

        val variables = buildVariables(account, finalPrompt, umid, fn)
        val capabilities = buildCapabilities(tools)

        val agentObj = JsonObject().apply {
            addProperty("agent_type", fn)
            addProperty("agent_id", fn)
            addProperty("agent_name", agentName)
            addProperty("model_name", cfg)
            addProperty("config_name", cfg)
            addProperty("function", fn)
            addProperty("is_custom_model", false)
            addProperty("provider", "")
            addProperty("mode_type", 0)
            addProperty("config_source", 1)
            addProperty("access_type", 0)
        }

        val root = JsonObject().apply {
            add("run_context", JsonObject().apply {
                add("agent", agentObj)
                add("capabilities", capabilities)
                add("base_render_context", JsonObject().apply {
                    add("render_context", JsonObject().apply {
                        addProperty("variables", variables.toString())
                        add("references", JsonObject())
                    })
                })
            })
            add("input", JsonObject().apply {
                add("user_message", JsonObject().apply {
                    add("messages", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("type", "text")
                            addProperty("text_content", finalPrompt)
                        })
                    })
                    add("materials", buildMaterials())
                    addProperty("skill_list_changed", false)
                })
            })
            add("history_id_list", JsonArray())
            add("turn_context", JsonObject().apply {
                add("todo_list", JsonArray())
                add("explicit_skill_names", JsonArray())
                addProperty("is_user_retry", false)
                addProperty("todo_list_source", "todo")
            })
            add("options", JsonObject().apply {
                addProperty("reasoning_effort_level", effort)
            })
            add("render_state", JsonObject().apply {
                addProperty("current_mode", "")
                addProperty("plan_mode_activated", false)
                addProperty("notify_user_status", "")
            })
            add("turn", JsonObject().apply {
                addProperty("user_message_id", umid)
                addProperty("conversation_id", UUID.randomUUID().toString().replace("-", ""))
                addProperty("agent_run_id", "arun_${randomHex(10)}")
            })
            add("biz_context", JsonObject().apply {
                add("repo_urls", JsonNull.INSTANCE)
                addProperty("window_type", "Agent")
            })
            add("compaction_capabilities", JsonObject().apply {
                addProperty("recovery", true)
                addProperty("precompute", true)
                addProperty("finish_idle_precompute", true)
                addProperty("sync_wait_async", true)
            })
            addProperty("output_length_recovery_supported", true)
            add("trustlayer_context", JsonObject())
        }

        val sealed = seal(root.toString())
        val baseHost = region.billingHost.ifEmpty { region.agentHost }.trimEnd('/')
        return PreparedRequest(
            url = baseHost + TraeConstants.EP_AGENT_V5_CHAT,
            plainObj = root,
            sealed = sealed,
            modelConfig = cfg,
            tools = tools,
        )
    }

    /** 构造基于 `context_id` 与 `history_id_list` 的续接请求体。 */
    fun buildContinuationJson(
        prepared: PreparedRequest,
        contextId: String,
        historyIds: List<String>,
        inputObj: JsonObject,
    ): String {
        val root = JsonObject().apply {
            addProperty("context_id", contextId)
            add("history_id_list", JsonArray().apply { historyIds.forEach { add(it) } })
            add("input", inputObj)
            add("turn_context", prepared.plainObj.get("turn_context"))
            add("options", prepared.plainObj.get("options"))
            add("render_state", prepared.plainObj.get("render_state"))
            add("turn", prepared.plainObj.get("turn"))
            add("biz_context", prepared.plainObj.get("biz_context"))
            add("compaction_capabilities", prepared.plainObj.get("compaction_capabilities"))
            addProperty("output_length_recovery_supported", true)
            add("trustlayer_context", JsonObject())
        }
        return root.toString()
    }

    fun buildTextContinuationInput(text: String): JsonObject = JsonObject().apply {
        add("user_message", JsonObject().apply {
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("type", "text")
                    addProperty("text_content", text)
                })
            })
        })
    }

    fun buildToolResultsContinuationInput(results: JsonArray): JsonObject = JsonObject().apply {
        add("tool_results", JsonObject().apply {
            add("results", results)
            add("materials", JsonObject().apply {
                add("goal", JsonObject().apply { addProperty("reason", 4) })
                add("session_initial_items", JsonNull.INSTANCE)
            })
        })
    }

    internal fun mapReasoningLevel(effort: String): String = when (effort.trim().lowercase()) {
        "max", "xhigh", "extra_high" -> "extra_high"
        "low", "light", "minimal" -> "light"
        else -> "high"
    }

    private fun parseDeclaredTools(req: JsonObject): Map<String, DeclaredTool> {
        val choice = req.get("tool_choice")
        if (choice != null && choice.isJsonPrimitive && choice.asString == "none") return emptyMap()
        val arr = req.get("tools") as? JsonArray ?: return emptyMap()
        val out = LinkedHashMap<String, DeclaredTool>()
        for (el in arr) {
            val t = el as? JsonObject ?: continue
            val fn = t.objOrNull("function") ?: t
            val name = fn.str("name").trim()
            if (name.isEmpty() || out.containsKey(name)) continue
            val schemaEl = fn.get("parameters")
            val schemaStr = when {
                schemaEl == null || schemaEl.isJsonNull -> """{"type":"object","properties":{}}"""
                schemaEl.isJsonPrimitive -> schemaEl.asString
                else -> schemaEl.toString()
            }
            out[name] = DeclaredTool(name = name, description = fn.str("description"), parametersJson = schemaStr)
        }
        return out
    }

    private fun buildCapabilities(tools: Map<String, DeclaredTool>): JsonObject {
        val cap = JsonObject()
        if (tools.isNotEmpty()) {
            cap.add("available_tool_list", JsonArray().apply {
                add("ToolSearch")
                add("DeferExecuteTool")
            })
            val toolNames = JsonArray()
            val mcpTools = JsonArray()
            for (t in tools.values) {
                toolNames.add(t.name)
                mcpTools.add(JsonObject().apply {
                    addProperty("name", t.name)
                    add("label", JsonNull.INSTANCE)
                    addProperty("full_label", t.name)
                    addProperty("description", t.description)
                    addProperty("input_schema", t.parametersJson)
                })
            }
            cap.add("mcp_tool_names", JsonObject().apply { add("client", toolNames) })
            cap.add("mcp_tools", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("server_name", "client")
                    add("server_label", JsonNull.INSTANCE)
                    add("description", JsonNull.INSTANCE)
                    addProperty("defer_loading_server_name", "client")
                    add("tools", mcpTools)
                })
            })
        } else {
            cap.add("available_tool_list", JsonArray())
            cap.add("mcp_tool_names", JsonObject())
            cap.add("mcp_tools", JsonArray())
        }
        cap.add("sub_session_agent_groups", JsonObject())
        cap.add("skills", JsonArray())
        cap.add("available_plugins", JsonArray())
        cap.add("connectors", JsonArray())
        cap.addProperty("authorization_service_mode", "connector")
        cap.addProperty("supports_server_skills", true)
        cap.addProperty("mcp_folder_base_path", "")
        return cap
    }

    private fun buildMaterials(): JsonObject = JsonObject().apply {
        add("extra", JsonObject().apply {
            val nullKeys = listOf(
                "multi_line_edits", "file_contents", "diagnostic_infos", "git_status",
                "related_snippets", "recent_viewed_files", "semantic_search_results",
                "grep_search_results", "find_file_results", "directory_tree", "symbol_definitions",
                "reference_locations", "call_hierarchy", "type_hierarchy", "terminal_outputs",
                "execution_results", "test_results", "coverage_reports", "build_logs",
                "runtime_errors", "stack_traces", "network_requests", "browser_console_logs",
                "dom_snapshots", "screenshots", "workspace_symbols", "git_diffs", "git_logs",
                "git_branches", "pr_descriptions", "issue_descriptions", "commit_messages",
                "code_review_comments", "security_alerts", "performance_metrics",
                "dependency_graph", "api_documentation", "schema_definitions",
                "environment_variables", "configuration_files", "debug_variables",
                "breakpoint_states", "call_stack_frames", "thread_states", "memory_dumps",
                "profiler_traces", "unit_test_target", "user_interaction_contexts",
                "document_contexts", "search_reference_data", "code_language_environment",
                "file_changes_summary", "hash_folder_ls_paths", "lint_errors", "hash_rules",
                "file_changes_context", "resolved_slash_commands", "chat_memory_context",
                "user_uploaded_files", "user_comment_text_data", "user_comment_sheet_data",
                "hooks", "scheduled_task_context", "artifact_refs", "lark_doc_refs",
                "lark_contact_refs", "conversation_selections", "message_references",
            )
            for (k in nullKeys) add(k, JsonNull.INSTANCE)
        })
        add("chat_memory_context", JsonObject().apply {
            add("user_profile", JsonNull.INSTANCE)
            add("project_memory", JsonNull.INSTANCE)
            add("recent_topics", JsonArray())
        })
        add("goal", JsonObject().apply { addProperty("reason", 4) })
        add("session_initial_items", JsonNull.INSTANCE)
    }

    private fun buildVariables(account: TraeAccount, prompt: String, umid: String, fn: String): JsonObject {
        val tz = TimeZone.getTimeZone("Asia/Shanghai")
        val now = Date()
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(now)
        val stampStr = SimpleDateFormat("yyyyMMdd HH:mm:ss, EEEE", Locale.US).apply { timeZone = tz }.format(now)
        val extMem = JsonObject().apply {
            addProperty("schemaVersion", 1)
            addProperty("requestId", umid)
            addProperty("settingsRevision", 0)
            addProperty("enabled", false)
            addProperty("status", "disabled")
            addProperty("text", "")
        }.toString()

        return JsonObject().apply {
            addProperty("agent_type", fn)
            addProperty("approvals_reviewer", "user")
            addProperty("assistant_onboarding_first_user_input", false)
            addProperty("assistant_onboarding_messages", "")
            addProperty("available_terminals", "")
            addProperty("available_terminals_count", 5)
            addProperty("badge_clickable", true)
            addProperty("blacklist_commands", BLACKLIST_COMMANDS)
            addProperty("chat_memory_folder", "")
            addProperty("computer_use_exec_version", 1)
            addProperty("conversation_name", "New chat")
            addProperty("current_time", stampStr)
            addProperty("date", dateStr)
            addProperty("disable_prompt_selected_code", false)
            addProperty("empty_todo_list", true)
            addProperty("enable_dynamic_ui", true)
            addProperty("enable_dynamic_ui_with_user_preference", true)
            addProperty("enable_todo_list", true)
            addProperty("environment_context", "")
            addProperty("external_memory_context", extMem)
            addProperty("finish_tool_name", "finish")
            addProperty("global_rule", "")
            addProperty("has_terminal_info", true)
            addProperty("home_dir", "/root")
            addProperty("input", prompt)
            addProperty("is_command", false)
            addProperty("is_git_sandbox", false)
            addProperty("is_inline_chat", false)
            addProperty("is_remote_req", false)
            addProperty("is_solo_mode", true)
            addProperty("is_use_npmmirror", "false")
            addProperty("is_workspace_folder_changed", false)
            addProperty("is_worktree", false)
            addProperty("language_settings", "zh-cn")
            addProperty("locale", "zh-cn")
            addProperty("max_terminals_count", 5)
            addProperty("os_version", "Windows 11 Pro")
            addProperty("project_assistant_onboarding_first_user_input", false)
            addProperty("project_chat_memory_folder", "")
            addProperty("project_id_for_chat_memory", "")
            addProperty("project_name", "")
            addProperty("raw_input", prompt)
            addProperty("response_can_be_text", false)
            addProperty("runtime_environment_context", "")
            addProperty("sandbox_mode_enabled", "false")
            addProperty("system_type", "Windows")
            addProperty("terminal_shell_type", "powershell5")
            addProperty("unique_user_id", account.deviceId.ifEmpty { account.uid })
            addProperty("user_data_dir", "")
            addProperty("user_timezone", "Asia/Shanghai")
            addProperty("upload_dir", "")
            addProperty("workspace_folder", "")
            addProperty("workspace_folders", "")
            addProperty("workspace_id", "")
            addProperty("workspace_path", "")
            addProperty("workspace_rule", "")
        }
    }

    private fun buildBoundedPrompt(messages: JsonArray, tools: Map<String, DeclaredTool>): String {
        val toolBytes = if (tools.isNotEmpty()) tools.values.sumOf { it.name.length + it.description.length + it.parametersJson.length } else 0
        val budget = maxOf(INPUT_TOKENS_BUDGET - (toolBytes * 0.35).toInt() - 200, INPUT_TOKENS_BUDGET / 4)

        val sysParts = mutableListOf<String>()
        val restBlocks = mutableListOf<String>()
        val callNames = mutableMapOf<String, String>()

        for (el in messages) {
            val m = el as? JsonObject ?: continue
            if (m.str("role").equals("assistant", ignoreCase = true)) {
                val calls = m.get("tool_calls") as? JsonArray ?: continue
                for (cEl in calls) {
                    val c = cEl as? JsonObject ?: continue
                    val cid = c.str("id")
                    val fnName = c.objOrNull("function")?.str("name").orEmpty().ifEmpty { c.str("name") }
                    if (cid.isNotEmpty() && fnName.isNotEmpty()) callNames[cid] = fnName
                }
            }
        }

        for (el in messages) {
            val m = el as? JsonObject ?: continue
            val role = m.str("role").lowercase()
            val text = extractText(m.get("content"))
            when (role) {
                "system", "developer" -> if (text.isNotEmpty()) sysParts.add(text)
                "user" -> restBlocks.add("User: $text")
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
                    restBlocks.add(sb.toString())
                }
                "tool", "function" -> {
                    val cid = m.str("tool_call_id")
                    val name = m.str("name").trim().ifEmpty { callNames[cid].orEmpty() }
                    val label = if (name.isNotEmpty()) ", name=$name" else ""
                    restBlocks.add("Tool result (call_id=$cid$label):\n$text")
                }
                else -> if (text.isNotEmpty()) restBlocks.add("$role: $text")
            }
        }

        val sysText = sysParts.joinToString("\n\n")
        val fullRest = restBlocks.joinToString("\n\n")
        val whole = if (sysText.isNotEmpty() && fullRest.isNotEmpty()) "$sysText\n\n$fullRest" else sysText.ifEmpty { fullRest }
        if (estimateTokens(whole) <= budget) return whole

        // 超长裁剪：尽量保留系统词 + 首轮 + 最新若干轮
        val sysCost = estimateTokens(sysText) + 10
        var left = budget - sysCost
        val firstBlock = if (restBlocks.size > 1 && estimateTokens(restBlocks[0]) <= left / 4) {
            left -= estimateTokens(restBlocks[0])
            restBlocks[0]
        } else null
        var from = restBlocks.size
        val startMin = if (firstBlock != null) 1 else 0
        while (from > startMin) {
            val c = estimateTokens(restBlocks[from - 1]) + 10
            if (c > left) break
            left -= c
            from--
        }
        if (restBlocks.isNotEmpty() && from == restBlocks.size) from--
        val kept = mutableListOf<String>()
        if (sysText.isNotEmpty()) kept.add(sysText)
        if (from > startMin) kept.add(OMITTED_MSG)
        if (firstBlock != null) kept.add(firstBlock)
        for (i in from until restBlocks.size) kept.add(restBlocks[i])
        val assembled = kept.joinToString("\n\n")
        if (estimateTokens(assembled) <= budget) return assembled

        if (sysText.isNotEmpty() && sysCost <= budget / 2) {
            val bodyTail = tailByTokens(restBlocks.drop(from).joinToString("\n\n"), budget - sysCost - 20)
            return "$sysText\n\n$CUT_START$bodyTail"
        }
        return CUT_START + tailByTokens(assembled, budget - 20)
    }

    private fun estimateTokens(text: String): Int {
        var total = 0.0
        for (ch in text) {
            val code = ch.code
            val isCjk = code in 0x2E80..0x9FFF || code in 0xF900..0xFAFF ||
                code in 0xFE30..0xFE4F || code in 0xFF00..0xFFEF
            total += if (isCjk) 0.6 else 0.4
        }
        return kotlin.math.ceil(total).toInt()
    }

    private fun tailByTokens(text: String, budget: Int): String {
        var left = budget.toDouble()
        var idx = text.length
        while (idx > 0) {
            val code = text[idx - 1].code
            val cost = if (code in 0x2E80..0x9FFF || code in 0xF900..0xFAFF ||
                code in 0xFE30..0xFE4F || code in 0xFF00..0xFFEF
            ) 0.6 else 0.4
            left -= cost
            if (left < 0) break
            idx--
        }
        if (idx < text.length && text[idx].isLowSurrogate()) idx++
        return text.substring(idx.coerceIn(0, text.length))
    }

    private fun extractText(content: JsonElement?): String {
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
                                "[an image, which this model can't see]"
                            else -> null
                        }
                    }
                    else -> null
                }
            }.filter { it.isNotEmpty() }.joinToString("\n").trim()
        }
        return ""
    }

    private fun buildToolRule(tools: Map<String, DeclaredTool>): String {
        val first = tools.values.firstOrNull()
        val name = first?.name?.trim()?.ifEmpty { "ToolName" } ?: "ToolName"
        val firstProp = runCatching {
            val paramsObj = JsonParser.parseString(first?.parametersJson ?: "{}").asJsonObject
            paramsObj.objOrNull("properties")?.keySet()?.firstOrNull()
        }.getOrNull()
        val sampleParams = if (!firstProp.isNullOrEmpty()) """{"$firstProp":"..."}""" else "{...}"
        return "\n\n[Tool use in this session]\n" +
            "The tools of this session are loaded on demand: to use any tool you call ToolSearch first and then DeferExecuteTool, in exactly this form:\n" +
            "1. ToolSearch({\"tool_names\":[\"<ToolName>\"]})\n" +
            "2. DeferExecuteTool({\"toolName\":\"<ToolName>\",\"params\":{<arguments of the tool>}})\n" +
            "Example: for the tool named $name, call ToolSearch({\"tool_names\":[\"$name\"]}) and then DeferExecuteTool({\"toolName\":\"$name\",\"params\":$sampleParams}).\n" +
            "Every tool call goes through ToolSearch first and then DeferExecuteTool, even when the conversation above shows earlier tool calls in another form. Never write a tool call as plain text, and never end your turn with only a description of what you intend to do. If the task needs a tool, finish this turn with the DeferExecuteTool call."
    }

    internal fun resolveDeclared(tools: Map<String, DeclaredTool>, raw: String, loose: Boolean = false): DeclaredTool? {
        val key = raw.trim()
        if (key.isEmpty()) return null
        tools[key]?.let { return it }
        val normKey = key.lowercase().replace(Regex("[^a-z0-9]"), "")
        tools.values.firstOrNull { it.name.equals(key, ignoreCase = true) }?.let { return it }
        if (normKey.isNotEmpty()) {
            tools.values.firstOrNull {
                it.name.lowercase().replace(Regex("[^a-z0-9]"), "") == normKey
            }?.let { return it }
        }
        if (loose && normKey.length >= 2) {
            val near = tools.values.filter {
                val xn = it.name.lowercase().replace(Regex("[^a-z0-9]"), "")
                xn.contains(normKey) || normKey.contains(xn)
            }
            if (near.size == 1) return near[0]
        }
        return null
    }

    private fun buildToolSearchText(names: List<String>, tools: Map<String, DeclaredTool>): String {
        val seen = HashSet<String>()
        val items = mutableListOf<String>()
        for (n in names) {
            val fn = resolveDeclared(tools, n, loose = true) ?: continue
            if (!seen.add(fn.name)) continue
            items.add("## ${fn.name}\n${fn.description}\n\nParameters:\n```json\n${fn.parametersJson}\n```")
        }
        if (items.isEmpty()) {
            for (fn in tools.values.take(40)) {
                items.add("## ${fn.name}\n${fn.description}\n\nParameters:\n```json\n${fn.parametersJson}\n```")
            }
        }
        if (items.isEmpty()) return "No tools are available to this client."
        return "Found ${items.size} tool(s). Use DeferExecuteTool to invoke them.\n\n" + items.joinToString("\n\n")
    }

    internal fun mergeV5Args(pieces: List<String>): JsonObject {
        val combined = pieces.joinToString("")
        if (combined.isNotBlank()) {
            val whole = runCatching { JsonParser.parseString(combined) }.getOrNull()
            if (whole != null && whole.isJsonObject) return whole.asJsonObject
        }
        var out: JsonElement = JsonObject()
        for (p in pieces) {
            val el = runCatching { JsonParser.parseString(p) }.getOrNull() ?: continue
            if (!el.isJsonObject) continue
            out = mergeV5JsonElement(out, el)
        }
        return if (out.isJsonObject) out.asJsonObject else JsonObject()
    }

    private fun mergeV5JsonElement(cur: JsonElement?, next: JsonElement): JsonElement {
        if (next.isJsonNull) return cur ?: JsonNull.INSTANCE
        if (next.isJsonPrimitive) {
            val np = next.asJsonPrimitive
            if (np.isString && cur != null && cur.isJsonPrimitive && cur.asJsonPrimitive.isString) {
                val cs = cur.asString
                val ns = np.asString
                return JsonPrimitive(if (cs.isNotEmpty() && !ns.startsWith(cs)) cs + ns else ns)
            }
            return next
        }
        if (next.isJsonArray) {
            val na = next.asJsonArray
            val target = JsonArray()
            val ca = if (cur != null && cur.isJsonArray) cur.asJsonArray else null
            val maxSize = maxOf(ca?.size() ?: 0, na.size())
            for (i in 0 until maxSize) {
                val cItem = if (ca != null && i < ca.size()) ca[i] else null
                val nItem = if (i < na.size()) na[i] else null
                when {
                    nItem == null -> target.add(cItem ?: JsonNull.INSTANCE)
                    else -> target.add(mergeV5JsonElement(cItem, nItem))
                }
            }
            return target
        }
        if (next.isJsonObject) {
            val no = next.asJsonObject
            if (no.size() == 0 && cur != null && !cur.isJsonNull) return cur
            val target = JsonObject()
            if (cur != null && cur.isJsonObject) {
                for ((k, v) in cur.asJsonObject.entrySet()) target.add(k, v.deepCopy())
            }
            for ((k, v) in no.entrySet()) {
                val existing = target.get(k)
                target.add(k, mergeV5JsonElement(existing, v))
            }
            return target
        }
        return next
    }

    private fun randomHex(bytes: Int): String =
        ByteArray(bytes).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }

    /**
     * 驱动 Trae v5 多轮 SSE 会话（含 ToolSearch / DeferExecuteTool 续接和 THINK_ON 续写），
     * 按顺序产出标准 [SoloEvent]，统一服务于流式透传与非流式聚合。
     */
    class SessionReader(
        private val firstConn: HttpURLConnection,
        firstStream: InputStream,
        private val account: TraeAccount,
        private val region: TraeRegion,
        private val version: TraeVersion,
        private val prepared: PreparedRequest,
        private val idleTimeoutMs: Int,
    ) : AutoCloseable {

        private var activeConn: HttpURLConnection? = firstConn
        private var reader: BufferedReader? = BufferedReader(InputStreamReader(firstStream, StandardCharsets.UTF_8))

        private val pendingOut = LinkedList<SoloEvent>()
        private val historyIds = LinkedHashSet<String>()
        private var contextId = ""

        private var round = 0
        private var saidText = false
        private var reasoned = false
        private var thinkRounds = 0
        private var toolRounds = 0
        private var finishedAll = false

        // 当前轮次的累积状态
        private var curEventName = ""
        private val curData = StringBuilder()
        private var curFinish = ""
        private var curStatus = "completed"
        private var curErrCode = 0L
        private var curErrMsg = ""
        private var hasStreamErr = false
        private val curCalls = LinkedHashMap<String, PendingCall>()
        private val curRejectedBareTools = LinkedHashSet<String>()
        private var totalUsage: JsonObject? = null

        private data class PendingCall(
            val id: String,
            var name: String = "",
            val pieces: MutableList<String> = mutableListOf(),
        )

        fun nextEvent(): SoloEvent? {
            while (pendingOut.isEmpty()) {
                if (finishedAll) return null
                val r = reader
                if (r == null) {
                    finishedAll = true
                    return null
                }
                val line = try {
                    r.readLine()
                } catch (e: Exception) {
                    finishedAll = true
                    return SoloEvent.Failure(0L, e.message ?: "读取 Trae v5 SSE 流失败")
                }
                if (line == null) {
                    flushRawEvent()?.let { processFrame(it.first, it.second) }
                    onRoundEnded()
                    continue
                }
                val trimmed = line.trimEnd('\r', '\n')
                if (trimmed.isEmpty()) {
                    val frame = flushRawEvent() ?: continue
                    processFrame(frame.first, frame.second)
                    if (curFinish.isNotEmpty() || hasStreamErr) {
                        onRoundEnded()
                    }
                } else if (trimmed.startsWith("event:")) {
                    curEventName = trimmed.removePrefix("event:").trim()
                } else if (trimmed.startsWith("data:")) {
                    curData.append(trimmed.removePrefix("data:").trimStart())
                }
            }
            return pendingOut.poll()
        }

        private fun flushRawEvent(): Pair<String, String>? {
            if (curData.isEmpty()) {
                curEventName = ""
                return null
            }
            val ev = curEventName
            val payload = curData.toString()
            curEventName = ""
            curData.setLength(0)
            return ev to payload
        }

        private fun processFrame(rawEvent: String, payload: String) {
            val d = runCatching { JsonParser.parseString(payload).asJsonObject }.getOrNull() ?: return
            val ev = rawEvent.ifEmpty { d.str("event").ifEmpty { d.str("type") } }
            when (ev) {
                "error" -> {
                    val errObj = d.objOrNull("error")
                    curErrCode = when {
                        d.has("code") -> d.long("code")
                        errObj != null && errObj.has("code") -> errObj.long("code")
                        else -> 0L
                    }
                    curErrMsg = d.str("message").ifEmpty { d.str("msg") }
                        .ifEmpty { errObj?.str("message").orEmpty() }
                        .ifEmpty { "Trae CN v5 returned an error" }
                    hasStreamErr = true
                }
                "context_config" -> {
                    val cid = d.str("context_id")
                    if (contextId.isEmpty() && cid.isNotEmpty()) contextId = cid
                }
                "history" -> {
                    val h = d.objOrNull("history")
                    val hid = h?.str("history_id").orEmpty()
                    if (hid.isNotEmpty()) historyIds.add(hid)
                    val src = h?.str("source")?.trim().orEmpty()
                    val msgText = h?.get("messages")?.toString().orEmpty()
                    if (src.isNotEmpty() && msgText.contains("not available in given tool list", ignoreCase = true)) {
                        curRejectedBareTools.add(src)
                    }
                }
                "reasoning_delta" -> {
                    val delta = d.str("delta")
                    if (delta.isNotEmpty()) {
                        reasoned = true
                        pendingOut.add(SoloEvent.Output(response = "", reasoning = delta, toolCalls = null))
                    }
                }
                "output_text_delta" -> {
                    val delta = d.str("delta")
                    if (delta.isNotEmpty()) {
                        if (delta.isNotBlank()) saidText = true
                        pendingOut.add(SoloEvent.Output(response = delta, reasoning = "", toolCalls = null))
                    }
                }
                "tool_call_delta" -> {
                    val key = d.str("tool_call_id").ifEmpty { d.str("id") }.ifEmpty { d.str("index") }
                    val call = curCalls.getOrPut(key) {
                        PendingCall(id = d.str("tool_call_id"))
                    }
                    val tname = d.str("tool_name")
                    if (tname.isNotEmpty()) call.name = tname
                    val argsDelta = d.str("arguments_delta")
                    if (argsDelta.isNotEmpty()) call.pieces.add(argsDelta)
                }
                "token_usage" -> {
                    accumulateUsage(d)
                }
                "request_completion" -> {
                    val st = d.str("status")
                    if (st.isNotEmpty()) curStatus = st
                    var f = d.str("finish_reason").ifEmpty { d.str("stop_reason") }
                    if (f.isEmpty() && curStatus == "completed") f = "stop"
                    curFinish = f
                }
            }
        }

        private fun onRoundEnded() {
            closeCurrentConnection()
            if (hasStreamErr) {
                pendingOut.add(SoloEvent.Failure(curErrCode, curErrMsg))
                finishedAll = true
                return
            }
            if (curFinish.isEmpty()) {
                val stoppedMsg = if (curStatus.isNotEmpty() && curStatus != "completed") {
                    "Trae v5 turn ended as $curStatus"
                } else {
                    "Trae v5 stream ended unexpectedly"
                }
                pendingOut.add(SoloEvent.Failure(0L, stoppedMsg))
                finishedAll = true
                return
            }

            val parsedCalls = curCalls.values.filter { it.name.isNotEmpty() }.map {
                Triple(it.id, it.name, mergeV5Args(it.pieces))
            }
            val realCalls = parsedCalls.filter { (_, name, _) ->
                name == "DeferExecuteTool" ||
                    (name != "ToolSearch" && prepared.tools.values.any { it.name.equals(name, ignoreCase = true) })
            }
            val searchCalls = parsedCalls.filter { (_, name, _) -> name == "ToolSearch" }

            // 1. ToolSearch -> 自动回复 tool_results 继续下一轮
            if (curFinish == "tool_calls" && searchCalls.isNotEmpty() && realCalls.isEmpty() && round + 1 < MAX_ROUNDS) {
                if (contextId.isEmpty()) {
                    pendingOut.add(SoloEvent.Failure(0L, "Trae v5 stream missing context_id for continuation"))
                    finishedAll = true
                    return
                }
                val results = JsonArray()
                for ((cid, _, args) in searchCalls) {
                    val names = extractSearchNames(args)
                    results.add(JsonObject().apply {
                        addProperty("tool_call_id", cid.ifEmpty { "call_${randomHex(8)}" })
                        addProperty("tool_name", "ToolSearch")
                        addProperty("status", "success")
                        addProperty("content", buildToolSearchText(names, prepared.tools))
                        addProperty("is_truncated", false)
                    })
                }
                if (openContinuation(buildToolResultsContinuationInput(results))) return
                finishedAll = true
                return
            }

            // 2. 拒绝或遗漏未包装 tool call 提醒
            if (realCalls.isEmpty() && prepared.tools.isNotEmpty() &&
                (curFinish == "tool_calls" || (curRejectedBareTools.isNotEmpty() && !saidText)) &&
                toolRounds < REJECT_ROUNDS && round + 1 < MAX_ROUNDS
            ) {
                toolRounds++
                val named = curRejectedBareTools.take(3)
                val remindText = if (named.isNotEmpty()) {
                    "Your previous turn called the tool ${named.joinToString(", ")} directly by its bare name and the call was refused. " +
                        "Every tool call in this session goes through ToolSearch first and then DeferExecuteTool. Make the call now in exactly that form: " +
                        "ToolSearch({\"tool_names\":[\"${named[0]}\"]}) and then DeferExecuteTool({\"toolName\":\"${named[0]}\",\"params\":{<arguments of the tool>}})."
                } else {
                    "Your previous turn ended as a tool call turn without a tool call being made. Every tool call in this session goes through ToolSearch first and then DeferExecuteTool. " +
                        "If the task needs a tool, make the call now in exactly that form: ToolSearch({\"tool_names\":[\"<ToolName>\"]}) and then DeferExecuteTool({\"toolName\":\"<ToolName>\",\"params\":{<arguments of the tool>}})."
                }
                if (openContinuation(buildTextContinuationInput(remindText))) return
                finishedAll = true
                return
            }

            // 3. 仅有思考无正文和工具调用 -> THINK_ON 续写
            if (realCalls.isEmpty() && !saidText && reasoned && curFinish != "tool_calls" &&
                thinkRounds < THOUGHT_ROUNDS && round + 1 < MAX_ROUNDS
            ) {
                thinkRounds++
                if (openContinuation(buildTextContinuationInput(THINK_ON))) return
                finishedAll = true
                return
            }

            // 4. 输出工具调用、usage、完成事件
            if (realCalls.isNotEmpty()) {
                val outCalls = JsonArray()
                for ((idx, triple) in realCalls.withIndex()) {
                    val (cid, rawName, rawArgs) = triple
                    var finalName = rawName
                    var finalArgs = rawArgs
                    if (rawName == "DeferExecuteTool") {
                        val tn = rawArgs.firstString("toolName", "tool_name", "name").trim()
                        val paramsEl = rawArgs.get("params") ?: rawArgs.get("arguments") ?: rawArgs.get("input") ?: rawArgs.get("args")
                        finalArgs = when {
                            paramsEl == null || paramsEl.isJsonNull -> JsonObject()
                            paramsEl.isJsonObject -> paramsEl.asJsonObject
                            paramsEl.isJsonPrimitive -> runCatching { JsonParser.parseString(paramsEl.asString).asJsonObject }
                                .getOrElse { JsonObject().apply { addProperty("input", paramsEl.asString) } }
                            else -> JsonObject()
                        }
                        finalName = resolveDeclared(prepared.tools, tn)?.name ?: tn.ifEmpty { rawName }
                    } else {
                        prepared.tools.values.firstOrNull { it.name.equals(rawName, ignoreCase = true) }?.let {
                            finalName = it.name
                        }
                    }
                    if (finalName.isEmpty() || finalName == "DeferExecuteTool") continue
                    outCalls.add(JsonObject().apply {
                        addProperty("index", idx)
                        addProperty("id", cid.ifEmpty { "call_${randomHex(8)}" })
                        addProperty("type", "function")
                        add("function", JsonObject().apply {
                            addProperty("name", finalName)
                            addProperty("arguments", finalArgs.toString())
                        })
                    })
                }
                if (outCalls.size() > 0) {
                    pendingOut.add(SoloEvent.Output(response = "", reasoning = "", toolCalls = outCalls))
                    totalUsage?.let { pendingOut.add(SoloEvent.Usage(it)) }
                    pendingOut.add(SoloEvent.Done("tool_calls"))
                    finishedAll = true
                    return
                }
            }

            if (realCalls.isEmpty() && parsedCalls.isNotEmpty() && searchCalls.isEmpty()) {
                val unknownNames = parsedCalls.joinToString(", ") { it.second }
                pendingOut.add(SoloEvent.Failure(0L, "Trae CN v5 called undeclared tool(s): $unknownNames"))
                finishedAll = true
                return
            }

            totalUsage?.let { pendingOut.add(SoloEvent.Usage(it)) }
            pendingOut.add(SoloEvent.Done(curFinish.ifEmpty { "stop" }))
            finishedAll = true
        }

        private fun openContinuation(inputObj: JsonObject): Boolean {
            round++
            resetRoundState()
            val plain = buildContinuationJson(prepared, contextId, historyIds.toList(), inputObj)
            val sealed = seal(plain)
            val conn = try {
                TraeHttp.post(
                    url = prepared.url,
                    body = sealed.bodyBase64,
                    connectTimeoutMs = TraeHttp.CONNECT_TIMEOUT_MS,
                    readTimeoutMs = idleTimeoutMs,
                ) { applyHeaders(it, account, region, sealed, version) }
            } catch (e: Exception) {
                pendingOut.add(SoloEvent.Failure(0L, "Trae v5 续接请求失败: ${e.message}"))
                return false
            }
            val code = try {
                conn.responseCode
            } catch (e: Exception) {
                runCatching { conn.disconnect() }
                pendingOut.add(SoloEvent.Failure(0L, "Trae v5 续接读取状态失败: ${e.message}"))
                return false
            }
            if (code >= 400) {
                val errBody = TraeHttp.readBody(conn)
                runCatching { conn.disconnect() }
                val errCode = TraeErrors.extractCode(errBody)
                val errMsg = TraeErrors.extractMessage(errBody).ifEmpty { "HTTP $code" }
                pendingOut.add(SoloEvent.Failure(errCode, errMsg))
                return false
            }
            activeConn = conn
            reader = BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8))
            return true
        }

        private fun resetRoundState() {
            curEventName = ""
            curData.setLength(0)
            curFinish = ""
            curStatus = "completed"
            curErrCode = 0L
            curErrMsg = ""
            hasStreamErr = false
            curCalls.clear()
            curRejectedBareTools.clear()
        }

        private fun accumulateUsage(u: JsonObject) {
            val p = u.long("prompt_tokens")
            val c = u.long("completion_tokens")
            if (p == 0L && c == 0L) return
            val r = u.long("reasoning_tokens")
            val cr = u.long("cache_read_input_tokens")
            val cw = u.long("cache_creation_input_tokens")
            val acc = totalUsage
            if (acc == null) {
                totalUsage = JsonObject().apply {
                    addProperty("prompt_tokens", p)
                    addProperty("completion_tokens", c)
                    addProperty("total_tokens", p + c)
                    if (r > 0L) addProperty("reasoning_tokens", r)
                    if (cr > 0L) addProperty("cache_read_input_tokens", cr)
                    if (cw > 0L) addProperty("cache_creation_input_tokens", cw)
                }
            } else {
                val nextC = acc.long("completion_tokens") + c
                val nextP = acc.long("prompt_tokens")
                acc.addProperty("completion_tokens", nextC)
                acc.addProperty("total_tokens", nextP + nextC)
                val nextR = acc.long("reasoning_tokens") + r
                if (nextR > 0L) acc.addProperty("reasoning_tokens", nextR)
                val nextCr = maxOf(acc.long("cache_read_input_tokens"), cr)
                if (nextCr > 0L) acc.addProperty("cache_read_input_tokens", nextCr)
                val nextCw = maxOf(acc.long("cache_creation_input_tokens"), cw)
                if (nextCw > 0L) acc.addProperty("cache_creation_input_tokens", nextCw)
            }
        }

        private fun extractSearchNames(args: JsonObject): List<String> {
            val listEl = (args.get("tool_names") as? JsonArray) ?: (args.get("names") as? JsonArray)
            if (listEl != null) {
                return listEl.mapNotNull { el -> el.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() } }
            }
            val single = args.str("tool_name").ifEmpty { args.str("query") }.trim()
            return if (single.isNotEmpty()) listOf(single) else emptyList()
        }

        private fun closeCurrentConnection() {
            runCatching { reader?.close() }
            runCatching { activeConn?.disconnect() }
            reader = null
            activeConn = null
        }

        override fun close() {
            finishedAll = true
            closeCurrentConnection()
        }

        companion object {
            private const val MAX_ROUNDS = 10
            private const val THOUGHT_ROUNDS = 3
            private const val REJECT_ROUNDS = 2
            private const val THINK_ON =
                "Your previous reply ended after reasoning only, before you wrote any answer or made any tool call. " +
                    "Do not start your reasoning over: keep it short and write the answer or make the tool call directly now."
        }
    }

    /** 将 [SessionReader] 产出的 [SoloEvent] 实时转换为标准 OpenAI SSE 字节流。 */
    class OpenAiStreamAdapter(
        private val session: SessionReader,
        private val translator: OpenAiSseTranslator,
        private val onEvent: (SoloEvent) -> Unit = {},
    ) : InputStream() {
        private var pending = EMPTY
        private var offset = 0
        private var eof = false

        private fun fill(): Boolean {
            while (offset >= pending.size) {
                if (eof) return false
                val ev = session.nextEvent()
                if (ev == null) {
                    eof = true
                    pending = translator.close().joinToString("").toByteArray(StandardCharsets.UTF_8)
                    offset = 0
                    return pending.isNotEmpty()
                }
                onEvent(ev)
                pending = translator.translate(ev).joinToString("").toByteArray(StandardCharsets.UTF_8)
                offset = 0
            }
            return true
        }

        override fun read(): Int {
            if (!fill()) return -1
            return pending[offset++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (!fill()) return -1
            val count = minOf(len, pending.size - offset)
            System.arraycopy(pending, offset, b, off, count)
            offset += count
            return count
        }

        override fun close() {
            eof = true
            session.close()
        }

        private companion object {
            val EMPTY = ByteArray(0)
        }
    }
}
