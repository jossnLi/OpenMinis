package com.openminis.app.provider

import android.content.Context
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.LLMModel
import com.openminis.app.data.model.LLMResponse
import com.openminis.app.data.model.LLMStreamChunk
import com.openminis.app.data.model.ModelOverrides
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.logging.AppLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Transparent [LLMProvider] wrapper that automatically fails over across
 * multiple keys configured in [ApiKeyPoolStore] when a key triggers auth,
 * quota, or rate-limit errors.
 */
internal class PooledLLMProvider(
    private val instance: ProviderInstance,
    private val fallbackPrimaryKey: String,
    initialModel: LLMModel,
    private val context: Context?,
    private val sessionId: String?,
    private val overrides: ModelOverrides?,
    private val delegateBuilder: (key: String, currentModel: LLMModel) -> LLMProvider,
) : LLMProvider {

    companion object {
        private const val TAG = "ApiKeyPool"
    }

    private var activeModel: LLMModel = initialModel
    private val primaryDelegate: LLMProvider by lazy {
        val candidates = ApiKeyPoolStore.getOrderedCandidates(instance.id, fallbackPrimaryKey, context)
        delegateBuilder(candidates.firstOrNull() ?: fallbackPrimaryKey, activeModel)
    }

    override val name: String
        get() = primaryDelegate.name

    override var model: LLMModel
        get() = activeModel
        set(value) {
            activeModel = value
            primaryDelegate.model = value
        }

    override val defaultMaxOutputTokens: Int
        get() = primaryDelegate.defaultMaxOutputTokens

    override val streamTextIsMonolithic: Boolean
        get() = primaryDelegate.streamTextIsMonolithic

    override fun echoesReasoningContent(thinkingLevel: ThinkingLevel): Boolean =
        primaryDelegate.echoesReasoningContent(thinkingLevel)

    override suspend fun sendMessageClamped(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
    ): LLMResponse {
        val candidates = ApiKeyPoolStore.getOrderedCandidates(instance.id, fallbackPrimaryKey, context)
            .ifEmpty { listOf(fallbackPrimaryKey) }
        var lastError: Throwable? = null
        for (idx in candidates.indices) {
            val key = candidates[idx]
            val delegate = delegateBuilder(key, activeModel)
            try {
                val res = delegate.sendMessageClamped(
                    messages, systemPrompt, maxTokens, temperature, imageParts, tools, thinkingLevel,
                )
                ApiKeyPoolStore.reportSuccess(instance.id, key, context)
                return res
            } catch (t: Throwable) {
                lastError = t
                if (idx < candidates.lastIndex && ApiKeyPoolStore.isRotatableKeyError(t)) {
                    ApiKeyPoolStore.reportFailure(instance.id, key, t, context)
                    AppLogger.warning(
                        TAG,
                        "Key #${idx + 1}/${candidates.size} failed for ${instance.label}, rotating: ${t.message}",
                    )
                    continue
                }
                if (ApiKeyPoolStore.isRotatableKeyError(t)) {
                    ApiKeyPoolStore.reportFailure(instance.id, key, t, context)
                }
                throw t
            }
        }
        throw lastError ?: IllegalStateException("No available API key in pool")
    }

    override fun streamMessageClamped(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
    ): Flow<LLMStreamChunk> = flow {
        val candidates = ApiKeyPoolStore.getOrderedCandidates(instance.id, fallbackPrimaryKey, context)
            .ifEmpty { listOf(fallbackPrimaryKey) }
        var lastError: Throwable? = null
        for (idx in candidates.indices) {
            val key = candidates[idx]
            val delegate = delegateBuilder(key, activeModel)
            var emittedMeaningfulChunk = false
            try {
                delegate.streamMessageClamped(
                    messages, systemPrompt, maxTokens, temperature, imageParts, tools, thinkingLevel,
                ).collect { chunk ->
                    if (isMeaningfulChunk(chunk)) {
                        emittedMeaningfulChunk = true
                    }
                    emit(chunk)
                }
                ApiKeyPoolStore.reportSuccess(instance.id, key, context)
                return@flow
            } catch (t: Throwable) {
                lastError = t
                val canRotate = !emittedMeaningfulChunk &&
                    idx < candidates.lastIndex &&
                    ApiKeyPoolStore.isRotatableKeyError(t)
                if (ApiKeyPoolStore.isRotatableKeyError(t)) {
                    ApiKeyPoolStore.reportFailure(instance.id, key, t, context)
                }
                if (canRotate) {
                    AppLogger.warning(
                        TAG,
                        "Stream key #${idx + 1}/${candidates.size} failed before output for ${instance.label}, rotating: ${t.message}",
                    )
                    continue
                }
                throw t
            }
        }
        throw lastError ?: IllegalStateException("No available API key in pool")
    }

    private fun isMeaningfulChunk(chunk: LLMStreamChunk): Boolean = when (chunk) {
        is LLMStreamChunk.Text -> chunk.text.isNotEmpty()
        is LLMStreamChunk.ThinkingDelta -> chunk.text.isNotEmpty()
        is LLMStreamChunk.ReasoningContent -> chunk.content.isNotEmpty()
        is LLMStreamChunk.ToolUseStart,
        is LLMStreamChunk.ToolInputDelta,
        is LLMStreamChunk.ToolCallComplete,
        is LLMStreamChunk.MediaAttachment -> true
        else -> false
    }
}
