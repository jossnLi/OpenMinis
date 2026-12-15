package com.openminis.app.image

import android.content.Context
import android.util.Base64
import com.openminis.app.data.model.LLMMediaAttachment
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.ModelEntry
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.provider.ProviderFactory
import com.openminis.app.provider.gemini.GeminiProvider
import com.openminis.app.provider.openai.OpenAIProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class StudioPresetTemplate(
    val id: String,
    val name: String,
    val subtitle: String,
    val config: CustomImageEndpointConfig,
)

object StudioCustomPresets {
    val templates = listOf(
        StudioPresetTemplate(
            id = "siliconflow_janus",
            name = "硅基流动 · Janus-Pro / FLUX",
            subtitle = "DeepSeek Janus-Pro-7B 或 FLUX.1",
            config = CustomImageEndpointConfig(
                url = "https://api.siliconflow.cn/v1/images/generations",
                model = "deepseek-ai/Janus-Pro-7B",
                bodyTemplateJson = """
                    {
                      "model": "{{model}}",
                      "prompt": "{{prompt}}",
                      "image_size": "{{size}}",
                      "batch_size": {{n}}
                    }
                """.trimIndent(),
            ),
        ),
        StudioPresetTemplate(
            id = "volc_seedream",
            name = "火山引擎 · Seedream",
            subtitle = "豆包 Seedream 通用生图接口",
            config = CustomImageEndpointConfig(
                url = "https://ark.cn-beijing.volces.com/api/v3/images/generations",
                model = "doubao-seedream-3-0-t2i-250415",
                bodyTemplateJson = """
                    {
                      "model": "{{model}}",
                      "prompt": "{{prompt}}",
                      "size": "{{size}}",
                      "response_format": "b64_json",
                      "watermark": false
                    }
                """.trimIndent(),
            ),
        ),
        StudioPresetTemplate(
            id = "openai_std",
            name = "通用 OpenAI Images",
            subtitle = "标准 /v1/images/generations",
            config = CustomImageEndpointConfig(
                url = "https://api.openai.com/v1/images/generations",
                model = "gpt-image-1",
                bodyTemplateJson = """
                    {
                      "model": "{{model}}",
                      "prompt": "{{prompt}}",
                      "size": "{{size}}",
                      "n": {{n}},
                      "response_format": "b64_json"
                    }
                """.trimIndent(),
            ),
        ),
        StudioPresetTemplate(
            id = "sd_webui",
            name = "SD WebUI / Forge 本地",
            subtitle = "本地 / 局域网 txt2img 接口",
            config = CustomImageEndpointConfig(
                url = "http://127.0.0.1:7860/sdapi/v1/txt2img",
                model = "sd_xl_base",
                bodyTemplateJson = """
                    {
                      "prompt": "{{prompt}}",
                      "negative_prompt": "{{negative_prompt}}",
                      "steps": 25,
                      "batch_size": {{n}}
                    }
                """.trimIndent(),
            ),
        ),
    )
}

data class ImageGenerationRequest(
    val prompt: String,
    val negativePrompt: String = "",
    val size: String = "1024x1024",
    val quality: String? = null,
    val count: Int = 1,
    val protocol: ImageApiProtocol = ImageApiProtocol.AUTO,
    val selectedEntry: ModelEntry? = null,
    val pathOverride: String? = null,
    val extraBodyJson: String = "",
    val customConfig: CustomImageEndpointConfig = CustomImageEndpointConfig(),
    val referenceImages: List<LLMMessage.ImagePart> = emptyList(),
)

data class ImageGenerationOutcome(
    val savedImages: List<StudioGeneratedImage>,
    val assistantNote: String?,
)

/**
 * Multi-protocol image generation engine supporting:
 * - OpenAI Images API (/images/generations & /images/edits)
 * - OpenAI Chat Multimodal (/chat/completions returning inline base64 or image URLs)
 * - Google Gemini Native (inlineData)
 * - Arbitrary Custom HTTP JSON endpoints via template substitution
 */
object ImageStudioEngine {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun generate(
        context: Context,
        providerRepository: ProviderRepository,
        request: ImageGenerationRequest,
    ): ImageGenerationOutcome = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val store = ImageStudioStore.getInstance(context)

