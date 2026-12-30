package com.openminis.app.provider.local

import android.content.Context
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.LLMError
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.LLMModel
import com.openminis.app.data.model.LLMResponse
import com.openminis.app.data.model.LLMStreamChunk
import com.openminis.app.data.model.LLMUsage
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.provider.LLMProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Offline on-device [LLMProvider] backed by native llama.cpp JNI inference.
 */
class LocalLlamaProvider(
    private val context: Context?,
    override var model: LLMModel,
) : LLMProvider {

    override val name: String = "本地大模型 (llama.cpp)"

    override val defaultMaxOutputTokens: Int
        get() = model.maxOutputTokens ?: 2048

    private fun resolveModelInfo(): LocalModelInfo {
        val ctx = context ?: throw LLMError.ProviderError("缺少应用上下文，无法加载本地 GGUF 模型")
        return LocalModelRegistry.findModel(ctx, model.id)
            ?: LocalModelRegistry.listModels(ctx).firstOrNull()
            ?: throw LLMError.ProviderError(
                "尚未导入本地 .gguf 模型，请前往「设置 -> 服务商 -> 本地大模型」导入设备上的 .gguf 模型文件",
            )
    }

    private fun buildRolesAndContents(
        messages: List<LLMMessage>,
        systemPrompt: String?,
    ): Pair<Array<String>, Array<String>> {
        val roles = ArrayList<String>(messages.size + 1)
        val contents = ArrayList<String>(messages.size + 1)

        if (!systemPrompt.isNullOrBlank()) {
            roles.add("system")
            contents.add(systemPrompt.trim())
        }

        for (msg in messages) {
            val text = msg.content.ifBlank { "" }.trim()
            if (text.isNotEmpty()) {
                roles.add(msg.role.value)
                contents.add(text)
            }
        }

        if (roles.isEmpty()) {
            roles.add("user")
            contents.add("Hello")
        }
        return roles.toTypedArray() to contents.toTypedArray()
    }

    override suspend fun sendMessageClamped(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
    ): LLMResponse {
        val info = resolveModelInfo()
        val (roles, contents) = buildRolesAndContents(messages, systemPrompt)
        val out = StringBuilder()
        val temp = (temperature ?: 0.7).toFloat().coerceIn(0f, 1.5f)
        val genCount = try {
            LocalLlamaRuntime.formatAndGenerate(
                info = info,
                roles = roles,
                contents = contents,
                maxTokens = maxTokens.coerceIn(64, info.contextWindow),
                temperature = temp,
                onToken = { piece -> out.append(piece) },
            )
        } catch (t: Throwable) {
            throw LLMError.ProviderError(t.message ?: "本地模型推理失败")
        }
        val approxIn = contents.sumOf { it.length / 3 }.coerceAtLeast(1)
        return LLMResponse(
            text = out.toString(),
            stopReason = "end_turn",
            usage = LLMUsage(inputTokens = approxIn, outputTokens = genCount.coerceAtLeast(0)),
        )
    }

    override fun streamMessageClamped(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
    ): Flow<LLMStreamChunk> = callbackFlow {
        val job = launch(Dispatchers.IO) {
            try {
                val info = resolveModelInfo()
                val (roles, contents) = buildRolesAndContents(messages, systemPrompt)
                val temp = (temperature ?: 0.7).toFloat().coerceIn(0f, 1.5f)
                trySend(LLMStreamChunk.Started)

                val genCount = LocalLlamaRuntime.formatAndGenerate(
                    info = info,
                    roles = roles,
                    contents = contents,
                    maxTokens = maxTokens.coerceIn(64, info.contextWindow),
                    temperature = temp,
                    onToken = { piece ->
                        if (piece.isNotEmpty()) {
                            trySend(LLMStreamChunk.Text(piece))
                        }
                    },
                )
                val approxIn = contents.sumOf { it.length / 3 }.coerceAtLeast(1)
                trySend(
                    LLMStreamChunk.Usage(
                        LLMUsage(inputTokens = approxIn, outputTokens = genCount.coerceAtLeast(0)),
                    ),
                )
                trySend(LLMStreamChunk.Finished("end_turn"))
                close()
            } catch (t: Throwable) {
                close(LLMError.ProviderError(t.message ?: "本地模型推理失败"))
            }
        }
        awaitClose {
            LocalLlamaRuntime.abortCurrent()
            job.cancel()
        }
    }.flowOn(Dispatchers.IO)
}
