package com.openminis.app.data.kb

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

/**
 * 文档解析与智能切块管线：支持 TXT / Markdown / 代码 / DOCX / 基础 PDF 文本提取与挂载目录同步。
 */
object KnowledgeIngestion {

    private val SUPPORTED_TEXT_EXTS = setOf(
        "txt", "md", "markdown", "json", "yaml", "yml", "xml", "csv", "log",
        "kt", "java", "py", "js", "ts", "tsx", "jsx", "c", "cpp", "h", "rs", "go", "sh", "sql",
    )

    private val SUPPORTED_ALL_EXTS = SUPPORTED_TEXT_EXTS + setOf("docx", "pdf")

    data class ImportResult(
        val importedCount: Int,
        val skippedCount: Int,
        val failedFiles: List<String> = emptyList(),
    )

    /**
     * 从系统文件选择器返回的 Uri 列表批量导入文档到指定知识库。
     */
    suspend fun importUris(
        context: Context,
        store: KnowledgeStore,
        kbId: String,
        uris: List<Uri>,
        folderPath: String = "/",
    ): ImportResult = withContext(Dispatchers.IO) {
        val kb = store.getKnowledgeBase(kbId) ?: return@withContext ImportResult(0, 0, listOf("知识库不存在"))
        var imported = 0
        var skipped = 0
        val failed = mutableListOf<String>()

        for (uri in uris) {
            try {
                val (fileName, fileSize) = queryUriMeta(context, uri)
                val ext = fileName.substringAfterLast('.', "txt").lowercase()
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes == null || bytes.isEmpty()) {
                    failed.add("$fileName（空文件或无法读取）")
                    continue
                }
                val hash = sha256(bytes)
                val sections = extractSections(ext, bytes)
                if (sections.isEmpty()) {
                    failed.add("$fileName（未能提取到有效文本内容）")
                    continue
                }
                val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
                if (chunks.isEmpty()) {
                    skipped++
                    continue
                }
                store.upsertDocumentWithChunks(
                    kbId = kbId,
                    title = fileName,
                    folderPath = folderPath,
                    sourceUri = uri.toString(),
                    fileExt = ext,
                    fileSize = if (fileSize > 0) fileSize else bytes.size.toLong(),
                    contentHash = hash,
                    chunks = chunks,
                )
                imported++
            } catch (e: Exception) {
                failed.add("${uri.lastPathSegment ?: "文档"}（${e.message ?: "解析失败"}）")
            }
        }
        ImportResult(imported, skipped, failed)
    }

    /**
     * 扫描并增量同步本地挂载目录中的受支持文档。
     */
    suspend fun syncMountFolder(
        store: KnowledgeStore,
        kbId: String,
        rootDir: File,
    ): ImportResult = withContext(Dispatchers.IO) {
        val kb = store.getKnowledgeBase(kbId) ?: return@withContext ImportResult(0, 0, listOf("知识库不存在"))
        if (!rootDir.exists() || !rootDir.isDirectory) {
            return@withContext ImportResult(0, 0, listOf("目录不存在或不可访问: ${rootDir.absolutePath}"))
        }

        val existingDocs = store.listDocuments(kbId).associateBy { "${it.folderPath}/${it.title}" }
        val seenKeys = HashSet<String>()
        var imported = 0
        var skipped = 0
        val failed = mutableListOf<String>()

        rootDir.walkTopDown()
            .filter { it.isFile && !it.name.startsWith(".") }
            .forEach { file ->
                val ext = file.extension.lowercase()
                if (ext !in SUPPORTED_ALL_EXTS) return@forEach

                val relParent = file.parentFile?.relativeToOrNull(rootDir)?.invariantSeparatorsPath ?: ""
                val folderPath = if (relParent.isEmpty()) "/" else "/$relParent"
                val key = "$folderPath/${file.name}"
                seenKeys.add(key)

                try {
                    val bytes = file.readBytes()
                    if (bytes.isEmpty()) {
                        skipped++
                        return@forEach
                    }
                    val hash = sha256(bytes)
                    val existing = existingDocs[key]
                    if (existing != null && existing.contentHash == hash) {
                        skipped++
                        return@forEach
                    }
                    val sections = extractSections(ext, bytes)
                    if (sections.isEmpty()) {
                        failed.add("${file.name}（未提取到文本）")
                        return@forEach
                    }
                    val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
                    if (chunks.isEmpty()) {
                        skipped++
                        return@forEach
                    }
                    store.upsertDocumentWithChunks(
                        kbId = kbId,
                        title = file.name,
                        folderPath = folderPath,
                        sourceUri = file.absolutePath,
                        fileExt = ext,
                        fileSize = file.length(),
                        contentHash = hash,
                        chunks = chunks,
                    )
                    imported++
                } catch (e: Exception) {
                    failed.add("${file.name}（${e.message ?: "读取失败"}）")
                }
            }

        // 清理已从挂载目录移除的旧文档
        for ((key, doc) in existingDocs) {
            if (key !in seenKeys && doc.sourceUri.startsWith(rootDir.absolutePath)) {
                store.deleteDocument(doc.id)
            }
        }
        store.updateKnowledgeBase(kbId = kbId, lastSyncedAt = System.currentTimeMillis())
        ImportResult(imported, skipped, failed)
    }

    /**
     * 同步版本：扫描并增量同步本地挂载目录中的受支持文档（供工具同步执行）。
     */
    fun syncMountFolderBlocking(
        store: KnowledgeStore,
        kbId: String,
        rootDir: File,
    ): ImportResult {
        val kb = store.getKnowledgeBase(kbId) ?: return ImportResult(0, 0, listOf("知识库不存在"))
        if (!rootDir.exists() || !rootDir.isDirectory) {
            return ImportResult(0, 0, listOf("目录不存在或不可访问: ${rootDir.absolutePath}"))
        }

        val existingDocs = store.listDocuments(kbId).associateBy { "${it.folderPath}/${it.title}" }
        val seenKeys = HashSet<String>()
        var imported = 0
        var skipped = 0
        val failed = mutableListOf<String>()

        rootDir.walkTopDown()
            .filter { it.isFile && !it.name.startsWith(".") }
            .forEach { file ->
                val ext = file.extension.lowercase()
                if (ext !in SUPPORTED_ALL_EXTS) return@forEach

                val relParent = file.parentFile?.relativeToOrNull(rootDir)?.invariantSeparatorsPath ?: ""
                val folderPath = if (relParent.isEmpty()) "/" else "/$relParent"
                val key = "$folderPath/${file.name}"
                seenKeys.add(key)

                try {
                    val bytes = file.readBytes()
                    if (bytes.isEmpty()) {
                        skipped++
                        return@forEach
                    }
                    val hash = sha256(bytes)
                    val existing = existingDocs[key]
                    if (existing != null && existing.contentHash == hash) {
                        skipped++
                        return@forEach
                    }
                    val sections = extractSections(ext, bytes)
                    if (sections.isEmpty()) {
                        failed.add("${file.name}（未提取到文本）")
                        return@forEach
                    }
                    val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
                    if (chunks.isEmpty()) {
                        skipped++
                        return@forEach
                    }
                    store.upsertDocumentWithChunks(
                        kbId = kbId,
                        title = file.name,
                        folderPath = folderPath,
                        sourceUri = file.absolutePath,
                        fileExt = ext,
                        fileSize = file.length(),
                        contentHash = hash,
                        chunks = chunks,
                    )
                    imported++
                } catch (e: Exception) {
                    failed.add("${file.name}（${e.message ?: "读取失败"}）")
                }
            }

        for ((key, doc) in existingDocs) {
            if (key !in seenKeys && doc.sourceUri.startsWith(rootDir.absolutePath)) {
                store.deleteDocument(doc.id)
            }
        }
        store.updateKnowledgeBase(kbId = kbId, lastSyncedAt = System.currentTimeMillis())
        return ImportResult(imported, skipped, failed)
    }

    /**
     * 从本地文件路径导入单份文档到指定知识库。
     */
    fun importLocalFile(
        store: KnowledgeStore,
        kbId: String,
        file: File,
        folderPath: String = "/",
    ): KnowledgeDocument {
        val kb = store.getKnowledgeBase(kbId) ?: throw IllegalArgumentException("知识库不存在: $kbId")
        require(file.exists() && file.isFile) { "文件不存在或不是常规文件: ${file.absolutePath}" }
        val ext = file.extension.lowercase().ifBlank { "txt" }
        require(ext in SUPPORTED_ALL_EXTS) { "不支持的文件格式: .$ext" }
        val bytes = file.readBytes()
        require(bytes.isNotEmpty()) { "文件内容为空: ${file.name}" }
        val sections = extractSections(ext, bytes)
        require(sections.isNotEmpty()) { "未能从 ${file.name} 提取到有效文本" }
        val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
        require(chunks.isNotEmpty()) { "切块结果为空: ${file.name}" }
        return store.upsertDocumentWithChunks(
            kbId = kbId,
            title = file.name,
            folderPath = folderPath,
            sourceUri = file.absolutePath,
            fileExt = ext,
            fileSize = file.length(),
            contentHash = sha256(bytes),
            chunks = chunks,
        )
    }

    /**
     * 局部编辑或追加已有文档内容，并按当前知识库切块策略自动重建索引。
     * mode: "replace" | "append" | "overwrite"
     */
    fun editDocumentContent(
        store: KnowledgeStore,
        docId: String,
        mode: String,
        oldText: String? = null,
        newText: String = "",
        newTitle: String? = null,
        newFolderPath: String? = null,
    ): KnowledgeDocument {
        val doc = store.getDocument(docId) ?: throw IllegalArgumentException("文档不存在: $docId")
        val kb = store.getKnowledgeBase(doc.kbId) ?: throw IllegalArgumentException("所属知识库不存在")

        val updatedMeta = if (newTitle != null || newFolderPath != null) {
            store.updateDocumentMeta(docId, title = newTitle, folderPath = newFolderPath) ?: doc
        } else {
            doc
        }

        if (mode == "meta_only") return updatedMeta

        val currentText = store.getDocumentFullText(docId)
        val finalContent = when (mode.lowercase()) {
            "replace" -> {
                val target = oldText.orEmpty()
                require(target.isNotEmpty()) { "replace 模式必须提供 old_text" }
                require(currentText.contains(target)) { "文档中未找到要替换的 old_text" }
                currentText.replace(target, newText)
            }
            "append" -> {
                if (currentText.isBlank()) newText else "$currentText\n\n$newText"
            }
            "overwrite" -> newText
            else -> throw IllegalArgumentException("不支持的编辑模式: $mode（可选: replace, append, overwrite, meta_only）")
        }

        val bytes = finalContent.toByteArray(Charsets.UTF_8)
        val sections = if (updatedMeta.fileExt.lowercase() in setOf("md", "markdown")) {
            splitMarkdownSections(finalContent)
        } else {
            listOf("正文" to finalContent)
        }
        val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
        return store.upsertDocumentWithChunks(
            kbId = updatedMeta.kbId,
            title = updatedMeta.title,
            folderPath = updatedMeta.folderPath,
            sourceUri = updatedMeta.sourceUri.ifBlank { "note://${System.currentTimeMillis()}" },
            fileExt = updatedMeta.fileExt,
            fileSize = bytes.size.toLong(),
            contentHash = sha256(bytes),
            chunks = chunks,
        )
    }

    /**
     * 直接将一段 Markdown/文本笔记写入指定知识库并索引。
     */
    fun upsertTextNote(
        store: KnowledgeStore,
        kbId: String,
        title: String,
        content: String,
        folderPath: String = "/笔记",
    ): KnowledgeDocument? {
        val kb = store.getKnowledgeBase(kbId) ?: return null
        val bytes = content.toByteArray(Charsets.UTF_8)
        val sections = splitMarkdownSections(content)
        val chunks = chunkSections(sections, kb.chunkSize, kb.chunkOverlap)
        if (chunks.isEmpty()) return null
        return store.upsertDocumentWithChunks(
            kbId = kbId,
            title = if (title.endsWith(".md", ignoreCase = true)) title else "$title.md",
            folderPath = folderPath,
            sourceUri = "note://${System.currentTimeMillis()}",
            fileExt = "md",
            fileSize = bytes.size.toLong(),
            contentHash = sha256(bytes),
            chunks = chunks,
        )
    }

    // ------------------------------------------------------------------ 文本提取

    internal fun extractSections(ext: String, bytes: ByteArray): List<Pair<String, String>> {
        return when (ext.lowercase()) {
            "docx" -> extractDocxSections(bytes)
            "pdf" -> extractPdfSections(bytes)
            "md", "markdown" -> splitMarkdownSections(bytes.toString(Charsets.UTF_8))
            else -> {
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (text.isEmpty()) emptyList() else listOf("正文" to text)
            }
        }
    }

    internal fun splitMarkdownSections(text: String): List<Pair<String, String>> {
        val lines = text.lines()
        val sections = mutableListOf<Pair<String, String>>()
        var currentLabel = "概览"
        val buffer = StringBuilder()

        fun flush() {
            val content = buffer.toString().trim()
            if (content.isNotEmpty()) {
                sections.add(currentLabel to content)
            }
            buffer.setLength(0)
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#")) {
                val heading = trimmed.trimStart('#').trim()
                if (heading.isNotEmpty()) {
                    flush()
                    currentLabel = "#$heading"
                    buffer.append(trimmed).append('\n')
                    continue
                }
            }
            buffer.append(line).append('\n')
        }
        flush()
        return sections
    }

    private fun extractDocxSections(bytes: ByteArray): List<Pair<String, String>> {
        var docXml: ByteArray? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    docXml = zis.readBytes()
                    break
                }
                entry = zis.nextEntry
            }
        }
        val xmlBytes = docXml ?: return emptyList()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "t" || parser.name.endsWith(":t")) {
                        sb.append(parser.nextText())
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "p" || parser.name.endsWith(":p")) {
                        if (sb.isNotEmpty() && sb.last() != '\n') {
                            sb.append('\n')
                        }
                    }
                }
            }
            event = parser.next()
        }
        val text = sb.toString().trim()
        return if (text.isEmpty()) emptyList() else listOf("DOCX 正文" to text)
    }

    /**
     * 轻量级纯 Kotlin PDF 文本提取（支持未压缩流与常见 FlateDecode 文本流）。
     */
    private fun extractPdfSections(bytes: ByteArray): List<Pair<String, String>> {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val sections = mutableListOf<Pair<String, String>>()
        val streamRegex = Regex("stream\\r?\\n([\\s\\S]*?)\\r?\\nendstream")
        var pageIndex = 1

        for (match in streamRegex.findAll(raw)) {
            val streamBytes = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val decoded = tryInflate(streamBytes) ?: streamBytes
            val content = String(decoded, Charsets.ISO_8859_1)
            if (!content.contains("Tj") && !content.contains("TJ")) continue

            val extracted = extractPdfTextOperators(content)
            if (extracted.isNotBlank()) {
                sections.add("第 $pageIndex 页" to extracted)
                pageIndex++
            }
        }

        if (sections.isEmpty()) {
            val fallback = extractPdfTextOperators(raw)
            if (fallback.isNotBlank()) {
                sections.add("PDF 正文" to fallback)
            }
        }
        return sections
    }

    private fun tryInflate(input: ByteArray): ByteArray? = try {
        InflaterInputStream(ByteArrayInputStream(input)).use { iis ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (true) {
                val n = iis.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                if (out.size() > 4 * 1024 * 1024) break
            }
            out.toByteArray()
        }
    } catch (_: Exception) {
        null
    }

    private fun extractPdfTextOperators(streamText: String): String {
        val sb = StringBuilder()
        val tjRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        for (m in tjRegex.findAll(streamText)) {
            val s = unescapePdfLiteral(m.groupValues[1])
            if (s.isNotBlank()) sb.append(s).append(' ')
        }
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val innerLiteralRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
        for (arrMatch in tjArrayRegex.findAll(streamText)) {
            val lineBuf = StringBuilder()
            for (lit in innerLiteralRegex.findAll(arrMatch.groupValues[1])) {
                lineBuf.append(unescapePdfLiteral(lit.groupValues[1]))
            }
            if (lineBuf.isNotBlank()) {
                sb.append(lineBuf).append('\n')
            }
        }
        return sb.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun unescapePdfLiteral(s: String): String =
        s.replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")

    // ------------------------------------------------------------------ 切块算法

    internal fun chunkSections(
        sections: List<Pair<String, String>>,
        chunkSize: Int,
        overlap: Int,
    ): List<Pair<String, String>> {
        val safeSize = chunkSize.coerceIn(200, 2000)
        val safeOverlap = overlap.coerceIn(0, safeSize / 2)
        val result = mutableListOf<Pair<String, String>>()

        for ((label, rawText) in sections) {
            val text = rawText.trim()
            if (text.isEmpty()) continue
            if (text.length <= safeSize) {
                result.add(label to text)
                continue
            }

            var start = 0
            while (start < text.length) {
                var end = (start + safeSize).coerceAtMost(text.length)
                if (end < text.length) {
                    // 优先在换行或中英文句末标点处断开
                    val searchStart = (end - safeSize / 3).coerceAtLeast(start)
                    val breakIdx = findNaturalBreak(text, searchStart, end)
                    if (breakIdx > start + safeSize / 3) {
                        end = breakIdx + 1
                    }
                }
                val slice = text.substring(start, end).trim()
                if (slice.isNotEmpty()) {
                    result.add(label to slice)
                }
                if (end >= text.length) break
                val nextStart = (end - safeOverlap).coerceAtLeast(start + 1)
                start = nextStart
            }
        }
        return result
    }

    private fun findNaturalBreak(text: String, from: Int, to: Int): Int {
        val separators = charArrayOf('\n', '。', '！', '？', '.', '!', '?')
        for (i in (to - 1) downTo from) {
            if (text[i] in separators) return i
        }
        return -1
    }

    private fun queryUriMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