        val effectivePrompt = buildString {
            append(request.prompt.trim())
            if (request.negativePrompt.isNotBlank() &&
                request.protocol != ImageApiProtocol.CUSTOM_WEBHOOK
            ) {
                append("\n\nNegative prompt / Avoid: ")
                append(request.negativePrompt.trim())
            }
        }

        val collectedMedia = mutableListOf<LLMMediaAttachment>()
        var noteText: String? = null
        var usedModelName: String
        var usedProtocolLabel: String

        if (request.protocol == ImageApiProtocol.CUSTOM_WEBHOOK) {
            usedModelName = request.customConfig.model.ifBlank { "Custom Endpoint" }
            usedProtocolLabel = ImageApiProtocol.CUSTOM_WEBHOOK.label
            val media = callCustomWebhook(request)
            collectedMedia.addAll(media)
        } else {
            val entry = request.selectedEntry
                ?: throw IllegalStateException("请先选择一个生图模型，或切换到「自定义 HTTP 接口」模式")
            val instance = providerRepository.instance(entry.providerInstanceId)
                ?: throw IllegalStateException("未找到对应的供应商实例")
            val apiKey = providerRepository.requestCredential(instance)
                ?: throw IllegalStateException("请先为 ${instance.displayLabel} 配置凭证或 API Key")

            usedModelName = entry.displayName.ifBlank { entry.model.id }

            val provider = ProviderFactory.create(
                instance = instance,
                apiKey = apiKey,
                model = entry.model,
                context = context,
                sessionId = ProviderFactory.oneOffSessionId(),
                overrides = entry.overrides,
            )

            val resolvedProtocol = when (request.protocol) {
                ImageApiProtocol.AUTO -> when (instance.providerType) {
                    ProviderType.gemini -> ImageApiProtocol.GEMINI_NATIVE
                    else -> ImageApiProtocol.OPENAI_IMAGES
                }
                else -> request.protocol
            }
            usedProtocolLabel = resolvedProtocol.label

            when (resolvedProtocol) {
                ImageApiProtocol.GEMINI_NATIVE -> {
                    if (provider !is GeminiProvider) {
                        throw IllegalStateException("当前所选供应商不是 Gemini 类型")
                    }
                    val resp = provider.sendMessage(
                        messages = listOf(
                            LLMMessage(
                                role = LLMMessage.Role.USER,
                                content = effectivePrompt,
                                imageParts = request.referenceImages,
                            )
                        ),
                        systemPrompt = null,
                        maxTokens = 4096,
                        thinkingLevel = ThinkingLevel.OFF,
                    )
                    collectedMedia.addAll(resp.mediaAttachments)
                    collectedMedia.addAll(extractMediaFromText(resp.text))
                    noteText = resp.text.takeIf { it.isNotBlank() && collectedMedia.isEmpty() }
                }

                ImageApiProtocol.OPENAI_IMAGES -> {
                    val openAI = provider as? OpenAIProvider
                        ?: throw IllegalStateException("当前供应商不支持 OpenAI /images/generations 协议")
                    request.pathOverride?.takeIf { it.isNotBlank() }?.let {
                        openAI.imagePathOverride = it.trim()
                    }
                    parseJsonObjectMap(request.extraBodyJson)?.let {
                        openAI.imageExtraBody = it
                    }

                    val response = try {
                        if (request.referenceImages.isNotEmpty()) {
                            openAI.editImage(
                                prompt = effectivePrompt,
                                images = request.referenceImages,
                                n = request.count,
                                size = request.size,
                                quality = request.quality,
                            )
                        } else {
                            openAI.generateImage(
                                prompt = effectivePrompt,
                                n = request.count,
                                size = request.size,
                                quality = request.quality,
                            )
                        }
                    } catch (e: Throwable) {
                        // In AUTO mode, fall back to multimodal chat_completions if endpoint is missing (404/405)
                        if (request.protocol == ImageApiProtocol.AUTO && looksLikeEndpointMissing(e.message)) {
                            usedProtocolLabel = "对话多模态回退"
                            provider.sendMessage(
                                messages = listOf(
                                    LLMMessage(
                                        role = LLMMessage.Role.USER,
                                        content = effectivePrompt,
                                        imageParts = request.referenceImages,
                                    )
                                ),
                                systemPrompt = null,
                                maxTokens = 4096,
                                thinkingLevel = ThinkingLevel.OFF,
                            )
                        } else {
                            throw e
                        }
                    }
                    collectedMedia.addAll(response.mediaAttachments)
                    collectedMedia.addAll(extractMediaFromText(response.text))
                    noteText = response.text.takeIf { it.isNotBlank() && collectedMedia.isEmpty() }
                }

                ImageApiProtocol.OPENAI_CHAT, ImageApiProtocol.AUTO -> {
                    usedProtocolLabel = ImageApiProtocol.OPENAI_CHAT.label
                    val resp = provider.sendMessage(
                        messages = listOf(
                            LLMMessage(
                                role = LLMMessage.Role.USER,
                                content = effectivePrompt,
                                imageParts = request.referenceImages,
                            )
                        ),
                        systemPrompt = null,
                        maxTokens = 4096,
                        thinkingLevel = ThinkingLevel.OFF,
                    )
                    collectedMedia.addAll(resp.mediaAttachments)
                    collectedMedia.addAll(extractMediaFromText(resp.text))
                    noteText = resp.text.takeIf { it.isNotBlank() && collectedMedia.isEmpty() }
                }

                ImageApiProtocol.CUSTOM_WEBHOOK -> Unit
            }
        }

