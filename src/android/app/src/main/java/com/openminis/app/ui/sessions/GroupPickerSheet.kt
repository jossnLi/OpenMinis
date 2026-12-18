package com.openminis.app.ui.sessions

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.db.FolderEntity
import com.openminis.app.ui.theme.AppIcons

/**
 * [T-android-session-grouping] What the user chose in the group picker.
 *
 * Ported from iOS `FolderPickerSheet.Choice`. Modelled as a sealed type rather
 * than a nullable folder id so "file into nothing" is a distinct, named
 * decision instead of an ambiguous null.
 */
sealed interface GroupChoice {
    data class Existing(val folderId: String) : GroupChoice

    data class Create(val name: String, val description: String?) : GroupChoice

    /** "No Group" — detach the session(s) from whatever group they are in. */
    data object RemoveFromGroup : GroupChoice
}

/**
 * [T-android-group-picker-recent] The Move to Group picker's order: most
 * recently active group first. A group's activity is the later of its newest
 * member session's `updatedAt` ([lastActivity], by group id) and its own
 * record time (`updatedAt` / `createdAt`: a rename or pin, or when it was
 * made). So an empty group ranks by its own record time. Ties keep [folders]'
 * incoming order — the sort is stable — so the result never jitters between
 * opens.
 */
internal fun groupPickerOrder(folders: List<FolderEntity>, lastActivity: Map<String, Long>): List<FolderEntity> =
    folders.sortedByDescending { f ->
        maxOf(f.updatedAt, f.createdAt, lastActivity[f.id] ?: Long.MIN_VALUE)
    }

/**
 * v4 "Move to Group" bottom sheet: top bar with Cancel, centered title,
 * single-session title hint, one grouped container of choices, a separate
 * "＋ New group…" row, and the bottom hint. Choosing a row files immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPickerSheet(
    folders: List<FolderEntity>,
    memberCounts: Map<String, Int>,
    sessionCount: Int,
    anyFiled: Boolean,
    onChoose: (GroupChoice) -> Unit,
    onDismiss: () -> Unit,
    suggesting: Boolean = false,
    suggestFailed: Boolean = false,
    suggestion: SessionListViewModel.GroupSuggestion? = null,
    onSuggest: (() -> Unit)? = null,
    sessionTitle: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var createMode by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }

    val createSuggestion = suggestion as? SessionListViewModel.GroupSuggestion.Create
    LaunchedEffect(createSuggestion) {
        if (createSuggestion != null) {
            newName = createSuggestion.name
            createSuggestion.description?.let { newDesc = it.take(FolderEntity.DESC_MAX_CHARS) }
        }
    }

    val trimmedName = newName.trim()
    val duplicate = remember(trimmedName, folders) {
        if (trimmedName.isEmpty()) null
        else folders.firstOrNull { it.name.trim().equals(trimmedName, ignoreCase = true) }
    }
    val canCreate = trimmedName.isNotEmpty() && duplicate == null

    val title = when {
        sessionCount > 1 && anyFiled -> stringResource(R.string.group_picker_title_change_n, sessionCount)
        sessionCount > 1 -> stringResource(R.string.group_picker_title_move_n, sessionCount)
        anyFiled -> stringResource(R.string.group_picker_title_change)
        else -> stringResource(R.string.group_picker_title_move)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        tonalElevation = 0.dp,
        dragHandle = { GroupSheetDragHandle() },
    ) {
        if (!createMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            ) {
                GroupSheetTopBar(
                    title = title,
                    leftText = stringResource(R.string.common_cancel),
                    onLeft = onDismiss,
                )
                if (sessionCount == 1 && !sessionTitle.isNullOrBlank()) {
                    Text(
                        text = sessionTitle,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 32.dp, bottom = 12.dp),
                    )
                }

                GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        item(key = "no_group") {
                            GroupSelectRow(
                                title = stringResource(R.string.group_none_short),
                                selected = !anyFiled,
                                onClick = {
                                    if (anyFiled) onChoose(GroupChoice.RemoveFromGroup)
                                    else onDismiss()
                                },
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            GroupSheetDivider()
                            val count = memberCounts[folder.id] ?: 0
                            GroupSelectRow(
                                title = folder.name,
                                subtitle = stringResource(R.string.group_n_chats, count),
                                onClick = { onChoose(GroupChoice.Existing(folder.id)) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                    GroupCenteredActionRow(
                        text = "＋ " + stringResource(R.string.group_new_row),
                        color = MaterialTheme.colorScheme.primary,
                        onClick = { createMode = true },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.group_move_hint),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            ) {
                GroupSheetTopBar(
                    title = stringResource(R.string.sessionlist_new_group),
                    leftText = stringResource(R.string.common_cancel),
                    onLeft = onDismiss,
                )
                Text(
                    text = stringResource(R.string.group_create_subtitle),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
                )
                GroupInputField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = stringResource(R.string.group_new_name_hint),
                    autoFocus = true,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                if (duplicate != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChoose(GroupChoice.Existing(duplicate.id)) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Icon(
                            AppIcons.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text(
                                stringResource(R.string.group_duplicate_exists, duplicate.name),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                stringResource(R.string.group_duplicate_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                (suggestion as? SessionListViewModel.GroupSuggestion.Merge)?.let { merge ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChoose(GroupChoice.Existing(merge.folderId)) }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Icon(
                            AppIcons.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.size(12.dp))
                        Text(
                            stringResource(R.string.group_suggest_merge, merge.folderName),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (onSuggest != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !suggesting) { onSuggest() }
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        if (suggesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                AppIcons.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        Text(
                            stringResource(
                                if (suggestFailed) R.string.group_suggest_failed
                                else R.string.group_suggest,
                            ),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                    GroupCenteredActionRow(
                        text = stringResource(R.string.group_create),
                        color = if (canCreate) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                        fontWeight = FontWeight.SemiBold,
                        onClick = {
                            if (canCreate) {
                                onChoose(
                                    GroupChoice.Create(
                                        name = trimmedName,
                                        description = newDesc.trim().ifBlank { null },
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}