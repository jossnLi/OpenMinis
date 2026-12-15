package com.openminis.app.image

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class ImageApiProtocol(val id: String, val label: String, val description: String) {
    AUTO("auto", "智能探测", "自动适配 OpenAI /images/generations、对话多模态与 Gemini 原生"),
    OPENAI_IMAGES("openai_images", "OpenAI Images API", "标准 /images/generations（支持 DALL-E、FLUX、Janus-Pro、Seedream 等）"),
    OPENAI_CHAT("openai_chat", "对话多模态出图", "通过 /chat/completions 返回图片（兼容各类中转站与 Gemini 代理）"),
    GEMINI_NATIVE("gemini_native", "Gemini 原生接口", "Google Gemini generateContent 原生 inlineData 图像输出"),
    CUSTOM_WEBHOOK("custom_webhook", "自定义 HTTP 接口", "任意第三方 JSON 接口（支持自定义 URL、Headers 与请求模板）");

    companion object {
        fun fromId(id: String?): ImageApiProtocol =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class CustomImageEndpointConfig(
    val url: String = "https://api.siliconflow.cn/v1/images/generations",
    val apiKey: String = "",
    val model: String = "deepseek-ai/Janus-Pro-7B",
    val headersJson: String = "",
    val bodyTemplateJson: String = """
        {
          "model": "{{model}}",
          "prompt": "{{prompt}}",
          "image_size": "{{size}}",
          "batch_size": {{n}}
        }
    """.trimIndent(),
)

data class StudioGeneratedImage(
    val id: String,
    val prompt: String,
    val negativePrompt: String,
    val modelName: String,
    val protocolLabel: String,
    val sizeLabel: String,
    val filePath: String,
    val createdAt: Long,
    val durationMs: Long,
)

/**
 * Persists generated images, studio history, and custom endpoint templates locally.
 */
class ImageStudioStore private constructor(private val context: Context) {

    private val baseDir = File(context.filesDir, "image-studio").apply { mkdirs() }
    private val imagesDir = File(baseDir, "images").apply { mkdirs() }
    private val historyFile = File(baseDir, "history.json")
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun saveGeneratedBytes(
        bytes: ByteArray,
        mimeType: String,
        prompt: String,
        negativePrompt: String,
        modelName: String,
        protocolLabel: String,
        sizeLabel: String,
        durationMs: Long,
    ): StudioGeneratedImage {
        val ext = when {
            mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true) -> "jpg"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "png"
        }
        val id = UUID.randomUUID().toString().take(12)
        val outFile = File(imagesDir, "$id.$ext")
        outFile.writeBytes(bytes)

        val entry = StudioGeneratedImage(
            id = id,
            prompt = prompt,
            negativePrompt = negativePrompt,
            modelName = modelName,
            protocolLabel = protocolLabel,
            sizeLabel = sizeLabel,
            filePath = outFile.absolutePath,
            createdAt = System.currentTimeMillis(),
            durationMs = durationMs,
        )
        val current = loadHistory().toMutableList()
        current.add(0, entry)
        persistHistory(current.take(MAX_HISTORY_ITEMS))
        return entry
    }

    @Synchronized
    fun loadHistory(): List<StudioGeneratedImage> {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(historyFile.readText())
            val list = ArrayList<StudioGeneratedImage>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val path = obj.optString("filePath")
                if (path.isBlank() || !File(path).exists()) continue
                list.add(
                    StudioGeneratedImage(
                        id = obj.optString("id"),
                        prompt = obj.optString("prompt"),
                        negativePrompt = obj.optString("negativePrompt"),
                        modelName = obj.optString("modelName"),
                        protocolLabel = obj.optString("protocolLabel"),
                        sizeLabel = obj.optString("sizeLabel"),
                        filePath = path,
                        createdAt = obj.optLong("createdAt"),
                        durationMs = obj.optLong("durationMs"),
                    )
                )
            }
            list
        }.getOrElse { emptyList() }
    }

    @Synchronized
    fun deleteImage(id: String) {
        val current = loadHistory().toMutableList()
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
            current.removeAll { it.id == id }
            persistHistory(current)
        }
    }

    fun exportToGallery(item: StudioGeneratedImage): Boolean {
        val src = File(item.filePath)
        if (!src.exists()) return false
        val mime = when {
            src.name.endsWith(".jpg", true) -> "image/jpeg"
            src.name.endsWith(".webp", true) -> "image/webp"
            else -> "image/png"
        }
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "OpenMinis_${item.id}.${src.extension}")
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OpenMinis")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { it.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.onFailure {
            Log.e(TAG, "Failed to export image to gallery: ${it.message}")
        }.getOrDefault(false)
    }

    fun loadCustomConfig(): CustomImageEndpointConfig = CustomImageEndpointConfig(
        url = prefs.getString(KEY_CUSTOM_URL, "https://api.siliconflow.cn/v1/images/generations")
            ?: "https://api.siliconflow.cn/v1/images/generations",
        apiKey = prefs.getString(KEY_CUSTOM_KEY, "") ?: "",
        model = prefs.getString(KEY_CUSTOM_MODEL, "deepseek-ai/Janus-Pro-7B")
            ?: "deepseek-ai/Janus-Pro-7B",
        headersJson = prefs.getString(KEY_CUSTOM_HEADERS, "") ?: "",
        bodyTemplateJson = prefs.getString(KEY_CUSTOM_BODY, CustomImageEndpointConfig().bodyTemplateJson)
            ?: CustomImageEndpointConfig().bodyTemplateJson,
    )

    fun saveCustomConfig(config: CustomImageEndpointConfig) {
        prefs.edit()
            .putString(KEY_CUSTOM_URL, config.url)
            .putString(KEY_CUSTOM_KEY, config.apiKey)
            .putString(KEY_CUSTOM_MODEL, config.model)
            .putString(KEY_CUSTOM_HEADERS, config.headersJson)
            .putString(KEY_CUSTOM_BODY, config.bodyTemplateJson)
            .apply()
    }

    private fun persistHistory(items: List<StudioGeneratedImage>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("prompt", item.prompt)
                    put("negativePrompt", item.negativePrompt)
                    put("modelName", item.modelName)
                    put("protocolLabel", item.protocolLabel)
                    put("sizeLabel", item.sizeLabel)
                    put("filePath", item.filePath)
                    put("createdAt", item.createdAt)
                    put("durationMs", item.durationMs)
                }
            )
        }
        historyFile.writeText(arr.toString())
    }

    companion object {
        private const val TAG = "ImageStudioStore"
        private const val PREFS_NAME = "image_studio_prefs"
        private const val KEY_CUSTOM_URL = "custom_url"
        private const val KEY_CUSTOM_KEY = "custom_key"
        private const val KEY_CUSTOM_MODEL = "custom_model"
        private const val KEY_CUSTOM_HEADERS = "custom_headers"
        private const val KEY_CUSTOM_BODY = "custom_body"
        private const val MAX_HISTORY_ITEMS = 120

        @Volatile
        private var instance: ImageStudioStore? = null

        fun getInstance(context: Context): ImageStudioStore =
            instance ?: synchronized(this) {
                instance ?: ImageStudioStore(context.applicationContext).also { instance = it }
            }
    }
}
