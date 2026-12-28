package com.openminis.app.data.kb

import java.io.File

/**
 * 原生 sqlite-vec（SQLite 3.47 + sqlite-vec v0.1.6）JNI 封装。
 * 负责维护独立的向量索引库（openminis_knowledge_vec.db），
 * 在 JVM 单测或原生库不可用时优雅降级为不可用状态。
 */
internal class SqliteVecBridge(dbFile: File) {

    private val lock = Any()
    private var handle: Long = 0L

    val isAvailable: Boolean
        get() = nativeLoaded && ensureOpen()

    private val targetPath: String = dbFile.absolutePath

    init {
        dbFile.parentFile?.mkdirs()
    }

    private fun ensureOpen(): Boolean {
        if (!nativeLoaded) return false
        synchronized(lock) {
            if (handle != 0L) return true
            handle = runCatching { nativeOpen(targetPath) }.getOrDefault(0L)
            return handle != 0L
        }
    }

    fun count(): Int {
        if (!ensureOpen()) return 0
        synchronized(lock) {
            return nativeCount(handle)
        }
    }

    fun upsertChunks(chunks: List<KnowledgeChunk>): Int {
        val withVec = chunks.filter { it.embedding != null && it.embedding.isNotEmpty() }
        if (withVec.isEmpty() || !ensureOpen()) return 0
        val chunkIds = Array(withVec.size) { withVec[it].id }
        val kbIds = Array(withVec.size) { withVec[it].kbId }
        val docIds = Array(withVec.size) { withVec[it].docId }
        val vectors = Array(withVec.size) { withVec[it].embedding!! }
        synchronized(lock) {
            return nativeUpsertBatch(handle, chunkIds, kbIds, docIds, vectors)
        }
    }

    fun deleteByDocId(docId: String) {
        if (!ensureOpen()) return
        synchronized(lock) {
            nativeDeleteByDocId(handle, docId)
        }
    }

    fun deleteByKbId(kbId: String) {
        if (!ensureOpen()) return
        synchronized(lock) {
            nativeDeleteByKbId(handle, kbId)
        }
    }

    /**
     * 使用 sqlite-vec 执行余弦距离 KNN 检索，并返回 `chunkId -> cosineSimilarity [0.0, 1.0]`。
     */
    fun search(
        queryVector: FloatArray,
        kbIds: List<String>,
        topK: Int,
    ): Map<String, Double> {
        if (queryVector.isEmpty() || topK <= 0 || !ensureOpen()) return emptyMap()
        val kbFilter = if (kbIds.isEmpty()) null else kbIds.toTypedArray()
        val rows = synchronized(lock) {
            nativeSearch(handle, queryVector, kbFilter, topK)
        }
        if (rows.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Double>(rows.size)
        for (row in rows) {
            val sep = row.lastIndexOf('\t')
            if (sep <= 0) continue
            val chunkId = row.substring(0, sep)
            val dist = row.substring(sep + 1).toDoubleOrNull() ?: continue
            // sqlite-vec distance_metric=cosine 返回余弦距离 (1 - cosine_similarity)
            val sim = (1.0 - dist).coerceIn(0.0, 1.0)
            out[chunkId] = sim
        }
        return out
    }

    fun close() {
        synchronized(lock) {
            if (handle != 0L) {
                runCatching { nativeClose(handle) }
                handle = 0L
            }
        }
    }

    private external fun nativeOpen(dbPath: String): Long
    private external fun nativeClose(handle: Long)
    private external fun nativeUpsertBatch(
        handle: Long,
        chunkIds: Array<String>,
        kbIds: Array<String>,
        docIds: Array<String>,
        vectors: Array<FloatArray>,
    ): Int
    private external fun nativeDeleteByDocId(handle: Long, docId: String): Int
    private external fun nativeDeleteByKbId(handle: Long, kbId: String): Int
    private external fun nativeCount(handle: Long): Int
    private external fun nativeSearch(
        handle: Long,
        queryVector: FloatArray,
        kbIds: Array<String>?,
        topK: Int,
    ): Array<String>

    companion object {
        private val nativeLoaded: Boolean = try {
            System.loadLibrary("minis_vec")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }
}
