package com.openminis.app.tools

import android.content.Context
import com.openminis.app.data.kb.KnowledgeIngestion
import com.openminis.app.data.kb.KnowledgeSettings
import com.openminis.app.data.kb.KnowledgeStore
import com.openminis.app.data.model.AgentToolDefinition
import com.openminis.app.data.model.AgentToolParam
import com.openminis.app.sandbox.PRootKernel
import org.json.JSONObject
import java.io.File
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
    const val TOOL_KB_MANAGE = "kb_manage"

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

    fun kbManageDefinition(): AgentToolDefinition = AgentToolDefinition(
        name = TOOL_KB_MANAGE,
        description = "Create, update, sync, or delete local knowledge bases and manage documents inside them (read full text, create/overwrite, partial edit, import local file, delete). " +
            "For destructive actions ('delete_kb', 'delete_doc'), ask the user for confirmation first and pass confirm=true only after approval.",
        parameters = mapOf(
            "tool_title" to AgentToolParam("string", "A concise 4-8 word summary shown to the user (e.g. '新建知识库' or '更新知识库文档'). Use the user's language."),
            "action" to AgentToolParam(
                "string",
                "Operation to perform.",
                enumValues = listOf(
                    "create_kb",
                    "update_kb",
                    "delete_kb",
                    "sync_kb",
                    "import_file",
                    "read_doc",
                    "upsert_doc",
                    "edit_doc",
                    "delete_doc",
                ),
            ),
            "kb_id" to AgentToolParam("string", "Knowledge base ID (required for update_kb, delete_kb, sync_kb, import_file, upsert_doc)."),
            "doc_id" to AgentToolParam("string", "Document ID (required for read_doc, edit_doc, delete_doc)."),
            "name" to AgentToolParam("string", "Knowledge base name (for create_kb / update_kb)."),
            "description" to AgentToolParam("string", "Knowledge base description (for create_kb / update_kb)."),
            "mount_path" to AgentToolParam("string", "Optional local folder path to bind/sync (for create_kb / update_kb)."),
            "chunk_size" to AgentToolParam("integer", "Chunk size in characters (200-2000, optional)."),
            "chunk_overlap" to AgentToolParam("integer", "Chunk overlap in characters (0-400, optional)."),
            "file_path" to AgentToolParam("string", "Local file path to import (for import_file, supports txt/md/pdf/docx/code)."),
            "title" to AgentToolParam("string", "Document title (for upsert_doc or renaming in edit_doc)."),
            "folder_path" to AgentToolParam("string", "Folder path inside knowledge base (default '/' or '/笔记')."),
            "content" to AgentToolParam("string", "Full document content (for upsert_doc / edit_doc overwrite)."),
            "mode" to AgentToolParam(
                "string",
                "Edit mode for edit_doc: 'replace', 'append', 'overwrite', or 'meta_only'.",
                enumValues = listOf("replace", "append", "overwrite", "meta_only"),
            ),
            "old_text" to AgentToolParam("string", "Exact text to replace (for edit_doc with mode='replace')."),
            "new_text" to AgentToolParam("string", "Replacement or appended text (for edit_doc)."),
            "confirm" to AgentToolParam("boolean", "Must be true for destructive actions (delete_kb, delete_doc) after user confirmation."),
        ),
        required = listOf("tool_title", "action"),
        propertyOrdering = listOf(
            "tool_title", "action", "kb_id", "doc_id", "name", "description", "mount_path",
            "chunk_size", "chunk_overlap", "file_path", "title", "folder_path", "content",
            "mode", "old_text", "new_text", "confirm",
        ),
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

    private fun resolveHostFile(context: Context, sessionId: String, rawPath: String): File {
        val trimmed = rawPath.trim()
        val resolved = PRootKernel.resolveSessionHostPath(sessionId, trimmed, context)
        return if (resolved != null && resolved.exists()) {
            resolved
        } else {
            val direct = File(trimmed)
            if (direct.exists()) direct else (resolved ?: direct)
        }
    }

    fun executeKbManage(context: Context, argsJson: String, sessionId: String = "default"): ToolExecutionResult {
        return try {
            val obj = JSONObject(argsJson)
            val action = obj.optString("action", "").trim().lowercase()
            val toolTitle = obj.optString("tool_title", "管理知识库").ifBlank { "管理知识库" }
            val store = KnowledgeStore.getInstance(context)

            when (action) {
                "create_kb" -> {
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) {
                        return ToolExecutionResult("Error: name is required for create_kb", false, toolTitle = toolTitle)
                    }
                    val desc = obj.optString("description", "").trim()
                    val mountPath = obj.optString("mount_path", "").trim().ifEmpty { null }
                    val chunkSize = if (obj.has("chunk_size")) obj.optInt("chunk_size") else KnowledgeSettings.getDefaultChunkSize(context)
                    val overlap = if (obj.has("chunk_overlap")) obj.optInt("chunk_overlap") else KnowledgeSettings.getDefaultChunkOverlap(context)
                    val created = store.createKnowledgeBase(
                        name = name,
                        description = desc,
                        chunkSize = chunkSize,
                        chunkOverlap = overlap,
                        boundMountPath = mountPath,
                    )
                    var syncMsg = ""
                    if (mountPath != null) {
                        val hostDir = resolveHostFile(context, sessionId, mountPath)
                        val res = KnowledgeIngestion.syncMountFolderBlocking(store, created.id, hostDir)
                        syncMsg = "，已同步导入 ${res.importedCount} 份文档"
                        if (res.failedFiles.isNotEmpty()) {
                            syncMsg += "（${res.failedFiles.joinToString("; ")}）"
                        }
                    }
                    ToolExecutionResult(
                        "已创建知识库「${created.name}」(kb_id=${created.id})$syncMsg。",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "update_kb" -> {
                    val kbId = obj.optString("kb_id", "").trim()
                    val existing = store.getKnowledgeBase(kbId)
                        ?: return ToolExecutionResult("Error: Knowledge base not found: $kbId", false, toolTitle = toolTitle)
                    val name = if (obj.has("name")) obj.optString("name").trim() else null
                    val desc = if (obj.has("description")) obj.optString("description").trim() else null
                    val hasMount = obj.has("mount_path")
                    val mountPath = if (hasMount) obj.optString("mount_path", "").trim() else null
                    val chunkSize = if (obj.has("chunk_size")) obj.optInt("chunk_size") else null
                    val overlap = if (obj.has("chunk_overlap")) obj.optInt("chunk_overlap") else null
                    store.updateKnowledgeBase(
                        kbId = kbId,
                        name = name,
                        description = desc,
                        boundMountPath = mountPath?.ifEmpty { null },
                        clearMountPath = hasMount && mountPath.isNullOrEmpty(),
                        chunkSize = chunkSize,
                        chunkOverlap = overlap,
                    )
                    val updated = store.getKnowledgeBase(kbId) ?: existing
                    ToolExecutionResult(
                        "已更新知识库「${updated.name}」(kb_id=${updated.id}, chunk=${updated.chunkSize}/${updated.chunkOverlap})。",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "delete_kb" -> {
                    val kbId = obj.optString("kb_id", "").trim()
                    val existing = store.getKnowledgeBase(kbId)
                        ?: return ToolExecutionResult("Error: Knowledge base not found: $kbId", false, toolTitle = toolTitle)
                    if (!obj.optBoolean("confirm", false)) {
                        return ToolExecutionResult(
                            "Safety check: Deleting knowledge base「${existing.name}」(${existing.docCount} docs, ${existing.chunkCount} chunks) requires explicit user confirmation. Ask the user first, then call kb_manage(action='delete_kb', kb_id='$kbId', confirm=true).",
                            false,
                            toolTitle = toolTitle,
                        )
                    }
                    store.deleteKnowledgeBase(kbId)
                    ToolExecutionResult("已删除知识库「${existing.name}」及其全部索引。", true, toolTitle = toolTitle)
                }

                "sync_kb" -> {
                    val kbId = obj.optString("kb_id", "").trim()
                    val kb = store.getKnowledgeBase(kbId)
                        ?: return ToolExecutionResult("Error: Knowledge base not found: $kbId", false, toolTitle = toolTitle)
                    val mountPath = kb.boundMountPath
                    if (mountPath.isNullOrBlank()) {
                        return ToolExecutionResult("Error: 知识库「${kb.name}」未绑定本地目录，请先用 update_kb 设置 mount_path。", false, toolTitle = toolTitle)
                    }
                    val hostDir = resolveHostFile(context, sessionId, mountPath)
                    val res = KnowledgeIngestion.syncMountFolderBlocking(store, kbId, hostDir)
                    val msg = buildString {
                        append("同步知识库「${kb.name}」完成：新增/更新 ${res.importedCount} 份，未变更 ${res.skippedCount} 份")
                        if (res.failedFiles.isNotEmpty()) {
                            append("，失败 ${res.failedFiles.size} 份（${res.failedFiles.joinToString("; ")}）")
                        }
                    }
                    ToolExecutionResult(msg, true, toolTitle = toolTitle)
                }

                "import_file" -> {
                    val kbId = obj.optString("kb_id", "").trim()
                    val filePath = obj.optString("file_path", "").trim()
                    val folderPath = obj.optString("folder_path", "/").ifBlank { "/" }
                    if (kbId.isEmpty() || filePath.isEmpty()) {
                        return ToolExecutionResult("Error: kb_id and file_path are required", false, toolTitle = toolTitle)
                    }
                    val hostFile = resolveHostFile(context, sessionId, filePath)
                    val doc = KnowledgeIngestion.importLocalFile(store, kbId, hostFile, folderPath)
                    ToolExecutionResult(
                        "已导入文档「${doc.title}」(doc_id=${doc.id}, ${doc.chunkCount} 个切片)。",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "read_doc" -> {
                    val docId = obj.optString("doc_id", "").trim()
                    val doc = store.getDocument(docId)
                        ?: return ToolExecutionResult("Error: Document not found: $docId", false, toolTitle = toolTitle)
                    val fullText = store.getDocumentFullText(docId)
                    ToolExecutionResult(
                        "文档「${doc.title}」(doc_id=${doc.id}, 目录=${doc.folderPath}, ${doc.chunkCount} 块)：\n\n$fullText",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "upsert_doc" -> {
                    val kbId = obj.optString("kb_id", "").trim()
                    val title = obj.optString("title", "").trim()
                    val content = obj.optString("content", "").trim()
                    val folderPath = obj.optString("folder_path", "/笔记").ifBlank { "/笔记" }
                    if (kbId.isEmpty() || title.isEmpty() || content.isEmpty()) {
                        return ToolExecutionResult("Error: kb_id, title, and content are required", false, toolTitle = toolTitle)
                    }
                    val doc = KnowledgeIngestion.upsertTextNote(store, kbId, title, content, folderPath)
                        ?: return ToolExecutionResult("Error: Knowledge base not found or content empty", false, toolTitle = toolTitle)
                    ToolExecutionResult(
                        "已保存并索引文档「${doc.title}」(doc_id=${doc.id}, ${doc.chunkCount} 个切片)。",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "edit_doc" -> {
                    val docId = obj.optString("doc_id", "").trim()
                    val mode = obj.optString("mode", "replace").trim()
                    val oldText = if (obj.has("old_text")) obj.optString("old_text") else null
                    val newText = if (obj.has("new_text")) obj.optString("new_text") else obj.optString("content", "")
                    val newTitle = if (obj.has("title")) obj.optString("title") else null
                    val newFolder = if (obj.has("folder_path")) obj.optString("folder_path") else null
                    if (docId.isEmpty()) {
                        return ToolExecutionResult("Error: doc_id is required", false, toolTitle = toolTitle)
                    }
                    val updated = KnowledgeIngestion.editDocumentContent(
                        store = store,
                        docId = docId,
                        mode = mode,
                        oldText = oldText,
                        newText = newText,
                        newTitle = newTitle,
                        newFolderPath = newFolder,
                    )
                    ToolExecutionResult(
                        "已更新文档「${updated.title}」(doc_id=${updated.id}, 重建为 ${updated.chunkCount} 个切片)。",
                        true,
                        toolTitle = toolTitle,
                    )
                }

                "delete_doc" -> {
                    val docId = obj.optString("doc_id", "").trim()
                    val existing = store.getDocument(docId)
                        ?: return ToolExecutionResult("Error: Document not found: $docId", false, toolTitle = toolTitle)
                    if (!obj.optBoolean("confirm", false)) {
                        return ToolExecutionResult(
                            "Safety check: Deleting document「${existing.title}」(${existing.chunkCount} chunks) requires explicit user confirmation. Ask the user first, then call kb_manage(action='delete_doc', doc_id='$docId', confirm=true).",
                            false,
                            toolTitle = toolTitle,
                        )
                    }
                    store.deleteDocument(docId)
                    ToolExecutionResult("已从知识库删除文档「${existing.title}」。", true, toolTitle = toolTitle)
                }

                else -> ToolExecutionResult("Error: Unknown kb_manage action '$action'", false, toolTitle = toolTitle)
            }
        } catch (e: Exception) {
            ToolExecutionResult("Error executing kb_manage: ${e.message}", false)
        }
    }
}
