package com.openminis.app.tools

import com.openminis.app.data.model.AgentSchemaNode
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.AgentToolParam
import com.openminis.app.ui.chat.AssistantBlock
import com.openminis.app.ui.chat.ToolBlockStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * 内置任务进度工具（`update_steps` 与 `update_focus`）及其纯解析模型。
 *
 * 工具调用本身作为 `AssistantBlock` 持久化在消息中，UI 层通过
 * [parseProgress] 确定性归并出双层进度板（步骤清单 + 阶段语义动作流），
 * 无需新增数据库表字段。
 */
object AgentProgressTools {

    const val UPDATE_STEPS = "update_steps"
    const val UPDATE_FOCUS = "update_focus"

    const val PROMPT_GUIDANCE = """
<progress_reporting>
- Skip both `update_steps` and `update_focus` in Advisory / Pure Q&A Mode or simple 1-step lookups.
- Required 4-phase loop (Plan -> Execute/Delegate -> Verify -> Finish) for Builder / Multi-step Mode:
  1. **Plan first**: On every new user task (replacing any prior turn's plan), call `update_steps` (3-6 concise imperative steps: first `in_progress`, remaining `pending`) and `update_focus` (3-8 words) FIRST before running execution tools (`shell_execute`, `file_write`, `file_edit`, `browser_use`, `subagent_task`) so the user sees the execution plan ahead of execution.
  2. **Execute / Parallel Delegate**: Run steps according to the plan (offload 3+ independent items or heavy exploration to parallel `subagent_task` calls so main context stays clean), updating `update_steps` and `update_focus` on every phase transition.
  3. **Verify before done**: For code, script, web UI, or generated files, inspect outputs or run targeted build/test commands AFTER the final edit before marking the concluding step `done` (read `/var/minis/docs/verification-guardrails.md` for full checklist when needed).
  4. **Finish**: Mark all steps `done` (or `failed`) and reply concisely with verified results.
</progress_reporting>"""

    const val PLAN_FIRST_REMINDER_MARKER = "[minis:plan-first-reminder]"

    private val EXECUTION_TOOLS_NEEDING_PLAN = setOf(
        "shell_execute",
        FileWriteTool.NAME,
        FileEditTool.NAME,
        "browser_use",
        com.openminis.app.agent.jobs.HelperRunner.TOOL_NAME,
        com.openminis.app.agent.jobs.HelperRunner.LEGACY_TOOL_NAME,
        ConnectorTools.TOOL_CONNECTOR_ACTION,
        ReadImageTool.NAME,
    )

    fun isExecutionToolNeedingPlan(toolName: String?): Boolean =
        toolName in EXECUTION_TOOLS_NEEDING_PLAN

    fun planFirstReminderText(toolName: String): String =
        "\n\n<system-reminder>$PLAN_FIRST_REMINDER_MARKER You called `$toolName` before creating a step plan. " +
            "For multi-step tasks, follow Plan-First: call `update_steps` (3-6 steps, current step `in_progress`, " +
            "remaining `pending`) and `update_focus` right now before continuing further execution so the user's " +
            "progress bar displays the plan first.</system-reminder>"

