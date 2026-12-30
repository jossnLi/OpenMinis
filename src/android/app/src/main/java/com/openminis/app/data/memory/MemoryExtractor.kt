package com.openminis.app.data.memory

import android.content.Context
import android.util.Log
import com.openminis.app.data.MemoryGlobalPrefs
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.LLMModel
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.provider.ProviderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Background automatic memory extractor inspired by Mem0's ADD / UPDATE / DELETE lifecycle.
 * Runs asynchronously after a chat turn completes without blocking the conversation UI.
 */
object MemoryExtractor {

    private const val TAG = "MemoryExtractor"
    private const val EXTRACT_TIMEOUT_MS = 25_000L
    private const val MIN_USER_CHARS = 10

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    fun scheduleAfterTurn(
        context: Context,
        sessionId: String,
        userText: String,
        assistantText: String,
        instance: ProviderInstance?,
        apiKey: String?,
        model: LLMModel?,
    ) {
        val appCtx = context.applicationContext
        if (!MemoryGlobalPrefs.isGlobalEnabled(appCtx) ||
            !MemoryGlobalPrefs.isAutoExtractEnabled(appCtx)
        ) {
            return
        }
        val cleanUser = userText.trim()
        val cleanAssistant = assistantText.trim()
        if (cleanUser.length < MIN_USER_CHARS || instance == null || apiKey.isNullOrBlank() || model == null) {
            return
        }

        val fingerprint = "$sessionId:${cleanUser.hashCode()}:${cleanAssistant.take(120).hashCode()}"
        val now = System.currentTimeMillis()
        val prev = recentFingerprints[fingerprint]
        if (prev != null && now - prev < 60_000L) return
        recentFingerprints[fingerprint] = now
        if (recentFingerprints.size > 200) {
            recentFingerprints.entries.removeIf { now - it.value > 300_000L }
        }

        scope.launch {
            runCatching {
                extractAndApply(
                    context = appCtx,
                    sessionId = sessionId,
                    userText = cleanUser.take(1500),
                    assistantText = cleanAssistant.take(1500),
                    instance = instance,
                    apiKey = apiKey,
                    model = model,
                )
            }.onFailure { t ->
                Log.w(TAG, "Background memory extraction skipped: ${t.message}")
            }
        }
    }

