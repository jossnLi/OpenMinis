package com.openminis.app.tools

import android.content.Context
import com.openminis.app.data.kb.KnowledgeIngestion
import com.openminis.app.data.kb.KnowledgeStore
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.AgentToolParam
import org.json.JSONObject
import java.util.Locale

/**
 * Agent 知识库（RAG）工具定义与执行器：
 * - kb_list：列出知识库及文档列表
 * - kb_search：检索知识库切片并返回带页码/章节的引用溯源
 * - kb_read_around：读取命中切片的上下文相邻片段
 * - kb_upsert_note：将整理后的 Markdown 笔记写入指定知识库
 */
object KnowledgeTools {

    const val TOOL_KB_LIST = "kb_list"
    const val TOOL_KB_SEARCH = "kb_search"
    const val TOOL_KB_READ_AROUND = "kb_read_around"
    const val TOOL_KB_UPSERT_NOTE = "kb_upsert_note"

    fun kbListDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_KB_LIST,
        description = "List available local knowledge bases or inspect documents inside a specific knowledge base.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise 4-8 word summary shown to the user (e.g. '查看知识库列表'). Use the user's language."),
            "kb_id" to AgentToolParam("string", "Optional knowledge base ID. If omitted, lists all knowledge bases; if provided, lists documents inside that knowledge base."),
        ),
        required = listOf("tool_title"),
        propertyOrdering = listOf("tool_title", "kb_id"),
    )

    fun kbSearchDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_KB_SEARCH,
        description = "Search local knowledge bases for relevant document chunks using hybrid BM25 + semantic matching. Returns matching passages with source file name, location label (page/heading), doc_id, chunk_index, and relevance score.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise 4-8 word summary shown to the user (e.g. '检索知识库相关文档'). Use the user's language."),
            "query" to AgentToolParam("string", "The search query or keywords to look up in the knowledge base."),
            "kb_id" to AgentToolParam("string", "Optional knowledge base ID to restrict search. Omit to search bound/all knowledge bases."),
            "top_k" to AgentToolParam("integer", "Maximum number of chunks to return (1-10, default 5)."),
        ),
        required = listOf("tool_title", "query"),
        propertyOrdering = listOf("tool_title", "query", "kb_id", "top_k"),
    )

    fun kbReadAroundDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_KB_READ_AROUND,
        description = "Read adjacent chunks around a retrieved chunk (by doc_id and chunk_index) when more surrounding context is needed.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise summary shown to the user (e.g. '读取文档上下文片段')."),
            "doc_id" to AgentToolParam("string", "The document ID returned by kb_search."),
            "chunk_index" to AgentToolParam("integer", "The center chunk index returned by kb_search."),
            "radius" to AgentToolParam("integer", "Number of chunks before and after to read (default 1, max 3)."),
        ),
        required = listOf("tool_title", "doc_id", "chunk_index"),
        propertyOrdering = listOf("tool_title", "doc_id", "chunk_index", "radius"),
    )

    fun kbUpsertNoteDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_KB_UPSERT_NOTE,
        description = "Create or update a Markdown note inside a knowledge base and index it immediately. Only use when the user asks to save/archive notes into a knowledge base.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise summary shown to the user (e.g. '保存笔记到知识库')."),
            "kb_id" to AgentToolParam("string", "Target knowledge base ID (use kb_list first if unknown)."),
            "title" to AgentToolParam("string", "Document title (e.g. '架构决策记录.md')."),
            "content" to AgentToolParam("string", "Markdown content to store and index."),
            "folder_path" to AgentToolParam("string", "Optional folder path inside the knowledge base (default '/笔记')."),
        ),
        required = listOf("tool_title", "kb_id", "title", "content"),
        propertyOrdering = listOf("tool_title", "kb_id", "title", "content", "folder_path"),
    )

    fun executeKbList(context: Context, argsJson: String): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val toolTitle = obj.optString("tool_title", "查看知识库").ifBlank { "查看知识库" }
            val kbId = obj.optString("kb_id", "").trim()
            val store = KnowledgeStore.getInstance(context)

            if (kbId.isNotEmpty()) {
                val kb = store.getKnowledgeBase(kbId)
                    ?: return ToolExecutionResult("Error: Knowledge base not found: $kbId", false, toolTitle = toolTitle)
                val docs = store.listDocuments(kbId)
                val sb = StringBuilder()
                sb.append("知识库「${kb.name}」(id=${kb.id}) 共 ${docs.size} 份文档，${kb.chunkCount} 个切片：\n")
                if (docs.isEmpty()) {
                    sb.append("（暂无文档）")
                } else {
                    docs.forEach { d ->
                        sb.append("- [${d.fileExt.uppercase()}] ${d.folderPath}/${d.title} (doc_id=${d.id}, ${d.chunkCount} 块)\n")
                    }
                }
                ToolExecutionResult(sb.toString().trim(), true, toolTitle = toolTitle)
            } else {
                val kbs = store.listKnowledgeBases()
                if (kbs.isEmpty()) {
                    return ToolExecutionResult("当前还没有创建任何知识库。", true, toolTitle = toolTitle)
                }
                val sb = StringBuilder("可用知识库列表（共 ${kbs.size} 个）：\n")
                kbs.forEach { kb ->
                    sb.append("- ${kb.name} (id=${kb.id})：${kb.docCount} 份文档，${kb.chunkCount} 个切片，模式=${kb.embeddingModel}")
                    if (kb.description.isNotBlank()) sb.append("，简介：${kb.description}")
                    sb.append('\n')
                }
                ToolExecutionResult(sb.toString().trim(), true, toolTitle = toolTitle)
            }
        } catch (e: Exception) {
            ToolExecutionResult("Error executing kb_list: ${e.message}", false)
        }
    }

    fun executeKbSearch(
        context: Context,
        argsJson: String,
        defaultKbIds: List<String> = emptyList(),
    ): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val toolTitle = obj.optString("tool_title", "检索知识库").ifBlank { "检索知识库" }
            val query = obj.optString("query", "").trim()
            if (query.isEmpty()) {
                return ToolExecutionResult("Error: query is required", false, toolTitle = toolTitle)
            }
            val kbId = obj.optString("kb_id", "").trim()
            val topK = obj.optInt("top_k", 5).coerceIn(1, 10)
            val targetIds = when {
                kbId.isNotEmpty() -> listOf(kbId)
                defaultKbIds.isNotEmpty() -> defaultKbIds
                else -> null
            }

            val store = KnowledgeStore.getInstance(context)
            val hits = store.search(query = query, kbIds = targetIds, topK = topK)
            if (hits.isEmpty()) {
                return ToolExecutionResult("未在知识库中找到与「$query」相关的内容。", true, toolTitle = toolTitle)
            }

            val sb = StringBuilder("检索到 ${hits.size} 条相关切片（请优先基于以下引用来源作答并在末尾列出参考来源）：\n\n")
            hits.forEachIndexed { idx, hit ->
                val scoreText = String.format(Locale.US, "%.2f", hit.finalScore)
                sb.append("[${idx + 1}] 来源：${hit.kbName} / ${hit.chunk.docTitle}")
                if (hit.chunk.locationLabel.isNotBlank()) {
                    sb.append(" · ${hit.chunk.locationLabel}")
                }
                sb.append(" (得分 $scoreText | doc_id=${hit.chunk.docId} | chunk_index=${hit.chunk.chunkIndex})\n")
                sb.append(hit.chunk.content).append("\n\n")
            }
            val displayTitle = "已检索 · ${hits.first().kbName} (${hits.size} 条)"
            ToolExecutionResult(sb.toString().trim(), true, toolTitle = displayTitle)
        } catch (e: Exception) {
            ToolExecutionResult("Error executing kb_search: ${e.message}", false)
        }
    }

    fun executeKbReadAround(context: Context, argsJson: String): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val toolTitle = obj.optString("tool_title", "读取上下文切片").ifBlank { "读取上下文切片" }
            val docId = obj.optString("doc_id", "").trim()
            val centerIdx = obj.optInt("chunk_index", -1)
            val radius = obj.optInt("radius", 1).coerceIn(1, 3)
            if (docId.isEmpty() || centerIdx < 0) {
                return ToolExecutionResult("Error: doc_id and valid chunk_index are required", false, toolTitle = toolTitle)
            }
            val store = KnowledgeStore.getInstance(context)
            val chunks = store.getAdjacentChunks(docId, centerIdx, radius)
            if (chunks.isEmpty()) {
                return ToolExecutionResult("未找到对应文档切片。", false, toolTitle = toolTitle)
            }
            val sb = StringBuilder("文档「${chunks.first().docTitle}」上下文切片：\n\n")
            chunks.forEach { c ->
                sb.append("--- 切片 #${c.chunkIndex} (${c.locationLabel}) ---\n${c.content}\n\n")
            }
            ToolExecutionResult(sb.toString().trim(), true, toolTitle = toolTitle)
        } catch (e: Exception) {
            ToolExecutionResult("Error executing kb_read_around: ${e.message}", false)
        }
    }

    fun executeKbUpsertNote(context: Context, argsJson: String): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val toolTitle = obj.optString("tool_title", "保存知识库笔记").ifBlank { "保存知识库笔记" }
            val kbId = obj.optString("kb_id", "").trim()
            val title = obj.optString("title", "").trim()
            val content = obj.optString("content", "").trim()
            val folderPath = obj.optString("folder_path", "/笔记").ifBlank { "/笔记" }
            if (kbId.isEmpty() || title.isEmpty() || content.isEmpty()) {
                return ToolExecutionResult("Error: kb_id, title, and content are required", false, toolTitle = toolTitle)
            }
            val store = KnowledgeStore.getInstance(context)
            val doc = KnowledgeIngestion.upsertTextNote(store, kbId, title, content, folderPath)
                ?: return ToolExecutionResult("Error: Knowledge base not found or content empty", false, toolTitle = toolTitle)
            ToolExecutionResult(
                "已将「${doc.title}」保存并索引到知识库（共 ${doc.chunkCount} 个切片）。",
                true,
                toolTitle = toolTitle,
            )
        } catch (e: Exception) {
            ToolExecutionResult("Error executing kb_upsert_note: ${e.message}", false)
        }
    }
}
