package com.openminis.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.model.ProviderType
import com.openminis.app.provider.local.DownloadMirrorSource
import com.openminis.app.provider.local.LocalModelDownloadManager
import com.openminis.app.provider.local.LocalModelInfo
import com.openminis.app.provider.local.LocalModelRegistry
import com.openminis.app.provider.local.ModelDownloadState
import com.openminis.app.provider.local.OnlineModelCatalogItem
import com.openminis.app.provider.local.OnlineModelCategory
import com.openminis.app.provider.local.RepoGgufFile
import com.openminis.app.provider.local.formatByteSize
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.MinisModalBottomSheet
import com.openminis.app.ui.theme.ModelVariantIcon
import kotlinx.coroutines.launch

/**
 * Three-way acquisition sheet triggered from the "+ 获取模型" action on LocalLlama page:
 * 1) Browse online curated GGUF hub,
 * 2) Pick an existing .gguf file from device storage,
 * 3) Pull directly from a custom HTTP(S) .gguf URL or ModelScope `owner/repo`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalModelAcquireSheet(
    onOpenOnlineMarket: () -> Unit,
    onPickLocalFile: () -> Unit,
    onStartCustomUrl: (String) -> Unit,
    onOpenRepoFiles: (List<RepoGgufFile>, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var isResolving by remember { mutableStateOf(false) }
    var resolveError by remember { mutableStateOf<String?>(null) }

    fun submitInput() {
        val raw = urlInput.trim()
        if (raw.isEmpty() || isResolving) return
        resolveError = null
        val isHttpUrl = raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        val isDirectGguf = isHttpUrl && raw.substringBefore('?').endsWith(".gguf", ignoreCase = true)
        if (isDirectGguf) {
            onStartCustomUrl(raw)
            onDismiss()
            return
        }
        // Treat ModelScope repo URL or owner/repo shorthand via repo files API
        if (raw.contains("modelscope.cn/models/", ignoreCase = true) ||
            (!isHttpUrl && raw.contains('/'))
        ) {
            isResolving = true
            scope.launch {
                val res = LocalModelDownloadManager.resolveModelScopeRepoFiles(raw)
                isResolving = false
                res.onSuccess { files ->
                    if (files.size == 1) {
                        onStartCustomUrl(files.first().downloadUrl)
                        onDismiss()
                    } else {
                        onOpenRepoFiles(files, raw)
                    }
                }.onFailure { err ->
                    resolveError = err.message ?: "无法解析该仓库下的模型文件"
                }
            }
            return
        }
        if (isHttpUrl) {
            onStartCustomUrl(raw)
            onDismiss()
        } else {
            resolveError = "请输入 .gguf 下载直链或魔搭仓库路径（owner/repo）"
        }
    }

    MinisModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "获取本地模型",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            PaperCardGroup {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onOpenOnlineMarket()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "从在线模型库下载",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "魔搭国内直连与 HF 镜像，支持断点续传",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                    )
                }

                SettingsHairline(startInset = 47.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onPickLocalFile()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                ) {
                    SettingsGlyphView(
                        spec = SettingsGlyphs.Doc,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 21.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "从设备存储导入 .gguf",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "挑选手机目录内已有的量化模型权重",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            PaperCardGroup {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "通过直链或魔搭仓库拉取",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "自动校验 GGUF 魔数",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        BasicTextField(
                            value = urlInput,
                            onValueChange = {
                                urlInput = it
                                resolveError = null
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (urlInput.isEmpty()) {
                                        Text(
                                            text = "https://.../model.gguf 或 owner/repo",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (urlInput.isNotBlank() && !isResolving) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = urlInput.isNotBlank() && !isResolving) { submitInput() },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                if (isResolving) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Text(
                                        text = "拉取",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (urlInput.isNotBlank()) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (!resolveError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = resolveError!!,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Curated online GGUF marketplace sheet inspired by Operit's dual-source downloader,
 * styled to match OpenMinis' minimalist paper aesthetic and official ModelBrandIconRegistry icons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnlineModelMarketSheet(
    installedModels: List<LocalModelInfo>,
    onModelImported: () -> Unit,
    onDismiss: () -> Unit,
    initialCategory: OnlineModelCategory = OnlineModelCategory.ALL,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        LocalModelDownloadManager.ensureInitialized(context)
    }

    val downloadStates by LocalModelDownloadManager.states.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedMirror by remember { mutableStateOf(DownloadMirrorSource.MODELSCOPE) }
    var mirrorMenuExpanded by remember { mutableStateOf(false) }
    var showCustomUrlBox by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }
    var resolvingRepo by remember { mutableStateOf(false) }
    var customError by remember { mutableStateOf<String?>(null) }
    var repoChoices by remember { mutableStateOf<Pair<String, List<RepoGgufFile>>?>(null) }

    val availableBytes = remember(installedModels.size) {
        LocalModelRegistry.availableStorageBytes(context)
    }

    val filteredCatalog = remember(searchQuery, selectedCategory) {
        LocalModelDownloadManager.CURATED_CATALOG.filter { item ->
            val matchCat = selectedCategory == OnlineModelCategory.ALL || item.category == selectedCategory
            val q = searchQuery.trim()
            val matchSearch = q.isEmpty() ||
                item.displayName.contains(q, ignoreCase = true) ||
                item.summary.contains(q, ignoreCase = true) ||
                item.quantization.contains(q, ignoreCase = true)
            matchCat && matchSearch
        }
    }

    val customActiveTasks = remember(downloadStates) {
        downloadStates.filterKeys { it.startsWith("custom:") }
    }

    fun triggerCustomInput() {
        val raw = customInput.trim()
        if (raw.isEmpty() || resolvingRepo) return
        customError = null
        val isHttpUrl = raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        val isDirectGguf = isHttpUrl && raw.substringBefore('?').endsWith(".gguf", ignoreCase = true)
        if (isDirectGguf || (isHttpUrl && !raw.contains("modelscope.cn/models/", ignoreCase = true))) {
            LocalModelDownloadManager.startCustomUrlDownload(context, raw, onImported = onModelImported)
            customInput = ""
            return
        }
        resolvingRepo = true
        scope.launch {
            val res = LocalModelDownloadManager.resolveModelScopeRepoFiles(raw)
            resolvingRepo = false
            res.onSuccess { files ->
                if (files.size == 1) {
                    LocalModelDownloadManager.startCustomUrlDownload(
                        context = context,
                        rawUrl = files.first().downloadUrl,
                        onImported = onModelImported,
                    )
                    customInput = ""
                } else {
                    repoChoices = raw to files
                }
            }.onFailure { err ->
                customError = err.message ?: "仓库解析失败"
            }
        }
    }

    MinisModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 720.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            // Top Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "在线模型库",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                IconButton(
                    onClick = { showCustomUrlBox = !showCustomUrlBox },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Link,
                        contentDescription = "自定义链接拉取",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                // Search field + Mirror switcher capsule
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp),
                        )
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "搜索模型名称或量化规格",
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Box {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { mirrorMenuExpanded = true },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF16A34A)),
                                    )
                                    Text(
                                        text = selectedMirror.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = mirrorMenuExpanded,
                                onDismissRequest = { mirrorMenuExpanded = false },
                            ) {
                                DownloadMirrorSource.entries.forEach { src ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (src == DownloadMirrorSource.MODELSCOPE) {
                                                    "魔搭源（国内高速直连）"
                                                } else {
                                                    "HF 镜像（hf-mirror）"
                                                },
                                                fontSize = 13.sp,
                                            )
                                        },
                                        onClick = {
                                            selectedMirror = src
                                            mirrorMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Category chips + Storage available
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        OnlineModelCategory.entries.forEach { cat ->
                            val selected = selectedCategory == cat
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = if (selected) null else BorderStroke(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedCategory = cat },
                            ) {
                                Text(
                                    text = cat.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.surface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    if (availableBytes > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "剩余 ${formatByteSize(availableBytes)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Active custom download tasks if any
                if (customActiveTasks.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    PaperCardGroup {
                        customActiveTasks.entries.forEachIndexed { idx, (taskId, state) ->
                            if (idx > 0) SettingsHairline(startInset = 50.dp)
                            val title = when (state) {
                                is ModelDownloadState.Connecting -> state.title
                                is ModelDownloadState.Downloading -> state.title
                                is ModelDownloadState.Paused -> state.title
                                is ModelDownloadState.Completed -> state.title
                                is ModelDownloadState.Failed -> state.title
                                ModelDownloadState.Idle -> taskId
                            }
                            OnlineModelRow(
                                displayName = title,
                                defaultMeta = "自定义拉取",
                                isEmbedding = false,
                                isRecommended = false,
                                isInstalled = state is ModelDownloadState.Completed,
                                state = state,
                                onStart = { LocalModelDownloadManager.resumeDownload(context, taskId, onModelImported) },
                                onPause = { LocalModelDownloadManager.pauseDownload(taskId) },
                                onResume = { LocalModelDownloadManager.resumeDownload(context, taskId, onModelImported) },
                                onCancel = { LocalModelDownloadManager.cancelDownload(context, taskId) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(11.dp))

                // Curated Model List (bare official brand icons without background boxes)
                PaperCardGroup {
                    if (filteredCatalog.isEmpty()) {
                        Text(
                            text = "未找到匹配的在线模型",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        filteredCatalog.forEachIndexed { idx, item ->
                            if (idx > 0) SettingsHairline(startInset = 52.dp)
                            val installed = LocalModelDownloadManager.isInstalled(installedModels, item)
                            val dlState = downloadStates[item.id] ?: ModelDownloadState.Idle
                            OnlineModelRow(
                                displayName = item.displayName,
                                defaultMeta = "${item.formattedSize()} · ${item.quantization} · ${item.summary}",
                                isEmbedding = item.isEmbedding,
                                isRecommended = item.isRecommended,
                                isInstalled = installed,
                                state = dlState,
                                onStart = {
                                    LocalModelDownloadManager.startCatalogDownload(
                                        context = context,
                                        item = item,
                                        source = selectedMirror,
                                        onImported = onModelImported,
                                    )
                                },
                                onPause = { LocalModelDownloadManager.pauseDownload(item.id) },
                                onResume = {
                                    LocalModelDownloadManager.resumeDownload(
                                        context = context,
                                        taskId = item.id,
                                        onImported = onModelImported,
                                    )
                                },
                                onCancel = { LocalModelDownloadManager.cancelDownload(context, item.id) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Custom URL / ModelScope Repo pull card
                PaperCardGroup {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCustomUrlBox = !showCustomUrlBox }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "通过自定义 URL 或魔搭仓库拉取",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "支持 .gguf 下载直链或 owner/repo 自动解析",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    if (showCustomUrlBox) {
                        SettingsHairline(startInset = 14.dp)
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            ) {
                                BasicTextField(
                                    value = customInput,
                                    onValueChange = {
                                        customInput = it
                                        customError = null
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (customInput.isEmpty()) {
                                                Text(
                                                    text = "如 Qwen/Qwen2.5-7B-Instruct-GGUF 或直链",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (customInput.isNotBlank() && !resolvingRepo) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = customInput.isNotBlank() && !resolvingRepo) {
                                            triggerCustomInput()
                                        },
                                ) {
                                    Text(
                                        text = if (resolvingRepo) "解析中" else "拉取",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (customInput.isNotBlank()) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            if (!customError.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = customError!!,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    repoChoices?.let { (repoLabel, files) ->
        RepoFilesPickerSheet(
            repoLabel = repoLabel,
            files = files,
            onPickFile = { file ->
                repoChoices = null
                LocalModelDownloadManager.startCustomUrlDownload(
                    context = context,
                    rawUrl = file.downloadUrl,
                    onImported = onModelImported,
                )
            },
            onDismiss = { repoChoices = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoFilesPickerSheet(
    repoLabel: String,
    files: List<RepoGgufFile>,
    onPickFile: (RepoGgufFile) -> Unit,
    onDismiss: () -> Unit,
) {
    MinisModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
        ) {
            Text(
                text = "选择量化文件（$repoLabel）",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                PaperCardGroup {
                    files.forEachIndexed { idx, file ->
                        if (idx > 0) SettingsHairline(startInset = 14.dp)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickFile(file) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.fileName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = file.formattedSize(),
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            ) {
                                Text(
                                    text = "下载",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineModelRow(
    displayName: String,
    defaultMeta: String,
    isEmbedding: Boolean,
    isRecommended: Boolean,
    isInstalled: Boolean,
    state: ModelDownloadState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
) {
    val activeProgress: Float? = when (state) {
        is ModelDownloadState.Downloading -> state.progress
        is ModelDownloadState.Paused -> state.progress
        else -> null
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val amberColor = Color(0xFFD97706)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            // Official unboxed vector brand mark
            if (isEmbedding && !displayName.contains("qwen", ignoreCase = true)) {
                SettingsGlyphView(
                    spec = SettingsGlyphs.Layers,
                    tint = Color(0xFF1E40AF),
                    size = 22.dp,
                )
            } else {
                ModelVariantIcon(
                    modelIdOrName = displayName,
                    fallbackProviderType = ProviderType.localLlama,
                    size = 24.dp,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isRecommended && !isInstalled && state is ModelDownloadState.Idle) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = primaryColor.copy(alpha = 0.09f),
                        ) {
                            Text(
                                text = "本机首选",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryColor,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.5.dp))
                val (metaText, metaColor) = when (state) {
                    is ModelDownloadState.Connecting -> "正在连接下载源…" to primaryColor
                    is ModelDownloadState.Downloading -> {
                        val pct = (state.progress * 100).toInt()
                        val parts = buildList {
                            add("$pct% · ${state.speedText}")
                            if (state.etaText.isNotBlank()) add(state.etaText)
                            if (state.totalBytes > 0L) {
                                add("${formatByteSize(state.downloadedBytes)}/${formatByteSize(state.totalBytes)}")
                            }
                        }
                        parts.joinToString(" · ") to primaryColor
                    }
                    is ModelDownloadState.Paused -> {
                        val pct = (state.progress * 100).toInt()
                        val dlText = formatByteSize(state.downloadedBytes)
                        val totText = if (state.totalBytes > 0L) " / ${formatByteSize(state.totalBytes)}" else ""
                        "已暂停 $pct% · $dlText$totText" to amberColor
                    }
                    is ModelDownloadState.Failed -> state.error to MaterialTheme.colorScheme.error
                    else -> defaultMeta to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = metaText,
                    fontSize = 11.sp,
                    color = metaColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when {
                isInstalled -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF16A34A).copy(alpha = 0.1f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                tint = Color(0xFF15803D),
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "已导入",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF15803D),
                            )
                        }
                    }
                }
                state is ModelDownloadState.Connecting -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = primaryColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                state is ModelDownloadState.Downloading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onPause() },
                        ) {
                            val prog = state.progress.coerceIn(0f, 1f)
                            Canvas(modifier = Modifier.size(26.dp)) {
                                val stroke = 2.4.dp.toPx()
                                val inset = stroke / 2f
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                drawArc(
                                    color = primaryColor.copy(alpha = 0.16f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * prog,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                val sq = size.width * 0.28f
                                val left = (size.width - sq) / 2f
                                drawRect(
                                    color = primaryColor,
                                    topLeft = Offset(left, left),
                                    size = Size(sq, sq),
                                )
                            }
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "取消下载",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                state is ModelDownloadState.Paused -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = amberColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onResume() },
                        ) {
                            Text(
                                text = "继续",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp),
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "放弃下载",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                state is ModelDownloadState.Failed -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onStart() },
                        ) {
                            Text(
                                text = "重试",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp),
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "清除失败状态",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = primaryColor.copy(alpha = 0.1f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onStart() },
                    ) {
                        Text(
                            text = "下载",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryColor,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        if (activeProgress != null) {
            val barColor = if (state is ModelDownloadState.Paused) amberColor else primaryColor
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(barColor.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(activeProgress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun PaperCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