    private suspend fun extractAndApply(
        context: Context,
        sessionId: String,
        userText: String,
        assistantText: String,
        instance: ProviderInstance,
        apiKey: String,
        model: LLMModel,
    ) {
        val store = StructuredMemoryStore.getInstance(context)
        val existingCandidates = store.searchHybrid(userText, limit = 10).map { it.item }

        val existingJson = if (existingCandidates.isEmpty()) {
            "[]"
        } else {
            JSONArray().apply {
                existingCandidates.forEach { item ->
                    put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("category", item.category.id)
                            put("content", item.content)
                        }
                    )
                }
            }.toString()
        }

        val systemPrompt = """
            你是一个端侧长期记忆提炼器。请从最新一轮对话中提取值得跨会话长期记住的信息（用户偏好、身份与环境信息、项目规范与约定、关键事实）。
            规则：
            1. 忽略一次性闲聊、临时调试输出、无长期价值的问答、以及密码/密钥/Token 等敏感信息。
            2. 对照已有记忆列表，决定操作类型：
               - ADD：全新的长期记忆
               - UPDATE：更新或修正某条已有记忆（必须填写对应的 id）
               - DELETE：用户明确推翻或要求遗忘某条已有记忆（必须填写对应的 id）
               - NOOP：没有需要新增或变更的长期记忆（返回空数组 []）
            3. category 只能是 PREFERENCE、FACT、PROJECT、ENV 之一。
            4. 可选附带结构化实体关系三元组字段 relations，格式为 [{"subject":"实体A","relation":"关系","object":"实体B"}]，用于知识图谱关联召回。
            5. 必须只输出合法 JSON 数组，不要任何解释文字或 Markdown 围栏。
            格式示例：
            [{"op":"ADD","category":"ENV","content":"用户的 Android 容器当前使用 Ubuntu 24.04 arm64","keywords":"Ubuntu arm64 容器","relations":[{"subject":"Android容器","relation":"运行系统","object":"Ubuntu 24.04 arm64"}]}]
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("已有相关记忆：")
            appendLine(existingJson)
            appendLine()
            appendLine("最新对话：")
            appendLine("用户: $userText")
            appendLine("助手: $assistantText")
        }

        val provider = ProviderFactory.create(
            instance = instance,
            apiKey = apiKey,
            model = model,
            context = context,
            sessionId = ProviderFactory.oneOffSessionId(),
        )

        val response = withTimeoutOrNull(EXTRACT_TIMEOUT_MS) {
            provider.sendMessage(
                messages = listOf(LLMMessage(role = LLMMessage.Role.USER, content = userPrompt)),
                systemPrompt = systemPrompt,
                maxTokens = 600,
                temperature = 0.1,
                thinkingLevel = ThinkingLevel.OFF,
            )
        } ?: return

        val applied = applyOperationsJson(store, sessionId, response.text)
        if (applied > 0) {
            // Best-effort offline vector embedding for recently touched memories when a local GGUF embedder exists
            runCatching {
                val recent = store.listAll(limit = applied.coerceAtMost(6))
                for (item in recent) {
                    if (item.embedding == null) {
                        val emb = com.openminis.app.provider.local.LocalLlamaRuntime.embedText(context, item.content)
                        if (emb != null) {
                            store.updateMemory(item.id, item.category, item.content, item.keywords, embedding = emb)
                        }
                    }
                }
            }
            Log.i(TAG, "Applied $applied memory mutation(s) from session=${sessionId.take(8)}")
        }
    }

    internal fun applyOperationsJson(
        store: StructuredMemoryStore,
        sessionId: String,
        rawResponse: String,
    ): Int {
        val cleaned = rawResponse
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val startIdx = cleaned.indexOf('[')
        val endIdx = cleaned.lastIndexOf(']')
        if (startIdx < 0 || endIdx <= startIdx) return 0

        val jsonText = cleaned.substring(startIdx, endIdx + 1)
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return 0

        var applied = 0
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val op = obj.optString("op").uppercase().trim()
            val id = obj.optString("id").trim()
            val category = MemoryCategory.fromId(obj.optString("category"))
            val content = obj.optString("content").trim()
            val keywords = obj.optString("keywords").trim()
                .ifBlank { StructuredMemoryStore.extractSimpleKeywords(content) }
            val relations = parseRelations(obj.optJSONArray("relations"))

            when (op) {
                "ADD" -> {
                    if (content.length >= 4) {
                        store.addMemory(
                            category = category,
                            content = content,
                            keywords = keywords,
                            sourceSessionId = sessionId,
                            deduplicate = true,
                            relations = relations,
                        )
                        applied++
                    }
                }
                "UPDATE" -> {
                    if (id.isNotEmpty() && content.length >= 4) {
                        if (store.updateMemory(id, category, content, keywords, relations = relations.ifEmpty { null })) {
                            applied++
                        } else {
                            store.addMemory(
                                category = category,
                                content = content,
                                keywords = keywords,
                                sourceSessionId = sessionId,
                                deduplicate = true,
                                relations = relations,
                            )
                            applied++
                        }
                    }
                }
                "DELETE" -> {
                    if (id.isNotEmpty() && store.deleteMemory(id)) {
                        applied++
                    }
                }
                else -> Unit
            }
        }
        return applied
    }

    private fun parseRelations(arr: JSONArray?): List<EntityRelationInput> {
        if (arr == null || arr.length() == 0) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val s = obj.optString("subject").trim()
                val r = obj.optString("relation").trim()
                val t = obj.optString("object").trim()
                if (s.length >= 2 && r.isNotEmpty() && t.length >= 2) {
                    add(EntityRelationInput(source = s, relation = r, target = t))
                }
            }
        }
    }
}
