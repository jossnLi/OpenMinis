package com.openminis.app.ui.kb

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val WarmBg = Color(0xFFF7F6F1)
private val CardWhite = Color(0xFFFFFFFF)
private val Hairline = Color(0x14191814)
private val TextPrimary = Color(0xFF1D1C18)
private val TextSecondary = Color(0xFF7D7A72)
private val AccentBlue = Color(0xFF467EE8)
private val AccentBlueBg = Color(0xFFEAF1FE)
private val AccentGreen = Color(0xFF1F844E)
private val AccentGreenBg = Color(0xFFE7F5ED)
private val AccentTeal = Color(0xFF148A72)
private val AccentTealBg = Color(0xFFE6F6F2)

/**
 * 知识库管理中心主页面。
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // 顶部极简导航栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = TextPrimary,
                )
            }
            Text(
                text = "知识库",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
            )
            IconButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "新建知识库",
                    tint = TextPrimary,
                )
            }
        }

        if (isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
                Text("正在解析并建立知识索引...", fontSize = 12.sp, color = TextSecondary)
            }
        }

        val totalDocs = knowledgeBases.sumOf { it.docCount }
        val totalChunks = knowledgeBases.sumOf { it.chunkCount }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 顶部液态玻璃概览大卡
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White),
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xF5FFFFFF), Color(0xDCEEF3FC)),
                                ),
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "端侧混合检索",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "BM25 分词 + 向量余弦就绪",
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AccentBlueBg,
                                modifier = Modifier.clickable { showGlobalRecallDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "召回测试",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AccentBlue,
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = AccentBlue,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Hairline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatCell(value = "${knowledgeBases.size}", label = "知识库", modifier = Modifier.weight(1f))
                            StatCell(value = "$totalDocs", label = "文档数", modifier = Modifier.weight(1f))
                            StatCell(value = "$totalChunks", label = "总切片", modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 分组标题
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "我的知识库",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    Text(
                        text = "+ 新建知识库",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = AccentBlue,
                        modifier = Modifier.clickable { showCreateDialog = true },
                    )
                }
            }

            if (knowledgeBases.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = CardWhite,
                        border = BorderStroke(1.dp, Hairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryBooks,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(32.dp),
                            )
                            Text("还没有知识库", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text(
                                "新建知识库并导入 PDF、DOCX、Markdown 或绑定挂载目录，即可让 Agent 在对话中按需检索引用。",
                                fontSize = 12.5.sp,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text("创建第一个知识库", fontSize = 13.sp)
                            }
                        }
                    }
                }
            } else {
                items(knowledgeBases, key = { it.id }) { kb ->
                    KnowledgeBaseCard(
                        kb = kb,
                        onOpen = { onOpenDetail(kb.id) },
                        onImportClick = {
                            pendingImportKbId = kb.id
                            filePicker.launch(arrayOf("*/*"))
                        },
                        onSyncClick = {
                            val mountPath = kb.boundMountPath
                            if (mountPath.isNullOrBlank()) {
                                onOpenDetail(kb.id)
                            } else {
                                scope.launch {
                                    isBusy = true
                                    val res = KnowledgeIngestion.syncMountFolder(store, kb.id, File(mountPath))
                                    isBusy = false
                                    reload()
                                    Toast.makeText(
                                        context,
                                        "同步完成：新增/更新 ${res.importedCount} 份，未变更 ${res.skippedCount} 份",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    )
                }
            }

            // 默认策略分组
            item {
                Text(
                    text = "默认策略",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, Hairline),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showChunkPresetDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("切片大小与重叠", fontSize = 14.sp, color = TextPrimary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$chunkSize 字 / $chunkOverlap 重叠",
                                    fontSize = 12.5.sp,
                                    color = TextSecondary,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = Hairline)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("对话自动召回注入", fontSize = 14.sp, color = TextPrimary)
                            Switch(
                                checked = autoInject,
                                onCheckedChange = { checked ->
                                    autoInject = checked
                                    KnowledgeSettings.setAutoInjectEnabled(context, checked)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AccentBlue,
                                    checkedThumbColor = Color.White,
                                ),
                            )
                        }
                    }
                }
            }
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
                        KnowledgeIngestion.syncMountFolder(store, created.id, File(mountPath))
                        isBusy = false
                        reload()
                    }
                }
            },
        )
    }

    if (showChunkPresetDialog) {
        val presets = listOf(
            300 to 50,
            500 to 80,
            800 to 120,
            1200 to 150,
        )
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
                            color = if (selected) AccentBlueBg else Color(0xFFF4F3EE),
                        ) {
                            Text(
                                text = "$size 字符 / $overlap 字符重叠",
                                fontSize = 13.5.sp,
                                color = if (selected) AccentBlue else TextPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChunkPresetDialog = false }) { Text("关闭") }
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

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        Text(text = label, fontSize = 11.sp, color = TextSecondary)
    }
}

