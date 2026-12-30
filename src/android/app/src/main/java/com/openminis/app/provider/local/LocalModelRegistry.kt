package com.openminis.app.provider.local

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.openminis.app.data.model.LLMModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class LocalModelInfo(
    val id: String,
    val name: String,
    val filePath: String,
    val sizeBytes: Long,
    val quantization: String = "",
    val contextWindow: Int = 4096,
    val threads: Int = 4,
    val isEmbeddingModel: Boolean = false,
    val source: String = "本地导入",
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun fileExists(): Boolean = File(filePath).let { it.exists() && it.isFile && it.length() > 0L }

    fun toLLMModel(): LLMModel = LLMModel(
        id = id,
        displayName = if (quantization.isNotBlank()) "$name ($quantization)" else name,
        provider = "本地模型 (llama.cpp)",
        contextWindow = contextWindow,
        maxOutputTokens = (contextWindow / 2).coerceIn(512, 4096),
        supportsReasoning = false,
        inputModalities = listOf("text"),
        outputModalities = listOf("text"),
    )

    fun formattedSize(): String {
        val mb = sizeBytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }
}

/**
 * Manages imported GGUF models inside app-private storage (`filesDir/local_models`)
 * and persists metadata in `local_models.json`.
 */
object LocalModelRegistry {
    private const val DIR_NAME = "local_models"
    private const val META_FILE = "local_models.json"
    private val GGUF_MAGIC = byteArrayOf(0x47, 0x47, 0x55, 0x46) // "GGUF"

    private val lock = Any()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun modelsDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    fun availableStorageBytes(context: Context): Long = runCatching {
        StatFs(modelsDir(context).absolutePath).availableBytes
    }.getOrDefault(-1L)

    private fun metaFile(context: Context): File =
        File(modelsDir(context), META_FILE)

    fun listModels(context: Context): List<LocalModelInfo> = synchronized(lock) {
        val file = metaFile(context)
        val persisted = readMetaLocked(file).associateBy { it.filePath }.toMutableMap()
        // Discover any manually placed .gguf files inside local_models directory
        val dir = modelsDir(context)
        val diskFiles = dir.listFiles { f -> f.isFile && f.name.endsWith(".gguf", ignoreCase = true) }
            .orEmpty()
        var dirty = false
        for (f in diskFiles) {
            if (!persisted.containsKey(f.absolutePath)) {
                val created = buildInfoForFile(f)
                persisted[f.absolutePath] = created
                dirty = true
            }
        }
        val active = persisted.values
            .filter { it.fileExists() }
            .sortedByDescending { it.addedAt }
        if (dirty || active.size != persisted.size) {
            writeMetaLocked(file, active)
        }
        active
    }

