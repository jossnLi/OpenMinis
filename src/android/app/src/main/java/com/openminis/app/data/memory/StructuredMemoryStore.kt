package com.openminis.app.data.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import org.json.JSONArray
import java.io.File
import java.util.UUID
import kotlin.math.ln
import kotlin.math.sqrt

enum class MemoryCategory(val id: String, val label: String) {
    PREFERENCE("PREFERENCE", "偏好"),
    FACT("FACT", "事实"),
    PROJECT("PROJECT", "项目"),
    ENV("ENV", "环境");

    companion object {
        fun fromId(id: String?): MemoryCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FACT
    }
}

data class MemoryItem(
    val id: String,
    val category: MemoryCategory,
    val content: String,
    val keywords: String,
    val embedding: FloatArray? = null,
    val sourceSessionId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val accessCount: Int = 0,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemoryItem) return false
        return id == other.id &&
            category == other.category &&
            content == other.content &&
            keywords == other.keywords &&
            updatedAt == other.updatedAt
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + category.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }
}

data class MemorySearchResult(
    val item: MemoryItem,
    val score: Double,
)

enum class GraphNodeType { CORE, CATEGORY, MEMORY }

data class MemoryGraphNode(
    val id: String,
    val label: String,
    val type: GraphNodeType,
    val category: MemoryCategory?,
    val memoryItem: MemoryItem? = null,
)

data class MemoryGraphEdge(
    val fromId: String,
    val toId: String,
    val isCrossLink: Boolean = false,
    val relationLabel: String? = null,
)

data class MemoryGraphData(
    val nodes: List<MemoryGraphNode>,
    val edges: List<MemoryGraphEdge>,
)

/**
 * On-device structured long-term memory store backed by SQLite.
 * Supports hybrid lexical (BM25 + CJK bigram) and optional vector cosine similarity search.
 */
class StructuredMemoryStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_MEMORIES (
                id TEXT PRIMARY KEY,
                category TEXT NOT NULL,
                content TEXT NOT NULL,
                keywords TEXT NOT NULL DEFAULT '',
                embedding TEXT,
                source_session_id TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                access_count INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_memories_category ON $TABLE_MEMORIES(category)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_memories_updated ON $TABLE_MEMORIES(updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations
    }

    @Synchronized
    fun addMemory(
        category: MemoryCategory,
        content: String,
        keywords: String = "",
        embedding: FloatArray? = null,
        sourceSessionId: String? = null,
    ): MemoryItem {
        val cleanContent = content.trim()
        require(cleanContent.isNotEmpty()) { "Memory content must not be empty" }
        val now = System.currentTimeMillis()
        val item = MemoryItem(
            id = UUID.randomUUID().toString().take(12),
            category = category,
            content = cleanContent,
            keywords = keywords.trim(),
            embedding = embedding,
            sourceSessionId = sourceSessionId,
            createdAt = now,
            updatedAt = now,
            accessCount = 0,
        )
        writableDatabase.insertOrThrow(TABLE_MEMORIES, null, item.toContentValues())
        return item
    }

    @Synchronized
    fun updateMemory(
        id: String,
        category: MemoryCategory? = null,
        content: String,
        keywords: String? = null,
        embedding: FloatArray? = null,
    ): Boolean {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return false
        val existing = getById(id) ?: return false
        val values = ContentValues().apply {
            put("category", (category ?: existing.category).id)
            put("content", cleanContent)
            put("keywords", (keywords ?: existing.keywords).trim())
            if (embedding != null) {
                put("embedding", encodeEmbedding(embedding))
            }
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update(TABLE_MEMORIES, values, "id = ?", arrayOf(id)) > 0
    }

    @Synchronized
    fun deleteMemory(id: String): Boolean =
        writableDatabase.delete(TABLE_MEMORIES, "id = ?", arrayOf(id)) > 0

    @Synchronized
    fun clearAll(): Int = writableDatabase.delete(TABLE_MEMORIES, null, null)

    @Synchronized
    fun count(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_MEMORIES", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    @Synchronized
    fun getById(id: String): MemoryItem? {
        readableDatabase.query(
            TABLE_MEMORIES,
            null,
            "id = ?",
            arrayOf(id),
            null,
            null,
            null,
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toMemoryItem() else null
        }
    }

    @Synchronized
    fun listAll(category: MemoryCategory? = null, limit: Int = 500): List<MemoryItem> {
        val selection = if (category != null) "category = ?" else null
        val selectionArgs = if (category != null) arrayOf(category.id) else null
        val list = mutableListOf<MemoryItem>()
        readableDatabase.query(
            TABLE_MEMORIES,
            null,
            selection,
            selectionArgs,
            null,
            null,
            "updated_at DESC",
            limit.toString(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toMemoryItem())
            }
        }
        return list
    }

    @Synchronized
    fun touchAccess(ids: List<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) {
                db.execSQL(
                    "UPDATE $TABLE_MEMORIES SET access_count = access_count + 1 WHERE id = ?",
                    arrayOf(id),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Hybrid search combining:
     * 1) Token BM25-like lexical score (ASCII words + CJK bigrams)
     * 2) Bigram Jaccard overlap
     * 3) Optional vector cosine similarity when embeddings are available
     * 4) Recency boost
     */
    fun searchHybrid(
        query: String,
        queryEmbedding: FloatArray? = null,
        categoryFilter: MemoryCategory? = null,
        limit: Int = 8,
    ): List<MemorySearchResult> {
        val all = listAll(category = categoryFilter, limit = 1000)
        if (all.isEmpty()) return emptyList()

        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return all.take(limit).map { MemorySearchResult(it, 1.0) }
        }

        val qTokens = tokenize(cleanQuery)
        if (qTokens.isEmpty() && queryEmbedding == null) {
            return all.take(limit).map { MemorySearchResult(it, 1.0) }
        }

        val now = System.currentTimeMillis()
        val docCount = all.size.coerceAtLeast(1)

        // Pre-compute document frequency for query tokens
        val docTokensList = all.map { item ->
            val combined = if (item.keywords.isNotBlank()) {
                "${item.content} ${item.keywords}"
            } else {
                item.content
            }
            tokenize(combined)
        }

        val df = HashMap<String, Int>()
        for (qt in qTokens) {
            var count = 0
            for (dt in docTokensList) {
                if (qt in dt) count++
            }
            df[qt] = count
        }

        val scored = ArrayList<MemorySearchResult>(all.size)
        for (i in all.indices) {
            val item = all[i]
            val dTokens = docTokensList[i]

            // Lexical BM25-inspired score
            var bm25 = 0.0
            if (qTokens.isNotEmpty() && dTokens.isNotEmpty()) {
                val tfMap = dTokens.groupingBy { it }.eachCount()
                val dl = dTokens.size.toDouble()
                val avgDl = 24.0
                val k1 = 1.2
                val b = 0.75
                for (qt in qTokens) {
                    val freq = tfMap[qt] ?: 0
                    if (freq > 0) {
                        val n = df[qt] ?: 0
                        val idf = ln(1.0 + (docCount - n + 0.5) / (n + 0.5))
                        val tfNorm = (freq * (k1 + 1.0)) / (freq + k1 * (1.0 - b + b * (dl / avgDl)))
                        bm25 += idf * tfNorm
                    }
                }
            }

            // Direct substring boost for exact phrase / keyword match
            val lowerQ = cleanQuery.lowercase()
            val lowerContent = item.content.lowercase()
            val lowerKw = item.keywords.lowercase()
            val exactHit = if (lowerContent.contains(lowerQ) || lowerKw.contains(lowerQ)) 1.0 else 0.0

            // Normalized lexical score in 0..1+
            val lexicalNorm = (bm25 / (qTokens.size.coerceAtLeast(1) * 1.6)).coerceAtMost(1.0)
            val lexicalScore = (lexicalNorm * 0.75 + exactHit * 0.45).coerceAtMost(1.0)

            // Vector cosine similarity if both query & doc have embeddings
            val vecSim = if (queryEmbedding != null && item.embedding != null) {
                cosineSimilarity(queryEmbedding, item.embedding).coerceIn(0.0, 1.0)
            } else null

            val baseScore = if (vecSim != null) {
                vecSim * 0.60 + lexicalScore * 0.40
            } else {
                lexicalScore
            }

            if (baseScore <= 0.04) continue

            // Gentle recency & frequency boost (at most +0.12)
            val ageDays = ((now - item.updatedAt).coerceAtLeast(0L) / 86_400_000.0)
            val recencyBoost = 0.08 * kotlin.math.exp(-ageDays / 45.0)
            val freqBoost = (item.accessCount.coerceAtMost(10) / 10.0) * 0.04

            scored.add(MemorySearchResult(item, baseScore + recencyBoost + freqBoost))
        }

        return scored.sortedByDescending { it.score }.take(limit)
    }

    /**
     * Sync existing Markdown entries (GLOBAL.md and YYYY-MM-DD.md) into structured DB
     * without creating duplicates. Returns number of newly imported entries.
     */
    @Synchronized
    fun importFromMarkdownDir(memoryDir: File): Int {
        if (!memoryDir.exists()) return 0
        val existingContents = listAll(limit = 2000).mapTo(HashSet()) { it.content.trim() }
        var imported = 0

        val files = memoryDir.listFiles { f -> f.isFile && f.name.endsWith(".md") } ?: return 0
        for (file in files) {
            val isGlobal = file.name.equals("GLOBAL.md", ignoreCase = true)
            val text = runCatching { file.readText() }.getOrNull().orEmpty()
            if (text.isBlank()) continue

            val blocks = text
                .split(Regex("""<!--\s*\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\s*-->"""))
                .map { it.trim() }
                .filter { it.length >= 6 }

            for (block in blocks) {
                val normalized = block.lines()
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("## ").trim() }
                    .trim()
                if (normalized.length < 6 || normalized in existingContents) continue

                val category = when {
                    isGlobal -> MemoryCategory.PREFERENCE
                    normalized.contains("偏好") || normalized.contains("喜欢") || normalized.contains("prefer", true) -> MemoryCategory.PREFERENCE
                    normalized.contains("Ubuntu", true) || normalized.contains("Alpine", true) ||
                        normalized.contains("Debian", true) || normalized.contains("环境") -> MemoryCategory.ENV
                    normalized.contains("项目") || normalized.contains("仓库") || normalized.contains("project", true) -> MemoryCategory.PROJECT
                    else -> MemoryCategory.FACT
                }
                addMemory(
                    category = category,
                    content = normalized.take(500),
                    keywords = extractSimpleKeywords(normalized),
                )
                existingContents.add(normalized)
                imported++
            }
        }
        Log.i(TAG, "Imported $imported memory item(s) from ${memoryDir.absolutePath}")
        return imported
    }

    /**
     * Build a knowledge graph connecting the central hub, category hubs,
     * individual memory nodes, and cross-memory semantic keyword edges.
     */
    fun buildMemoryGraph(
        categoryFilter: MemoryCategory? = null,
        maxMemoryNodes: Int = 36,
    ): MemoryGraphData {
        val items = listAll(category = categoryFilter, limit = maxMemoryNodes)
        val nodes = mutableListOf<MemoryGraphNode>()
        val edges = mutableListOf<MemoryGraphEdge>()

        val coreId = "hub_core"
        nodes.add(
            MemoryGraphNode(
                id = coreId,
                label = "记忆核心",
                type = GraphNodeType.CORE,
                category = null,
            )
        )

        val categories = if (categoryFilter != null) listOf(categoryFilter) else MemoryCategory.entries
        for (cat in categories) {
            val catId = "hub_${cat.id}"
            nodes.add(
                MemoryGraphNode(
                    id = catId,
                    label = cat.label,
                    type = GraphNodeType.CATEGORY,
                    category = cat,
                )
            )
            edges.add(MemoryGraphEdge(fromId = coreId, toId = catId))
        }

        val tokenMap = HashMap<String, Set<String>>()
        for (item in items) {
            val nodeId = "mem_${item.id}"
            val shortLabel = item.content.trim().let {
                if (it.length <= 12) it else it.take(11) + "…"
            }
            nodes.add(
                MemoryGraphNode(
                    id = nodeId,
                    label = shortLabel,
                    type = GraphNodeType.MEMORY,
                    category = item.category,
                    memoryItem = item,
                )
            )
            edges.add(MemoryGraphEdge(fromId = "hub_${item.category.id}", toId = nodeId))

            val kwSet = (item.keywords.split(Regex("\\s+")) + tokenize(item.content))
                .map { it.trim().lowercase() }
                .filter { it.length >= 2 }
                .toSet()
            tokenMap[nodeId] = kwSet
        }

        // Cross-memory semantic links via shared keywords
        val memNodes = nodes.filter { it.type == GraphNodeType.MEMORY }
        for (i in memNodes.indices) {
            val a = memNodes[i]
            val tokensA = tokenMap[a.id].orEmpty()
            var linksForA = 0
            for (j in i + 1 until memNodes.size) {
                if (linksForA >= 2) break
                val b = memNodes[j]
                val tokensB = tokenMap[b.id].orEmpty()
                val shared = tokensA.intersect(tokensB).firstOrNull()
                if (shared != null) {
                    edges.add(
                        MemoryGraphEdge(
                            fromId = a.id,
                            toId = b.id,
                            isCrossLink = true,
                            relationLabel = shared,
                        )
                    )
                    linksForA++
                }
            }
        }

        return MemoryGraphData(nodes = nodes, edges = edges)
    }

    private fun MemoryItem.toContentValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("category", category.id)
        put("content", content)
        put("keywords", keywords)
        put("embedding", embedding?.let { encodeEmbedding(it) })
        put("source_session_id", sourceSessionId)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("access_count", accessCount)
    }

    private fun android.database.Cursor.toMemoryItem(): MemoryItem {
        val embStr = getString(getColumnIndexOrThrow("embedding"))
        return MemoryItem(
            id = getString(getColumnIndexOrThrow("id")),
            category = MemoryCategory.fromId(getString(getColumnIndexOrThrow("category"))),
            content = getString(getColumnIndexOrThrow("content")),
            keywords = getString(getColumnIndexOrThrow("keywords")) ?: "",
            embedding = embStr?.let { decodeEmbedding(it) },
            sourceSessionId = getString(getColumnIndexOrThrow("source_session_id")),
            createdAt = getLong(getColumnIndexOrThrow("created_at")),
            updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
            accessCount = getInt(getColumnIndexOrThrow("access_count")),
        )
    }

    companion object {
        private const val TAG = "StructuredMemoryStore"
        private const val DB_NAME = "minis_structured_memory.db"
        private const val DB_VERSION = 1
        private const val TABLE_MEMORIES = "memories"

        @Volatile
        private var instance: StructuredMemoryStore? = null

        fun getInstance(context: Context): StructuredMemoryStore =
            instance ?: synchronized(this) {
                instance ?: StructuredMemoryStore(context.applicationContext).also { instance = it }
            }

        /**
         * Tokenize mixed CJK + Latin text:
         * - ASCII words (length >= 2)
         * - CJK bigrams (2-char sliding window) + unigrams for short queries
         */
        internal fun tokenize(text: String): List<String> {
            val tokens = mutableListOf<String>()
            val asciiWord = StringBuilder()
            val cjkRun = StringBuilder()

            fun flushAscii() {
                if (asciiWord.length >= 2) {
                    tokens.add(asciiWord.toString().lowercase())
                }
                asciiWord.clear()
            }

            fun flushCjk() {
                val s = cjkRun.toString()
                if (s.length == 1) {
                    tokens.add(s)
                } else if (s.length >= 2) {
                    for (i in 0 until s.length - 1) {
                        tokens.add(s.substring(i, i + 2))
                    }
                    // Also include individual chars for short CJK fragments
                    if (s.length <= 4) {
                        for (ch in s) tokens.add(ch.toString())
                    }
                }
                cjkRun.clear()
            }

            for (ch in text) {
                when {
                    ch.isLetterOrDigit() && ch.code < 128 -> {
                        flushCjk()
                        asciiWord.append(ch)
                    }
                    Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.HAN -> {
                        flushAscii()
                        cjkRun.append(ch)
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

        internal fun extractSimpleKeywords(text: String): String =
            tokenize(text)
                .distinct()
                .filter { it.length >= 2 }
                .take(8)
                .joinToString(" ")

        private fun cosineSimilarity(a: FloatArray, b: FloatArray): Double {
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
            return if (denom > 1e-9) dot / denom else 0.0
        }

        private fun encodeEmbedding(vec: FloatArray): String {
            val arr = JSONArray()
            for (v in vec) arr.put(v.toDouble())
            return arr.toString()
        }

        private fun decodeEmbedding(raw: String): FloatArray? = runCatching {
            val arr = JSONArray(raw)
            FloatArray(arr.length()) { idx -> arr.getDouble(idx).toFloat() }
        }.getOrNull()
    }
}
