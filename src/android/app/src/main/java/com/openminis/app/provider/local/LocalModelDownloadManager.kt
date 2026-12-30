package com.openminis.app.provider.local

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class DownloadMirrorSource(val label: String) {
    MODELSCOPE("魔搭源"),
    HF_MIRROR("HF 镜像"),
}

enum class OnlineModelCategory(val label: String) {
    ALL("全部"),
    LIGHT_CHAT("轻量对话"),
    REASONING("深度思考"),
    LONG_CONTEXT("主力长文"),
    EMBEDDING("向量"),
}

data class OnlineModelCatalogItem(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val quantization: String,
    val summary: String,
    val category: OnlineModelCategory,
    val repoPath: String,
    val modelScopeUrl: String,
    val hfMirrorUrl: String,
    val isEmbedding: Boolean = false,
    val isRecommended: Boolean = false,
) {
    fun urlFor(source: DownloadMirrorSource): String = when (source) {
        DownloadMirrorSource.MODELSCOPE -> modelScopeUrl
        DownloadMirrorSource.HF_MIRROR -> hfMirrorUrl
    }

    fun formattedSize(): String = formatByteSize(sizeBytes)
}

data class RepoGgufFile(
    val fileName: String,
    val sizeBytes: Long,
    val downloadUrl: String,
) {
    fun formattedSize(): String = formatByteSize(sizeBytes)
}

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState
    data class Connecting(
        val title: String,
        val fileName: String,
    ) : ModelDownloadState

    data class Downloading(
        val title: String,
        val fileName: String,
        val progress: Float,
        val speedText: String,
        val etaText: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ModelDownloadState

    data class Paused(
        val title: String,
        val fileName: String,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val url: String,
        val sourceLabel: String,
        val isEmbedding: Boolean,
    ) : ModelDownloadState

    data class Completed(
        val title: String,
        val fileName: String,
    ) : ModelDownloadState

    data class Failed(
        val title: String,
        val fileName: String,
        val error: String,
    ) : ModelDownloadState
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "未知大小"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

/**
 * Online on-demand GGUF downloader with ModelScope / HF-Mirror dual sources,
 * HTTP Range resume, direct `.download_cache` staging, and atomic GGUF magic verification
 * into [LocalModelRegistry].
 */
object LocalModelDownloadManager {

    private const val CACHE_DIR_NAME = ".download_cache"
    private const val PERSIST_FILE_NAME = "local_model_downloads.json"
    private const val TEMP_SUFFIX = ".tmp"

    val CURATED_CATALOG: List<OnlineModelCatalogItem> = listOf(
        OnlineModelCatalogItem(
            id = "qwen2.5-1.5b-instruct-q4_k_m",
            displayName = "Qwen2.5-1.5B-Instruct",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_117_320_736L,
            quantization = "Q4_K_M",
            summary = "中英双语均衡 · 设备首选",
            category = OnlineModelCategory.LIGHT_CHAT,
            repoPath = "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/master/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            hfMirrorUrl = "https://hf-mirror.com/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            isRecommended = true,
        ),
        OnlineModelCatalogItem(
            id = "qwen3-1.7b-q4_k_m",
            displayName = "Qwen3-1.7B",
            fileName = "Qwen3-1.7B-Q4_K_M.gguf",
            sizeBytes = 1_107_409_472L,
            quantization = "Q4_K_M",
            summary = "Qwen3 新一代思考与对话",
            category = OnlineModelCategory.REASONING,
            repoPath = "unsloth/Qwen3-1.7B-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/unsloth/Qwen3-1.7B-GGUF/resolve/master/Qwen3-1.7B-Q4_K_M.gguf",
            hfMirrorUrl = "https://hf-mirror.com/unsloth/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q4_K_M.gguf",
        ),
        OnlineModelCatalogItem(
            id = "qwen2.5-3b-instruct-q4_k_m",
            displayName = "Qwen2.5-3B-Instruct",
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            sizeBytes = 2_104_932_768L,
            quantization = "Q4_K_M",
            summary = "主力长文与复杂逻辑",
            category = OnlineModelCategory.LONG_CONTEXT,
            repoPath = "Qwen/Qwen2.5-3B-Instruct-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/master/qwen2.5-3b-instruct-q4_k_m.gguf",
            hfMirrorUrl = "https://hf-mirror.com/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
        ),
        OnlineModelCatalogItem(
            id = "deepseek-r1-distill-qwen-1.5b-q4_k_m",
            displayName = "DeepSeek-R1-Distill-Qwen-1.5B",
            fileName = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            sizeBytes = 1_117_321_312L,
            quantization = "Q4_K_M",
            summary = "端侧轻量深度推理思考",
            category = OnlineModelCategory.REASONING,
            repoPath = "unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/master/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
            hfMirrorUrl = "https://hf-mirror.com/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf",
        ),
        OnlineModelCatalogItem(
            id = "gemma-3-1b-it-q4_k_m",
            displayName = "Gemma-3-1B-it",
            fileName = "gemma-3-1b-it-Q4_K_M.gguf",
            sizeBytes = 806_058_272L,
            quantization = "Q4_K_M",
            summary = "轻量极速响应 · 低内存友好",
            category = OnlineModelCategory.LIGHT_CHAT,
            repoPath = "unsloth/gemma-3-1b-it-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/unsloth/gemma-3-1b-it-GGUF/resolve/master/gemma-3-1b-it-Q4_K_M.gguf",
            hfMirrorUrl = "https://hf-mirror.com/unsloth/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf",
        ),
        OnlineModelCatalogItem(
            id = "qwen3-embedding-0.6b-q8_0",
            displayName = "Qwen3-Embedding-0.6B",
            fileName = "Qwen3-Embedding-0.6B-Q8_0.gguf",
            sizeBytes = 639_150_592L,
            quantization = "Q8_0",
            summary = "中文记忆向量检索模型",
            category = OnlineModelCategory.EMBEDDING,
            repoPath = "Qwen/Qwen3-Embedding-0.6B-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/Qwen/Qwen3-Embedding-0.6B-GGUF/resolve/master/Qwen3-Embedding-0.6B-Q8_0.gguf",
            hfMirrorUrl = "https://hf-mirror.com/Qwen/Qwen3-Embedding-0.6B-GGUF/resolve/main/Qwen3-Embedding-0.6B-Q8_0.gguf",
            isEmbedding = true,
        ),
        OnlineModelCatalogItem(
            id = "qwen2.5-0.5b-instruct-q4_k_m",
            displayName = "Qwen2.5-0.5B-Instruct",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 491_400_032L,
            quantization = "Q4_K_M",
            summary = "468 MB 超轻极速尝鲜",
            category = OnlineModelCategory.LIGHT_CHAT,
            repoPath = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/master/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            hfMirrorUrl = "https://hf-mirror.com/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
        ),
        OnlineModelCatalogItem(
            id = "llama-3.2-1b-instruct-q4_0",
            displayName = "Llama-3.2-1B-Instruct",
            fileName = "Llama-3.2-1B-Instruct-Q4_0.gguf",
            sizeBytes = 773_025_824L,
            quantization = "Q4_0",
            summary = "Meta 端侧轻量对话基础",
            category = OnlineModelCategory.LIGHT_CHAT,
            repoPath = "unsloth/Llama-3.2-1B-Instruct-GGUF",
            modelScopeUrl = "https://modelscope.cn/models/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/master/Llama-3.2-1B-Instruct-Q4_0.gguf",
            hfMirrorUrl = "https://hf-mirror.com/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_0.gguf",
        ),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _states = MutableStateFlow<Map<String, ModelDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, ModelDownloadState>> = _states.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, Boolean>()
    @Volatile
    private var initialized = false

    private data class PersistTask(
        val id: String,
        val title: String,
        val fileName: String,
        val url: String,
        val totalBytes: Long,
        val sourceLabel: String,
        val isEmbedding: Boolean,
    )

    private val persisted = ConcurrentHashMap<String, PersistTask>()

    private fun cacheDir(context: Context): File =
        File(LocalModelRegistry.modelsDir(context), CACHE_DIR_NAME).apply { mkdirs() }

    private fun persistFile(context: Context): File =
        File(context.applicationContext.filesDir, PERSIST_FILE_NAME)

    private fun sanitizeFileName(raw: String): String {
        val base = raw.trim().substringAfterLast('/').substringBefore('?')
        val cleaned = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return when {
            cleaned.isBlank() -> "model-${System.currentTimeMillis()}.gguf"
            cleaned.endsWith(".gguf", ignoreCase = true) -> cleaned
            else -> "$cleaned.gguf"
        }
    }

    private fun tempFileFor(context: Context, fileName: String): File =
        File(cacheDir(context), "${sanitizeFileName(fileName)}$TEMP_SUFFIX")

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            val appCtx = context.applicationContext
            val pf = persistFile(appCtx)
            if (pf.exists()) {
                runCatching {
                    val arr = JSONArray(pf.readText())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id", "").trim()
                        val title = o.optString("title", "").trim()
                        val fileName = o.optString("fileName", "").trim()
                        val url = o.optString("url", "").trim()
                        val totalBytes = o.optLong("totalBytes", 0L)
                        val sourceLabel = o.optString("sourceLabel", "在线下载")
                        val isEmbedding = o.optBoolean("isEmbedding", false)
                        if (id.isEmpty() || fileName.isEmpty() || url.isEmpty()) continue
                        val tmp = tempFileFor(appCtx, fileName)
                        if (tmp.exists() && tmp.length() > 0L) {
                            persisted[id] = PersistTask(id, title, fileName, url, totalBytes, sourceLabel, isEmbedding)
                            val prog = if (totalBytes > 0L) {
                                (tmp.length().toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                            } else {
                                0f
                            }
                            setState(
                                id,
                                ModelDownloadState.Paused(
                                    title = title,
                                    fileName = fileName,
                                    progress = prog,
                                    downloadedBytes = tmp.length(),
                                    totalBytes = totalBytes,
                                    url = url,
                                    sourceLabel = sourceLabel,
                                    isEmbedding = isEmbedding,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    fun isInstalled(installedModels: List<LocalModelInfo>, item: OnlineModelCatalogItem): Boolean {
        val targetStem = item.fileName.removeSuffix(".gguf")
        return installedModels.any { m ->
            m.name.equals(targetStem, ignoreCase = true) ||
                m.filePath.endsWith("/${item.fileName}", ignoreCase = true)
        }
    }

    fun startCatalogDownload(
        context: Context,
        item: OnlineModelCatalogItem,
        source: DownloadMirrorSource,
        onImported: (() -> Unit)? = null,
    ) {
        ensureInitialized(context)
        startDownloadInternal(
            context = context,
            taskId = item.id,
            title = item.displayName,
            fileName = item.fileName,
            url = item.urlFor(source),
            knownSize = item.sizeBytes,
            sourceLabel = if (source == DownloadMirrorSource.MODELSCOPE) "魔搭在线下载" else "HF 镜像下载",
            isEmbedding = item.isEmbedding,
            onImported = onImported,
        )
    }

    fun startCustomUrlDownload(
        context: Context,
        rawUrl: String,
        onImported: (() -> Unit)? = null,
    ) {
        ensureInitialized(context)
        val trimmed = rawUrl.trim()
        val safeName = sanitizeFileName(trimmed)
        val stem = safeName.removeSuffix(".gguf")
        val isEmb = stem.contains("embed", ignoreCase = true) || stem.contains("bge", ignoreCase = true)
        val sourceLabel = when {
            trimmed.contains("modelscope", ignoreCase = true) -> "魔搭在线下载"
            trimmed.contains("hf-mirror", ignoreCase = true) -> "HF 镜像下载"
            else -> "直链拉取"
        }
        startDownloadInternal(
            context = context,
            taskId = "custom:$safeName",
            title = stem,
            fileName = safeName,
            url = trimmed,
            knownSize = -1L,
            sourceLabel = sourceLabel,
            isEmbedding = isEmb,
            onImported = onImported,
        )
    }

    fun resumeDownload(
        context: Context,
        taskId: String,
        onImported: (() -> Unit)? = null,
    ) {
        ensureInitialized(context)
        val paused = _states.value[taskId] as? ModelDownloadState.Paused
        val task = persisted[taskId]
        val url = paused?.url ?: task?.url ?: return
        val title = paused?.title ?: task?.title ?: return
        val fileName = paused?.fileName ?: task?.fileName ?: return
        val total = paused?.totalBytes ?: task?.totalBytes ?: -1L
        val sourceLabel = paused?.sourceLabel ?: task?.sourceLabel ?: "在线下载"
        val isEmb = paused?.isEmbedding ?: task?.isEmbedding ?: false
        startDownloadInternal(
            context = context,
            taskId = taskId,
            title = title,
            fileName = fileName,
            url = url,
            knownSize = total,
            sourceLabel = sourceLabel,
            isEmbedding = isEmb,
            onImported = onImported,
        )
    }

    fun pauseDownload(taskId: String) {
        pauseFlags[taskId] = true
    }

    fun cancelDownload(context: Context, taskId: String) {
        pauseFlags[taskId] = false
        activeJobs.remove(taskId)?.cancel()
        val removed = persisted.remove(taskId)
        val currentState = _states.value[taskId]
        val fileName = removed?.fileName ?: when (currentState) {
            is ModelDownloadState.Downloading -> currentState.fileName
            is ModelDownloadState.Paused -> currentState.fileName
            is ModelDownloadState.Connecting -> currentState.fileName
            is ModelDownloadState.Failed -> currentState.fileName
            else -> null
        }
        if (fileName != null) {
            runCatching { tempFileFor(context, fileName).delete() }
        }
        savePersisted(context)
        setState(taskId, ModelDownloadState.Idle)
    }

    suspend fun resolveModelScopeRepoFiles(repoPath: String): Result<List<RepoGgufFile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleaned = repoPath.trim()
                    .removePrefix("https://modelscope.cn/models/")
                    .removePrefix("http://modelscope.cn/models/")
                    .trim('/')
                val parts = cleaned.split('/').filter { it.isNotBlank() }
                if (parts.size < 2) {
                    throw IllegalArgumentException("请输入正确的魔搭仓库（如 owner/repo）或完整 .gguf 直链")
                }
                val owner = parts[0]
                val repo = parts[1]
                val apiUrl = "https://modelscope.cn/api/v1/models/$owner/$repo/repo/files?Recursive=1"
                val req = Request.Builder()
                    .url(apiUrl)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) OpenMinis/1.0")
                    .header("Accept", "application/json")
                    .build()
                val bodyStr = okHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("仓库查询失败（HTTP ${resp.code}）")
                    }
                    resp.body?.string().orEmpty()
                }
                val root = JSONObject(bodyStr)
                if (!root.optBoolean("Success", false)) {
                    throw IllegalStateException(root.optString("Message", "魔搭仓库返回错误"))
                }
                val filesArr = root.optJSONObject("Data")?.optJSONArray("Files") ?: JSONArray()
                buildList {
                    for (i in 0 until filesArr.length()) {
                        val f = filesArr.optJSONObject(i) ?: continue
                        val path = f.optString("Path", "").ifBlank { f.optString("Name", "") }
                        val type = f.optString("Type", "")
                        if (type == "tree" || !path.endsWith(".gguf", ignoreCase = true)) continue
                        val size = f.optLong("Size", 0L)
                        val resolveUrl = "https://modelscope.cn/models/$owner/$repo/resolve/master/$path"
                        add(RepoGgufFile(fileName = path.substringAfterLast('/'), sizeBytes = size, downloadUrl = resolveUrl))
                    }
                }.sortedWith(
                    compareByDescending<RepoGgufFile> { it.fileName.contains("q4_k_m", ignoreCase = true) }
                        .thenBy { it.sizeBytes },
                ).also {
                    if (it.isEmpty()) throw IllegalStateException("该仓库下未找到 .gguf 模型文件")
                }
            }
        }

    private fun startDownloadInternal(
        context: Context,
        taskId: String,
        title: String,
        fileName: String,
        url: String,
        knownSize: Long,
        sourceLabel: String,
        isEmbedding: Boolean,
        onImported: (() -> Unit)?,
    ) {
        val current = _states.value[taskId]
        if (current is ModelDownloadState.Downloading || current is ModelDownloadState.Connecting) return

        val appCtx = context.applicationContext
        pauseFlags[taskId] = false
        setState(taskId, ModelDownloadState.Connecting(title = title, fileName = fileName))
        activeJobs.remove(taskId)?.cancel()

        val job = scope.launch {
            try {
                val safeName = sanitizeFileName(fileName)
                val tempFile = tempFileFor(appCtx, safeName)
                var existingBytes = if (tempFile.exists()) tempFile.length() else 0L

                val avail = LocalModelRegistry.availableStorageBytes(appCtx)
                if (avail > 0L && knownSize > 0L && (knownSize - existingBytes) > avail - 64L * 1024L * 1024L) {
                    setState(
                        taskId,
                        ModelDownloadState.Failed(
                            title = title,
                            fileName = safeName,
                            error = "可用存储空间不足（需至少 ${formatByteSize(knownSize)}）",
                        ),
                    )
                    return@launch
                }

                // Resolve expected server length via HEAD if unknown
                var expectedTotal = knownSize
                if (expectedTotal <= 0L) {
                    runCatching {
                        val headReq = Request.Builder()
                            .url(url)
                            .head()
                            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) OpenMinis/1.0")
                            .build()
                        okHttp.newCall(headReq).execute().use { resp ->
                            if (resp.isSuccessful) {
                                resp.header("Content-Length")?.toLongOrNull()?.let { len ->
                                    if (len > 0L) expectedTotal = len
                                }
                            }
                        }
                    }
                }

                persisted[taskId] = PersistTask(
                    id = taskId,
                    title = title,
                    fileName = safeName,
                    url = url,
                    totalBytes = expectedTotal.coerceAtLeast(0L),
                    sourceLabel = sourceLabel,
                    isEmbedding = isEmbedding,
                )
                savePersisted(appCtx)

                // If previous temp already reached exact size, register immediately
                if (expectedTotal > 0L && existingBytes == expectedTotal) {
                    finishAndRegister(appCtx, taskId, title, safeName, tempFile, isEmbedding, sourceLabel, onImported)
                    return@launch
                }

                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) OpenMinis/1.0")
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                okHttp.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 416) {
                        // Temp file larger or mismatched; reset and fail cleanly for retry
                        runCatching { tempFile.delete() }
                        setState(
                            taskId,
                            ModelDownloadState.Failed(title, safeName, "服务器分片校验异常，请重试下载"),
                        )
                        return@launch
                    }
                    if (!resp.isSuccessful && resp.code != 206) {
                        setState(
                            taskId,
                            ModelDownloadState.Failed(title, safeName, "下载失败（HTTP ${resp.code}）"),
                        )
                        return@launch
                    }

                    val isPartial = resp.code == 206
                    if (!isPartial && existingBytes > 0L) {
                        // Server ignored Range and restarted from 0
                        existingBytes = 0L
                    }

                    val body = resp.body ?: run {
                        setState(taskId, ModelDownloadState.Failed(title, safeName, "服务器返回空响应"))
                        return@launch
                    }

                    val contentLen = body.contentLength()
                    val totalBytes = when {
                        isPartial && contentLen > 0L -> existingBytes + contentLen
                        contentLen > 0L -> contentLen
                        expectedTotal > 0L -> expectedTotal
                        else -> 0L
                    }
                    if (totalBytes > 0L) {
                        persisted[taskId]?.let { prev ->
                            persisted[taskId] = prev.copy(totalBytes = totalBytes)
                            savePersisted(appCtx)
                        }
                    }

                    var currentBytes = existingBytes
                    var lastReportAt = System.currentTimeMillis()
                    var lastReportBytes = existingBytes
                    val buf = ByteArray(64 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile, isPartial && existingBytes > 0L).use { output ->
                            while (true) {
                                if (pauseFlags[taskId] == true) {
                                    output.flush()
                                    val prog = if (totalBytes > 0L) {
                                        (currentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                                    } else {
                                        0f
                                    }
                                    setState(
                                        taskId,
                                        ModelDownloadState.Paused(
                                            title = title,
                                            fileName = safeName,
                                            progress = prog,
                                            downloadedBytes = currentBytes,
                                            totalBytes = totalBytes,
                                            url = url,
                                            sourceLabel = sourceLabel,
                                            isEmbedding = isEmbedding,
                                        ),
                                    )
                                    return@launch
                                }

                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                currentBytes += read

                                val now = System.currentTimeMillis()
                                val dtMs = now - lastReportAt
                                if (dtMs >= 350L) {
                                    val speedBps = ((currentBytes - lastReportBytes) * 1000.0) / dtMs.coerceAtLeast(1L)
                                    val prog = if (totalBytes > 0L) {
                                        (currentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                                    } else {
                                        0f
                                    }
                                    val etaText = if (totalBytes > currentBytes && speedBps > 1024.0) {
                                        formatEta(((totalBytes - currentBytes) / speedBps).toLong())
                                    } else {
                                        ""
                                    }
                                    setState(
                                        taskId,
                                        ModelDownloadState.Downloading(
                                            title = title,
                                            fileName = safeName,
                                            progress = prog,
                                            speedText = formatSpeed(speedBps),
                                            etaText = etaText,
                                            downloadedBytes = currentBytes,
                                            totalBytes = totalBytes,
                                        ),
                                    )
                                    lastReportAt = now
                                    lastReportBytes = currentBytes
                                }
                            }
                            output.flush()
                        }
                    }

                    finishAndRegister(appCtx, taskId, title, safeName, tempFile, isEmbedding, sourceLabel, onImported)
                }
            } catch (_: CancellationException) {
                // Cancelled explicitly via cancelDownload
            } catch (e: Exception) {
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "网络异常，已保留断点，可点击重试"
                setState(taskId, ModelDownloadState.Failed(title = title, fileName = fileName, error = msg))
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
    }

    private fun finishAndRegister(
        context: Context,
        taskId: String,
        title: String,
        fileName: String,
        tempFile: File,
        isEmbedding: Boolean,
        sourceLabel: String,
        onImported: (() -> Unit)?,
    ) {
        val regRes = LocalModelRegistry.registerDownloadedFile(
            context = context,
            tempFile = tempFile,
            targetFileName = fileName,
            isEmbeddingHint = if (isEmbedding) true else null,
            sourceLabel = sourceLabel,
        )
        regRes.onSuccess {
            persisted.remove(taskId)
            savePersisted(context)
            setState(taskId, ModelDownloadState.Completed(title = title, fileName = fileName))
            onImported?.invoke()
        }.onFailure { err ->
            persisted.remove(taskId)
            savePersisted(context)
            setState(
                taskId,
                ModelDownloadState.Failed(
                    title = title,
                    fileName = fileName,
                    error = err.message ?: "GGUF 文件校验失败",
                ),
            )
        }
    }

    private fun savePersisted(context: Context) {
        runCatching {
            val file = persistFile(context.applicationContext)
            val list = persisted.values.toList()
            if (list.isEmpty()) {
                if (file.exists()) file.delete()
                return
            }
            val arr = JSONArray()
            list.forEach { t ->
                arr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("fileName", t.fileName)
                        put("url", t.url)
                        put("totalBytes", t.totalBytes)
                        put("sourceLabel", t.sourceLabel)
                        put("isEmbedding", t.isEmbedding)
                    },
                )
            }
            file.writeText(arr.toString())
        }
    }

    private fun setState(taskId: String, state: ModelDownloadState) {
        _states.update { cur ->
            if (state is ModelDownloadState.Idle) cur - taskId else cur + (taskId to state)
        }
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB/s", mb)
        } else {
            String.format(Locale.US, "%.0f KB/s", (bytesPerSec / 1024.0).coerceAtLeast(1.0))
        }
    }

    private fun formatEta(seconds: Long): String = when {
        seconds < 60L -> "剩 ${seconds.coerceAtLeast(1L)}s"
        seconds < 3600L -> "剩 ${seconds / 60}m ${seconds % 60}s"
        else -> "剩 ${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}
