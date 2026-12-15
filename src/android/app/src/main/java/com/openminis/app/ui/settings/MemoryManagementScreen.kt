package com.openminis.app.ui.settings

import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.R
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.MinisTextButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.openminis.app.data.MemoryGlobalPrefs
import com.openminis.app.data.memory.MemoryCategory
import com.openminis.app.data.memory.MemoryItem
import com.openminis.app.data.memory.StructuredMemoryStore
import com.openminis.app.data.repository.MemoryRepository
import com.openminis.app.ui.components.DialogTextField
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings-level memory file management.
 * Lists GLOBAL.md + daily logs in grouped card style.
 * Tapping a file navigates to a full-page editor.
 * GLOBAL.md cannot be deleted.
 * Mirrors iOS MemoryManagementView.
 */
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

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var structuredItems by remember { mutableStateOf<List<MemoryItem>>(emptyList()) }
    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var deleteMemoryItem by remember { mutableStateOf<MemoryItem?>(null) }

    fun reloadStructured() {
        structuredItems = if (searchQuery.isBlank()) {
            structuredStore.listAll(category = selectedCategory, limit = 200)
        } else {
            structuredStore.searchHybrid(
                query = searchQuery,
                categoryFilter = selectedCategory,
                limit = 50,
            ).map { it.item }
        }
    }

    LaunchedEffect(Unit) {
        files = memoryRepository.listAllFiles()
        reloadStructured()
    }

    LaunchedEffect(searchQuery, selectedCategory) {
        reloadStructured()
    }

    SettingsScaffold(title = stringResource(R.string.memory_title), onBack = onBack) {
        // 1. Global memory & intelligent engine switches
        SettingsSection(
            header = stringResource(R.string.settings_memory_global_header),
            footer = stringResource(R.string.settings_memory_global_footer),
        ) {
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
                subtitle = "每轮对话后后台提取偏好、环境与项目约定，自动合并冲突条目",
                checked = autoExtractOn,
                onCheckedChange = { newValue ->
                    autoExtractOn = newValue
                    MemoryGlobalPrefs.setAutoExtractEnabled(context, newValue)
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                title = "混合语义召回",
                subtitle = "结合本地 BM25 与中文语义切片，自动将相关长期记忆注入对话",
                checked = semanticRecallOn,
                onCheckedChange = { newValue ->
                    semanticRecallOn = newValue
                    MemoryGlobalPrefs.setSemanticRecallEnabled(context, newValue)
                },
                showDivider = false,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))

        // 2. Structured Long-Term Memory Center
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "结构化长期记忆 (${structuredItems.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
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
                    ) {
                        Text(
                            text = "同步日志",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showAddMemoryDialog = true },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                AppIcons.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "新增",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("检索记忆内容或关键词...", fontSize = 13.sp) },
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
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                val filterOptions: List<Pair<MemoryCategory?, String>> = listOf(null to "全部") +
                    MemoryCategory.entries.map { it to it.label }
                filterOptions.forEach { (cat, label) ->
                    val selected = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = if (selected) null else BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { selectedCategory = cat },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (structuredItems.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            "暂无结构化记忆。对话后将自动提炼，也可点击右上角「新增」或「同步日志」。"
                        } else {
                            "未检索到与「$searchQuery」相关的记忆。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    structuredItems.forEach { item ->
                        StructuredMemoryCard(
                            item = item,
                            onEdit = { editingItem = item },
                            onDelete = { deleteMemoryItem = item },
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))

        if (files.isEmpty()) {
            // [T-paper-memory] Empty state on the paper, not a centred M3
            // headline: same 15sp/11.5sp pair the provider list's empty block
            // uses, so "nothing here yet" reads the same everywhere.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    stringResource(R.string.memory_empty_title),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    stringResource(R.string.memory_empty_description),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                )
            }
        } else {
            SettingsSection(
                header = stringResource(R.string.memory_section_files),
                footer = stringResource(R.string.memory_section_footer),
            ) {
                files.forEachIndexed { index, file ->
                    MemoryFileRow(
                        file = file,
                        onClick = { onFileClick(file.name, file.isGlobal) },
                        onDelete = if (!file.isGlobal) { { deleteFileName = file.name } } else null,
                    )
                    if (index < files.size - 1) {
                        // [T-paper-memory] The page's one hairline, inset to the
                        // text edge. outlineVariant at 50% drew the darkest line
                        // on the screen between the lightest surfaces.
                        SettingsHairline(startInset = 46.dp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Delete confirmation
    deleteFileName?.let { name ->
        // [T-paper-memory] MinisAlertDialog, not a bare M3 AlertDialog: the
        // paper dialog already owns the radius, the ink text and the red
        // destructive confirm this page needs.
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
private fun StructuredMemoryCard(
    item: MemoryItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when (item.category) {
        MemoryCategory.PREFERENCE -> Color(0xFF2563EB)
        MemoryCategory.FACT -> Color(0xFF16A34A)
        MemoryCategory.PROJECT -> Color(0xFF9333EA)
        MemoryCategory.ENV -> Color(0xFFD97706)
    }
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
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
                                MaterialTheme.colorScheme.primary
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
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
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