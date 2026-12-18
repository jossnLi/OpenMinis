package com.openminis.app.ui.kb

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.kb.KnowledgeBase
import com.openminis.app.data.kb.KnowledgeChunk
import com.openminis.app.data.kb.KnowledgeDocument
import com.openminis.app.data.kb.KnowledgeIngestion
import com.openminis.app.data.kb.KnowledgeSearchHit
import com.openminis.app.data.kb.KnowledgeSettings
import com.openminis.app.data.kb.KnowledgeStore
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsScaffold
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsSwitchRow
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * 知识库管理中心主页面（严格复用 SettingsScaffold / SettingsSection / SettingsRow 原生样式）。
 */
@Composable
fun KnowledgeBaseListScreen(
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { KnowledgeStore.getInstance(context) }

    var knowledgeBases by remember { mutableStateOf(store.listKnowledgeBases()) }
    var chunkSize by remember { mutableIntStateOf(KnowledgeSettings.getDefaultChunkSize(context)) }
    var chunkOverlap by remember { mutableIntStateOf(KnowledgeSettings.getDefaultChunkOverlap(context)) }
    var autoInject by remember { mutableStateOf(KnowledgeSettings.isAutoInjectEnabled(context)) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showGlobalRecallDialog by remember { mutableStateOf(false) }
    var showChunkPresetDialog by remember { mutableStateOf(false) }
    var pendingImportKbId by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun reload() {
        knowledgeBases = store.listKnowledgeBases()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        val kbId = pendingImportKbId ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val res = KnowledgeIngestion.importUris(context, store, kbId, uris)
            isBusy = false
            reload()
            val msg = buildString {
                append("已导入 ${res.importedCount} 份文档")
                if (res.skippedCount > 0) append("，跳过 ${res.skippedCount} 份")
                if (res.failedFiles.isNotEmpty()) append("，失败 ${res.failedFiles.size} 份")
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val totalDocs = knowledgeBases.sumOf { it.docCount }
    val totalChunks = knowledgeBases.sumOf { it.chunkCount }

    SettingsScaffold(
        title = "知识库",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showCreateDialog = true }) {
                Icon(AppIcons.Add, contentDescription = "新建知识库")
            }
        },
    ) {
        if (isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text(
                    text = "正在解析并建立知识索引...",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. 端侧引擎概览
        SettingsSection(
            header = "端侧引擎",
            footer = "采用 BM25 关键词 + 中文双字 Bigram 分词检索，支持 PDF、DOCX、Markdown 与挂载目录同步。",
        ) {
            SettingsRow(
                title = "混合检索引擎",
                subtitle = "${knowledgeBases.size} 个知识库 · $totalDocs 份文档 · $totalChunks 个切片",
                icon = AppIcons.Search,
                onClick = { showGlobalRecallDialog = true },
                trailing = {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    ) {
                        Text(
                            text = "召回测试",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                },
                showDivider = false,
            )
        }

        // 2. 我的知识库列表
        SettingsSection(header = "我的知识库") {
            if (knowledgeBases.isEmpty()) {
                SettingsRow(
                    title = "新建知识库",
                    subtitle = "导入 PDF、DOCX、Markdown 或绑定挂载目录",
                    icon = AppIcons.Add,
                    iconColor = MaterialTheme.colorScheme.primary,
                    onClick = { showCreateDialog = true },
                    showDivider = false,
                )
            } else {
                knowledgeBases.forEachIndexed { idx, kb ->
                    val isMounted = !kb.boundMountPath.isNullOrBlank()
                    val subText = if (isMounted) {
                        "${kb.docCount} 份文档 · ${kb.chunkCount} 切片 · 挂载同步"
                    } else {
                        "${kb.docCount} 份文档 · ${kb.chunkCount} 切片 · ${kb.embeddingModel}"
                    }
                    SettingsRow(
                        title = kb.name,
                        subtitle = subText,
                        icon = if (isMounted) AppIcons.Folder else AppIcons.Book,
                        onClick = { onOpenDetail(kb.id) },
                        trailing = {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.clickable {
                                    if (isMounted) {
                                        scope.launch {
                                            isBusy = true
                                            val res = KnowledgeIngestion.syncMountFolder(
                                                store,
                                                kb.id,
                                                resolveMountDir(context, kb.boundMountPath!!),
                                            )
                                            isBusy = false
                                            reload()
                                            Toast.makeText(
                                                context,
                                                "同步完成：更新 ${res.importedCount} 份",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    } else {
                                        pendingImportKbId = kb.id
                                        filePicker.launch(arrayOf("*/*"))
                                    }
                                },
                            ) {
                                Text(
                                    text = if (isMounted) "同步" else "导入",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        },
                        showDivider = idx < knowledgeBases.lastIndex,
                    )
                }
            }
        }

        // 3. 默认策略
        SettingsSection(header = "默认策略") {
            SettingsRow(
                title = "切片大小与重叠",
                subtitle = "$chunkSize 字符 / $chunkOverlap 重叠",
                onClick = { showChunkPresetDialog = true },
                showDivider = true,
            )
            SettingsSwitchRow(
                title = "对话自动召回注入",
                subtitle = "会话关联知识库后，自动检索 Top-3 片段注入上下文",
                checked = autoInject,
                onCheckedChange = { checked ->
                    autoInject = checked
                    KnowledgeSettings.setAutoInjectEnabled(context, checked)
                },
                showDivider = false,
            )
        }
    }

    if (showCreateDialog) {
        CreateKnowledgeBaseDialog(
            defaultChunkSize = chunkSize,
            defaultOverlap = chunkOverlap,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, mountPath ->
                val created = store.createKnowledgeBase(
                    name = name,
                    description = desc,
                    chunkSize = chunkSize,
                    chunkOverlap = chunkOverlap,
                    boundMountPath = mountPath.ifBlank { null },
                )
                showCreateDialog = false
                reload()
                if (mountPath.isNotBlank()) {
                    scope.launch {
                        isBusy = true
                        KnowledgeIngestion.syncMountFolder(store, created.id, resolveMountDir(context, mountPath))
                        isBusy = false
                        reload()
                    }
                }
            },
        )
    }

    if (showChunkPresetDialog) {
        val presets = listOf(300 to 50, 500 to 80, 800 to 120, 1200 to 150)
        AlertDialog(
            onDismissRequest = { showChunkPresetDialog = false },
            title = { Text("默认切片参数", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (size, overlap) ->
                        val selected = size == chunkSize && overlap == chunkOverlap
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chunkSize = size
                                    chunkOverlap = overlap
                                    KnowledgeSettings.setDefaultChunkSize(context, size)
                                    KnowledgeSettings.setDefaultChunkOverlap(context, overlap)
                                    showChunkPresetDialog = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                        ) {
                            Text(
                                text = "$size 字符 / $overlap 字符重叠",
                                fontSize = 13.5.sp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                MinisTextButton(onClick = { showChunkPresetDialog = false }) { Text("关闭") }
            },
        )
    }

    if (showGlobalRecallDialog) {
        GlobalRecallTestDialog(
            store = store,
            onDismiss = { showGlobalRecallDialog = false },
        )
    }
}

/**
 * 知识库详情页：复用 SettingsScaffold 与 SettingsSection。
 */
@Composable
fun KnowledgeBaseDetailScreen(
    kbId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { KnowledgeStore.getInstance(context) }

    var kb by remember { mutableStateOf(store.getKnowledgeBase(kbId)) }
    var docs by remember { mutableStateOf(store.listDocuments(kbId)) }
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }
    var isBusy by remember { mutableStateOf(false) }

    var recallQuery by remember { mutableStateOf("") }
    var recallHits by remember { mutableStateOf<List<KnowledgeSearchHit>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }

    var previewDoc by remember { mutableStateOf<KnowledgeDocument?>(null) }
    var previewChunks by remember { mutableStateOf<List<KnowledgeChunk>>(emptyList()) }
    var showBindMountDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun reload() {
        kb = store.getKnowledgeBase(kbId)
        docs = store.listDocuments(kbId)
        docs.map { it.folderPath }.distinct().forEach { folder ->
            if (!expandedFolders.containsKey(folder)) {
                expandedFolders[folder] = true
            }
        }
    }

    LaunchedEffect(kbId) { reload() }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            val res = KnowledgeIngestion.importUris(context, store, kbId, uris)
            isBusy = false
            reload()
            Toast.makeText(
                context,
                "已导入 ${res.importedCount} 份文档" +
                    if (res.failedFiles.isNotEmpty()) "（失败 ${res.failedFiles.size} 份）" else "",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val currentKb = kb
    if (currentKb == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val groupedDocs = remember(docs) { docs.groupBy { it.folderPath } }

    SettingsScaffold(
        title = currentKb.name,
        onBack = onBack,
        actions = {
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    AppIcons.Delete,
                    contentDescription = "删除知识库",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        if (isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("正在处理文档...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 1. 文档导入与同步
        SettingsSection(header = "文档管理") {
            SettingsRow(
                title = "上传本地文档",
                subtitle = "支持 PDF、DOCX、Markdown、TXT 与代码文件",
                onClick = { filePicker.launch(arrayOf("*/*")) },
                showChevron = false,
                showDivider = true,
                trailing = {
                    Text(
                        text = "上传",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            SettingsRow(
                title = "绑定或同步本地目录",
                subtitle = currentKb.boundMountPath?.ifBlank { null } ?: "未绑定目录",
                onClick = { showBindMountDialog = true },
                showChevron = false,
                showDivider = true,
                trailing = {
                    Text(
                        text = "绑定",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
            )
            SettingsRow(
                title = "刷新 / 重建索引",
                subtitle = "共 ${currentKb.docCount} 份文档，${currentKb.chunkCount} 个切片",
                onClick = {
                    if (isBusy) return@SettingsRow
                    val mount = currentKb.boundMountPath
                    if (mount.isNullOrBlank()) {
                        reload()
                        Toast.makeText(context, "索引已刷新（共 ${currentKb.chunkCount} 个切片）", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch {
                            isBusy = true
                            val res = KnowledgeIngestion.syncMountFolder(store, kbId, resolveMountDir(context, mount))
                            isBusy = false
                            reload()
                            Toast.makeText(context, "同步完成：更新 ${res.importedCount} 份", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                showChevron = false,
                showDivider = false,
                trailing = {
                    Text(
                        text = if (isBusy) "刷新中…" else "刷新",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isBusy) 0.4f else 1f),
                    )
                },
            )
        }

        // 2. 目录与文档树
        SettingsSection(header = "目录与文档 (${docs.size})") {
            if (groupedDocs.isEmpty()) {
                SettingsRow(
                    title = "暂无文档",
                    subtitle = "点击上方「上传本地文档」或「绑定本地目录」添加",
                    showDivider = false,
                )
            } else {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    groupedDocs.forEach { (folderPath, folderDocs) ->
                        val expanded = expandedFolders[folderPath] ?: true
                        val folderChunks = folderDocs.sumOf { it.chunkCount }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandedFolders[folderPath] = !expanded }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (expanded) AppIcons.ExpandMore else AppIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Icon(
                                    imageVector = AppIcons.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                                Text(
                                    text = if (folderPath == "/") "根目录" else folderPath,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${folderDocs.size} 份 · $folderChunks 块",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier.padding(start = 18.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                folderDocs.forEach { doc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                            .clickable {
                                                previewDoc = doc
                                                scope.launch {
                                                    previewChunks = withContext(Dispatchers.IO) {
                                                        store.getDocumentChunks(doc.id, limit = 80)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ExtensionBadge(doc.fileExt)
                                            Text(
                                                text = doc.title,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = "${doc.chunkCount} 块",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        SettingsHairline()
                    }
                }
            }
        }

        // 3. 在线召回测试
        SettingsSection(header = "在线召回测试") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = recallQuery,
                        onValueChange = { recallQuery = it },
                        placeholder = { Text("输入测试问题以验证切片召回...", fontSize = 12.5.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val hits = withContext(Dispatchers.IO) {
                                    store.search(query = recallQuery, kbIds = listOf(kbId), topK = 5)
                                }
                                recallHits = hits
                                hasSearched = true
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("测试", fontSize = 12.5.sp)
                    }
                }

                if (hasSearched && recallHits.isEmpty()) {
                    Text(
                        text = "未命中相关切片，请尝试更换关键词。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                recallHits.forEach { hit ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = buildString {
                                        append(hit.chunk.docTitle)
                                        if (hit.chunk.locationLabel.isNotBlank()) {
                                            append(" · ${hit.chunk.locationLabel}")
                                        }
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "得分 ${String.format(Locale.US, "%.2f", hit.finalScore)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = hit.chunk.content,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    val docToPreview = previewDoc
    if (docToPreview != null) {
        AlertDialog(
            onDismissRequest = { previewDoc = null },
            title = { Text(docToPreview.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(previewChunks, key = { it.id }) { chunk ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "#${chunk.chunkIndex + 1} · ${chunk.locationLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(chunk.content, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            dismissButton = {
                MinisTextButton(
                    onClick = {
                        store.deleteDocument(docToPreview.id)
                        previewDoc = null
                        reload()
                    },
                ) {
                    Text("删除文档", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                MinisTextButton(onClick = { previewDoc = null }) { Text("关闭") }
            },
        )
    }

    if (showBindMountDialog) {
        var pathInput by remember { mutableStateOf(currentKb.boundMountPath.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showBindMountDialog = false },
            title = { Text("绑定本地/挂载目录", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "输入手机内目录或挂载路径，将自动扫描 TXT / MD / DOCX / PDF / 代码文档。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pathInput,
                        onValueChange = { pathInput = it },
                        placeholder = { Text("/sdcard/Documents/Knowledge") },
                        singleLine = true,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showBindMountDialog = false }) { Text("取消") }
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        val trimmed = pathInput.trim()
                        store.updateKnowledgeBase(
                            kbId = kbId,
                            boundMountPath = trimmed.ifEmpty { null },
                            clearMountPath = trimmed.isEmpty(),
                        )
                        showBindMountDialog = false
                        reload()
                        if (trimmed.isNotEmpty()) {
                            scope.launch {
                                isBusy = true
                                val res = KnowledgeIngestion.syncMountFolder(store, kbId, resolveMountDir(context, trimmed))
                                isBusy = false
                                reload()
                                Toast.makeText(context, "同步完成：导入 ${res.importedCount} 份", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                ) { Text("保存并同步") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除知识库", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = { Text("确定删除「${currentKb.name}」及其所有文档索引吗？本地原始文件不会被删除。") },
            dismissButton = {
                MinisTextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        store.deleteKnowledgeBase(kbId)
                        showDeleteConfirm = false
                        onBack()
                    },
                ) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

@Composable
private fun ExtensionBadge(ext: String) {
    val upper = ext.uppercase()
    val (bg, fg) = when (ext.lowercase()) {
        "pdf" -> Color(0xFFFDECEB) to Color(0xFFC93E37)
        "md", "markdown" -> Color(0xFFEAEFFD) to Color(0xFF3567D6)
        "docx" -> Color(0xFFE6F4FE) to Color(0xFF1D6FB8)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = upper.take(4),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CreateKnowledgeBaseDialog(
    defaultChunkSize: Int,
    defaultOverlap: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, mountPath: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var mountPath by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建知识库", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("知识库名称") },
                    placeholder = { Text("如：产品需求与架构文档") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("简介（供 Agent 判断用途，可选）") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mountPath,
                    onValueChange = { mountPath = it },
                    label = { Text("绑定本地目录（可选）") },
                    placeholder = { Text("/sdcard/Documents/...") },
                    singleLine = true,
                )
                Text(
                    text = "默认切片策略：$defaultChunkSize 字 / $defaultOverlap 重叠",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        dismissButton = {
            MinisTextButton(onClick = onDismiss) { Text("取消") }
        },
        confirmButton = {
            MinisTextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name.trim(), desc.trim(), mountPath.trim()) },
            ) {
                Text("创建")
            }
        },
    )
}

@Composable
private fun GlobalRecallTestDialog(
    store: KnowledgeStore,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<KnowledgeSearchHit>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("全局召回测试", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("输入查询词...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                hits = withContext(Dispatchers.IO) { store.search(query = query, topK = 5) }
                                searched = true
                            }
                        },
                    ) { Text("测试") }
                }
                if (searched && hits.isEmpty()) {
                    Text("未命中切片", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(hits) { hit ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${hit.kbName} / ${hit.chunk.docTitle} (${String.format(Locale.US, "%.2f", hit.finalScore)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = hit.chunk.content,
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            MinisTextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

private fun resolveMountDir(context: android.content.Context, rawPath: String): File {
    val trimmed = rawPath.trim()
    val resolved = com.openminis.app.sandbox.PRootKernel.resolveSessionHostPath("default", trimmed, context)
    return if (resolved != null && resolved.exists()) {
        resolved
    } else {
        val direct = File(trimmed)
        if (direct.exists()) direct else (resolved ?: direct)
    }
}
