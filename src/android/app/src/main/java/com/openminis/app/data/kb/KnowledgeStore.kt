package com.openminis.app.data.kb

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * 知识库实体。
 */
data class KnowledgeBase(
    val id: String,
    val name: String,
    val description: String = "",
    val embeddingEnabled: Boolean = false,
    val embeddingModel: String = "BM25 本地",
    val chunkSize: Int = 500,
    val chunkOverlap: Int = 80,
    val boundMountPath: String? = null,
    val docCount: Int = 0,
    val chunkCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * 知识库文档实体。
 */
data class KnowledgeDocument(
    val id: String,
    val kbId: String,
    val title: String,
    val folderPath: String = "/",
    val sourceUri: String = "",
    val fileExt: String = "txt",
    val fileSize: Long = 0L,
    val contentHash: String = "",
    val chunkCount: Int = 0,
    val status: String = STATUS_READY,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val STATUS_READY = "ready"
        const val STATUS_INDEXING = "indexing"
        const val STATUS_FAILED = "failed"
    }
}

/**
 * 知识库文本切片实体。
 */
data class KnowledgeChunk(
    val id: String,
    val kbId: String,
    val docId: String,
    val docTitle: String,
    val folderPath: String,
    val chunkIndex: Int,
    val locationLabel: String,
    val content: String,
    val embedding: FloatArray? = null,
)

/**
 * 知识库检索命中结果。
 */
data class KnowledgeSearchHit(
    val chunk: KnowledgeChunk,
    val kbId: String,
    val kbName: String,
    val bm25Score: Double,
    val vectorScore: Double,
    val finalScore: Double,
)

/**
 * 知识库全局配置与当前会话关联状态。
 */
object KnowledgeSettings {
    private const val PREFS_NAME = "openminis_kb_settings"
    private const val KEY_CHUNK_SIZE = "default_chunk_size"
    private const val KEY_CHUNK_OVERLAP = "default_chunk_overlap"
    private const val KEY_AUTO_INJECT = "auto_inject_enabled"
    private const val KEY_SESSION_KB_PREFIX = "session_kbs_"

    fun getDefaultChunkSize(context: Context): Int =
        prefs(context).getInt(KEY_CHUNK_SIZE, 500).coerceIn(200, 2000)

    fun setDefaultChunkSize(context: Context, size: Int) {
        prefs(context).edit().putInt(KEY_CHUNK_SIZE, size.coerceIn(200, 2000)).apply()
    }

    fun getDefaultChunkOverlap(context: Context): Int =
        prefs(context).getInt(KEY_CHUNK_OVERLAP, 80).coerceIn(0, 400)

    fun setDefaultChunkOverlap(context: Context, overlap: Int) {
        prefs(context).edit().putInt(KEY_CHUNK_OVERLAP, overlap.coerceIn(0, 400)).apply()
    }

