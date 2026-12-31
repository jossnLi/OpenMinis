package com.openminis.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.db.FolderEntity
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.MinisModalBottomSheet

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
 * Move-to-group / create-group sheet, restyled to share SessionEditSheet's
 * sheet chrome, paper fields, header and primary ink button.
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

    val mergeSuggestion = suggestion as? SessionListViewModel.GroupSuggestion.Merge
    val isDark = ChatColors.isDark
    val cardBg = if (isDark) Color(0xFF201E19) else Color(0xFFFBFAF5)
    val wash55 = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.055f)
    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.085f)

    SessionSolidModalSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        if (!createMode) {
            val showSessionTitle = sessionCount == 1 && !sessionTitle.isNullOrBlank()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
            ) {
                GroupEditSheetHeader(
                    title = title,
                    onClose = onDismiss,
                    bottomPadding = if (showSessionTitle) 2.dp else 12.dp,
                )
                if (showSessionTitle) {
                    Text(
                        text = sessionTitle.orEmpty(),
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    )
                }

                // Unified paper-grouped folder list card (mirrors Scene 05 Right)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(0.75.dp, hairline, RoundedCornerShape(16.dp)),
                ) {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(folders, key = { it.id }) { folder ->
                            val count = memberCounts[folder.id] ?: 0
                            val isSuggested = mergeSuggestion?.folderId == folder.id
                            val catKey = remember(folder.name) { inferFolderCategoryKey(folder.name) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSuggested) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                                        else Color.Transparent,
                                    )
                                    .clickable { onChoose(GroupChoice.Existing(folder.id)) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SessionCategoryBadge(
                                    category = catKey,
                                    boxSize = 36.dp,
                                    iconSize = 19.dp,
                                    lit = isSuggested,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = folder.name,
                                            fontSize = 14.5.sp,
                                            fontWeight = if (isSuggested) FontWeight.SemiBold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isSuggested) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "AI 推荐",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = stringResource(R.string.group_n_chats, count),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                            }
                            GroupSheetDivider(startInset = 14.dp)
                        }

                        item(key = "no_group") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (!anyFiled) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                                        else Color.Transparent,
                                    )
                                    .clickable {
                                        if (anyFiled) onChoose(GroupChoice.RemoveFromGroup)
                                        else onDismiss()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SessionCategoryBadge(
                                    category = "other",
                                    boxSize = 36.dp,
                                    iconSize = 19.dp,
                                    lit = false,
                                )
                                Text(
                                    text = if (anyFiled) "移出分组（未分组）" else stringResource(R.string.group_none_short),
                                    fontSize = 14.5.sp,
                                    fontWeight = if (!anyFiled) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (!anyFiled) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!anyFiled) {
                                    Text(
                                        text = "当前",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(wash55)
                        .clickable { createMode = true },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.group_new_row),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp),
            ) {
                GroupEditSheetHeader(
                    title = stringResource(R.string.sessionlist_new_group),
                    onClose = onDismiss,
                    bottomPadding = 4.dp,
                )
                Text(
                    text = stringResource(R.string.group_create_subtitle),
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                )

                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    GroupInputField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = stringResource(R.string.group_new_name_hint),
                        autoFocus = true,
                        trailing = if (onSuggest != null) {
                            {
                                Box(
                                    Modifier
                                        .width(0.5.dp)
                                        .height(20.dp)
                                        .background(
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        ),
                                )
                                Spacer(Modifier.width(10.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = !suggesting) { onSuggest?.invoke() }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (suggesting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.5.dp,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = stringResource(
                                            when {
                                                suggesting -> R.string.group_suggesting
                                                suggestFailed -> R.string.group_suggest_retry
                                                else -> R.string.group_suggest
                                            },
                                        ),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = when {
                                            suggesting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                            suggestFailed -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        } else null,
                    )

                    if (duplicate != null) {
                        Spacer(Modifier.height(10.dp))
                        GroupSheetContainer {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onChoose(GroupChoice.Existing(duplicate.id)) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    AppIcons.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.group_duplicate_exists, duplicate.name),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        stringResource(R.string.group_duplicate_hint),
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    (suggestion as? SessionListViewModel.GroupSuggestion.Merge)?.let { merge ->
                        Spacer(Modifier.height(10.dp))
                        GroupSheetContainer {
                            GroupCenteredActionRow(
                                text = stringResource(R.string.group_suggest_merge, merge.folderName),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                onClick = { onChoose(GroupChoice.Existing(merge.folderId)) },
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    val inkFill = if (ChatColors.isDark) Color(0xFFF5F1E7) else Color(0xFF15140F)
                    val inkText = if (ChatColors.isDark) Color(0xFF15140F) else Color(0xFFF7F5F0)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (canCreate) inkFill
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            )
                            .clickable(enabled = canCreate) {
                                if (canCreate) {
                                    onChoose(
                                        GroupChoice.Create(
                                            name = trimmedName,
                                            description = newDesc.trim().ifBlank { null },
                                        ),
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.group_create),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canCreate) inkText
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        )
                    }
                }
            }
        }
    }
}

/** Maps a folder's name to the closest Eta Flat semantic category badge for scannable rows. */
private fun inferFolderCategoryKey(name: String): String {
    val q = name.trim().lowercase()
    if (q.isEmpty()) return "other"
    return allSessionCategoryMetas.firstOrNull { meta ->
        meta.keywords.split(' ').any { kw -> kw.length >= 2 && q.contains(kw) }
    }?.key ?: "education"
}
