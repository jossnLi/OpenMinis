package com.openminis.app.ui.chat

import com.openminis.app.data.model.FallbackStrategy
import com.openminis.app.data.model.LLMStreamChunk
import com.openminis.app.data.model.ModelEntry
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.provider.LLMProvider
import com.openminis.app.scheduled.PrefilledToolCall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * 双模型接力协同执行引擎：
 * 阶段 01：由规划模型（planner）分析问题并生成结构化执行计划；
 * 可选门控：若关闭「自动接力」，暂停等待用户确认后交接；
 * 阶段 02：由执行模型（executor）携带执行计划进入完整 Agent 工具循环并输出最终回复。
 */
internal suspend fun ChatViewModel.runCollaborativePipelineTurn(
    pipelineConfig: MultiModelPipelineConfig,
    plannerPair: Pair<LLMProvider, ModelEntry>,
    executorPair: Pair<LLMProvider, ModelEntry>,
    baseSystemPrompt: String?,
    fallbackStrategy: FallbackStrategy,
    prefill: List<PrefilledToolCall>,
) {
    val (plannerProvider, plannerEntry) = plannerPair
    val (executorProvider, executorEntry) = executorPair
    val configSnapshot = providerRepository.config.value

    val plannerProviderType = configSnapshot.instances
        .firstOrNull { it.id == plannerEntry.providerInstanceId }
        ?.providerType
    val executorProviderType = configSnapshot.instances
        .firstOrNull { it.id == executorEntry.providerInstanceId }
        ?.providerType

    val plannerName = plannerEntry.model.displayName.ifBlank { plannerEntry.model.id }
    val executorName = executorEntry.model.displayName.ifBlank { executorEntry.model.id }

    val assistantId = "assistant_${System.currentTimeMillis()}"
    val startedAt = System.currentTimeMillis()

    withContext(Dispatchers.Main) {
        if (_messages.value.none { it.id == assistantId }) {
            _messages.value = _messages.value + ChatMessage(
                id = assistantId,
                role = "assistant",
                content = "",
                isStreaming = true,
                isAwaitingModelResponse = true,
                thinkingLevel = pipelineConfig.plannerThinkingLevel,
            )
        }
    }

    fun updatePipelineState(transform: (PipelineRunState) -> PipelineRunState) {
        _pipelineRunsByMessageId.update { map ->
            val current = map[assistantId] ?: PipelineRunState(
                messageId = assistantId,
                plannerName = plannerName,
                plannerProviderType = plannerProviderType,
                executorName = executorName,
                executorProviderType = executorProviderType,
                startedAtMs = startedAt,
            )
            map + (assistantId to transform(current))
        }
    }

    updatePipelineState { it }

    val planBuilder = StringBuilder()
    val planStartMs = System.currentTimeMillis()
    try {
        val planSystemPrompt = """
            你是任务规划师（Planner）。请仔细分析用户的最新需求与对话上下文，制定一份清晰、可落地的执行计划。
            要求：
            1. 仅输出 2 到 5 条编号步骤（如 `1. ...`、`2. ...`），每步简洁明确，包含关键文件、方法或检查点；
            2. 不要寒暄，不要执行代码，也不要假设已经完成执行；
            3. 将在后续阶段由执行模型接力调用工具并完成最终答复。
        """.trimIndent()

        val planContextMessages = agentHistory.takeLast(6)
        val planThinking = if (plannerEntry.model.supportsReasoning == true) {
            pipelineConfig.plannerThinkingLevel
        } else {
            ThinkingLevel.OFF
        }
        val planFlow = plannerProvider.streamMessage(
            messages = planContextMessages,
            systemPrompt = planSystemPrompt,
            maxTokens = 2048,
            tools = emptyList(),
            thinkingLevel = planThinking,
        )

        var lastUiUpdateMs = 0L
        planFlow.collect { chunk ->
            when (chunk) {
                is LLMStreamChunk.Text -> {
                    planBuilder.append(chunk.text)
                    val now = System.currentTimeMillis()
                    if (now - lastUiUpdateMs >= 80L) {
                        lastUiUpdateMs = now
                        val textNow = planBuilder.toString()
                        val stepsNow = extractPipelinePlanSteps(textNow)
                        updatePipelineState {
                            it.copy(
                                planRawText = textNow,
                                planSteps = stepsNow,
                            )
                        }
                    }
                }
                else -> {}
            }
        }
    } catch (ce: CancellationException) {
        withContext(Dispatchers.Main) {
            updateAssistantMessage(
                id = assistantId,
                content = "",
                isStreaming = false,
                toolBlocksIn = emptyList(),
                isAwaitingModelResponse = false,
            )
        }
        throw ce
    } catch (t: Throwable) {
        withContext(Dispatchers.Main) {
            updateAssistantMessage(
                id = assistantId,
                content = "",
                isStreaming = false,
                toolBlocksIn = emptyList(),
                isAwaitingModelResponse = false,
            )
        }
        updatePipelineState {
            it.copy(
                phase = PipelinePhase.ERROR,
                errorMessage = t.message ?: "规划阶段请求失败",
                totalDurationMs = System.currentTimeMillis() - startedAt,
            )
        }
        throw t
    }

    val planDurationMs = (System.currentTimeMillis() - planStartMs).coerceAtLeast(100L)
    val finalPlanText = planBuilder.toString().trim()
    val finalPlanSteps = extractPipelinePlanSteps(finalPlanText)

    updatePipelineState {
        it.copy(
            planDurationMs = planDurationMs,
            planRawText = finalPlanText,
            planSteps = finalPlanSteps,
        )
    }

    // 若未启用自动接力，则暂停等待用户确认计划
    if (!pipelineConfig.autoRelay) {
        val deferred = CompletableDeferred<Boolean>()
        pendingPipelineConfirm = deferred
        updatePipelineState { it.copy(phase = PipelinePhase.AWAITING_CONFIRM) }
        val confirmed = try {
            deferred.await()
        } finally {
            if (pendingPipelineConfirm === deferred) {
                pendingPipelineConfirm = null
            }
        }
        if (!confirmed) {
            withContext(Dispatchers.Main) {
                updateAssistantMessage(
                    id = assistantId,
                    content = "",
                    isStreaming = false,
                    toolBlocksIn = emptyList(),
                    isAwaitingModelResponse = false,
                )
            }
            updatePipelineState {
                it.copy(
                    phase = PipelinePhase.COMPLETED,
                    totalDurationMs = System.currentTimeMillis() - startedAt,
                )
            }
            return
        }
    }

    // 阶段 02：由执行模型接力完成工具调用与最终输出
    updatePipelineState { it.copy(phase = PipelinePhase.EXECUTING) }

    val execSystemPrompt = buildString {
        if (!baseSystemPrompt.isNullOrBlank()) {
            append(baseSystemPrompt.trim())
            append("\n\n")
        }
        if (finalPlanText.isNotBlank()) {
            append("[MULTI-MODEL PIPELINE EXECUTION PLAN]\n")
            append("规划模型 ($plannerName) 已为你制定如下执行计划：\n")
            append(finalPlanText)
            append("\n\n请严格参考以上执行计划调用所需工具并完成任务，直接向用户输出高质量的执行结果。")
        }
    }

    try {
        runAgentLoop(
            provider = executorProvider,
            systemPrompt = execSystemPrompt,
            fallbackProviders = buildFallbackProviders(executorProvider),
            fallbackStrategy = fallbackStrategy,
            prefill = prefill,
            precreatedAssistantId = assistantId,
            thinkingLevelOverride = pipelineConfig.executorThinkingLevel,
        )
        updatePipelineState {
            it.copy(
                phase = PipelinePhase.COMPLETED,
                totalDurationMs = System.currentTimeMillis() - startedAt,
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        updatePipelineState {
            it.copy(
                phase = PipelinePhase.ERROR,
                errorMessage = t.message,
                totalDurationMs = System.currentTimeMillis() - startedAt,
            )
        }
        throw t
    }
}
