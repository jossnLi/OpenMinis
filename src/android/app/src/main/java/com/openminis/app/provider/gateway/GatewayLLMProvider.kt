package com.openminis.app.provider.gateway

import android.content.Context
import android.util.Base64
import com.openminis.app.data.model.AgentContentPart
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.LLMError
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.LLMModel
import com.openminis.app.data.model.LLMResponse
import com.openminis.app.data.model.LLMStreamChunk
import com.openminis.app.data.model.LLMUsage
import com.openminis.app.data.model.ModelOverrides
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.provider.LLMProvider
import dev.aigw.core.provider.ChatCall
import dev.aigw.core.provider.ErrorKind
import dev.aigw.core.provider.Provider
import dev.aigw.core.provider.ProviderAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * 将 Android-AI-gateway 的 [Provider] 直接桥接为 OpenMinis 的 [LLMProvider]。
 */
class GatewayLLMProvider(
    private val context: Context,
    private val instance: ProviderInstance,
    private val rawCredential: String,
    override var model: LLMModel,
    private val overrides: ModelOverrides? = null,
) : LLMProvider {

    override val name: String = instance.providerType.displayName

    override val streamTextIsMonolithic: Boolean = true

    private fun resolveProviderAndAccount(): Pair<Provider, ProviderAccount> {
        val provider = GatewayCoreHost.providerFor(context, instance.providerType)
            ?: throw LLMError.ProviderError("未找到嵌入式供应商驱动：${instance.providerType.displayName}")
        val account = GatewayCoreHost.parseAccount(context, instance.providerType, rawCredential, instance.label)
            ?: throw LLMError.InvalidApiKey("未登录或凭证已失效，请在供应商详情页重新登录")
        return provider to account
    }

    override suspend fun sendMessageClamped(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
    ): LLMResponse = withContext(Dispatchers.IO) {
        val (provider, account) = resolveProviderAndAccount()
        val body = buildOpenAiBody(
            messages = messages,
            systemPrompt = systemPrompt,
            maxTokens = maxTokens,
            temperature = temperature,
            imageParts = imageParts,
            tools = tools,
            thinkingLevel = thinkingLevel,
            stream = false,
        )
        val call = provider.openChat(account, body)
        try {
            call.throwIfError()
            val agg = call.aggregated
            if (!agg.isNullOrBlank()) {
                return@withContext parseAggregatedResponse(agg)
            }
            val textBuf = StringBuilder()
            var usage: LLMUsage? = null
            var stopReason: String? = null
            val stream = call.stream ?: throw LLMError.ProviderError("上游未返回响应内容")
            consumeSseStream(stream) { chunk ->
                when (chunk) {
                    is LLMStreamChunk.Text -> textBuf.append(chunk.text)
                    is LLMStreamChunk.Usage -> usage = chunk.usage
                    is LLMStreamChunk.Finished -> stopReason = chunk.stopReason
                    else -> Unit
                }
            }
            LLMResponse(
                text = textBuf.toString(),
                stopReason = stopReason,
                usage = usage,
            )
        } finally {
            runCatching { call.close() }
        }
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
        val (provider, account) = resolveProviderAndAccount()
        val body = buildOpenAiBody(
            messages = messages,
            systemPrompt = systemPrompt,
            maxTokens = maxTokens,
            temperature = temperature,
            imageParts = imageParts,
            tools = tools,
            thinkingLevel = thinkingLevel,
            stream = true,
        )
        val call = provider.openChat(account, body)
        try {
            call.throwIfError()
            emit(LLMStreamChunk.Started)
            val stream = call.stream
            if (stream != null) {
                consumeSseStream(stream) { chunk -> emit(chunk) }
            } else if (!call.aggregated.isNullOrBlank()) {
                val raw = call.aggregated!!
                val resp = parseAggregatedResponse(raw)
                if (resp.text.isNotEmpty()) emit(LLMStreamChunk.Text(resp.text))
                val tcArr = runCatching {
                    JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)
                        ?.optJSONObject("message")?.optJSONArray("tool_calls")
                }.getOrNull()
                if (tcArr != null) {
                    for (i in 0 until tcArr.length()) {
                        val tc = tcArr.optJSONObject(i) ?: continue
                        val tcId = tc.optString("id", "call_$i")
                        val fn = tc.optJSONObject("function") ?: continue
                        val fnName = fn.optString("name", "")
                        val argsObj = runCatching {
                            JSONObject(fn.optString("arguments", "{}").ifBlank { "{}" })
                        }.getOrDefault(JSONObject())
                        emit(LLMStreamChunk.ToolUseStart(tcId, fnName))
                        emit(LLMStreamChunk.ToolCallComplete(tcId, fnName, argsObj))
                    }
                }
                resp.usage?.let { emit(LLMStreamChunk.Usage(it)) }
                emit(LLMStreamChunk.Finished(resp.stopReason))
            } else {
                throw LLMError.ProviderError("上游未返回流式响应")
            }
        } finally {
            runCatching { call.close() }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun consumeSseStream(
        input: java.io.InputStream,
        emitChunk: suspend (LLMStreamChunk) -> Unit,
    ) {
        val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
        val pendingTools = LinkedHashMap<Int, PendingToolCall>()
        val reasoningAcc = StringBuilder()
        var lastStopReason: String? = null
        var emittedFinish = false

        suspend fun flushPendingTools() {
            for ((_, tc) in pendingTools) {
                if (tc.completed) continue
                tc.completed = true
                val rawArgs = tc.args.toString().trim().ifEmpty { "{}" }
                val argsObj = runCatching { JSONObject(rawArgs) }.getOrDefault(JSONObject())
                emitChunk(LLMStreamChunk.ToolCallComplete(tc.id, tc.name, argsObj))
            }
        }

        reader.useLines { lines ->
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith(":")) continue
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload == "[DONE]") {
                    flushPendingTools()
                    if (reasoningAcc.isNotEmpty()) {
                        emitChunk(LLMStreamChunk.ReasoningContent(reasoningAcc.toString()))
                    }
                    emitChunk(LLMStreamChunk.Finished(lastStopReason ?: "stop"))
                    emittedFinish = true
                    break
                }
                val json = runCatching { JSONObject(payload) }.getOrNull() ?: continue
                val errObj = json.optJSONObject("error")
                if (errObj != null) {
                    val msg = errObj.optString("message", payload)
                    throw LLMError.ProviderError(msg)
                }
                val usageObj = json.optJSONObject("usage")
                if (usageObj != null) {
                    val inputTok = usageObj.optInt("prompt_tokens", 0)
                    val outputTok = usageObj.optInt("completion_tokens", 0)
                    if (inputTok > 0 || outputTok > 0) {
                        emitChunk(LLMStreamChunk.Usage(LLMUsage(inputTok, outputTok)))
                    }
                }
                val choices = json.optJSONArray("choices") ?: continue
                if (choices.length() == 0) continue
                val choice = choices.optJSONObject(0) ?: continue
                val finishReason = choice.optString("finish_reason", "").takeIf { it.isNotEmpty() && it != "null" }
                if (finishReason != null) lastStopReason = finishReason

                val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message")
                if (delta != null) {
                    val reasoning = delta.optString("reasoning_content", "")
                        .ifEmpty { delta.optString("reasoning", "") }
                    if (reasoning.isNotEmpty()) {
                        reasoningAcc.append(reasoning)
                        emitChunk(LLMStreamChunk.ThinkingDelta(reasoning))
                    }
                    val content = delta.optString("content", "")
                    if (content.isNotEmpty() && content != "null") {
                        emitChunk(LLMStreamChunk.Text(content))
                    }
                    val toolCalls = delta.optJSONArray("tool_calls")
                    if (toolCalls != null) {
                        for (i in 0 until toolCalls.length()) {
                            val tcObj = toolCalls.optJSONObject(i) ?: continue
                            val idx = tcObj.optInt("index", i)
                            val entry = pendingTools.getOrPut(idx) {
                                PendingToolCall(
                                    id = tcObj.optString("id", "").ifEmpty { "call_$idx" },
                                    name = "",
                                )
                            }
                            tcObj.optString("id", "").takeIf { it.isNotEmpty() }?.let { entry.id = it }
                            val fn = tcObj.optJSONObject("function")
                            if (fn != null) {
                                val fnName = fn.optString("name", "")
                                if (fnName.isNotEmpty()) {
                                    val isNewName = entry.name.isEmpty()
                                    entry.name = fnName
                                    if (isNewName) {
                                        emitChunk(LLMStreamChunk.ToolUseStart(entry.id, entry.name))
                                    }
                                }
                                val fnArgs = fn.optString("arguments", "")
                                if (fnArgs.isNotEmpty()) {
                                    entry.args.append(fnArgs)
                                    emitChunk(LLMStreamChunk.ToolInputDelta(entry.id, entry.args.toString()))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!emittedFinish) {
            flushPendingTools()
            if (reasoningAcc.isNotEmpty()) {
                emitChunk(LLMStreamChunk.ReasoningContent(reasoningAcc.toString()))
            }
            emitChunk(LLMStreamChunk.Finished(lastStopReason ?: "stop"))
        }
    }

    private fun parseAggregatedResponse(raw: String): LLMResponse {
        val json = runCatching { JSONObject(raw) }.getOrNull()
            ?: throw LLMError.ProviderError("响应 JSON 解析失败")
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
        val msg = choice?.optJSONObject("message")
        val content = msg?.optString("content", "") ?: ""
        val usageObj = json.optJSONObject("usage")
        val usage = if (usageObj != null) {
            LLMUsage(
                inputTokens = usageObj.optInt("prompt_tokens", 0),
                outputTokens = usageObj.optInt("completion_tokens", 0),
            )
        } else null
        return LLMResponse(
            text = content,
            stopReason = choice?.optString("finish_reason", "stop"),
            usage = usage,
        )
    }

    private fun ChatCall.throwIfError() {
        val err = failure
        if (err != null) {
            when (err.kind) {
                ErrorKind.SESSION_DEAD -> throw LLMError.InvalidApiKey(err.message)
                ErrorKind.SOFT_RATE -> throw LLMError.RateLimited(detail = err.message)
                else -> throw LLMError.ProviderError(err.message, status)
            }
        }
        if (status !in 200..299) {
            val detail = errorBody.ifBlank { "HTTP $status" }
            when (status) {
                401, 403 -> throw LLMError.InvalidApiKey(detail)
                429 -> throw LLMError.RateLimited(detail = detail)
                else -> throw LLMError.ProviderError(detail, status)
            }
        }
    }

    private fun buildOpenAiBody(
        messages: List<LLMMessage>,
        systemPrompt: String?,
        maxTokens: Int,
        temperature: Double?,
        imageParts: List<LLMMessage.ImagePart>,
        tools: List<AgentToolDefinition>,
        thinkingLevel: ThinkingLevel,
        stream: Boolean,
    ): String {
        val root = JSONObject()
        root.put("model", model.id)
        root.put("stream", stream)
        if (maxTokens > 0) root.put("max_tokens", maxTokens)
        (overrides?.temperature ?: temperature)?.let { root.put("temperature", it) }
        overrides?.topP?.let { root.put("top_p", it) }

        if (thinkingLevel != ThinkingLevel.OFF) {
            val effort = when (thinkingLevel) {
                ThinkingLevel.LOW -> "low"
                ThinkingLevel.MEDIUM -> "medium"
                else -> "high"
            }
            root.put("reasoning_effort", effort)
        }

        val msgsArr = JSONArray()
        if (!systemPrompt.isNullOrBlank()) {
            msgsArr.put(
                JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                },
            )
        }

        for ((idx, msg) in messages.withIndex()) {
            when (msg.role) {
                LLMMessage.Role.USER -> {
                    val toolResults = msg.contentParts.filterIsInstance<AgentContentPart.ToolResult>()
                    if (toolResults.isNotEmpty()) {
                        for (tr in toolResults) {
                            msgsArr.put(
                                JSONObject().apply {
                                    put("role", "tool")
                                    put("tool_call_id", tr.id)
                                    put("content", tr.content)
                                },
                            )
                        }
                    } else {
                        val attachedImages = if (idx == messages.lastIndex && imageParts.isNotEmpty()) {
                            msg.imageParts + imageParts
                        } else {
                            msg.imageParts
                        }
                        if (attachedImages.isEmpty()) {
                            msgsArr.put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put("content", msg.content)
                                },
                            )
                        } else {
                            val contentArr = JSONArray()
                            if (msg.content.isNotEmpty()) {
                                contentArr.put(
                                    JSONObject().apply {
                                        put("type", "text")
                                        put("text", msg.content)
                                    },
                                )
                            }
                            for (img in attachedImages) {
                                val b64 = Base64.encodeToString(img.data, Base64.NO_WRAP)
                                contentArr.put(
                                    JSONObject().apply {
                                        put("type", "image_url")
                                        put(
                                            "image_url",
                                            JSONObject().put("url", "data:${img.mimeType};base64,$b64"),
                                        )
                                    },
                                )
                            }
                            msgsArr.put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put("content", contentArr)
                                },
                            )
                        }
                    }
                }
                LLMMessage.Role.ASSISTANT -> {
                    val toolUseParts = msg.contentParts.filterIsInstance<AgentContentPart.ToolUse>()
                    val textParts = msg.contentParts.filterIsInstance<AgentContentPart.Text>()
                    val txt = if (textParts.isNotEmpty()) {
                        textParts.joinToString("\n") { it.text }
                    } else {
                        msg.content
                    }
                    val assistantObj = JSONObject().apply {
                        put("role", "assistant")
                        if (txt.isNotEmpty() || toolUseParts.isEmpty()) {
                            put("content", txt)
                        } else {
                            put("content", JSONObject.NULL)
                        }
                        msg.reasoningContent?.takeIf { it.isNotEmpty() }?.let {
                            put("reasoning_content", it)
                        }
                        if (toolUseParts.isNotEmpty()) {
                            val tcArr = JSONArray()
                            for (tu in toolUseParts) {
                                tcArr.put(
                                    JSONObject().apply {
                                        put("id", tu.id)
                                        put("type", "function")
                                        put(
                                            "function",
                                            JSONObject().apply {
                                                put("name", tu.name)
                                                put("arguments", tu.input.toString())
                                            },
                                        )
                                    },
                                )
                            }
                            put("tool_calls", tcArr)
                        }
                    }
                    msgsArr.put(assistantObj)
                }
            }
        }
        root.put("messages", msgsArr)

        if (tools.isNotEmpty()) {
            val toolsArr = JSONArray()
            for (t in tools) {
                val props = JSONObject()
                for ((key, param) in t.parameters) {
                    props.put(key, param.toJson())
                }
                val schema = JSONObject().apply {
                    put("type", "object")
                    put("properties", props)
                    if (t.required.isNotEmpty()) put("required", JSONArray(t.required))
                }
                toolsArr.put(
                    JSONObject().apply {
                        put("type", "function")
                        put(
                            "function",
                            JSONObject().apply {
                                put("name", t.name)
                                put("description", t.description)
                                put("parameters", schema)
                            },
                        )
                    },
                )
            }
            root.put("tools", toolsArr)
        }

        return root.toString()
    }

    private data class PendingToolCall(
        var id: String,
        var name: String,
        val args: StringBuilder = StringBuilder(),
        var completed: Boolean = false,
    )
}
