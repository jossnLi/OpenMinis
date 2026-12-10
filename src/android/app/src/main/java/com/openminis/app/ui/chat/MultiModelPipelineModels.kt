package com.openminis.app.ui.chat

import android.content.Context
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.model.ThinkingLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * 双模型接力协同全局配置。
 */
data class MultiModelPipelineConfig(
    val enabled: Boolean = false,
    val plannerEntryId: String = "",
    val executorEntryId: String = "",
    val autoRelay: Boolean = true,
    val plannerThinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM,
    val executorThinkingLevel: ThinkingLevel = ThinkingLevel.MEDIUM,
)

/**
 * 持久化存储双模型接力配置，供所有会话共享与实时观察。
 */
object MultiModelPipelineStore {
    private const val PREFS_NAME = "minis_multi_model_pipeline"
    private const val KEY_JSON = "config_json"

    private val _config = MutableStateFlow(MultiModelPipelineConfig())
    val config: StateFlow<MultiModelPipelineConfig> = _config.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_JSON, null)
            if (!raw.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(raw)
                    _config.value = MultiModelPipelineConfig(
                        enabled = obj.optBoolean("enabled", false),
                        plannerEntryId = obj.optString("plannerEntryId", ""),
                        executorEntryId = obj.optString("executorEntryId", ""),
                        autoRelay = obj.optBoolean("autoRelay", true),
                        plannerThinkingLevel = parseThinkingLevel(obj.optString("plannerThinkingLevel", "MEDIUM")),
                        executorThinkingLevel = parseThinkingLevel(obj.optString("executorThinkingLevel", "MEDIUM")),
                    )
                }
            }
            initialized = true
        }
    }

    fun update(context: Context, transform: (MultiModelPipelineConfig) -> MultiModelPipelineConfig) {
        ensureLoaded(context)
        val next = transform(_config.value)
        _config.value = next
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val obj = JSONObject().apply {
            put("enabled", next.enabled)
            put("plannerEntryId", next.plannerEntryId)
            put("executorEntryId", next.executorEntryId)
            put("autoRelay", next.autoRelay)
            put("plannerThinkingLevel", next.plannerThinkingLevel.name)
            put("executorThinkingLevel", next.executorThinkingLevel.name)
        }
        prefs.edit().putString(KEY_JSON, obj.toString()).apply()
    }

    private fun parseThinkingLevel(raw: String): ThinkingLevel =
        ThinkingLevel.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ThinkingLevel.MEDIUM
}

enum class PipelinePhase {
    PLANNING,
    AWAITING_CONFIRM,
    EXECUTING,
    COMPLETED,
    ERROR,
}

/**
 * 单次多模型协同对话的执行态快照，用于在方案 C「统一协同任务卡」中展示双阶段进度。
 */
data class PipelineRunState(
    val messageId: String,
    val plannerName: String,
    val plannerProviderType: ProviderType?,
    val executorName: String,
    val executorProviderType: ProviderType?,
    val phase: PipelinePhase = PipelinePhase.PLANNING,
    val startedAtMs: Long = System.currentTimeMillis(),
    val planDurationMs: Long? = null,
    val totalDurationMs: Long? = null,
    val planSteps: List<String> = emptyList(),
    val planRawText: String = "",
    val errorMessage: String? = null,
)

/**
 * 从规划模型的输出文本中提取编号或列表步骤，最多保留 6 条用于任务卡展示。
 */
internal fun extractPipelinePlanSteps(rawText: String): List<String> {
    if (rawText.isBlank()) return emptyList()
    val numberedRegex = Regex("""^\s*(?:0?\d+[.)、:]|[-*•])\s+(.+)$""")
    val steps = mutableListOf<String>()
    for (line in rawText.lines()) {
        val trimmed = line.trim()
        if (trimmed.isBlank()) continue
        val m = numberedRegex.matchEntire(trimmed)
        if (m != null) {
            val cleaned = m.groupValues[1]
                .replace("**", "")
                .replace("__", "")
                .trim()
            if (cleaned.isNotEmpty()) {
                steps.add(cleaned)
                if (steps.size >= 6) break
            }
        }
    }
    if (steps.isEmpty()) {
        // 兜底：按非空段落拆成至多 3 条摘要
        rawText.lines()
            .map { it.trim().replace("**", "") }
            .filter { it.length >= 4 }
            .take(3)
            .forEach { steps.add(it) }
    }
    return steps
}
