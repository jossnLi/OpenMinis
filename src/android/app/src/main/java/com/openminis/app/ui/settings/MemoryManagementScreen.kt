package com.openminis.app.ui.settings

import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.R
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisTextButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.MemoryGlobalPrefs
import com.openminis.app.data.memory.GraphNodeType
import com.openminis.app.data.memory.MemoryCategory
import com.openminis.app.data.memory.MemoryGraphData
import com.openminis.app.data.memory.MemoryGraphNode
import com.openminis.app.data.memory.MemoryItem
import com.openminis.app.data.memory.StructuredMemoryStore
import com.openminis.app.data.repository.MemoryRepository
import com.openminis.app.ui.components.DialogTextField
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class MemoryViewTab(val label: String) {
    CARDS("记忆卡片"),
    GRAPH("记忆图谱"),
}

private fun categoryAccentColor(category: MemoryCategory?): Color = when (category) {
    MemoryCategory.PREFERENCE -> Color(0xFF2563EB)
    MemoryCategory.FACT -> Color(0xFF16A34A)
    MemoryCategory.PROJECT -> Color(0xFF9333EA)
    MemoryCategory.ENV -> Color(0xFFD97706)
    null -> Color(0xFF1E293B)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryManagementScreen(
    memoryRepository: MemoryRepository,
    onBack: () -> Unit,
    onFileClick: (fileName: String, isGlobal: Boolean) -> Unit = { _, _ -> },
) {
    var files by remember { mutableStateOf<List<MemoryRepository.MemoryFileInfo>>(emptyList()) }
    var deleteFileName by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val structuredStore = remember(context) { StructuredMemoryStore.getInstance(context) }

    var globalMemoryOn by remember { mutableStateOf(MemoryGlobalPrefs.isGlobalEnabled(context)) }
    var autoExtractOn by remember { mutableStateOf(MemoryGlobalPrefs.isAutoExtractEnabled(context)) }
    var semanticRecallOn by remember { mutableStateOf(MemoryGlobalPrefs.isSemanticRecallEnabled(context)) }

    var currentTab by remember { mutableStateOf(MemoryViewTab.CARDS) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var allItems by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var structuredItems by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var graphData by remember { mutableStateOf(MemoryGraphData(emptyList(), emptyList())) }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showFilesExpanded by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var deleteMemoryItem by remember { mutableStateOf<MemoryItem?>(null) }

    fun reloadStructured() {
        allItems = structuredStore.listAll(category = null, limit = 500)
        structuredItems = if (searchQuery.isBlank()) {
            if (selectedCategory == null) allItems else allItems.filter { it.category == selectedCategory }
        } else {
            structuredStore.searchHybrid(
                query = searchQuery,
                categoryFilter = selectedCategory,
                limit = 60,
            ).map { it.item }
        }
        graphData = structuredStore.buildMemoryGraph(categoryFilter = selectedCategory)
    }

    LaunchedEffect(Unit) {
        files = memoryRepository.listAllFiles()
        reloadStructured()
    }

    LaunchedEffect(searchQuery, selectedCategory) {
        reloadStructured()
    }

    val pageBg = MaterialTheme.colorScheme.surface
    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(stringResource(R.string.memory_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    SettingsTopBarTextAction(
                        text = stringResource(R.string.memory_add_short),
                        onClick = { showAddMemoryDialog = true },
                    )
                    SettingsTopBarTextAction(
                        text = stringResource(R.string.memory_settings_short),
                        onClick = { showSettingsSheet = true },
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBg),
            )
        },
        containerColor = pageBg,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(pageBg),
        ) {
            // Segmented Tab Bar: Cards vs Knowledge Graph
            MemorySegmentedTabs(
                selected = currentTab,
                onSelect = { currentTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )

            when (currentTab) {
                MemoryViewTab.CARDS -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 28.dp),
                    ) {
                        // 1. Cockpit summary card
                        MemoryCockpitCard(
                            allItems = allItems,
                            globalOn = globalMemoryOn,
                            autoExtractOn = autoExtractOn,
                            semanticRecallOn = semanticRecallOn,
                            onOpenSettings = { showSettingsSheet = true },
                            onSyncLogs = {
                                val imported = structuredStore.importFromMarkdownDir(
                                    File(context.filesDir, "minis-global/memory"),
                                )
                                reloadStructured()
                                android.widget.Toast.makeText(
                                    context,
                                    if (imported > 0) "已从历史日志同步 $imported 条记忆" else "暂无新的历史日志条目",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )

                        // 2. Search + Category chips
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("检索记忆内容、环境或关键词...", fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(
                                        AppIcons.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            MemoryCategoryFilterRow(
                                selectedCategory = selectedCategory,
                                onSelect = { selectedCategory = it },
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3. Memory cards list
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            if (structuredItems.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                                    ) {
                                        Text(
                                            text = if (searchQuery.isBlank()) "暂无结构化记忆" else "未检索到相关记忆",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (searchQuery.isBlank()) {
                                                "对话结束后将自动提炼重要信息，也可点击右上角「+」手动录入。"
                                            } else {
                                                "换个关键词试试，或清空筛选查看全部维度。"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                structuredItems.forEach { item ->
                                    StructuredMemoryCard(
                                        item = item,
                                        onEdit = { editingItem = item },
                                        onDelete = { deleteMemoryItem = item },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // 4. Collapsible Raw Markdown Files Accordion
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showFilesExpanded = !showFilesExpanded }
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                ) {
                                    Icon(
                                        AppIcons.Article,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "原始 Markdown 记忆文件 (${files.size})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = if (showFilesExpanded) "收起" else "展开",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                AnimatedVisibility(visible = showFilesExpanded) {
                                    Column {
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                        )
                                        if (files.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.memory_empty_description),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(14.dp),
                                            )
                                        } else {
                                            files.forEachIndexed { index, file ->
                                                MemoryFileRow(
                                                    file = file,
                                                    onClick = { onFileClick(file.name, file.isGlobal) },
                                                    onDelete = if (!file.isGlobal) { { deleteFileName = file.name } } else null,
                                                )
                                                if (index < files.lastIndex) {
                                                    SettingsHairline(startInset = 46.dp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MemoryViewTab.GRAPH -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        MemoryCategoryFilterRow(
                            selectedCategory = selectedCategory,
                            onSelect = { selectedCategory = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )

                        MemoryKnowledgeGraphCanvas(
                            graphData = graphData,
                            onEditItem = { editingItem = it },
                            onDeleteItem = { deleteMemoryItem = it },
                            onFilterByKeyword = { kw ->
                                searchQuery = kw
                                currentTab = MemoryViewTab.CARDS
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    // Engine Settings Bottom Sheet
    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "记忆引擎设置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Text(
                    text = "端侧结构化存储与自动化整理策略",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Column {
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_memory_global_enabled_title),
                            subtitle = stringResource(R.string.settings_memory_global_enabled_subtitle),
                            checked = globalMemoryOn,
                            onCheckedChange = { newValue ->
                                globalMemoryOn = newValue
                                MemoryGlobalPrefs.setGlobalEnabled(context, newValue)
                            },
                            showDivider = true,
                        )
                        SettingsSwitchRow(
                            title = "自动提炼对话记忆",
                            subtitle = "每轮对话后后台提取偏好、环境与项目约定并自动去重更新",
                            checked = autoExtractOn,
                            onCheckedChange = { newValue ->
                                autoExtractOn = newValue
                                MemoryGlobalPrefs.setAutoExtractEnabled(context, newValue)
                            },
                            showDivider = true,
                        )
                        SettingsSwitchRow(
                            title = "混合语义召回",
                            subtitle = "结合 BM25 与中文切片自动将相关长期记忆注入上下文",
                            checked = semanticRecallOn,
                            onCheckedChange = { newValue ->
                                semanticRecallOn = newValue
                                MemoryGlobalPrefs.setSemanticRecallEnabled(context, newValue)
                            },
                            showDivider = false,
                        )
                    }
                }
            }
        }
    }

    // Delete markdown file confirmation
    deleteFileName?.let { name ->
        MinisAlertDialog(
            onDismissRequest = { deleteFileName = null },
            title = stringResource(R.string.memory_delete_confirm_title, name),
            text = stringResource(R.string.memory_delete_confirm_text),
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                memoryRepository.deleteFile(name)
                files = memoryRepository.listAllFiles()
                deleteFileName = null
            },
            isDestructive = true,
        )
    }

    if (showAddMemoryDialog || editingItem != null) {
        val current = editingItem
        MemoryEditDialog(
            initialCategory = current?.category ?: MemoryCategory.PREFERENCE,
            initialContent = current?.content.orEmpty(),
            isEdit = current != null,
            onDismiss = {
                showAddMemoryDialog = false
                editingItem = null
            },
            onConfirm = { cat, text ->
                if (current != null) {
                    structuredStore.updateMemory(
                        id = current.id,
                        category = cat,
                        content = text,
                        keywords = StructuredMemoryStore.extractSimpleKeywords(text),
                    )
                } else {
                    structuredStore.addMemory(
                        category = cat,
                        content = text,
                        keywords = StructuredMemoryStore.extractSimpleKeywords(text),
                    )
                }
                showAddMemoryDialog = false
                editingItem = null
                reloadStructured()
            },
        )
    }

    deleteMemoryItem?.let { target ->
        MinisAlertDialog(
            onDismissRequest = { deleteMemoryItem = null },
            title = "删除该条记忆？",
            text = target.content,
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                structuredStore.deleteMemory(target.id)
                deleteMemoryItem = null
                reloadStructured()
            },
            isDestructive = true,
        )
    }
}

@Composable
private fun MemorySegmentedTabs(
    selected: MemoryViewTab,
    onSelect: (MemoryViewTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            MemoryViewTab.entries.forEach { tab ->
                val isSelected = selected == tab
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(tab) },
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryCockpitCard(
    allItems: List<MemoryItem>,
    globalOn: Boolean,
    autoExtractOn: Boolean,
    semanticRecallOn: Boolean,
    onOpenSettings: () -> Unit,
    onSyncLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalCount = allItems.size
    val countsByCat = MemoryCategory.entries.map { cat ->
        cat to allItems.count { it.category == cat }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(15.dp),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Text(
                            text = "$totalCount 条长期记忆",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = buildString {
                                append(if (globalOn) "记忆已开启" else "记忆已暂停")
                                append(" · ")
                                append(if (autoExtractOn) "自动提炼" else "手动记录")
                                append(" · ")
                                append(if (semanticRecallOn) "混合召回" else "仅关键词")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onSyncLogs),
                        ) {
                            Text(
                                text = "同步日志",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenSettings),
                        ) {
                            Text(
                                text = "策略",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Multi-category distribution bar
                if (totalCount > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    ) {
                        countsByCat.filter { it.second > 0 }.forEach { (cat, count) ->
                            val ratio = (count.toFloat() / totalCount.toFloat()).coerceAtLeast(0.06f)
                            Box(
                                modifier = Modifier
                                    .weight(ratio)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(categoryAccentColor(cat)),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        countsByCat.forEach { (cat, count) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(categoryAccentColor(cat)),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${cat.label} $count",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun MemoryCategoryFilterRow(
    selectedCategory: MemoryCategory?,
    onSelect: (MemoryCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        val filterOptions: List<Pair<MemoryCategory?, String>> = listOf(null to "全部") +
            MemoryCategory.entries.map { it to it.label }
        filterOptions.forEach { (cat, label) ->
            val selected = selectedCategory == cat
            val accent = categoryAccentColor(cat)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) {
                    if (cat == null) MaterialTheme.colorScheme.primary else accent
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = if (selected) null else BorderStroke(
                    0.5.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelect(cat) },
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun StructuredMemoryCard(
    item: MemoryItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = categoryAccentColor(item.category)
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(badgeColor.copy(alpha = 0.85f)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.13f),
                    ) {
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${dateFmt.format(Date(item.updatedAt))} · 引用 ${item.accessCount} 次",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(
                            AppIcons.Edit,
                            contentDescription = "编辑",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            AppIcons.Delete,
                            contentDescription = "删除",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun MemoryKnowledgeGraphCanvas(
    graphData: MemoryGraphData,
    onEditItem: (MemoryItem) -> Unit,
    onDeleteItem: (MemoryItem) -> Unit,
    onFilterByKeyword: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    // Compute radial galaxy coordinates for nodes relative to (0, 0)
    val positions = remember(graphData, canvasSize) {
        computeGalaxyLayout(graphData, minOf(canvasSize.width, canvasSize.height).toFloat())
    }

    val selectedNode = remember(selectedNodeId, graphData) {
        graphData.nodes.firstOrNull { it.id == selectedNodeId }
    }
    val connectedNodeIds = remember(selectedNodeId, graphData) {
        if (selectedNodeId == null) emptySet()
        else buildSet {
            add(selectedNodeId!!)
            for (edge in graphData.edges) {
                if (edge.fromId == selectedNodeId) add(edge.toId)
                if (edge.toId == selectedNodeId) add(edge.fromId)
            }
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, outlineColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (graphData.nodes.count { it.type == GraphNodeType.MEMORY } == 0) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                    ) {
                        Text(
                            text = "记忆图谱暂无知识节点",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "对话后系统会自动提炼实体与偏好，或点击右上角「+」录入第一条记忆，即可生成星系关系图谱。",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { canvasSize = it }
                            .pointerInput(graphData) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    zoomScale = (zoomScale * zoom).coerceIn(0.55f, 2.6f)
                                    panOffset += pan
                                }
                            }
                            .pointerInput(positions, panOffset, zoomScale, canvasSize) {
                                detectTapGestures { tapOffset ->
                                    val center = Offset(canvasSize.width / 2f, canvasSize.height / 2f) + panOffset
                                    val hitRadiusPx = with(density) { 26.dp.toPx() }
                                    var bestNode: MemoryGraphNode? = null
                                    var bestDist = Float.MAX_VALUE
                                    for (node in graphData.nodes) {
                                        val rel = positions[node.id] ?: continue
                                        val screenPos = center + rel * zoomScale
                                        val d = hypot(tapOffset.x - screenPos.x, tapOffset.y - screenPos.y)
                                        if (d <= hitRadiusPx && d < bestDist) {
                                            bestDist = d
                                            bestNode = node
                                        }
                                    }
                                    selectedNodeId = if (bestNode?.id == selectedNodeId) null else bestNode?.id
                                }
                            },
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f) + panOffset

                        // Subtle concentric orbital rings
                        val baseOrbit = minOf(size.width, size.height) * 0.22f * zoomScale
                        listOf(1f, 1.85f).forEach { mult ->
                            drawCircle(
                                color = outlineColor.copy(alpha = 0.22f),
                                radius = baseOrbit * mult,
                                center = center,
                                style = Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
                                ),
                            )
                        }

                        // Draw edges
                        for (edge in graphData.edges) {
                            val fromRel = positions[edge.fromId] ?: continue
                            val toRel = positions[edge.toId] ?: continue
                            val p1 = center + fromRel * zoomScale
                            val p2 = center + toRel * zoomScale

                            val isHighlighted = selectedNodeId != null &&
                                (edge.fromId == selectedNodeId || edge.toId == selectedNodeId)
                            val dimmed = selectedNodeId != null && !isHighlighted

                            val edgeColor = when {
                                isHighlighted -> Color(0xFF2563EB).copy(alpha = 0.78f)
                                edge.isCrossLink -> Color(0xFF64748B).copy(alpha = if (dimmed) 0.08f else 0.34f)
                                else -> outlineColor.copy(alpha = if (dimmed) 0.14f else 0.65f)
                            }

                            drawLine(
                                color = edgeColor,
                                start = p1,
                                end = p2,
                                strokeWidth = if (isHighlighted) 2.2.dp.toPx() else 1.2.dp.toPx(),
                                pathEffect = if (edge.isCrossLink) {
                                    PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                                } else null,
                            )

                            val relLabel = edge.relationLabel?.takeIf { it.isNotBlank() }
                            if (relLabel != null && (isHighlighted || zoomScale >= 1.15f)) {
                                val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                                val relMeasured = textMeasurer.measure(
                                    text = relLabel,
                                    style = TextStyle(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isHighlighted) Color(0xFF2563EB) else onSurfaceColor.copy(alpha = 0.72f),
                                    ),
                                )
                                val padH = 5.dp.toPx()
                                val padV = 2.dp.toPx()
                                val pillW = relMeasured.size.width + padH * 2f
                                val pillH = relMeasured.size.height + padV * 2f
                                val pillTopLeft = Offset(mid.x - pillW / 2f, mid.y - pillH / 2f)
                                drawRoundRect(
                                    color = surfaceColor.copy(alpha = 0.94f),
                                    topLeft = pillTopLeft,
                                    size = androidx.compose.ui.geometry.Size(pillW, pillH),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f),
                                )
                                drawRoundRect(
                                    color = if (isHighlighted) {
                                        Color(0xFF2563EB).copy(alpha = 0.35f)
                                    } else {
                                        outlineColor.copy(alpha = 0.45f)
                                    },
                                    topLeft = pillTopLeft,
                                    size = androidx.compose.ui.geometry.Size(pillW, pillH),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(pillH / 2f, pillH / 2f),
                                    style = Stroke(width = 0.8.dp.toPx()),
                                )
                                drawText(
                                    textLayoutResult = relMeasured,
                                    topLeft = Offset(
                                        x = mid.x - relMeasured.size.width / 2f,
                                        y = mid.y - relMeasured.size.height / 2f,
                                    ),
                                )
                            }
                        }

                        // Draw nodes & labels
                        for (node in graphData.nodes) {
                            val rel = positions[node.id] ?: continue
                            val pos = center + rel * zoomScale
                            val accent = if (node.type == GraphNodeType.ENTITY) {
                                Color(0xFF7C3AED)
                            } else {
                                categoryAccentColor(node.category)
                            }
                            val isSelected = node.id == selectedNodeId
                            val isDimmed = selectedNodeId != null && node.id !in connectedNodeIds

                            val radiusDp = when (node.type) {
                                GraphNodeType.CORE -> 22.dp
                                GraphNodeType.CATEGORY -> 15.dp
                                GraphNodeType.ENTITY -> 11.5.dp
                                GraphNodeType.MEMORY -> 9.dp
                            }
                            val radiusPx = radiusDp.toPx() * zoomScale.coerceIn(0.8f, 1.35f)
                            val alpha = if (isDimmed) 0.28f else 1f

                            if (isSelected || node.type == GraphNodeType.CORE || node.type == GraphNodeType.ENTITY) {
                                drawCircle(
                                    color = accent.copy(alpha = (if (node.type == GraphNodeType.ENTITY) 0.14f else 0.18f) * alpha),
                                    radius = radiusPx * 1.48f,
                                    center = pos,
                                )
                            }
                            if (node.type == GraphNodeType.ENTITY) {
                                drawCircle(
                                    color = accent.copy(alpha = 0.55f * alpha),
                                    radius = radiusPx + 4.dp.toPx(),
                                    center = pos,
                                    style = Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                                    ),
                                )
                            }

                            drawCircle(
                                color = surfaceColor,
                                radius = radiusPx + 2.dp.toPx(),
                                center = pos,
                            )
                            drawCircle(
                                color = accent.copy(alpha = alpha),
                                radius = radiusPx,
                                center = pos,
                            )

                            // Node label
                            val fontSizeSp = when (node.type) {
                                GraphNodeType.CORE -> 11.sp
                                GraphNodeType.CATEGORY -> 11.sp
                                GraphNodeType.ENTITY -> 10.sp
                                GraphNodeType.MEMORY -> 9.5.sp
                            }
                            val measured = textMeasurer.measure(
                                text = node.label,
                                style = TextStyle(
                                    fontSize = fontSizeSp,
                                    fontWeight = if (node.type != GraphNodeType.MEMORY || isSelected) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = onSurfaceColor.copy(alpha = if (isDimmed) 0.35f else 0.92f),
                                ),
                            )
                            val labelTopLeft = Offset(
                                x = pos.x - measured.size.width / 2f,
                                y = pos.y + radiusPx + 4.dp.toPx(),
                            )
                            drawText(
                                textLayoutResult = measured,
                                topLeft = labelTopLeft,
                            )
                        }
                    }
                }

                // Top-left compact color legend pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(0.5.dp, outlineColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        val legendItems = listOf(
                            Color(0xFF2563EB) to "维度",
                            Color(0xFF7C3AED) to "实体",
                            Color(0xFF16A34A) to "记忆",
                        )
                        legendItems.forEach { (dotColor, label) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Top-right reset & cross-link legend pill
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                ) {
                    val crossCount = graphData.edges.count { it.isCrossLink }
                    if (graphData.entityCount > 0 || crossCount > 0) {
                        val badgeText = if (graphData.entityCount > 0) {
                            "${graphData.entityCount} 实体 · $crossCount 关联"
                        } else {
                            "$crossCount 条跨维度关联"
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(0.5.dp, outlineColor.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        border = BorderStroke(0.5.dp, outlineColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                panOffset = Offset.Zero
                                zoomScale = 1f
                                selectedNodeId = null
                            },
                    ) {
                        Text(
                            text = "重置视角",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Bottom floating detail card when a node is selected
                selectedNode?.let { node ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 6.dp,
                        border = BorderStroke(0.8.dp, categoryAccentColor(node.category).copy(alpha = 0.35f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        val item = node.memoryItem
                        val entity = node.entityInfo
                        if (item != null) {
                            val accent = categoryAccentColor(item.category)
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = accent.copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = item.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val relatedLinks = graphData.edges.count {
                                        it.isCrossLink && (it.fromId == node.id || it.toId == node.id)
                                    }
                                    Text(
                                        text = if (relatedLinks > 0) "关联 $relatedLinks 条记忆 · 引用 ${item.accessCount} 次" else "引用 ${item.accessCount} 次",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { onEditItem(item) }, modifier = Modifier.size(28.dp)) {
                                        Icon(AppIcons.Edit, contentDescription = "编辑", modifier = Modifier.size(15.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedNodeId = null
                                            onDeleteItem(item)
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            AppIcons.Delete,
                                            contentDescription = "删除",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        } else if (entity != null) {
                            val relEdges = graphData.edges.filter {
                                (it.fromId == node.id || it.toId == node.id) && !it.relationLabel.isNullOrBlank()
                            }
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF7C3AED).copy(alpha = 0.14f),
                                    ) {
                                        Text(
                                            text = "知识实体",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF7C3AED),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${entity.name} · 提及 ${entity.mentionCount} 次",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onFilterByKeyword(entity.name) },
                                    ) {
                                        Text(
                                            text = "查看关联记忆",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                val previewRels = relEdges.take(4).mapNotNull { edge ->
                                    val otherId = if (edge.fromId == node.id) edge.toId else edge.fromId
                                    val otherLabel = graphData.nodes.firstOrNull { it.id == otherId }?.label ?: return@mapNotNull null
                                    "${edge.relationLabel} · $otherLabel"
                                }
                                if (previewRels.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    ) {
                                        previewRels.forEach { relChip ->
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFF7C3AED).copy(alpha = 0.09f),
                                            ) {
                                                Text(
                                                    text = relChip,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF6D28D9),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val childCount = graphData.edges.count {
                                !it.isCrossLink && it.fromId == node.id
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(categoryAccentColor(node.category)),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${node.label}枢纽 · 包含 $childCount 个子节点（可拖拽缩放画布，点击叶节点查看详情）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeGalaxyLayout(
    graphData: MemoryGraphData,
    minDimPx: Float,
): Map<String, Offset> {
    val baseSpan = if (minDimPx > 0f) minDimPx else 760f
    val result = HashMap<String, Offset>(graphData.nodes.size)
    result["hub_core"] = Offset.Zero

    val entityNodes = graphData.nodes.filter { it.type == GraphNodeType.ENTITY }
    if (entityNodes.isNotEmpty()) {
        val entRadius = baseSpan * 0.13f
        val entCount = entityNodes.size
        entityNodes.forEachIndexed { idx, entNode ->
            val angle = -PI / 3.0 + (2.0 * PI * idx) / entCount
            result[entNode.id] = Offset(
                x = (entRadius * cos(angle)).toFloat(),
                y = (entRadius * sin(angle)).toFloat(),
            )
        }
    }

    val categoryNodes = graphData.nodes.filter { it.type == GraphNodeType.CATEGORY }
    val catRadius = baseSpan * 0.22f
    val catCount = categoryNodes.size.coerceAtLeast(1)

    categoryNodes.forEachIndexed { idx, catNode ->
        val angle = -PI / 2.0 + (2.0 * PI * idx) / catCount
        val catPos = Offset(
            x = (catRadius * cos(angle)).toFloat(),
            y = (catRadius * sin(angle)).toFloat(),
        )
        result[catNode.id] = catPos

        val children = graphData.nodes.filter {
            it.type == GraphNodeType.MEMORY && it.category == catNode.category
        }
        val leafCount = children.size
        if (leafCount > 0) {
            val spreadArc = if (catCount == 1) 2.0 * PI else (1.55 * PI / catCount)
            val leafOrbitBase = baseSpan * 0.19f
            children.forEachIndexed { cIdx, leaf ->
                val frac = if (leafCount == 1) 0.0 else (cIdx.toDouble() / (leafCount - 1) - 0.5)
                val leafAngle = angle + frac * spreadArc
                val stagger = if (cIdx % 2 == 0) 1.0f else 1.24f
                val dist = leafOrbitBase * stagger
                result[leaf.id] = catPos + Offset(
                    x = (dist * cos(leafAngle)).toFloat(),
                    y = (dist * sin(leafAngle)).toFloat(),
                )
            }
        }
    }
    return result
}

@Composable
private fun MemoryEditDialog(
    initialCategory: MemoryCategory,
    initialContent: String,
    isEdit: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (MemoryCategory, String) -> Unit,
) {
    var category by remember { mutableStateOf(initialCategory) }
    var text by remember { mutableStateOf(initialContent) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "编辑记忆" else "新增长期记忆") },
        text = {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        val selected = category == cat
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) {
                                categoryAccentColor(cat)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { category = cat },
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                DialogTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = "例如：用户偏好 Kotlin 与 Compose 现代卡片风格",
                    singleLine = false,
                    maxLines = 5,
                )
            }
        },
        confirmButton = {
            MinisTextButton(
                onClick = {
                    if (text.trim().isNotEmpty()) onConfirm(category, text.trim())
                },
                enabled = text.trim().isNotEmpty(),
            ) {
                Text(if (isEdit) "保存" else "添加")
            }
        },
        dismissButton = {
            MinisTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun MemoryFileRow(
    file: MemoryRepository.MemoryFileInfo,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // [T-paper-icons] A file-type glyph: every row used to look identical,
        // so the one persistent file (GLOBAL.md, an Article) and the dated
        // logs (a clock) were told apart only by reading the names.
        Icon(
            if (file.isGlobal) AppIcons.Article else AppIcons.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // [T-android-memory-row-date-wrap] The name+size group flexes and
                // truncates; the date never wraps.
                //
                // Previously neither child had a weight, so the name group claimed
                // its full intrinsic width and the date was left with the
                // remainder. A daily-log name is itself a date ("2026-08-16.md"),
                // which is long enough that the 16-char "yyyy-MM-dd HH:mm" stamp no
                // longer fit — it wrapped to two lines and made that one row
                // visibly taller than its neighbours (user-reported).
                //
                // Giving the name group weight(1f, fill = false) lets it shrink
                // only as far as needed, and maxLines/ellipsis on the NAME means
                // the truncation lands on the element that can afford it. softWrap
                // = false on the date is the actual guarantee of a uniform row
                // height — the date is short, fixed-width, and the one thing that
                // must never reflow. Deliberately NOT solved by shortening the
                // format: the time is real information, and dropping it would only
                // move the threshold rather than remove it.
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        file.name,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (file.fileSize.isNotBlank()) {
                        Text(
                            file.fileSize,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    file.modifiedDate,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (file.preview.isNotBlank()) {
                Text(
                    file.preview,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        // [T-memory-file-delete-entrypoint] Daily logs are deletable per the
        // repository contract, but the row previously accepted onDelete and
        // never rendered it — the confirm dialog was unreachable, so users
        // could not delete memory files at all (iOS exposes this via
        // List .onDelete swipe). An always-visible trash button is the
        // Android-convention equivalent; GLOBAL.md passes onDelete = null
        // and keeps its chevron-only layout.
        //
        // [T-paper-memory] Ink, not error red: a delete glyph on every row is
        // still just "this deletes something". Red is reserved for the dialog
        // that actually does it.
        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    AppIcons.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Icon(
            AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
            modifier = Modifier.size(14.dp),
        )
    }
}

/**
 * Full-page memory file editor, matching iOS MemoryFileEditView.
 * Monospaced text. The Save button stays ALWAYS visible.
 *
 * [T-global-memory-save-always-visible] Previously the Save action was
 * gated on a `hasChanges` flag that only flipped true inside the field's
 * onValueChange. Programmatic content changes (paste, IME commit, state
 * restore) don't always route through onValueChange, so Save could fail
 * to appear after a paste until the user typed another key — the exact
 * symptom reported on iOS/macOS. Keeping Save permanently
 * visible removes the dependency entirely; saveFile is idempotent so a
 * no-op Save on unchanged content is harmless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryFileEditScreen(
    fileName: String,
    isGlobal: Boolean,
    memoryRepository: MemoryRepository,
    onBack: () -> Unit,
) {
    var content by remember { mutableStateOf("") }
    var saveError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    // [T-memory-save-toast-feedback] Confirm Save actually committed by
    // flashing a toast — previously the Save tap silently closed nothing,
    // showed no state change, and the user had no signal that the edit
    // landed (user-reported confusion). Reuses the existing
    // memory_save_toast string already wired for the per-chat memory
    // detail editor's SavedToast so the wording stays consistent.
    val savedToastText = stringResource(R.string.memory_save_toast)

    LaunchedEffect(fileName) {
        content = memoryRepository.readFile(fileName)
    }

    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(fileName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    // [T-global-memory-save-always-visible] Always render Save —
                    // no hasChanges gate (see KDoc above).
                    MinisTextButton(onClick = {
                        try {
                            memoryRepository.saveFile(fileName, content)
                            saveError = null
                            android.widget.Toast.makeText(
                                context,
                                savedToastText,
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        } catch (e: Exception) {
                            saveError = e.message
                        }
                    }) {
                        Text("Save")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Editor. [T-android-editor-keyboard-overlap] The caret stays
            // above the keyboard; see DocumentEditorField.
            com.openminis.app.ui.components.DocumentEditorField(
                value = content,
                onValueChange = {
                    content = it
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                ),
                placeholder = stringResource(R.string.memory_editor_placeholder),
                outlined = true,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )

            // Footer text
            if (isGlobal) {
                Text(
                    stringResource(R.string.memory_global_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (saveError != null) {
                Text(
                    saveError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}