    fun updateStepsDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = UPDATE_STEPS,
        description = "Plan FIRST, execute SECOND: establish or update the user-visible step checklist for multi-step tasks (3-6 steps). Always call this BEFORE running execution tools on multi-step tasks, and update statuses as steps complete. Skip only for pure Q&A or simple 1-step lookups.",
        parameters = mapOf(
            "steps" to AgentToolParam(
                type = "array",
                description = "Ordered list of step objects: [{\"title\": \"...\", \"status\": \"pending|in_progress|done|failed|skipped\"}]",
                schema = AgentSchemaNode.Arr(
                    description = "Ordered list of step objects",
                    items = AgentSchemaNode.Obj(
                        properties = listOf(
                            "title" to AgentSchemaNode.Str(description = "Short imperative step title (2-6 words)"),
                            "status" to AgentSchemaNode.Str(
                                description = "Step status",
                                enumValues = listOf("pending", "in_progress", "done", "failed", "skipped"),
                            ),
                        ),
                        required = listOf("title", "status"),
                    ),
                ),
            ),
        ),
        required = listOf("steps"),
    )

    fun updateFocusDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = UPDATE_FOCUS,
        description = "Update the brief status phrase describing the current work phase (3-8 words).",
        parameters = mapOf(
            "focus" to AgentToolParam(
                type = "string",
                description = "Concise phase title, e.g. 'Inspecting auth token refresh'",
            ),
        ),
        required = listOf("focus"),
    )

    fun executeUpdateSteps(argsJson: String): ToolExecutionResult {
        val obj = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolExecutionResult("Invalid JSON arguments", false)
        val arr = obj.optJSONArray("steps")
            ?: return ToolExecutionResult("Missing 'steps' array", false)
        if (arr.length() == 0) {
            return ToolExecutionResult("'steps' cannot be empty", false)
        }
        return ToolExecutionResult("OK", true)
    }

    fun executeUpdateFocus(argsJson: String): ToolExecutionResult {
        val obj = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolExecutionResult("Invalid JSON arguments", false)
        val focus = obj.optString("focus", "").trim()
        if (focus.isEmpty()) {
            return ToolExecutionResult("Missing 'focus' string", false)
        }
        return ToolExecutionResult("OK", true)
    }

    fun isProgressTool(toolName: String?): Boolean =
        toolName == UPDATE_STEPS || toolName == UPDATE_FOCUS

    /**
     * 当模型在当前任务中未主动调用 `update_steps` 时，直接将当前轮次的真实工具调用
     * 归并为实时步骤清单，确保底部步骤条始终跟随当前对话正在执行的任务动态变化。
     */
    fun deriveLiveFallbackSteps(
        blocks: List<AssistantBlock>,
        titleResolver: (AssistantBlock) -> String,
    ): List<StepItem> {
        val actionBlocks = blocks.filter { !isProgressTool(it.toolName) }
        if (actionBlocks.isEmpty()) return emptyList()
        val deduped = mutableListOf<StepItem>()
        for (b in actionBlocks) {
            val title = titleResolver(b).trim()
            if (title.isEmpty()) continue
            val status = when (b.toolStatus) {
                ToolBlockStatus.RUNNING,
                ToolBlockStatus.STREAMING,
                ToolBlockStatus.PENDING,
                -> StepStatus.IN_PROGRESS
                ToolBlockStatus.FAILED,
                ToolBlockStatus.TIMEOUT,
                -> StepStatus.FAILED
                ToolBlockStatus.CANCELLED -> StepStatus.SKIPPED
                ToolBlockStatus.SUCCESS, null -> StepStatus.DONE
            }
            val last = deduped.lastOrNull()
            if (last != null && last.title == title) {
                // 连续同名操作合并更新状态，避免列表重复刷屏
                deduped[deduped.lastIndex] = last.copy(status = status)
            } else {
                deduped.add(StepItem(title = title, status = status))
            }
        }
        return if (deduped.size > 6) deduped.takeLast(6) else deduped
    }

    enum class StepStatus { PENDING, IN_PROGRESS, DONE, FAILED, SKIPPED }

    data class StepItem(
        val title: String,
        val status: StepStatus,
    )

    data class PhaseGroup(
        val title: String,
        val durationMs: Long,
        val isRunning: Boolean,
        val actions: List<AssistantBlock>,
    )

    data class TurnProgress(
        val steps: List<StepItem>,
        val phases: List<PhaseGroup>,
        val currentFocus: String?,
        val totalDurationMs: Long,
        val totalActionCount: Int,
        val failedCount: Int,
        val isStreaming: Boolean,
        val hasUnrecoveredFailure: Boolean = false,
    ) {
        val hasProgressUi: Boolean
            get() = steps.isNotEmpty() || phases.any { it.title.isNotEmpty() }

        val completedStepCount: Int
            get() = steps.count { it.status == StepStatus.DONE }

        val hasFailure: Boolean
            get() = hasUnrecoveredFailure || steps.any { it.status == StepStatus.FAILED }
    }

    /**
     * 从一条助手消息的全部 [AssistantBlock] 中归并出最新步骤、阶段与动作列表。
     */
    fun parseProgress(
        blocks: List<AssistantBlock>,
        messageIsStreaming: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        hasMessageError: Boolean = false,
    ): TurnProgress? {
        val toolBlocks = blocks.filter { it.kind == "tool_use" }
        val nonUserAskBlocks = toolBlocks.filter {
            it.toolName != com.openminis.app.agent.userask.UserAskPromptText.TOOL_NAME
        }
        if (nonUserAskBlocks.isEmpty()) return null

        var latestSteps: List<StepItem> = emptyList()
        var currentFocus: String? = null
        val phases = mutableListOf<PhaseGroup>()

        var currentPhaseTitle = ""
        var currentPhaseActions = mutableListOf<AssistantBlock>()
        var currentPhaseStartMs = 0L

        fun flushPhase(endMs: Long?, running: Boolean) {
            if (currentPhaseTitle.isEmpty() && currentPhaseActions.isEmpty()) return
            val dur = if (currentPhaseActions.isNotEmpty()) {
                val firstStart = currentPhaseActions.minOf { it.startTimeMs }.takeIf { it > 0L } ?: currentPhaseStartMs
                val explicitDur = currentPhaseActions.sumOf { it.durationMs ?: 0L }
                when {
                    running && firstStart > 0L -> (nowMs - firstStart).coerceAtLeast(0L)
                    endMs != null && firstStart > 0L -> (endMs - firstStart).coerceAtLeast(explicitDur)
                    else -> explicitDur
                }
            } else 0L
            phases.add(
                PhaseGroup(
                    title = currentPhaseTitle.ifEmpty { "执行任务" },
                    durationMs = dur,
                    isRunning = running,
                    actions = currentPhaseActions.toList(),
                ),
            )
            currentPhaseActions = mutableListOf()
        }

        for (block in toolBlocks) {
            when (block.toolName) {
                UPDATE_STEPS -> {
                    val parsed = parseStepsJson(block.toolArgs)
                    if (parsed.isNotEmpty()) latestSteps = parsed
                }
                UPDATE_FOCUS -> {
                    val focus = parseFocusJson(block.toolArgs)
                    if (!focus.isNullOrEmpty()) {
                        if (currentPhaseActions.isNotEmpty() || currentPhaseTitle.isNotEmpty()) {
                            flushPhase(endMs = block.startTimeMs.takeIf { it > 0L }, running = false)
                        }
                        currentPhaseTitle = focus
                        currentPhaseStartMs = block.startTimeMs
                        currentFocus = focus
                    }
                }
                else -> {
                    if (currentPhaseStartMs == 0L) currentPhaseStartMs = block.startTimeMs
                    currentPhaseActions.add(block)
                }
            }
        }
        val anyRunningAction = currentPhaseActions.any { it.toolStatus == ToolBlockStatus.RUNNING }
        flushPhase(
            endMs = null,
            running = messageIsStreaming && (anyRunningAction || currentPhaseActions.isEmpty()),
        )

        // 若流已结束或被停止，区分「真实未恢复的执行中断」与「排查过程碰壁后已恢复并给出完整回复」
        val allActions = phases.flatMap { it.actions }
        val failedCount = allActions.count {
            it.toolStatus == ToolBlockStatus.FAILED || it.toolStatus == ToolBlockStatus.TIMEOUT
        }
        val lastActionBlockIdx = blocks.indexOfLast {
            it.kind == "tool_use" &&
                !isProgressTool(it.toolName) &&
                it.toolName != com.openminis.app.agent.userask.UserAskPromptText.TOOL_NAME
        }
        val hasTrailingAnswerText = lastActionBlockIdx >= 0 &&
            blocks.drop(lastActionBlockIdx + 1).any { it.kind == "text" && it.content.isNotBlank() }
        val lastAction = allActions.lastOrNull()
        val tailFailedOrCancelled = lastAction != null && (
            lastAction.toolStatus == ToolBlockStatus.FAILED ||
                lastAction.toolStatus == ToolBlockStatus.TIMEOUT ||
                lastAction.toolStatus == ToolBlockStatus.CANCELLED
            )
        val isTerminalInterrupted = !messageIsStreaming &&
            (hasMessageError || (tailFailedOrCancelled && !hasTrailingAnswerText))

        val finalizedSteps = if (!messageIsStreaming) {
            latestSteps.map { step ->
                if (step.status == StepStatus.IN_PROGRESS) {
                    step.copy(status = if (isTerminalInterrupted) StepStatus.FAILED else StepStatus.DONE)
                } else {
                    step
                }
            }
        } else {
            latestSteps
        }

        val totalDur = phases.sumOf { it.durationMs }.coerceAtLeast(
            allActions.sumOf { it.durationMs ?: 0L },
        )

        return TurnProgress(
            steps = finalizedSteps,
            phases = phases.filter { it.actions.isNotEmpty() || it.isRunning },
            currentFocus = if (messageIsStreaming) currentFocus else null,
            totalDurationMs = totalDur,
            totalActionCount = allActions.size,
            failedCount = failedCount,
            isStreaming = messageIsStreaming,
            hasUnrecoveredFailure = isTerminalInterrupted,
        )
    }

    private fun parseStepsJson(argsJson: String): List<StepItem> {
        val obj = runCatching { JSONObject(argsJson) }.getOrNull() ?: return emptyList()
        val arr: JSONArray = obj.optJSONArray("steps") ?: return emptyList()
        val out = ArrayList<StepItem>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val title = item.optString("title", "").trim()
            if (title.isEmpty()) continue
            val status = when (item.optString("status", "pending").lowercase()) {
                "in_progress", "running" -> StepStatus.IN_PROGRESS
                "done", "completed" -> StepStatus.DONE
                "failed", "error" -> StepStatus.FAILED
                "skipped" -> StepStatus.SKIPPED
                else -> StepStatus.PENDING
            }
            out.add(StepItem(title = title, status = status))
        }
        return out
    }

    private fun parseFocusJson(argsJson: String): String? {
        val obj = runCatching { JSONObject(argsJson) }.getOrNull() ?: return null
        return obj.optString("focus", "").trim().takeIf { it.isNotEmpty() }
    }
}
