package com.openminis.app.ui.chat

import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import com.openminis.app.R
import com.openminis.app.data.repository.MemoryRepository
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsValueRow
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.openminis.app.ui.components.MinisTextButton

/**
 * Bottom sheet showing memory state for the current session.
 *
 * Three modes share the [StandardChatSheet] shell:
 *   - List: the default — Section 1 auto-injected + Section 2 op-log
 *   - Detail.AutoFile: read-only / editable view of GLOBAL.md or a daily log
 *   - Detail.Write: per-entry view of a memory_write op-log row, with
 *                   Edit / Save / Revoke
 *   - Detail.Get:   per-entry view of a memory_get op-log row
 *
 * The sheet header swaps its leading slot to a back-arrow when in any detail
 * mode; the trailing close X always dismisses the entire sheet, mirroring iOS
 * `NavigationStack` push behavior inside `SessionMemoryView`.
 */
@Composable
fun SessionMemorySheet(
    memoryRepository: MemoryRepository,
    toolRecords: List<MemoryToolRecord>,
    onDismiss: () -> Unit,
    onRevokeRecord: (MemoryToolRecord) -> MemoryRepository.EntryMutationResult,
    onSaveRecord: (MemoryToolRecord, String) -> MemoryRepository.EntryMutationResult,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf<MemorySheetMode>(MemorySheetMode.List) }
    val autoItems = remember(memoryRepository, context) { buildAutoInjectedItems(context, memoryRepository) }

    // Editing state for the active detail screen. Lives at the sheet level so
    // a single Save button in the header can read the latest buffer without
    // threading callbacks through the body composable.
    var isEditing by remember(mode) { mutableStateOf(false) }
    var editedContent by remember(mode) { mutableStateOf("") }
    var savedToastVisible by remember { mutableStateOf(false) }

    // Inline toast state replacing blocking RevokeConfirmDialog + MutationResultDialog.
    var inlineBannerMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(inlineBannerMessage) {
        if (inlineBannerMessage != null) {
            delay(2800)
            inlineBannerMessage = null
        }
    }

    // Auto-dismiss the "Saved" pill after 1.5s (matches iOS).
    LaunchedEffect(savedToastVisible) {
        if (savedToastVisible) {
            delay(1500)
            savedToastVisible = false
        }
    }

    // Reset editing buffer when entering a new detail view.
    LaunchedEffect(mode, isEditing) {
        if (isEditing) {
            editedContent = when (val m = mode) {
                is MemorySheetMode.AutoFile -> m.content
                is MemorySheetMode.Write -> m.record.writtenContent ?: ""
                else -> ""
            }
        }
    }

    val title = when (val m = mode) {
        MemorySheetMode.List -> stringResource(R.string.session_memory_title)
        is MemorySheetMode.AutoFile -> m.name
        is MemorySheetMode.Write -> m.record.title
        is MemorySheetMode.Get -> m.record.title
    }

    // [T-chat-paper-sheet] Detail actions (Edit / Save / Revoke) are header
    // actions now, so their callbacks are hoisted out of the branch bodies.
    // The old DetailToolbar was a second row above the content with a bare
    // 24dp Edit icon and a TextButton, sitting on a different text edge than
    // the sheet title.
    val startEdit: () -> Unit = {
        editedContent = when (val m = mode) {
            is MemorySheetMode.AutoFile -> m.content
            is MemorySheetMode.Write -> m.record.writtenContent ?: ""
            else -> ""
        }
        isEditing = true
    }
    val saveEdits: () -> Unit = {
        when (val m = mode) {
            is MemorySheetMode.AutoFile -> {
                try {
                    memoryRepository.saveFile(m.name, editedContent)
                    // SOUL.md drives [SoulStore.cachedMetadata] which backs the
                    // chat-bubble header name. The raw saveFile() path here
                    // bypasses SoulStore.save(), so refresh the cache manually
                    // to keep readers in sync after an in-sheet edit.
                    if (m.name == "SOUL.md") {
                        com.openminis.app.agent.SoulStore.refreshCache(context)
                    }
                    mode = MemorySheetMode.AutoFile(m.name, editedContent, m.editable)
                    isEditing = false
                    savedToastVisible = true
                } catch (_: Exception) { /* fall through; UI toast omitted on failure */ }
            }
            is MemorySheetMode.Write -> {
                val result = onSaveRecord(m.record, editedContent)
                if (result is MemoryRepository.EntryMutationResult.Success) {
                    // Update the displayed record in-place so a follow-up revoke
                    // targets the new body.
                    mode = MemorySheetMode.Write(m.record.copy(writtenContent = editedContent))
                    isEditing = false
                    savedToastVisible = true
                } else {
                    inlineBannerMessage = "保存失败，请重试"
                }
            }
            else -> Unit
        }
    }
    val canEditCurrent = when (val m = mode) {
        is MemorySheetMode.AutoFile -> m.editable
        is MemorySheetMode.Write -> m.record.writtenContent != null
        else -> false
    }
    val canRevokeCurrent = (mode as? MemorySheetMode.Write)?.record?.writtenContent != null

    StandardChatSheet(
        title = title,
        onDismiss = onDismiss,
        leadingAction = if (mode != MemorySheetMode.List) {
            {
                IconButton(onClick = {
                    if (isEditing) {
                        // Cancel edit, stay on detail.
                        isEditing = false
                    } else {
                        mode = MemorySheetMode.List
                    }
                }) {
                    Icon(
                        imageVector = AppIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.memory_action_back),
                    )
                }
            }
        } else null,
        actions = if (canEditCurrent) {
            {
                if (!isEditing) {
                    IconButton(onClick = startEdit, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = AppIcons.PenLine,
                            contentDescription = stringResource(R.string.memory_action_edit),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    MinisTextButton(onClick = saveEdits) {
                        Text(
                            stringResource(R.string.memory_action_save),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (canRevokeCurrent && !isEditing) {
                    val writeMode = mode as? MemorySheetMode.Write
                    IconButton(
                        onClick = {
                            if (writeMode != null) {
                                val res = onRevokeRecord(writeMode.record)
                                if (res is MemoryRepository.EntryMutationResult.Success) {
                                    mode = MemorySheetMode.List
                                    inlineBannerMessage = "已遗忘该条记录"
                                } else {
                                    inlineBannerMessage = "未能撤销，该条记录可能已被修改"
                                }
                            }
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Undo,
                            contentDescription = stringResource(R.string.memory_action_revoke),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        } else null,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (val m = mode) {
                MemorySheetMode.List -> ListBody(
                    memoryRepository = memoryRepository,
                    autoItems = autoItems,
                    toolRecords = toolRecords,
                    onAutoItemClick = { item ->
                        mode = MemorySheetMode.AutoFile(
                            name = item.fileName,
                            content = item.content,
                            editable = true,
                        )
                    },
                    onWriteClick = { rec -> mode = MemorySheetMode.Write(rec) },
                    onQuickForget = { rec ->
                        val res = onRevokeRecord(rec)
                        inlineBannerMessage = if (res is MemoryRepository.EntryMutationResult.Success) {
                            "已遗忘该条记录（无需二次弹窗）"
                        } else {
                            "未能撤销该条记录"
                        }
                    },
                    onGetClick = { rec -> mode = MemorySheetMode.Get(rec) },
                )

                is MemorySheetMode.AutoFile -> MemoryFileViewerBody(
                    initialContent = m.content,
                    isEditing = isEditing,
                    editedContent = editedContent,
                    onEditedContentChange = { editedContent = it },
                    showSavedToast = savedToastVisible,
                )

                is MemorySheetMode.Write -> MemoryWriteDetailBody(
                    record = m.record,
                    isEditing = isEditing,
                    editedContent = editedContent,
                    onEditedContentChange = { editedContent = it },
                    showSavedToast = savedToastVisible,
                )

                is MemorySheetMode.Get -> MemoryGetDetailBody(record = m.record)
            }

            inlineBannerMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ListBody(
    memoryRepository: MemoryRepository,
    autoItems: List<AutoItem>,
    toolRecords: List<MemoryToolRecord>,
    onAutoItemClick: (AutoItem) -> Unit,
    onWriteClick: (MemoryToolRecord) -> Unit,
    onQuickForget: (MemoryToolRecord) -> Unit,
    onGetClick: (MemoryToolRecord) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // ── Section 1: 本轮新记住与检索（优先展示人类可读结果） ──
        if (toolRecords.isNotEmpty()) {
            item {
                SettingsSection(
                    header = "本轮记忆动态",
                    footer = stringResource(R.string.memory_section_tool_activity_footer),
                ) {
                    toolRecords.forEachIndexed { index, record ->
                        MemoryToolRow(
                            record = record,
                            onClick = {
                                if (record.isWrite) onWriteClick(record) else onGetClick(record)
                            },
                            onForget = if (record.isWrite && record.writtenContent != null) {
                                { onQuickForget(record) }
                            } else null,
                            showDivider = index < toolRecords.size - 1,
                        )
                    }
                }
            }
        }

        // ── Section 2: 自动加载上下文 ──
        item {
            SettingsSection(
                header = stringResource(R.string.memory_section_auto_injected),
                footer = stringResource(R.string.memory_section_auto_injected_footer),
            ) {
                autoItems.forEachIndexed { index, item ->
                    SettingsValueRow(
                        title = item.name,
                        value = item.detail,
                        onClick = { onAutoItemClick(item) },
                        showDivider = index < autoItems.size - 1,
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    @Suppress("UNUSED_EXPRESSION") memoryRepository
}

@Composable
private fun MemoryToolRow(
    record: MemoryToolRecord,
    onClick: () -> Unit,
    onForget: (() -> Unit)? = null,
    showDivider: Boolean,
) {
    val opLabel = if (record.isWrite) "已记住" else "已召回"
    val detail = if (record.preview.isNotEmpty()) "$opLabel · ${record.preview}" else opLabel

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = ChatColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    fontSize = 11.5.sp,
                    color = ChatColors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onForget != null) {
                Spacer(modifier = Modifier.width(8.dp))
                androidx.compose.material3.Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .clickable(onClick = onForget),
                ) {
                    Text(
                        text = "遗忘",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        }
        if (showDivider) {
            SettingsHairline(startInset = 16.dp)
        }
    }
}

/**
 * Record of a memory tool call in the current session.
 */
data class MemoryToolRecord(
    val title: String,
    val isWrite: Boolean,
    val preview: String,
    val output: String,
    val writtenContent: String? = null,
    val keywords: String? = null,
)

/**
 * Sheet navigation state. Held by [SessionMemorySheet] so a back arrow in the
 * standard sheet header can pop without unmounting the bottom sheet host.
 */
private sealed class MemorySheetMode {
    data object List : MemorySheetMode()
    data class AutoFile(val name: String, val content: String, val editable: Boolean) : MemorySheetMode()
    data class Write(val record: MemoryToolRecord) : MemorySheetMode()
    data class Get(val record: MemoryToolRecord) : MemorySheetMode()
}

internal data class AutoItem(
    val name: String,
    val detail: String,
    /** On-disk filename (e.g. "GLOBAL.md" or "2026-04-26.md") used to load full content. */
    val fileName: String,
    /** Cached full content, snapshot at sheet open — keeps tap responsiveness fast. */
    val content: String,
)

private fun buildAutoInjectedItems(context: Context, memoryRepository: MemoryRepository): List<AutoItem> {
    val items = mutableListOf<AutoItem>()

    // SOUL.md — persona / identity. Lives in the same memory dir as
    // GLOBAL.md and is auto-injected into the system prompt by
    // SystemPromptBuilder.identitySection(). Surfaced here so the user
    // can see + edit the same file the model sees, mirroring GLOBAL.md.
    val soulContent = memoryRepository.readFile("SOUL.md")
    if (soulContent.isNotBlank()) {
        val lineCount = soulContent.lines().size
        items.add(AutoItem(
            name = "SOUL.md",
            detail = context.getString(R.string.memory_file_lines_full, lineCount),
            fileName = "SOUL.md",
            content = soulContent,
        ))
    } else {
        items.add(AutoItem(
            name = "SOUL.md",
            detail = context.getString(R.string.memory_file_empty),
            fileName = "SOUL.md",
            content = "",
        ))
    }

    // GLOBAL.md
    val globalContent = memoryRepository.loadGlobalMd()
    if (globalContent.isNotBlank()) {
        val lineCount = globalContent.lines().size
        items.add(AutoItem(
            name = "GLOBAL.md",
            detail = context.getString(R.string.memory_file_lines_full, lineCount),
            fileName = "GLOBAL.md",
            content = globalContent,
        ))
    } else {
        items.add(AutoItem(
            name = "GLOBAL.md",
            detail = context.getString(R.string.memory_file_empty),
            fileName = "GLOBAL.md",
            content = "",
        ))
    }

    // Today + yesterday
    val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val today = dateFmt.format(Date())
    val yesterday = dateFmt.format(Date(Date().time - 86400_000L))

    for (dateStr in listOf(today, yesterday)) {
        val fileName = "$dateStr.md"
        val label = if (dateStr == today) context.getString(R.string.time_today) else context.getString(R.string.time_yesterday)
        val content = memoryRepository.readFile(fileName)
        if (content.isNotBlank()) {
            val lineCount = content.lines().size
            val injected = minOf(lineCount, 200)
            val detail = if (lineCount > 200) {
                context.getString(R.string.memory_file_lines_injected, injected, lineCount)
            } else {
                context.getString(R.string.memory_file_lines_full, lineCount)
            }
            items.add(AutoItem(
                name = "$label — $fileName",
                detail = detail,
                fileName = fileName,
                content = content,
            ))
        }
    }

    return items
}