@Composable
private fun KnowledgeBaseCard(
    kb: KnowledgeBase,
    onOpen: () -> Unit,
    onImportClick: () -> Unit,
    onSyncClick: () -> Unit,
) {
    val isMounted = !kb.boundMountPath.isNullOrBlank()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, Hairline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (isMounted) AccentTealBg else AccentBlueBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isMounted) Icons.Outlined.Folder else Icons.Outlined.LibraryBooks,
                        contentDescription = null,
                        tint = if (isMounted) AccentTeal else AccentBlue,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = kb.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isMounted) AccentBlueBg else AccentGreenBg,
                        ) {
                            Text(
                                text = if (isMounted) "挂载同步" else "已索引",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMounted) AccentBlue else AccentGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    val subText = if (isMounted) {
                        "${kb.docCount} 份文档 · ${kb.boundMountPath}"
                    } else {
                        "${kb.docCount} 份文档 · ${kb.chunkCount} 切片 · ${kb.embeddingModel}"
                    }
                    Text(
                        text = subText,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color(0xFF9D9990),
                    modifier = Modifier.size(18.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AccentBlue,
                    modifier = Modifier.clickable(onClick = onImportClick),
                ) {
                    Text(
                        text = "导入文档",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFF4F3EE),
                    modifier = Modifier.clickable(onClick = onSyncClick),
                ) {
                    Text(
                        text = if (isMounted) "立即同步" else "目录与切片",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF3E3C37),
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

/**
 * 知识库详情页：目录树浏览、切片预览、挂载目录同步与在线召回测试。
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = TextPrimary)
            }
            Text(
                text = currentKb.name,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除知识库", tint = Color(0xFFC93E37))
            }
        }

        if (isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
                Text("正在处理文档...", fontSize = 12.sp, color = TextSecondary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 快捷操作条
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionChip(
                        label = "上传文档",
                        icon = { Icon(Icons.Outlined.UploadFile, null, tint = AccentBlue, modifier = Modifier.size(15.dp)) },
                        modifier = Modifier.weight(1f),
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                    )
                    QuickActionChip(
                        label = "关联目录",
                        icon = { Icon(Icons.Outlined.Folder, null, tint = AccentTeal, modifier = Modifier.size(15.dp)) },
                        modifier = Modifier.weight(1f),
                        onClick = { showBindMountDialog = true },
                    )
                    QuickActionChip(
                        label = "重建索引",
                        icon = { Icon(Icons.Outlined.Refresh, null, tint = TextPrimary, modifier = Modifier.size(15.dp)) },
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val mount = currentKb.boundMountPath
                            if (mount.isNullOrBlank()) {
                                reload()
                                Toast.makeText(context, "索引已刷新（共 ${currentKb.chunkCount} 个切片）", Toast.LENGTH_SHORT).show()
                            } else {
                                scope.launch {
                                    isBusy = true
                                    val res = KnowledgeIngestion.syncMountFolder(store, kbId, File(mount))
                                    isBusy = false
                                    reload()
                                    Toast.makeText(
                                        context,
                                        "同步完成：更新 ${res.importedCount} 份",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    )
                }
            }

            // 目录与文档树
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("目录与文档 (${docs.size})", fontSize = 12.sp, color = TextSecondary)
                    Text(
                        text = if (expandedFolders.values.all { it }) "全部折叠" else "全部展开",
                        fontSize = 12.sp,
                        color = AccentBlue,
                        modifier = Modifier.clickable {
                            val target = !expandedFolders.values.all { it }
                            groupedDocs.keys.forEach { expandedFolders[it] = target }
                        },
                    )
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, Hairline),
                ) {
                    if (groupedDocs.isEmpty()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("暂无文档，点击上方「上传文档」或「关联目录」导入内容。", fontSize = 12.5.sp, color = TextSecondary)
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            groupedDocs.forEach { (folderPath, folderDocs) ->
                                val expanded = expandedFolders[folderPath] ?: true
                                val folderChunks = folderDocs.sumOf { it.chunkCount }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { expandedFolders[folderPath] = !expanded }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Icon(
                                            imageVector = Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = AccentBlue,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (folderPath == "/") "根目录" else folderPath,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary,
                                        )
                                    }
                                    Text("${folderDocs.size} 份 · $folderChunks 块", fontSize = 11.sp, color = TextSecondary)
                                }

                                AnimatedVisibility(visible = expanded) {
                                    Column(
                                        modifier = Modifier.padding(start = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        folderDocs.forEach { doc ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(13.dp))
                                                    .background(Color(0xFFF8F7F3))
                                                    .clickable {
                                                        previewDoc = doc
                                                        scope.launch {
                                                            previewChunks = withContext(Dispatchers.IO) {
                                                                store.getDocumentChunks(doc.id, limit = 80)
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 9.dp),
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
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Text("${doc.chunkCount} 块 >", fontSize = 11.sp, color = TextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 在线召回测试卡片
            item {
                Text(
                    text = "在线召回测试",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, Color.White),
                    shadowElevation = 1.dp,
                ) {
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
                                shape = RoundedCornerShape(14.dp),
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
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("测试", fontSize = 12.5.sp)
                            }
                        }

                        if (hasSearched && recallHits.isEmpty()) {
                            Text("未命中任何相关切片，请尝试更换关键词。", fontSize = 12.sp, color = TextSecondary)
                        }

                        recallHits.forEach { hit ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF9FAFD),
                                border = BorderStroke(1.dp, Color(0x223B7DED)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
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
                                            color = AccentBlue,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Surface(shape = RoundedCornerShape(999.dp), color = AccentGreenBg) {
                                            Text(
                                                text = "得分 ${String.format(Locale.US, "%.2f", hit.finalScore)}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = AccentGreen,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = hit.chunk.content,
                                        fontSize = 12.sp,
                                        color = TextPrimary,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 文档切片预览弹窗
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
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF6F5F0),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "#${chunk.chunkIndex + 1} · ${chunk.locationLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AccentBlue,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(chunk.content, fontSize = 12.sp, color = TextPrimary)
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        store.deleteDocument(docToPreview.id)
                        previewDoc = null
                        reload()
                    },
                ) {
                    Text("删除文档", color = Color(0xFFC93E37))
                }
            },
            confirmButton = {
                TextButton(onClick = { previewDoc = null }) { Text("关闭") }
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
                    Text("输入手机内目录或挂载路径，将自动扫描 TXT / MD / DOCX / PDF / 代码文档。", fontSize = 12.sp, color = TextSecondary)
                    OutlinedTextField(
                        value = pathInput,
                        onValueChange = { pathInput = it },
                        placeholder = { Text("/sdcard/Documents/Knowledge") },
                        singleLine = true,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBindMountDialog = false }) { Text("取消") }
            },
            confirmButton = {
                TextButton(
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
                                val res = KnowledgeIngestion.syncMountFolder(store, kbId, File(trimmed))
                                isBusy = false
                                reload()
                                Toast.makeText(
                                    context,
                                    "同步完成：导入 ${res.importedCount} 份",
                                    Toast.LENGTH_SHORT,
                                ).show()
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
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.deleteKnowledgeBase(kbId)
                        showDeleteConfirm = false
                        onBack()
                    },
                ) { Text("确认删除", color = Color(0xFFC93E37)) }
            },
        )
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, Hairline),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            icon()
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
        }
    }
}

@Composable
private fun ExtensionBadge(ext: String) {
    val upper = ext.uppercase()
    val (bg, fg) = when (ext.lowercase()) {
        "pdf" -> Color(0xFFFDECEB) to Color(0xFFC93E37)
        "md", "markdown" -> Color(0xFFEAEFFD) to Color(0xFF3567D6)
        "docx" -> Color(0xFFE6F4FE) to Color(0xFF1D6FB8)
        else -> Color(0xFFEFECE4) to Color(0xFF5A574E)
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
                    color = TextSecondary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
        confirmButton = {
            TextButton(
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
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    ) { Text("测试") }
                }
                if (searched && hits.isEmpty()) {
                    Text("未命中切片", fontSize = 12.sp, color = TextSecondary)
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(hits) { hit ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF6F5F0),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${hit.kbName} / ${hit.chunk.docTitle} (${String.format(Locale.US, "%.2f", hit.finalScore)})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AccentBlue,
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
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}