        val imagesOnly = collectedMedia.filter { it.type == LLMMediaAttachment.MediaType.IMAGE && it.data.isNotEmpty() }
        if (imagesOnly.isEmpty()) {
            val detail = noteText?.take(240)?.let { "模型文本回复：$it" }
                ?: "接口未返回图片数据（请检查所选模型是否支持生图，或切换生图协议）"
            throw IllegalStateException(detail)
        }

        val elapsed = System.currentTimeMillis() - startMs
        val saved = imagesOnly.map { media ->
            store.saveGeneratedBytes(
                bytes = media.data,
                mimeType = media.mimeType,
                prompt = request.prompt.trim(),
                negativePrompt = request.negativePrompt.trim(),
                modelName = usedModelName,
                protocolLabel = usedProtocolLabel,
                sizeLabel = request.size,
                durationMs = elapsed,
            )
        }

        ImageGenerationOutcome(savedImages = saved, assistantNote = noteText)
    }

    private fun callCustomWebhook(request: ImageGenerationRequest): List<LLMMediaAttachment> {
        val cfg = request.customConfig
        val url = cfg.url.trim()
        require(url.startsWith("http://") || url.startsWith("https://")) {
            "自定义接口 URL 必须以 http:// 或 https:// 开头"
        }

        val renderedBody = cfg.bodyTemplateJson
            .replace("{{model}}", escapeJson(cfg.model))
            .replace("{{prompt}}", escapeJson(request.prompt.trim()))
            .replace("{{negative_prompt}}", escapeJson(request.negativePrompt.trim()))
            .replace("{{size}}", escapeJson(request.size))
            .replace("{{n}}", request.count.toString())
            .replace("{{seed}}", ((System.currentTimeMillis() % 1000000L)).toString())

        val reqBuilder = Request.Builder()
            .url(url)
            .post(renderedBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")

        if (cfg.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${cfg.apiKey.trim()}")
        }
        parseStringMap(cfg.headersJson)?.forEach { (k, v) ->
            reqBuilder.header(k, v)
        }

        val resp = httpClient.newCall(reqBuilder.build()).execute()
        val respText = resp.body?.string().orEmpty()
        val code = resp.code
        resp.close()

        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: ${respText.take(280)}")
        }

        val results = mutableListOf<LLMMediaAttachment>()
        val rootJson = runCatching { JSONObject(respText) }.getOrNull()
        if (rootJson != null) {
            extractImagesFromAnyJson(rootJson, results)
        }
        if (results.isEmpty()) {
            results.addAll(extractMediaFromText(respText))
        }
        return results
    }

    private fun extractImagesFromAnyJson(node: Any?, out: MutableList<LLMMediaAttachment>) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = node.opt(key)
                    when {
                        key in setOf("b64_json", "base64", "image_base64") && v is String && v.length > 64 -> {
                            decodeBase64Image(v)?.let { out.add(it) }
                        }
                        key in setOf("url", "image_url") && v is String && v.startsWith("http") -> {
                            downloadImageBytes(v)?.let { out.add(it) }
                        }
                        key == "images" && v is JSONArray -> {
                            for (i in 0 until v.length()) {
                                val item = v.opt(i)
                                if (item is String) {
                                    if (item.startsWith("http")) downloadImageBytes(item)?.let { out.add(it) }
                                    else if (item.length > 64) decodeBase64Image(item)?.let { out.add(it) }
                                } else {
                                    extractImagesFromAnyJson(item, out)
                                }
                            }
                        }
                        v is JSONObject || v is JSONArray -> extractImagesFromAnyJson(v, out)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    extractImagesFromAnyJson(node.opt(i), out)
                }
            }
        }
    }

    private fun extractMediaFromText(text: String): List<LLMMediaAttachment> {
        if (text.isBlank()) return emptyList()
        val out = mutableListOf<LLMMediaAttachment>()

        // Match data:image/...;base64,...
        val dataUriRegex = Regex("""data:(image/[a-zA-Z0-9.+-]+);base64,([A-Za-z0-9+/=_\-\s]+)""")
        dataUriRegex.findAll(text).forEach { m ->
            val mime = m.groupValues[1]
            val b64 = m.groupValues[2].replace("\\s".toRegex(), "")
            runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()?.let { bytes ->
                if (bytes.isNotEmpty()) {
                    out.add(LLMMediaAttachment(LLMMediaAttachment.MediaType.IMAGE, mime, bytes))
                }
            }
        }
        if (out.isNotEmpty()) return out

        // Match markdown image links ![...](https://...) or bare image URLs
        val mdImgRegex = Regex("""!\[[^\]]*]\((https?://[^\s)]+)\)""")
        mdImgRegex.findAll(text).forEach { m ->
            downloadImageBytes(m.groupValues[1])?.let { out.add(it) }
        }
        return out
    }

    private fun decodeBase64Image(raw: String): LLMMediaAttachment? {
        val cleaned = raw.substringAfter("base64,", raw).replace("\\s".toRegex(), "")
        val bytes = runCatching { Base64.decode(cleaned, Base64.DEFAULT) }.getOrNull() ?: return null
        if (bytes.size < 32) return null
        val mime = when {
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
            bytes.size >= 4 && bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() -> "image/webp"
            else -> "image/png"
        }
        return LLMMediaAttachment(LLMMediaAttachment.MediaType.IMAGE, mime, bytes)
    }

    private fun downloadImageBytes(url: String): LLMMediaAttachment? = runCatching {
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val mime = resp.header("Content-Type")?.substringBefore(';')?.trim() ?: "image/png"
            val bytes = resp.body?.bytes() ?: return null
            if (bytes.isEmpty()) return null
            LLMMediaAttachment(LLMMediaAttachment.MediaType.IMAGE, mime, bytes)
        }
    }.getOrNull()

    private fun looksLikeEndpointMissing(msg: String?): Boolean {
        val m = msg?.lowercase().orEmpty()
        return m.contains("404") || m.contains("405") || m.contains("not found") ||
            m.contains("no such endpoint") || m.contains("unknown endpoint") || m.contains("unsupported")
    }

    private fun escapeJson(s: String): String =
        JSONObject.quote(s).let { it.substring(1, it.length - 1) }

    private fun parseJsonObjectMap(raw: String): Map<String, Any?>? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        val obj = runCatching { JSONObject(t) }.getOrNull() ?: return null
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.opt(k)
        }
        return map
    }

    private fun parseStringMap(raw: String): Map<String, String>? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        val obj = runCatching { JSONObject(t) }.getOrNull() ?: return null
        val map = linkedMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k)
        }
        return map
    }
}