    fun findModel(context: Context, modelIdOrPath: String): LocalModelInfo? {
        val list = listModels(context)
        return list.firstOrNull {
            it.id == modelIdOrPath || it.filePath == modelIdOrPath || it.name == modelIdOrPath
        }
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {},
    ): Result<LocalModelInfo> = runCatching {
        val appCtx = context.applicationContext
        val resolver = appCtx.contentResolver
        var rawName = "local-model-${System.currentTimeMillis()}.gguf"
        var totalSize = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { rawName = it }
                    }
                    if (sizeIdx >= 0) {
                        totalSize = cursor.getLong(sizeIdx)
                    }
                }
            }

        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".gguf", ignoreCase = true)) it else "$it.gguf" }
        val destFile = resolveUniqueTargetFile(modelsDir(appCtx), safeName)

        resolver.openInputStream(uri)?.use { input ->
            val header = ByteArray(4)
            val headRead = input.read(header)
            if (headRead < 4 || !header.contentEquals(GGUF_MAGIC)) {
                throw IllegalArgumentException("所选文件不是有效的 GGUF 模型文件（魔数校验失败）")
            }
            FileOutputStream(destFile).use { output ->
                output.write(header, 0, headRead)
                val buf = ByteArray(256 * 1024)
                var copied = headRead.toLong()
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    copied += read
                    if (totalSize > 0L) {
                        onProgress((copied.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f))
                    }
                }
                output.flush()
            }
        } ?: throw IllegalStateException("无法读取所选模型文件")

        onProgress(1f)
        val info = buildInfoForFile(destFile, sourceLabel = "本地导入")
        synchronized(lock) {
            val current = readMetaLocked(metaFile(appCtx)).toMutableList()
            current.removeAll { it.filePath == info.filePath }
            current.add(0, info)
            writeMetaLocked(metaFile(appCtx), current)
        }
        bumpRevision()
        info
    }

    /**
     * Validates a finished temporary download file as GGUF, atomically moves it
     * into [modelsDir], persists metadata, and notifies observers.
     */
    fun registerDownloadedFile(
        context: Context,
        tempFile: File,
        targetFileName: String,
        isEmbeddingHint: Boolean? = null,
        sourceLabel: String = "在线下载",
    ): Result<LocalModelInfo> = runCatching {
        val appCtx = context.applicationContext
        if (!tempFile.exists() || tempFile.length() < 4L) {
            throw IllegalStateException("下载文件为空或不存在")
        }
        val header = ByteArray(4)
        tempFile.inputStream().use { input ->
            val n = input.read(header)
            if (n < 4 || !header.contentEquals(GGUF_MAGIC)) {
                runCatching { tempFile.delete() }
                throw IllegalArgumentException("下载文件不是有效的 GGUF 权重（魔数校验失败）")
            }
        }
        val safeName = targetFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.endsWith(".gguf", ignoreCase = true)) it else "$it.gguf" }
        val destFile = resolveUniqueTargetFile(modelsDir(appCtx), safeName)
        if (!tempFile.renameTo(destFile)) {
            tempFile.copyTo(destFile, overwrite = true)
            runCatching { tempFile.delete() }
        }
        val baseInfo = buildInfoForFile(destFile, sourceLabel = sourceLabel)
        val info = if (isEmbeddingHint != null && isEmbeddingHint != baseInfo.isEmbeddingModel) {
            baseInfo.copy(
                isEmbeddingModel = isEmbeddingHint,
                contextWindow = if (isEmbeddingHint) 1024 else 4096,
            )
        } else {
            baseInfo
        }
        synchronized(lock) {
            val current = readMetaLocked(metaFile(appCtx)).toMutableList()
            current.removeAll { it.filePath == info.filePath }
            current.add(0, info)
            writeMetaLocked(metaFile(appCtx), current)
        }
        bumpRevision()
        info
    }

    fun updateSettings(
        context: Context,
        id: String,
        contextWindow: Int,
        threads: Int,
        isEmbeddingModel: Boolean? = null,
    ): LocalModelInfo? = synchronized(lock) {
        val file = metaFile(context)
        val current = readMetaLocked(file)
        var updated: LocalModelInfo? = null
        val next = current.map { item ->
            if (item.id == id) {
                item.copy(
                    contextWindow = contextWindow.coerceIn(512, 32768),
                    threads = threads.coerceIn(1, 16),
                    isEmbeddingModel = isEmbeddingModel ?: item.isEmbeddingModel,
                ).also { updated = it }
            } else {
                item
            }
        }
        if (updated != null) {
            writeMetaLocked(file, next)
            bumpRevision()
        }
        updated
    }

    fun deleteModel(context: Context, id: String): Boolean {
        val removed = synchronized(lock) {
            val file = metaFile(context)
            val current = readMetaLocked(file)
            val target = current.firstOrNull { it.id == id } ?: return@synchronized null
            val next = current.filterNot { it.id == id }
            writeMetaLocked(file, next)
            target
        } ?: return false

        runCatching { File(removed.filePath).delete() }
        bumpRevision()
        return true
    }

    private fun buildInfoForFile(file: File, sourceLabel: String = "本地导入"): LocalModelInfo {
        val base = file.nameWithoutExtension
        val quant = Regex("(Q[0-9]_[A-Z0-9_]+|F16|BF16|IQ[0-9]_[A-Z]+)", RegexOption.IGNORE_CASE)
            .find(base)?.value?.uppercase(Locale.US).orEmpty()
        val isEmb = base.contains("embed", ignoreCase = true) || base.contains("bge", ignoreCase = true)
        return LocalModelInfo(
            id = "local:${UUID.randomUUID().toString().take(8)}",
            name = base,
            filePath = file.absolutePath,
            sizeBytes = file.length(),
            quantization = quant,
            contextWindow = if (isEmb) 1024 else 4096,
            threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6),
            isEmbeddingModel = isEmb,
            source = sourceLabel,
            addedAt = System.currentTimeMillis(),
        )
    }

    private fun resolveUniqueTargetFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val stem = candidate.nameWithoutExtension
        val ext = candidate.extension
        var idx = 2
        while (candidate.exists()) {
            candidate = File(dir, "${stem}_$idx.$ext")
            idx++
        }
        return candidate
    }

    private fun readMetaLocked(file: File): List<LocalModelInfo> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    val path = o.optString("filePath", "").trim()
                    if (id.isEmpty() || path.isEmpty()) continue
                    add(
                        LocalModelInfo(
                            id = id,
                            name = o.optString("name", File(path).nameWithoutExtension),
                            filePath = path,
                            sizeBytes = o.optLong("sizeBytes", 0L),
                            quantization = o.optString("quantization", ""),
                            contextWindow = o.optInt("contextWindow", 4096),
                            threads = o.optInt("threads", 4),
                            isEmbeddingModel = o.optBoolean("isEmbeddingModel", false),
                            source = o.optString("source", "本地导入"),
                            addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeMetaLocked(file: File, items: List<LocalModelInfo>) {
        file.parentFile?.mkdirs()
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("filePath", m.filePath)
                    put("sizeBytes", m.sizeBytes)
                    put("quantization", m.quantization)
                    put("contextWindow", m.contextWindow)
                    put("threads", m.threads)
                    put("isEmbeddingModel", m.isEmbeddingModel)
                    put("source", m.source)
                    put("addedAt", m.addedAt)
                },
            )
        }
        file.writeText(arr.toString())
    }

    private fun bumpRevision() {
        _revision.value = _revision.value + 1L
    }
}
