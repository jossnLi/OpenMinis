package com.openminis.app.data.memory

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import org.json.JSONArray
import java.io.File
import java.util.UUID
import kotlin.math.exp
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

enum class GraphNodeType { CORE, CATEGORY, ENTITY, MEMORY }

data class MemoryEntity(
    val id: String,
    val name: String,
    val entityType: String = "CONCEPT",
    val mentionCount: Int = 1,
)

data class MemoryRelationTriple(
    val id: String,
    val sourceEntityId: String,
    val sourceName: String,
    val relation: String,
    val targetEntityId: String,
    val targetName: String,
    val memoryId: String,
    val weight: Float = 1.0f,
)

data class EntityRelationInput(
    val source: String,
    val relation: String,
    val target: String,
    val sourceType: String = "CONCEPT",
    val targetType: String = "CONCEPT",
)

data class MemoryGraphNode(
    val id: String,
    val label: String,
    val type: GraphNodeType,
    val category: MemoryCategory?,
    val memoryItem: MemoryItem? = null,
    val entityInfo: MemoryEntity? = null,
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
    val entityCount: Int = 0,
    val relationCount: Int = 0,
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
        createGraphTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createGraphTables(db)
        }
    }

    private fun createGraphTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ENTITIES (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                normalized_name TEXT NOT NULL UNIQUE,
                entity_type TEXT NOT NULL DEFAULT 'CONCEPT',
                mention_count INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_RELATIONS (
                id TEXT PRIMARY KEY,
                source_entity_id TEXT NOT NULL,
                relation TEXT NOT NULL,
                target_entity_id TEXT NOT NULL,
                memory_id TEXT NOT NULL,
                weight REAL NOT NULL DEFAULT 1.0,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rel_memory ON $TABLE_RELATIONS(memory_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rel_src ON $TABLE_RELATIONS(source_entity_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_rel_tgt ON $TABLE_RELATIONS(target_entity_id)")
    }

    @Synchronized
    fun addMemory(
        category: MemoryCategory,
        content: String,
        keywords: String = "",
        embedding: FloatArray? = null,
        sourceSessionId: String? = null,
        deduplicate: Boolean = false,
        relations: List<EntityRelationInput> = emptyList(),
    ): MemoryItem {
        val cleanContent = content.trim()
        require(cleanContent.isNotEmpty()) { "Memory content must not be empty" }
        val cleanKeywords = keywords.trim().ifBlank { extractSimpleKeywords(cleanContent) }
        val now = System.currentTimeMillis()
        val db = writableDatabase

        if (deduplicate) {
            val duplicate = findNearDuplicateLocked(db, category, cleanContent)
            if (duplicate != null) {
                val mergedContent = if (cleanContent.length >= duplicate.content.length) cleanContent else duplicate.content
                val mergedKeywords = mergeKeywords(duplicate.keywords, cleanKeywords)
                val values = ContentValues().apply {
                    put("content", mergedContent)
                    put("keywords", mergedKeywords)
                    if (embedding != null) put("embedding", encodeEmbedding(embedding))
                    put("updated_at", now)
                    put("access_count", duplicate.accessCount + 1)
                }
                db.update(TABLE_MEMORIES, values, "id = ?", arrayOf(duplicate.id))
                val triplesToStore = relations.ifEmpty {
                    extractHeuristicTriples(category, mergedContent, mergedKeywords)
                }
                if (triplesToStore.isNotEmpty()) {
                    upsertRelationsLocked(db, duplicate.id, triplesToStore)
                }
                return duplicate.copy(
                    content = mergedContent,
                    keywords = mergedKeywords,
                    embedding = embedding ?: duplicate.embedding,
                    updatedAt = now,
                    accessCount = duplicate.accessCount + 1,
                )
            }
        }

        val item = MemoryItem(
            id = UUID.randomUUID().toString().take(12),
            category = category,
            content = cleanContent,
            keywords = cleanKeywords,
            embedding = embedding,
            sourceSessionId = sourceSessionId,
            createdAt = now,
            updatedAt = now,
            accessCount = 0,
        )
        db.insertOrThrow(TABLE_MEMORIES, null, item.toContentValues())
        val triplesToStore = relations.ifEmpty {
            extractHeuristicTriples(category, cleanContent, cleanKeywords)
        }
        if (triplesToStore.isNotEmpty()) {
            upsertRelationsLocked(db, item.id, triplesToStore)
        }
        return item
    }

    @Synchronized
    fun updateMemory(
        id: String,
        category: MemoryCategory? = null,
        content: String,
        keywords: String? = null,
        embedding: FloatArray? = null,
        relations: List<EntityRelationInput>? = null,
    ): Boolean {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return false
        val existing = getById(id) ?: return false
        val targetCat = category ?: existing.category
        val mergedKw = (keywords ?: existing.keywords).trim()
        val values = ContentValues().apply {
            put("category", targetCat.id)
            put("content", cleanContent)
            put("keywords", mergedKw)
            if (embedding != null) {
                put("embedding", encodeEmbedding(embedding))
            }
            put("updated_at", System.currentTimeMillis())
        }
        val db = writableDatabase
        val updated = db.update(TABLE_MEMORIES, values, "id = ?", arrayOf(id)) > 0
        if (updated) {
            val triples = relations ?: extractHeuristicTriples(targetCat, cleanContent, mergedKw)
            if (triples.isNotEmpty()) {
                deleteRelationsForMemoryLocked(db, id)
                upsertRelationsLocked(db, id, triples)
            }
        }
        return updated
    }

    @Synchronized
    fun deleteMemory(id: String): Boolean {
        val db = writableDatabase
        deleteRelationsForMemoryLocked(db, id)
        return db.delete(TABLE_MEMORIES, "id = ?", arrayOf(id)) > 0
    }

    @Synchronized
    fun clearAll(): Int {
        val db = writableDatabase
        db.delete(TABLE_RELATIONS, null, null)
        db.delete(TABLE_ENTITIES, null, null)
        return db.delete(TABLE_MEMORIES, null, null)
    }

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

            if (baseScore <= 0.03) continue

            // Hierarchical temporal decay: preferences stay fresh longest, transient facts decay faster
            val halfLifeDays = when (item.category) {
                MemoryCategory.PREFERENCE -> 180.0
                MemoryCategory.PROJECT -> 60.0
                MemoryCategory.ENV -> 45.0
                MemoryCategory.FACT -> 30.0
            }
            val ageDays = ((now - item.updatedAt).coerceAtLeast(0L) / 86_400_000.0)
            val recencyBoost = 0.08 * exp(-ageDays / halfLifeDays)
            val freqBoost = (ln(1.0 + item.accessCount.coerceAtMost(50)) / ln(51.0)) * 0.06

            scored.add(MemorySearchResult(item, baseScore + recencyBoost + freqBoost))
        }

        // 1-hop graph spreading activation: pull in memories sharing entities with query/seeds
        val graphBoostMap = computeSpreadingActivation(cleanQuery, qTokens, scored)
        if (graphBoostMap.isNotEmpty()) {
            val scoreById = scored.associateBy { it.item.id }.toMutableMap()
            val allById = all.associateBy { it.id }
            for ((memId, boost) in graphBoostMap) {
                val existing = scoreById[memId]
                if (existing != null) {
                    scoreById[memId] = existing.copy(score = existing.score + boost)
                } else if (boost >= 0.08) {
                    allById[memId]?.let { candidate ->
                        scoreById[memId] = MemorySearchResult(candidate, boost)
                    }
                }
            }
            return scoreById.values.sortedByDescending { it.score }.take(limit)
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
                    deduplicate = true,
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
     * persisted knowledge entities, individual memory nodes, and relation triples.
     */
    fun buildMemoryGraph(
        categoryFilter: MemoryCategory? = null,
        maxMemoryNodes: Int = 36,
    ): MemoryGraphData {
        val items = listAll(category = categoryFilter, limit = maxMemoryNodes)
        val itemIds = items.map { it.id }.toSet()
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

        // Inject persisted knowledge-graph entities & relation triples
        val entities = listEntities(limit = 40).associateBy { it.id }
        val triples = listRelations(limit = 120).filter { it.memoryId in itemIds }
        val activeEntityCounts = HashMap<String, Int>()
        for (t in triples) {
            activeEntityCounts[t.sourceEntityId] = (activeEntityCounts[t.sourceEntityId] ?: 0) + 1
            activeEntityCounts[t.targetEntityId] = (activeEntityCounts[t.targetEntityId] ?: 0) + 1
        }
        val selectedEntityIds = activeEntityCounts.entries
            .sortedByDescending { it.value }
            .take(12)
            .map { it.key }
            .toSet()

        val addedEntityNodes = HashSet<String>()
        for (eid in selectedEntityIds) {
            val entity = entities[eid] ?: continue
            val eNodeId = "ent_$eid"
            addedEntityNodes.add(eNodeId)
            nodes.add(
                MemoryGraphNode(
                    id = eNodeId,
                    label = if (entity.name.length <= 10) entity.name else entity.name.take(9) + "…",
                    type = GraphNodeType.ENTITY,
                    category = null,
                    entityInfo = entity,
                )
            )
        }

        val addedEdgeKeys = HashSet<String>()
        var relationCount = 0
        for (triple in triples) {
            val sNodeId = "ent_${triple.sourceEntityId}"
            val tNodeId = "ent_${triple.targetEntityId}"
            val memNodeId = "mem_${triple.memoryId}"

            if (sNodeId in addedEntityNodes && tNodeId in addedEntityNodes && sNodeId != tNodeId) {
                val key = "$sNodeId|$tNodeId|${triple.relation}"
                if (addedEdgeKeys.add(key)) {
                    edges.add(
                        MemoryGraphEdge(
                            fromId = sNodeId,
                            toId = tNodeId,
                            isCrossLink = true,
                            relationLabel = triple.relation,
                        )
                    )
                    relationCount++
                }
            }
            if (sNodeId in addedEntityNodes) {
                val key = "$memNodeId|$sNodeId"
                if (addedEdgeKeys.add(key)) {
                    edges.add(
                        MemoryGraphEdge(
                            fromId = memNodeId,
                            toId = sNodeId,
                            isCrossLink = true,
                            relationLabel = null,
                        )
                    )
                }
            }
            if (tNodeId in addedEntityNodes && tNodeId != sNodeId) {
                val key = "$memNodeId|$tNodeId"
                if (addedEdgeKeys.add(key)) {
                    edges.add(
                        MemoryGraphEdge(
                            fromId = memNodeId,
                            toId = tNodeId,
                            isCrossLink = true,
                            relationLabel = triple.relation,
                        )
                    )
                    relationCount++
                }
            }
        }

        // Fallback cross-memory semantic links via shared keywords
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

        return MemoryGraphData(
            nodes = nodes,
            edges = edges,
            entityCount = addedEntityNodes.size,
            relationCount = relationCount,
        )
    }

    @Synchronized
    fun upsertRelations(memoryId: String, triples: List<EntityRelationInput>) {
        if (triples.isEmpty()) return
        upsertRelationsLocked(writableDatabase, memoryId, triples)
    }

    @Synchronized
    fun listEntities(limit: Int = 100): List<MemoryEntity> {
        val list = mutableListOf<MemoryEntity>()
        readableDatabase.query(
            TABLE_ENTITIES,
            null,
            null,
            null,
            null,
            null,
            "mention_count DESC, updated_at DESC",
            limit.toString(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(
                    MemoryEntity(
                        id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        entityType = cursor.getString(cursor.getColumnIndexOrThrow("entity_type")),
                        mentionCount = cursor.getInt(cursor.getColumnIndexOrThrow("mention_count")),
                    )
                )
            }
        }
        return list
    }

    @Synchronized
    fun listRelations(limit: Int = 200): List<MemoryRelationTriple> {
        val sql = """
            SELECT r.id, r.source_entity_id, s.name AS src_name, r.relation,
                   r.target_entity_id, t.name AS tgt_name, r.memory_id, r.weight
            FROM $TABLE_RELATIONS r
            JOIN $TABLE_ENTITIES s ON r.source_entity_id = s.id
            JOIN $TABLE_ENTITIES t ON r.target_entity_id = t.id
            ORDER BY r.created_at DESC
            LIMIT ?
        """.trimIndent()
        val list = mutableListOf<MemoryRelationTriple>()
        readableDatabase.rawQuery(sql, arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) {
                list.add(
                    MemoryRelationTriple(
                        id = c.getString(0),
                        sourceEntityId = c.getString(1),
                        sourceName = c.getString(2),
                        relation = c.getString(3),
                        targetEntityId = c.getString(4),
                        targetName = c.getString(5),
                        memoryId = c.getString(6),
                        weight = c.getFloat(7),
                    )
                )
            }
        }
        return list
    }

    private fun computeSpreadingActivation(
        query: String,
        queryTokens: List<String>,
        seedResults: List<MemorySearchResult>,
    ): Map<String, Double> {
        val triples = listRelations(limit = 300)
        if (triples.isEmpty()) return emptyMap()

        val lowerQ = query.lowercase()
        val seedMemIds = seedResults.sortedByDescending { it.score }.take(4).map { it.item.id }.toSet()
        val activatedEntityWeights = HashMap<String, Double>()

        // Activate entities matching the query text directly
        for (triple in triples) {
            val sLower = triple.sourceName.lowercase()
            val tLower = triple.targetName.lowercase()
            if (lowerQ.contains(sLower) || queryTokens.any { sLower.contains(it) }) {
                activatedEntityWeights[triple.sourceEntityId] = maxOf(
                    activatedEntityWeights[triple.sourceEntityId] ?: 0.0,
                    0.85,
                )
            }
            if (lowerQ.contains(tLower) || queryTokens.any { tLower.contains(it) }) {
                activatedEntityWeights[triple.targetEntityId] = maxOf(
                    activatedEntityWeights[triple.targetEntityId] ?: 0.0,
                    0.85,
                )
            }
            if (triple.memoryId in seedMemIds) {
                activatedEntityWeights[triple.sourceEntityId] = maxOf(
                    activatedEntityWeights[triple.sourceEntityId] ?: 0.0,
                    0.55,
                )
                activatedEntityWeights[triple.targetEntityId] = maxOf(
                    activatedEntityWeights[triple.targetEntityId] ?: 0.0,
                    0.55,
                )
            }
        }
        if (activatedEntityWeights.isEmpty()) return emptyMap()

        // 1-hop entity-to-entity neighbor propagation
        val neighborWeights = HashMap(activatedEntityWeights)
        for (triple in triples) {
            val sw = activatedEntityWeights[triple.sourceEntityId]
            val tw = activatedEntityWeights[triple.targetEntityId]
            if (sw != null && sw > 0.0) {
                val prop = sw * 0.65
                neighborWeights[triple.targetEntityId] = maxOf(neighborWeights[triple.targetEntityId] ?: 0.0, prop)
            }
            if (tw != null && tw > 0.0) {
                val prop = tw * 0.65
                neighborWeights[triple.sourceEntityId] = maxOf(neighborWeights[triple.sourceEntityId] ?: 0.0, prop)
            }
        }

        val memBoosts = HashMap<String, Double>()
        for (triple in triples) {
            val weight = maxOf(
                neighborWeights[triple.sourceEntityId] ?: 0.0,
                neighborWeights[triple.targetEntityId] ?: 0.0,
            )
            if (weight > 0.0) {
                val contribution = (weight * 0.14).coerceAtMost(0.22)
                memBoosts[triple.memoryId] = ((memBoosts[triple.memoryId] ?: 0.0) + contribution).coerceAtMost(0.22)
            }
        }
        return memBoosts
    }

    private fun findNearDuplicateLocked(
        db: SQLiteDatabase,
        category: MemoryCategory,
        content: String,
    ): MemoryItem? {
        val candidates = mutableListOf<MemoryItem>()
        db.query(
            TABLE_MEMORIES,
            null,
            "category = ?",
            arrayOf(category.id),
            null,
            null,
            "updated_at DESC",
            "80",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                candidates.add(cursor.toMemoryItem())
            }
        }
        val cleanLower = content.lowercase()
        val newTokens = tokenize(content).toSet()
        for (item in candidates) {
            val oldLower = item.content.lowercase()
            if (oldLower == cleanLower) return item
            if ((oldLower.contains(cleanLower) || cleanLower.contains(oldLower)) &&
                kotlin.math.abs(oldLower.length - cleanLower.length) <= 12
            ) {
                return item
            }
            val oldTokens = tokenize(item.content).toSet()
            if (newTokens.isNotEmpty() && oldTokens.isNotEmpty()) {
                val inter = newTokens.intersect(oldTokens).size.toDouble()
                val union = newTokens.union(oldTokens).size.toDouble()
                if (union > 0.0 && inter / union >= 0.72) {
                    return item
                }
            }
        }
        return null
    }

    private fun mergeKeywords(oldKw: String, newKw: String): String =
        (oldKw.split(Regex("\\s+")) + newKw.split(Regex("\\s+")))
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(12)
            .joinToString(" ")

    private fun upsertRelationsLocked(
        db: SQLiteDatabase,
        memoryId: String,
        triples: List<EntityRelationInput>,
    ) {
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            for (triple in triples.take(6)) {
                val srcName = triple.source.trim().take(36)
                val rel = triple.relation.trim().take(20)
                val tgtName = triple.target.trim().take(36)
                if (srcName.length < 2 || tgtName.length < 2 || rel.isEmpty()) continue
                val srcId = ensureEntityLocked(db, srcName, triple.sourceType, now)
                val tgtId = ensureEntityLocked(db, tgtName, triple.targetType, now)
                db.insert(
                    TABLE_RELATIONS,
                    null,
                    ContentValues().apply {
                        put("id", UUID.randomUUID().toString().take(12))
                        put("source_entity_id", srcId)
                        put("relation", rel)
                        put("target_entity_id", tgtId)
                        put("memory_id", memoryId)
                        put("weight", 1.0f)
                        put("created_at", now)
                    },
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun ensureEntityLocked(
        db: SQLiteDatabase,
        name: String,
        entityType: String,
        now: Long,
    ): String {
        val norm = name.lowercase().replace(Regex("\\s+"), " ")
        db.query(
            TABLE_ENTITIES,
            arrayOf("id", "mention_count"),
            "normalized_name = ?",
            arrayOf(norm),
            null,
            null,
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getString(0)
                val mentions = cursor.getInt(1)
                db.update(
                    TABLE_ENTITIES,
                    ContentValues().apply {
                        put("mention_count", mentions + 1)
                        put("updated_at", now)
                    },
                    "id = ?",
                    arrayOf(id),
                )
                return id
            }
        }
        val newId = UUID.randomUUID().toString().take(12)
        db.insert(
            TABLE_ENTITIES,
            null,
            ContentValues().apply {
                put("id", newId)
                put("name", name)
                put("normalized_name", norm)
                put("entity_type", entityType.ifBlank { "CONCEPT" })
                put("mention_count", 1)
                put("created_at", now)
                put("updated_at", now)
            },
        )
        return newId
    }

    private fun deleteRelationsForMemoryLocked(db: SQLiteDatabase, memoryId: String) {
        val affectedEntityIds = HashSet<String>()
        db.query(
            TABLE_RELATIONS,
            arrayOf("source_entity_id", "target_entity_id"),
            "memory_id = ?",
            arrayOf(memoryId),
            null,
            null,
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                affectedEntityIds.add(cursor.getString(0))
                affectedEntityIds.add(cursor.getString(1))
            }
        }
        db.delete(TABLE_RELATIONS, "memory_id = ?", arrayOf(memoryId))
        for (eid in affectedEntityIds) {
            db.rawQuery(
                "SELECT COUNT(*) FROM $TABLE_RELATIONS WHERE source_entity_id = ? OR target_entity_id = ?",
                arrayOf(eid, eid),
            ).use { c ->
                val count = if (c.moveToFirst()) c.getInt(0) else 0
                if (count == 0) {
                    db.delete(TABLE_ENTITIES, "id = ?", arrayOf(eid))
                } else {
                    db.update(
                        TABLE_ENTITIES,
                        ContentValues().apply { put("mention_count", count) },
                        "id = ?",
                        arrayOf(eid),
                    )
                }
            }
        }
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
        private const val DB_VERSION = 2
        private const val TABLE_MEMORIES = "memories"
        private const val TABLE_ENTITIES = "memory_entities"
        private const val TABLE_RELATIONS = "memory_relations"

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

        /**
         * Lightweight heuristic entity-relation extraction when structured triples are not explicitly provided.
         */
        internal fun extractHeuristicTriples(
            category: MemoryCategory,
            content: String,
            keywords: String,
        ): List<EntityRelationInput> {
            val result = mutableListOf<EntityRelationInput>()
            val clean = content.trim()
            val prefMatch = Regex("""(?:偏好|喜欢|习惯|倾向|常用)\s*([A-Za-z0-9\u4e00-\u9fa5_+#.\-]{2,20})""").find(clean)
            if (prefMatch != null) {
                result.add(EntityRelationInput("用户", "偏好", prefMatch.groupValues[1], "PERSON", "CONCEPT"))
            }
            val useMatch = Regex("""(?:使用|采用|基于|运行于|运行在|部署在|框架为)\s*([A-Za-z0-9\u4e00-\u9fa5_+#.\-]{2,24})""").find(clean)
            if (useMatch != null) {
                val subj = if (category == MemoryCategory.PROJECT) "当前项目" else "运行环境"
                result.add(EntityRelationInput(subj, "使用", useMatch.groupValues[1], "CONTEXT", "TECH"))
            }
            val namedEntities = Regex("""[A-Z][A-Za-z0-9._\-]{1,22}""").findAll(clean)
                .map { it.value.trim('.', ',', ';', ':') }
                .filter { it.length >= 2 && it.lowercase() !in setOf("the", "and", "for", "with", "this", "that") }
                .distinct()
                .take(3)
                .toList()
            if (result.isEmpty() && namedEntities.isNotEmpty()) {
                val subj = when (category) {
                    MemoryCategory.PREFERENCE -> "用户"
                    MemoryCategory.PROJECT -> "当前项目"
                    MemoryCategory.ENV -> "设备环境"
                    MemoryCategory.FACT -> "事实记录"
                }
                for (ent in namedEntities) {
                    result.add(EntityRelationInput(subj, category.label, ent, "HUB", "TECH"))
                }
            }
            if (result.isEmpty()) {
                val firstKw = keywords.split(Regex("\\s+")).firstOrNull { it.length >= 2 }
                if (firstKw != null) {
                    result.add(EntityRelationInput(category.label, "关联", firstKw, "HUB", "CONCEPT"))
                }
            }
            return result.take(4)
        }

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