    fun isAutoInjectEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_INJECT, true)

    fun setAutoInjectEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_INJECT, enabled).apply()
    }

    fun getSessionKnowledgeBaseIds(context: Context, sessionId: String): Set<String> {
        if (sessionId.isBlank()) return emptySet()
        return prefs(context).getStringSet(KEY_SESSION_KB_PREFIX + sessionId, emptySet())?.toSet()
            ?: emptySet()
    }

    fun setSessionKnowledgeBaseIds(context: Context, sessionId: String, kbIds: Set<String>) {
        if (sessionId.isBlank()) return
        prefs(context).edit().putStringSet(KEY_SESSION_KB_PREFIX + sessionId, kbIds.toSet()).apply()
    }

    fun toggleSessionKnowledgeBase(context: Context, sessionId: String, kbId: String): Set<String> {
        val current = getSessionKnowledgeBaseIds(context, sessionId).toMutableSet()
        if (!current.add(kbId)) {
            current.remove(kbId)
        }
        setSessionKnowledgeBaseIds(context, sessionId, current)
        return current
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/**
 * 端侧知识库 SQLite 存储与混合检索引擎（BM25 + 中文 Bigram + sqlite-vec 原生向量索引）。
 */
class KnowledgeStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val appContext = context.applicationContext
    private val vecBridge: SqliteVecBridge by lazy {
        SqliteVecBridge(appContext.getDatabasePath(VEC_DB_NAME))
    }

    fun isSqliteVecAvailable(): Boolean = vecBridge.isAvailable

    fun getVecIndexedCount(): Int = vecBridge.count()

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS knowledge_bases (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                embedding_enabled INTEGER NOT NULL DEFAULT 0,
                embedding_model TEXT NOT NULL DEFAULT 'BM25 本地',
                chunk_size INTEGER NOT NULL DEFAULT 500,
                chunk_overlap INTEGER NOT NULL DEFAULT 80,
                bound_mount_path TEXT,
                last_synced_at INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS kb_documents (
                id TEXT PRIMARY KEY,
                kb_id TEXT NOT NULL,
                title TEXT NOT NULL,
                folder_path TEXT NOT NULL DEFAULT '/',
                source_uri TEXT NOT NULL DEFAULT '',
                file_ext TEXT NOT NULL DEFAULT 'txt',
                file_size INTEGER NOT NULL DEFAULT 0,
                content_hash TEXT NOT NULL DEFAULT '',
                chunk_count INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'ready',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                FOREIGN KEY (kb_id) REFERENCES knowledge_bases(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kb_docs_kb_id ON kb_documents(kb_id)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS kb_chunks (
                id TEXT PRIMARY KEY,
                kb_id TEXT NOT NULL,
                doc_id TEXT NOT NULL,
                doc_title TEXT NOT NULL,
                folder_path TEXT NOT NULL DEFAULT '/',
                chunk_index INTEGER NOT NULL,
                location_label TEXT NOT NULL DEFAULT '',
                content TEXT NOT NULL,
                embedding BLOB,
                FOREIGN KEY (kb_id) REFERENCES knowledge_bases(id) ON DELETE CASCADE,
                FOREIGN KEY (doc_id) REFERENCES kb_documents(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kb_chunks_kb_id ON kb_chunks(kb_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_kb_chunks_doc_id ON kb_chunks(doc_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    // ------------------------------------------------------------------ 知识库 CRUD

    @Synchronized
    fun createKnowledgeBase(
        name: String,
        description: String = "",
        chunkSize: Int = 500,
        chunkOverlap: Int = 80,
        boundMountPath: String? = null,
        embeddingEnabled: Boolean = false,
        embeddingModel: String = "BM25 本地",
    ): KnowledgeBase {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id)
            put("name", name.trim())
            put("description", description.trim())
            put("embedding_enabled", if (embeddingEnabled) 1 else 0)
            put("embedding_model", embeddingModel)
            put("chunk_size", chunkSize.coerceIn(200, 2000))
            put("chunk_overlap", chunkOverlap.coerceIn(0, 400))
            if (boundMountPath != null) put("bound_mount_path", boundMountPath)
            put("last_synced_at", 0L)
            put("created_at", now)
            put("updated_at", now)
        }
        writableDatabase.insertOrThrow("knowledge_bases", null, cv)
        return getKnowledgeBase(id)!!
    }

    @Synchronized
    fun listKnowledgeBases(): List<KnowledgeBase> {
        val sql = """
            SELECT kb.id, kb.name, kb.description, kb.embedding_enabled, kb.embedding_model,
                   kb.chunk_size, kb.chunk_overlap, kb.bound_mount_path, kb.last_synced_at,
                   kb.created_at, kb.updated_at,
                   (SELECT COUNT(*) FROM kb_documents d WHERE d.kb_id = kb.id) AS doc_count,
                   (SELECT COUNT(*) FROM kb_chunks c WHERE c.kb_id = kb.id) AS chunk_count
            FROM knowledge_bases kb
            ORDER BY kb.updated_at DESC
        """.trimIndent()
        val list = mutableListOf<KnowledgeBase>()
        readableDatabase.rawQuery(sql, null).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(readKnowledgeBaseRow(cursor))
            }
        }
        return list
    }

    @Synchronized
    fun getKnowledgeBase(kbId: String): KnowledgeBase? {
        val sql = """
            SELECT kb.id, kb.name, kb.description, kb.embedding_enabled, kb.embedding_model,
                   kb.chunk_size, kb.chunk_overlap, kb.bound_mount_path, kb.last_synced_at,
                   kb.created_at, kb.updated_at,
                   (SELECT COUNT(*) FROM kb_documents d WHERE d.kb_id = kb.id) AS doc_count,
                   (SELECT COUNT(*) FROM kb_chunks c WHERE c.kb_id = kb.id) AS chunk_count
            FROM knowledge_bases kb
            WHERE kb.id = ?
            LIMIT 1
        """.trimIndent()
        readableDatabase.rawQuery(sql, arrayOf(kbId)).use { cursor ->
            if (cursor.moveToFirst()) return readKnowledgeBaseRow(cursor)
        }
        return null
    }

    @Synchronized
    fun updateKnowledgeBase(
        kbId: String,
        name: String? = null,
        description: String? = null,
        boundMountPath: String? = null,
        clearMountPath: Boolean = false,
        chunkSize: Int? = null,
        chunkOverlap: Int? = null,
        lastSyncedAt: Long? = null,
    ) {
        val cv = ContentValues().apply {
            if (name != null) put("name", name.trim())
            if (description != null) put("description", description.trim())
            if (clearMountPath) putNull("bound_mount_path")
            else if (boundMountPath != null) put("bound_mount_path", boundMountPath)
            if (chunkSize != null) put("chunk_size", chunkSize.coerceIn(200, 2000))
            if (chunkOverlap != null) put("chunk_overlap", chunkOverlap.coerceIn(0, 400))
            if (lastSyncedAt != null) put("last_synced_at", lastSyncedAt)
            put("updated_at", System.currentTimeMillis())
        }
        writableDatabase.update("knowledge_bases", cv, "id = ?", arrayOf(kbId))
    }

    @Synchronized
    fun deleteKnowledgeBase(kbId: String) {
        writableDatabase.delete("knowledge_bases", "id = ?", arrayOf(kbId))
        vecBridge.deleteByKbId(kbId)
    }

    // ------------------------------------------------------------------ 文档与切片 CRUD

    @Synchronized
    fun listDocuments(kbId: String): List<KnowledgeDocument> {
        val list = mutableListOf<KnowledgeDocument>()
        readableDatabase.rawQuery(
            """
            SELECT id, kb_id, title, folder_path, source_uri, file_ext, file_size,
                   content_hash, chunk_count, status, created_at, updated_at
            FROM kb_documents
            WHERE kb_id = ?
            ORDER BY folder_path ASC, title ASC
            """.trimIndent(),
            arrayOf(kbId),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    KnowledgeDocument(
                        id = cursor.getString(0),
                        kbId = cursor.getString(1),
                        title = cursor.getString(2),
                        folderPath = cursor.getString(3),
                        sourceUri = cursor.getString(4),
                        fileExt = cursor.getString(5),
                        fileSize = cursor.getLong(6),
                        contentHash = cursor.getString(7),
                        chunkCount = cursor.getInt(8),
                        status = cursor.getString(9),
                        createdAt = cursor.getLong(10),
                        updatedAt = cursor.getLong(11),
                    ),
                )
            }
        }
        return list
    }

    @Synchronized
    fun getDocument(docId: String): KnowledgeDocument? {
        readableDatabase.rawQuery(
            """
            SELECT id, kb_id, title, folder_path, source_uri, file_ext, file_size,
                   content_hash, chunk_count, status, created_at, updated_at
            FROM kb_documents
            WHERE id = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(docId),
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                return KnowledgeDocument(
                    id = cursor.getString(0),
                    kbId = cursor.getString(1),
                    title = cursor.getString(2),
                    folderPath = cursor.getString(3),
                    sourceUri = cursor.getString(4),
                    fileExt = cursor.getString(5),
                    fileSize = cursor.getLong(6),
                    contentHash = cursor.getString(7),
                    chunkCount = cursor.getInt(8),
                    status = cursor.getString(9),
                    createdAt = cursor.getLong(10),
                    updatedAt = cursor.getLong(11),
                )
            }
        }
        return null
    }

    @Synchronized
    fun updateDocumentMeta(
        docId: String,
        title: String? = null,
        folderPath: String? = null,
    ): KnowledgeDocument? {
        val existing = getDocument(docId) ?: return null
        val newTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: existing.title
        val newFolder = folderPath?.let { normalizeFolderPath(it) } ?: existing.folderPath
        val now = System.currentTimeMillis()

        val db = writableDatabase
        db.beginTransaction()
        try {
            val docCv = ContentValues().apply {
                put("title", newTitle)
                put("folder_path", newFolder)
                put("updated_at", now)
            }
            db.update("kb_documents", docCv, "id = ?", arrayOf(docId))

            val chunkCv = ContentValues().apply {
                put("doc_title", newTitle)
                put("folder_path", newFolder)
            }
            db.update("kb_chunks", chunkCv, "doc_id = ?", arrayOf(docId))

            val kbCv = ContentValues().apply { put("updated_at", now) }
            db.update("knowledge_bases", kbCv, "id = ?", arrayOf(existing.kbId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return getDocument(docId)
    }

    @Synchronized
    fun getDocumentFullText(docId: String): String {
        val chunks = getDocumentChunks(docId, offset = 0, limit = Int.MAX_VALUE)
        if (chunks.isEmpty()) return ""
        val sb = StringBuilder()
        var prevLabel: String? = null
        for (chunk in chunks) {
            if (chunk.locationLabel.isNotBlank() && chunk.locationLabel != prevLabel &&
                !chunk.content.trimStart().startsWith("#")
            ) {
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append("## ").append(chunk.locationLabel).append('\n')
            } else if (sb.isNotEmpty()) {
                sb.append('\n')
            }
            sb.append(chunk.content)
            prevLabel = chunk.locationLabel
        }
        return sb.toString().trim()
    }

    @Synchronized
    fun upsertDocumentWithChunks(
        kbId: String,
        title: String,
        folderPath: String,
        sourceUri: String,
        fileExt: String,
        fileSize: Long,
        contentHash: String,
        chunks: List<Pair<String, String>>, // Pair(locationLabel, content)
    ): KnowledgeDocument {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        val normalizedFolder = normalizeFolderPath(folderPath)
        var existingDocId: String? = null
        var existingHash = ""

        db.rawQuery(
            "SELECT id, content_hash FROM kb_documents WHERE kb_id = ? AND folder_path = ? AND title = ? LIMIT 1",
            arrayOf(kbId, normalizedFolder, title),
        ).use { c ->
            if (c.moveToFirst()) {
                existingDocId = c.getString(0)
                existingHash = c.getString(1)
            }
        }

        if (existingDocId != null && existingHash.isNotEmpty() && existingHash == contentHash) {
            return listDocuments(kbId).first { it.id == existingDocId }
        }

        val docId = existingDocId ?: UUID.randomUUID().toString()
        db.beginTransaction()
        try {
            if (existingDocId != null) {
                db.delete("kb_chunks", "doc_id = ?", arrayOf(docId))
                val cv = ContentValues().apply {
                    put("source_uri", sourceUri)
                    put("file_ext", fileExt.lowercase())
                    put("file_size", fileSize)
                    put("content_hash", contentHash)
                    put("chunk_count", chunks.size)
                    put("status", KnowledgeDocument.STATUS_READY)
                    put("updated_at", now)
                }
                db.update("kb_documents", cv, "id = ?", arrayOf(docId))
            } else {
                val cv = ContentValues().apply {
                    put("id", docId)
                    put("kb_id", kbId)
                    put("title", title)
                    put("folder_path", normalizedFolder)
                    put("source_uri", sourceUri)
                    put("file_ext", fileExt.lowercase())
                    put("file_size", fileSize)
                    put("content_hash", contentHash)
                    put("chunk_count", chunks.size)
                    put("status", KnowledgeDocument.STATUS_READY)
                    put("created_at", now)
                    put("updated_at", now)
                }
                db.insertOrThrow("kb_documents", null, cv)
            }

            chunks.forEachIndexed { idx, (locationLabel, content) ->
                val cv = ContentValues().apply {
                    put("id", UUID.randomUUID().toString())
                    put("kb_id", kbId)
                    put("doc_id", docId)
                    put("doc_title", title)
                    put("folder_path", normalizedFolder)
                    put("chunk_index", idx)
                    put("location_label", locationLabel)
                    put("content", content)
                }
                db.insertOrThrow("kb_chunks", null, cv)
            }

            val kbUpdate = ContentValues().apply { put("updated_at", now) }
            db.update("knowledge_bases", kbUpdate, "id = ?", arrayOf(kbId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        vecBridge.deleteByDocId(docId)

        return KnowledgeDocument(
            id = docId,
            kbId = kbId,
            title = title,
            folderPath = normalizedFolder,
            sourceUri = sourceUri,
            fileExt = fileExt.lowercase(),
            fileSize = fileSize,
            contentHash = contentHash,
            chunkCount = chunks.size,
            status = KnowledgeDocument.STATUS_READY,
            createdAt = now,
            updatedAt = now,
        )
    }

    @Synchronized
    fun deleteDocument(docId: String) {
        writableDatabase.delete("kb_documents", "id = ?", arrayOf(docId))
        vecBridge.deleteByDocId(docId)
    }

    /**
     * 批量更新切片向量，同时持久化到 SQLite BLOB 并同步至 sqlite-vec 原生向量索引。
     */
    @Synchronized
    fun upsertChunkEmbeddings(embeddings: Map<String, FloatArray>): Int {
        if (embeddings.isEmpty()) return 0
        val db = writableDatabase
        val chunksToVec = ArrayList<KnowledgeChunk>(embeddings.size)
        db.beginTransaction()
        try {
            val chunkIds = embeddings.keys.toList()
            val placeholders = chunkIds.joinToString(",") { "?" }
            val metaMap = HashMap<String, Pair<String, String>>(chunkIds.size)
            db.rawQuery(
                "SELECT id, kb_id, doc_id FROM kb_chunks WHERE id IN ($placeholders)",
                chunkIds.toTypedArray(),
            ).use { c ->
                while (c.moveToNext()) {
                    metaMap[c.getString(0)] = c.getString(1) to c.getString(2)
                }
            }
            for ((chunkId, vec) in embeddings) {
                if (vec.isEmpty()) continue
                val meta = metaMap[chunkId] ?: continue
                val cv = ContentValues().apply {
                    put("embedding", floatArrayToBytes(vec))
                }
                db.update("kb_chunks", cv, "id = ?", arrayOf(chunkId))
                chunksToVec += KnowledgeChunk(
                    id = chunkId,
                    kbId = meta.first,
                    docId = meta.second,
                    docTitle = "",
                    folderPath = "/",
                    chunkIndex = 0,
                    locationLabel = "",
                    content = "",
                    embedding = vec,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return if (chunksToVec.isNotEmpty()) vecBridge.upsertChunks(chunksToVec) else 0
    }

    private fun ensureVecIndexSynced() {
        if (!vecBridge.isAvailable || vecBridge.count() > 0) return
        val pending = mutableListOf<KnowledgeChunk>()
        readableDatabase.rawQuery(
            "SELECT id, kb_id, doc_id, doc_title, folder_path, chunk_index, location_label, content, embedding FROM kb_chunks WHERE embedding IS NOT NULL",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val chunk = readChunkRow(c)
                if (chunk.embedding != null && chunk.embedding.isNotEmpty()) {
                    pending += chunk
                }
            }
        }
        if (pending.isNotEmpty()) {
            vecBridge.upsertChunks(pending)
        }
    }

    @Synchronized
    fun getDocumentChunks(docId: String, offset: Int = 0, limit: Int = 50): List<KnowledgeChunk> {
        val list = mutableListOf<KnowledgeChunk>()
        readableDatabase.rawQuery(
            """
            SELECT id, kb_id, doc_id, doc_title, folder_path, chunk_index, location_label, content, embedding
            FROM kb_chunks
            WHERE doc_id = ?
            ORDER BY chunk_index ASC
            LIMIT ? OFFSET ?
            """.trimIndent(),
            arrayOf(docId, limit.toString(), offset.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(readChunkRow(c))
            }
        }
        return list
    }

    @Synchronized
    fun getAdjacentChunks(docId: String, centerIndex: Int, radius: Int = 1): List<KnowledgeChunk> {
        val minIdx = (centerIndex - radius).coerceAtLeast(0)
        val maxIdx = centerIndex + radius
        val list = mutableListOf<KnowledgeChunk>()
        readableDatabase.rawQuery(
            """
            SELECT id, kb_id, doc_id, doc_title, folder_path, chunk_index, location_label, content, embedding
            FROM kb_chunks
            WHERE doc_id = ? AND chunk_index BETWEEN ? AND ?
            ORDER BY chunk_index ASC
            """.trimIndent(),
            arrayOf(docId, minIdx.toString(), maxIdx.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(readChunkRow(c))
            }
        }
        return list
    }

    // ------------------------------------------------------------------ 混合检索引擎

    @Synchronized
    fun search(
        query: String,
        kbIds: List<String>? = null,
        queryEmbedding: FloatArray? = null,
        topK: Int = 5,
        bm25Weight: Double = 0.35,
        vectorWeight: Double = 0.65,
    ): List<KnowledgeSearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val kbNameMap = listKnowledgeBases().associate { it.id to it.name }
        if (kbNameMap.isEmpty()) return emptyList()

        val targetIds = kbIds?.filter { kbNameMap.containsKey(it) }?.distinct().orEmpty()
        val chunks = loadChunksForSearch(targetIds)
        if (chunks.isEmpty()) return emptyList()

        val queryTokens = tokenize(trimmed)
        if (queryTokens.isEmpty() && queryEmbedding == null) return emptyList()

        val docCount = chunks.size
        val tokenizedDocs = ArrayList<List<String>>(docCount)
        val df = HashMap<String, Int>()
        var totalLen = 0

        for (chunk in chunks) {
            val tokens = tokenize("${chunk.docTitle} ${chunk.locationLabel} ${chunk.content}")
            tokenizedDocs.add(tokens)
            totalLen += tokens.size
            for (term in tokens.toHashSet()) {
                df[term] = (df[term] ?: 0) + 1
            }
        }
        val avgLen = if (docCount > 0) totalLen.toDouble() / docCount else 1.0
        val k1 = 1.5
        val b = 0.75

        val bm25Raw = DoubleArray(docCount)
        var maxBm25 = 0.0
        for (i in 0 until docCount) {
            val docTokens = tokenizedDocs[i]
            val docLen = docTokens.size.toDouble().coerceAtLeast(1.0)
            val tfMap = HashMap<String, Int>()
            for (t in docTokens) tfMap[t] = (tfMap[t] ?: 0) + 1

            var score = 0.0
            for (qt in queryTokens) {
                val freq = tfMap[qt] ?: 0
                if (freq == 0) continue
                val nqi = df[qt] ?: 0
                val idf = ln(((docCount - nqi + 0.5) / (nqi + 0.5)) + 1.0)
                val tfNorm = (freq * (k1 + 1.0)) / (freq + k1 * (1.0 - b + b * (docLen / avgLen)))
                score += idf * tfNorm
            }
            // 对完全包含查询词的精确短语给予额外加分
            if (chunks[i].content.contains(trimmed, ignoreCase = true)) {
                score += 1.5
            }
            bm25Raw[i] = score
            if (score > maxBm25) maxBm25 = score
        }

        val vecScores: Map<String, Double> = if (queryEmbedding != null && vecBridge.isAvailable) {
            ensureVecIndexSynced()
            vecBridge.search(
                queryVector = queryEmbedding,
                kbIds = targetIds,
                topK = (topK * 4).coerceIn(20, 100),
            )
        } else {
            emptyMap()
        }

        val hits = ArrayList<KnowledgeSearchHit>()
        for (i in 0 until docCount) {
            val chunk = chunks[i]
            val normBm25 = if (maxBm25 > 0.0) bm25Raw[i] / maxBm25 else 0.0
            val vecSim = if (queryEmbedding != null) {
                if (vecBridge.isAvailable) {
                    vecScores[chunk.id] ?: 0.0
                } else if (chunk.embedding != null && queryEmbedding.size == chunk.embedding.size) {
                    cosineSimilarity(queryEmbedding, chunk.embedding).coerceIn(0.0, 1.0)
                } else {
                    0.0
                }
            } else {
                0.0
            }

            val hasVector = queryEmbedding != null && (vecSim > 0.0 || chunk.embedding != null)
            val finalScore = if (hasVector) {
                bm25Weight * normBm25 + vectorWeight * vecSim
            } else {
                normBm25
            }

            if (finalScore <= 0.05) continue
            hits.add(
                KnowledgeSearchHit(
                    chunk = chunk,
                    kbId = chunk.kbId,
                    kbName = kbNameMap[chunk.kbId] ?: "知识库",
                    bm25Score = normBm25,
                    vectorScore = vecSim,
                    finalScore = finalScore,
                ),
            )
        }

        return hits.sortedByDescending { it.finalScore }.take(topK.coerceIn(1, 20))
    }

    private fun loadChunksForSearch(kbIds: List<String>): List<KnowledgeChunk> {
        val list = mutableListOf<KnowledgeChunk>()
        val sql: String
        val args: Array<String>?
        if (kbIds.isEmpty()) {
            sql = "SELECT id, kb_id, doc_id, doc_title, folder_path, chunk_index, location_label, content, embedding FROM kb_chunks"
            args = null
        } else {
            val placeholders = kbIds.joinToString(",") { "?" }
            sql = "SELECT id, kb_id, doc_id, doc_title, folder_path, chunk_index, location_label, content, embedding FROM kb_chunks WHERE kb_id IN ($placeholders)"
            args = kbIds.toTypedArray()
        }
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(readChunkRow(c))
            }
        }
        return list
    }

    private fun readKnowledgeBaseRow(c: android.database.Cursor): KnowledgeBase =
        KnowledgeBase(
            id = c.getString(0),
            name = c.getString(1),
            description = c.getString(2),
            embeddingEnabled = c.getInt(3) == 1,
            embeddingModel = c.getString(4),
            chunkSize = c.getInt(5),
            chunkOverlap = c.getInt(6),
            boundMountPath = if (c.isNull(7)) null else c.getString(7),
            lastSyncedAt = c.getLong(8),
            createdAt = c.getLong(9),
            updatedAt = c.getLong(10),
            docCount = c.getInt(11),
            chunkCount = c.getInt(12),
        )

    private fun readChunkRow(c: android.database.Cursor): KnowledgeChunk {
        val blob = if (c.isNull(8)) null else c.getBlob(8)
        return KnowledgeChunk(
            id = c.getString(0),
            kbId = c.getString(1),
            docId = c.getString(2),
            docTitle = c.getString(3),
            folderPath = c.getString(4),
            chunkIndex = c.getInt(5),
            locationLabel = c.getString(6),
            content = c.getString(7),
            embedding = blob?.let { bytesToFloatArray(it) },
        )
    }

    companion object {
        private const val DB_NAME = "openminis_knowledge_base.db"
        private const val VEC_DB_NAME = "openminis_knowledge_vec.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: KnowledgeStore? = null

        fun getInstance(context: Context): KnowledgeStore =
            instance ?: synchronized(this) {
                instance ?: KnowledgeStore(context.applicationContext).also { instance = it }
            }

        private fun normalizeFolderPath(path: String): String {
            val trimmed = path.trim()
            if (trimmed.isEmpty() || trimmed == "/") return "/"
            val withLeading = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
            return withLeading.trimEnd('/')
        }

        /**
         * 英文单词 + 中文单字/双字 Bigram 分词，兼顾短词精确匹配与中文语义召回。
         */
        fun tokenize(text: String): List<String> {
            val tokens = ArrayList<String>()
            val asciiWord = StringBuilder()
            val cjkBuffer = StringBuilder()

            fun flushAscii() {
                if (asciiWord.isNotEmpty()) {
                    val w = asciiWord.toString().lowercase()
                    if (w.length >= 2) tokens.add(w)
                    asciiWord.setLength(0)
                }
            }

            fun flushCjk() {
                if (cjkBuffer.isNotEmpty()) {
                    val s = cjkBuffer.toString()
                    if (s.length == 1) {
                        tokens.add(s)
                    } else {
                        for (i in 0 until s.length - 1) {
                            tokens.add(s.substring(i, i + 2))
                        }
                    }
                    cjkBuffer.setLength(0)
                }
            }

            for (ch in text) {
                when {
                    ch.code in 0x4E00..0x9FFF -> {
                        flushAscii()
                        cjkBuffer.append(ch)
                    }
                    ch.isLetterOrDigit() || ch == '_' -> {
                        flushCjk()
                        asciiWord.append(ch)
                    }
                    else -> {
                        flushAscii()
                        flushCjk()
                    }
                }
            }
            flushAscii()
            flushCjk()
            return tokens
        }

        fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
            if (a.size != b.size || a.isEmpty()) return 0.0
            var dot = 0.0
            var normA = 0.0
            var normB = 0.0
            for (i in a.indices) {
                val va = a[i].toDouble()
                val vb = b[i].toDouble()
                dot += va * vb
                normA += va * va
                normB += vb * vb
            }
            val denom = sqrt(normA) * sqrt(normB)
            return if (denom > 0.0) dot / denom else 0.0
        }

        fun floatArrayToBytes(values: FloatArray): ByteArray {
            val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (v in values) buf.putFloat(v)
            return buf.array()
        }

        fun bytesToFloatArray(bytes: ByteArray): FloatArray {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val result = FloatArray(bytes.size / 4)
            for (i in result.indices) {
                result[i] = buf.getFloat()
            }
            return result
        }
    }
}
