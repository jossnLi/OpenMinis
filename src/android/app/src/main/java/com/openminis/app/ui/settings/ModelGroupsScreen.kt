package com.openminis.app.ui.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.model.ModelGroup
import com.openminis.app.data.model.RoutingStrategy
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.components.SectionCard
import com.openminis.app.ui.components.SectionDesign
import com.openminis.app.ui.components.SectionDivider
import com.openminis.app.ui.components.SwipeRowAction
import com.openminis.app.ui.components.SwipeRowActions
import com.openminis.app.ui.theme.AppIcons
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Small sentence-case section label with an optional right-aligned count.
 *  Replaces the 17sp SectionHeader on this screen: three stacked sections of
 *  big titles made the page read as three pages, while the count is the only
 *  number the user needs at this level. */
@Composable
private fun ModelSectionLabel(text: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = SectionDesign.ScreenHorizontalPadding,
                end = SectionDesign.ScreenHorizontalPadding,
                bottom = SectionDesign.HeaderToCardGap,
            ),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.7.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(
                text = trailing,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )
        }
    }
}

/** One-line caption under a card. Kept to a single sentence: everything
 *  longer belongs in the row itself or in a secondary screen. */
@Composable
private fun ModelSectionNote(text: String) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            start = SectionDesign.ScreenHorizontalPadding + 4.dp,
            end = SectionDesign.ScreenHorizontalPadding + 4.dp,
            top = SectionDesign.CardToFooterGap + 2.dp,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelGroupsScreen(
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
    onGroupClick: (String) -> Unit,
    /** T185: navigate to the entries picker for the agent-loop set.
     *  Replaces T182's in-screen ModalBottomSheet so the picker shape
     *  matches AddModelsToGroupScreen (shared composable). */
    onAddAgentLoopModels: () -> Unit = {},
    /** T185: navigate to the groups picker for the agent-loop set. */
    onAddAgentLoopGroups: () -> Unit = {},
) {
    val config by providerRepository.config.collectAsState()
    val groups = config.modelGroups
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    // [T-android-swipe-row-actions] Pending swipe-delete target, hoisted out of
    // the row so the confirmation survives recomposition/reorder.
    var groupToDelete by remember { mutableStateOf<ModelGroup?>(null) }
    // Which default-model slot the bottom picker is editing.
    var pickerSlot by remember { mutableStateOf<DefaultSlot?>(null) }

    // T186: parent LazyListState shared with rememberReorderableLazyListState
    // so each agent-loop pinned row (rendered as its own LazyColumn item)
    // can carry a Modifier.draggableHandle and reorder live. The reorder
    // callback resolves the dragged row by its key (entry id / group id),
    // permutes our local copy, then commits via ProviderRepository.
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        // Two reorder zones share the same lazyListState — entries
        // (key prefix "agent_entry:") and groups ("agent_group:").
        // Refuse cross-zone drags so a user can't accidentally drop an
        // entry into the groups zone (the data shape would reject it
        // anyway, but a no-op is friendlier than a snap-back).
        when {
            fromKey.startsWith("agent_entry:") && toKey.startsWith("agent_entry:") -> {
                val fromId = fromKey.removePrefix("agent_entry:")
                val toId = toKey.removePrefix("agent_entry:")
                val cur = providerRepository.config.value.agentLoopModelEntryIds.toList()
                val fromIdx = cur.indexOf(fromId)
                val toIdx = cur.indexOf(toId)
                if (fromIdx < 0 || toIdx < 0) return@rememberReorderableLazyListState
                val newOrder = cur.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                providerRepository.reorderAgentLoopEntries(newOrder)
            }
            fromKey.startsWith("agent_group:") && toKey.startsWith("agent_group:") -> {
                val fromId = fromKey.removePrefix("agent_group:")
                val toId = toKey.removePrefix("agent_group:")
                val cur = providerRepository.config.value.agentLoopGroupIds.toList()
                val fromIdx = cur.indexOf(fromId)
                val toIdx = cur.indexOf(toId)
                if (fromIdx < 0 || toIdx < 0) return@rememberReorderableLazyListState
                val newOrder = cur.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                providerRepository.reorderAgentLoopGroups(newOrder)
            }
            // [T-android-modelgroup-reorder] Third zone: the user's Model
            // Groups themselves ("日常/编程/翻译"…). NOTE the prefix check
            // order is safe: "agent_group:" does not start with "group:", so
            // the zones cannot cross-match.
            fromKey.startsWith("group:") && toKey.startsWith("group:") -> {
                val fromId = fromKey.removePrefix("group:")
                val toId = toKey.removePrefix("group:")
                val cur = providerRepository.config.value.modelGroups.map { it.id }
                val fromIdx = cur.indexOf(fromId)
                val toIdx = cur.indexOf(toId)
                if (fromIdx < 0 || toIdx < 0) return@rememberReorderableLazyListState
                val newOrder = cur.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                providerRepository.reorderModelGroups(newOrder)
            }
        }
    }

    // Count of "Default models" slots that will actually resolve at runtime.
    // An empty Sub counts as configured because it inherits Primary, which is
    // exactly what the row reports — the header number must agree with the rows.
    val defaultsConfigured = listOf(
        config.defaultPrimaryGroupId,
        config.defaultSubGroupId ?: config.defaultPrimaryGroupId,
        config.voiceInputGroupId,
        config.voiceOutputGroupId,
        config.visionGroupId,
    ).count { it != null }

    // Resolve a slot id to the group name shown on the "Default models" rows.
    fun groupName(id: String?): String? =
        id?.let { gid -> groups.firstOrNull { it.id == gid }?.name }

    fun applySlot(slot: DefaultSlot, id: String?) {
        when (slot) {
            DefaultSlot.Primary -> providerRepository.defaultPrimaryGroupId = id
            DefaultSlot.Sub -> providerRepository.defaultSubGroupId = id
            DefaultSlot.VoiceInput -> providerRepository.voiceInputGroupId = id
            DefaultSlot.VoiceOutput -> providerRepository.voiceOutputGroupId = id
            DefaultSlot.Vision -> providerRepository.visionGroupId = id
        }
    }

    Scaffold(
        topBar = {
            MinisTopBar(
                // [T-modelgroups-single-line-title] One word, one line. The
                // counts that used to live under the title now sit in each
                // section header, next to the thing they count — a subtitle
                // above the first card is the furthest possible place from
                // the rows it describes.
                title = {
                    Text(
                        text = stringResource(R.string.model_groups_title_short),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.model_group_detail_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showNewGroupDialog = true }) {
                        Icon(AppIcons.Add, contentDescription = stringResource(R.string.model_groups_new_group))
                    }
                },
            )
        },
    ) { padding ->
        // T313: page background uses SectionDesign.screenBackgroundColor()
        // (= surfaceContainerLow), so the section cards painted in `surface`
        // visibly stand out as iOS-style inset-grouped panels.
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(SectionDesign.screenBackgroundColor()),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item("top_gap") { Spacer(modifier = Modifier.height(SectionDesign.FirstSectionTopGap)) }

            // T-ux-modelgroups: the Groups section is ALWAYS on screen.
            //
            // The old layout deleted the entire section — header included —
            // when the list was empty and dropped a floating glyph + caption
            // in the middle of the page, which left the screen without any
            // skeleton: you could not tell what it was for or where a new
            // group would appear. The empty state now lives INSIDE the card,
            // in the same shape as a row, with "New group" closing it.
            item("groups_section_header") {
                ModelSectionLabel(
                    text = stringResource(R.string.model_groups_model_groups),
                    trailing = stringResource(R.string.model_groups_group_count, groups.size),
                )
            }
            if (groups.isEmpty()) {
                item("groups_empty_card") {
                    SectionCard {
                        ModelGroupsEmptyState(onNewGroup = { showNewGroupDialog = true })
                    }
                }
            } else {
                // [T-android-modelgroup-reorder] Rows stay top-level
                // LazyColumn items so ReorderableLazyListState can see them;
                // the card visual is painted per row by cardRow().
                itemsIndexed(groups, key = { _, g -> "group:${g.id}" }) { index, group ->
                    ReorderableItem(
                        state = reorderState,
                        key = "group:${group.id}",
                    ) { _ ->
                        Column {
                            if (index != 0) SectionDividerInsetCard()
                            Box(
                                modifier = Modifier.cardRow(
                                    isFirst = index == 0,
                                    isLast = false,
                                ),
                            ) {
                                // [T-android-swipe-row-actions] Swipe left for
                                // Edit / Delete (confirmation in the dialog
                                // below, same copy as ModelGroupDetailScreen).
                                SwipeRowActions(
                                    actions = listOf(
                                        SwipeRowAction(
                                            label = stringResource(R.string.common_edit),
                                            icon = AppIcons.Edit,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            onClick = { onGroupClick(group.id) },
                                        ),
                                        SwipeRowAction(
                                            label = stringResource(R.string.common_delete),
                                            icon = AppIcons.Delete,
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            onClick = { groupToDelete = group },
                                        ),
                                    ),
                                ) {
                                    GroupRow(
                                        group = group,
                                        config = config,
                                        onClick = { onGroupClick(group.id) },
                                        dragHandleModifier = with(this@ReorderableItem) {
                                            Modifier.draggableHandle()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // "New group" closes the card once a group exists; the empty
            // state carries its own primary button instead of a second row.
            if (groups.isNotEmpty()) {
                item("new_group_row") {
                    Column {
                        SectionDividerInsetCard()
                        Box(
                            modifier = Modifier.cardRow(isFirst = false, isLast = true),
                        ) {
                            ModelGroupsActionRow(
                                label = stringResource(R.string.model_groups_new_group),
                                onClick = { showNewGroupDialog = true },
                            )
                        }
                    }
                }
            }

            // Section 2 — Default models. The five Material outlined dropdowns
            // are now label/value rows: a list of five fields each ~72dp tall
            // was the densest block on the page, and the floating label sat on
            // top of the value. Tapping a row opens one bottom sheet.
            item("defaults_section_spacer") {
                Spacer(modifier = Modifier.height(SectionDesign.SectionTopGap))
            }
            item("defaults_section_header") {
                ModelSectionLabel(
                    text = stringResource(R.string.model_groups_defaults_section),
                    trailing = stringResource(
                        R.string.model_groups_defaults_count,
                        defaultsConfigured,
                        5,
                    ),
                )
            }
            item("defaults_section_card") {
                SectionCard {
                    DefaultModelRow(
                        icon = AppIcons.HexagonCore,
                        label = stringResource(R.string.model_groups_default_primary),
                        value = groupName(config.defaultPrimaryGroupId)
                            ?: stringResource(R.string.model_groups_unset),
                        onClick = { pickerSlot = DefaultSlot.Primary },
                    )
                    SectionDivider()
                    DefaultModelRow(
                        icon = AppIcons.Feather,
                        label = stringResource(R.string.model_groups_default_sub),
                        value = groupName(config.defaultSubGroupId)
                            ?: stringResource(R.string.model_groups_inherits_primary),
                        onClick = { pickerSlot = DefaultSlot.Sub },
                    )
                    SectionDivider()
                    DefaultModelRow(
                        icon = AppIcons.Mic,
                        label = stringResource(R.string.model_groups_voice_input),
                        value = groupName(config.voiceInputGroupId)
                            ?: stringResource(R.string.model_groups_unset),
                        onClick = { pickerSlot = DefaultSlot.VoiceInput },
                    )
                    SectionDivider()
                    DefaultModelRow(
                        icon = AppIcons.VolumeUp,
                        label = stringResource(R.string.model_groups_voice_output),
                        value = groupName(config.voiceOutputGroupId)
                            ?: stringResource(R.string.model_groups_unset),
                        onClick = { pickerSlot = DefaultSlot.VoiceOutput },
                    )
                    SectionDivider()
                    DefaultModelRow(
                        icon = AppIcons.Visibility,
                        label = stringResource(R.string.model_groups_vision),
                        value = groupName(config.visionGroupId)
                            ?: stringResource(R.string.model_groups_unset),
                        onClick = { pickerSlot = DefaultSlot.Vision },
                    )
                }
            }
            item("defaults_section_footer") {
                ModelSectionNote(text = stringResource(R.string.model_groups_footer_short))
            }

            // Section 3 — models the Agent may call at runtime. Rows keep
            // their own LazyColumn items (drag to reorder, T186).
            agentLoopModelsSectionItems(
                providerRepository = providerRepository,
                config = config,
                reorderState = reorderState,
                onAddModelsTap = onAddAgentLoopModels,
                onAddGroupsTap = onAddAgentLoopGroups,
            )
        }
    }

    // Default-model picker: one sheet for all five slots. Rows keep the
    // screen's icon/value language instead of a Material dropdown menu.
    pickerSlot?.let { slot ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val currentId = when (slot) {
            DefaultSlot.Primary -> config.defaultPrimaryGroupId
            DefaultSlot.Sub -> config.defaultSubGroupId
            DefaultSlot.VoiceInput -> config.voiceInputGroupId
            DefaultSlot.VoiceOutput -> config.voiceOutputGroupId
            DefaultSlot.Vision -> config.visionGroupId
        }
        ModalBottomSheet(
            onDismissRequest = { pickerSlot = null },
            sheetState = sheetState,
            containerColor = SectionDesign.cardColor(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    text = stringResource(
                        R.string.model_groups_pick_title,
                        stringResource(slot.labelRes()),
                    ),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
                DefaultSlotPickerRow(
                    label = stringResource(R.string.model_groups_none),
                    selected = currentId == null,
                    onClick = {
                        applySlot(slot, null)
                        pickerSlot = null
                    },
                )
                groups.forEach { group ->
                    DefaultSlotPickerRow(
                        label = group.name,
                        selected = currentId == group.id,
                        onClick = {
                            applySlot(slot, group.id)
                            pickerSlot = null
                        },
                    )
                }
            }
        }
    }

    // T185: the in-screen ModalBottomSheet was replaced by full-screen
    // navigated picker screens (AddAgentLoopModelsScreen /
    // AddAgentLoopGroupsScreen). The "Add Models" / "Add Groups"
    // buttons inside AgentLoopModelsSection now invoke
    // onAddAgentLoopModels / onAddAgentLoopGroups passed from
    // AppNavigation, mirroring how AddModelsToGroupScreen is reached.

    if (showNewGroupDialog) {
        AlertDialog(
            onDismissRequest = {
                showNewGroupDialog = false
                newGroupName = ""
            },
            title = { Text(stringResource(R.string.model_groups_new_group)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.model_groups_new_group_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = { newGroupName = it },
                        label = { Text(stringResource(R.string.model_groups_group_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        if (newGroupName.isNotBlank()) {
                            val newGroup = ModelGroup(name = newGroupName.trim())
                            providerRepository.addGroup(newGroup)
                            // Auto-set as primary default if it's the first group
                            if (config.modelGroups.size == 1 && config.defaultPrimaryGroupId == null) {
                                providerRepository.defaultPrimaryGroupId = newGroup.id
                            }
                            newGroupName = ""
                            showNewGroupDialog = false
                        }
                    },
                    enabled = newGroupName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.model_groups_create))
                }
            },
            dismissButton = {
                MinisTextButton(onClick = {
                    showNewGroupDialog = false
                    newGroupName = ""
                }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    // [T-android-swipe-row-actions] Swipe-delete confirmation. Same title/body
    // strings and same removeGroup() call as ModelGroupDetailScreen's Delete
    // Group button — the swipe is a shortcut to that flow, not a second one.
    groupToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { groupToDelete = null },
            title = { Text(stringResource(R.string.model_group_detail_delete_group)) },
            text = {
                Text(
                    stringResource(
                        R.string.model_group_detail_delete_named_group_confirm,
                        target.name,
                    ),
                )
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        providerRepository.removeGroup(target.id)
                        groupToDelete = null
                    },
                ) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { groupToDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

/** Small colored badge label (e.g. "Primary", "Sub"). */
@Composable
private fun BadgeLabel(text: String, color: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
        )
    }
}

/** The one icon treatment this screen uses: a 20dp glyph in a 23dp column,
 *  no container and no accent colour. Role is carried by the glyph itself
 *  (hexagon core / feather / mic / speaker / eye), not by five different
 *  tints competing for attention. */
@Composable
private fun ModelGroupGlyph(icon: ImageVector) {
    Box(modifier = Modifier.size(23.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Empty state rendered inside the groups card: one centred column that
 *  explains the concept and carries the only action the screen can offer at
 *  this point. Splitting the copy and the button into two cards (the old
 *  layout) doubled the height and left the action reading as a text link. */
@Composable
private fun ModelGroupsEmptyState(onNewGroup: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = AppIcons.Layers,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.model_groups_empty_title_short),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = stringResource(R.string.model_groups_empty_desc_short),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        MinisButton(
            onClick = onNewGroup,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = null,
        ) {
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.model_groups_new_group),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** "＋ Label" row that closes a card (New group / Add models / Add groups). */
@Composable
private fun ModelGroupsActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = SectionDesign.RowHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(23.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = AppIcons.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** label / current value / chevron — one line, 56dp, no role subtitle.
 *  The value is 12.5sp so it recedes behind the label: the label is what the
 *  user is choosing, the value is only the current state. */
@Composable
private fun DefaultModelRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(start = SectionDesign.RowHorizontalPadding, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelGroupGlyph(icon)
        Spacer(Modifier.width(12.dp))
        Text(text = label, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            fontSize = 12.5.sp,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** One choice inside the default-slot bottom sheet. */
@Composable
private fun DefaultSlotPickerRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

/** Which default-model slot the bottom sheet is editing. */
private enum class DefaultSlot { Primary, Sub, VoiceInput, VoiceOutput, Vision }

/** Sheet title for a slot ("Choose a group for %s"). */
private fun DefaultSlot.labelRes(): Int = when (this) {
    DefaultSlot.Primary -> R.string.model_groups_default_primary
    DefaultSlot.Sub -> R.string.model_groups_default_sub
    DefaultSlot.VoiceInput -> R.string.model_groups_voice_input
    DefaultSlot.VoiceOutput -> R.string.model_groups_voice_output
    DefaultSlot.Vision -> R.string.model_groups_vision
}

/**
 * T182 — inline section embedded at the bottom of ModelGroupsScreen.
 * Mirrors iOS `AgentLoopModelsSection` from
 * `src/ios/Views/Providers/AgentLoopModelsView.swift` L1-72. Renders
 * the user's curated agent-loop usable set: pinned groups (rendered
 * first, since picking a group implicitly pins all its members) then
 * pinned individual entries. Each row carries a × icon to remove the
 * pin; the section footer hosts two add-sheet trigger buttons.
 *
 * The picker layouts behind those triggers live in
 * `AgentLoopAddSheets.kt` and use `LazyColumn` so a user with a 369-
 * entry OpenRouter instance doesn't freeze Compose the way the pre-
 * T182 `AgentLoopModelsScreen` did when it materialised every entry
 * in a single `Column`.
 */
@OptIn(ExperimentalMaterial3Api::class)
private fun LazyListScope.agentLoopModelsSectionItems(
    providerRepository: ProviderRepository,
    config: com.openminis.app.data.model.ProviderConfig,
    reorderState: ReorderableLazyListState,
    onAddModelsTap: () -> Unit,
    onAddGroupsTap: () -> Unit,
) {
    // [T-android-agentloop-dup-key-crash] distinctBy id (belt-and-suspenders
    // alongside the data-layer sink dedup). A config that's ALREADY corrupted
    // with a duplicate id (persisted before the sink fix) would otherwise yield
    // two rows sharing the same LazyColumn/Reorderable key and crash on scroll
    // (IllegalArgumentException: Key "..." was already used). Deduping here
    // makes the screen render so the user can even reach a state where the
    // persisted list gets rewritten clean. totalRows / absIndex below derive
    // from these deduped lists, so the row math stays consistent.
    val pinnedGroups = config.agentLoopGroupIds
        .mapNotNull { gid -> config.modelGroups.find { it.id == gid } }
        .distinctBy { it.id }
    val pinnedEntries = config.agentLoopModelEntryIds
        .mapNotNull { eid -> config.modelEntries.find { it.id == eid } }
        .distinctBy { it.id }
    val isEmpty = pinnedGroups.isEmpty() && pinnedEntries.isEmpty()

    // T313 — agent-loop section. Reorder rows MUST stay as top-level
    // LazyColumn items (ReorderableLazyListState only sees direct child
    // items), so the card visual is built per-row via SectionDesign
    // tokens: every row is wrapped with cardRow(isFirst, isLast) which
    // applies horizontal insets, surface fill, and rounded corners only
    // on the first/last row. SectionDivider is emitted as its own item
    // between rows so the inner card reads as one continuous panel.
    item("agent_loop_section_spacer") {
        Spacer(modifier = Modifier.height(SectionDesign.SectionTopGap))
    }
    item("agent_loop_section_header") {
        ModelSectionLabel(
            text = stringResource(R.string.agent_loop_section_title_short),
            trailing = stringResource(
                R.string.model_groups_group_count,
                pinnedGroups.size + pinnedEntries.size,
            ),
        )
    }
    item("agent_loop_section_desc") {
        Text(
            text = stringResource(R.string.agent_loop_section_desc),
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = SectionDesign.ScreenHorizontalPadding,
                end = SectionDesign.ScreenHorizontalPadding,
                bottom = SectionDesign.HeaderToCardGap,
            ),
        )
    }

    // No placeholder row when the list is empty: the header count already
    // reads 0 and the description above explains what belongs here.
    if (!isEmpty) {
        itemsIndexed(pinnedGroups, key = { _, g -> "agent_group:${g.id}" }) { index, group ->
            ReorderableItem(
                state = reorderState,
                key = "agent_group:${group.id}",
            ) { _ ->
                val resolvedCount = group.memberEntryIds.count { mid ->
                    config.modelEntries.any { it.id == mid }
                }
                val countLabel = if (resolvedCount == 1) {
                    stringResource(R.string.agent_loop_models_model_count_singular)
                } else {
                    stringResource(R.string.agent_loop_models_model_count_plural, resolvedCount)
                }
                Column {
                    if (index != 0) SectionDividerInsetCard()
                    Box(
                        modifier = Modifier.cardRow(
                            isFirst = index == 0,
                            isLast = false,
                        ),
                    ) {
                        AgentLoopRow(
                            icon = AppIcons.Layers,
                            title = group.name,
                            subtitle = stringResource(R.string.agent_loop_section_group_badge) + " · " + countLabel,
                            onRemove = { providerRepository.removeAgentLoopGroup(group.id) },
                            dragHandleModifier = Modifier.then(
                                with(this@ReorderableItem) {
                                    Modifier.draggableHandle()
                                }
                            ),
                        )
                    }
                }
            }
        }

        itemsIndexed(pinnedEntries, key = { _, e -> "agent_entry:${e.id}" }) { index, entry ->
            ReorderableItem(
                state = reorderState,
                key = "agent_entry:${entry.id}",
            ) { _ ->
                val instanceLabel = config.instances
                    .find { it.id == entry.providerInstanceId }
                    ?.label
                val absIndex = pinnedGroups.size + index
                Column {
                    if (absIndex != 0) SectionDividerInsetCard()
                    Box(
                        modifier = Modifier.cardRow(
                            isFirst = absIndex == 0,
                            isLast = false,
                        ),
                    ) {
                        AgentLoopRow(
                            icon = AppIcons.Terminal,
                            title = entry.model.displayName,
                            subtitle = instanceLabel,
                            onRemove = { providerRepository.removeAgentLoopEntry(entry.id) },
                            dragHandleModifier = Modifier.then(
                                with(this@ReorderableItem) {
                                    Modifier.draggableHandle()
                                }
                            ),
                        )
                    }
                }
            }
        }
    }

    // The two 50% pill buttons are gone: each add action is now a row of the
    // same card, so the section reads as one list with two ways to extend it.
    item("agent_loop_add_models") {
        Column {
            SectionDividerInsetCard()
            Box(modifier = Modifier.cardRow(isFirst = false, isLast = false)) {
                ModelGroupsActionRow(
                    label = stringResource(R.string.agent_loop_section_add_models),
                    onClick = onAddModelsTap,
                )
            }
        }
    }
    item("agent_loop_add_groups") {
        Column {
            SectionDividerInsetCard()
            Box(modifier = Modifier.cardRow(isFirst = false, isLast = true)) {
                ModelGroupsActionRow(
                    label = stringResource(R.string.agent_loop_section_add_groups),
                    onClick = onAddGroupsTap,
                )
            }
        }
    }

    item("agent_loop_section_footer") {
        ModelSectionNote(text = stringResource(R.string.agent_loop_footer_short))
    }

    item("bottom_gap") { Spacer(modifier = Modifier.height(SectionDesign.SectionTopGap)) }
}

/** Single row inside the agent-loop section. Drag handle on the left
 *  (T186), title + optional subtitle + optional "Group" badge in the
 *  middle, × to unpin on the right. The drag-handle modifier is built
 *  by the parent (since ReorderableItemScope.draggableHandle() is
 *  scope-bound) and threaded in here to keep the row composable
 *  scope-agnostic. */
@Composable
private fun AgentLoopRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onRemove: () -> Unit,
    dragHandleModifier: Modifier = Modifier,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // T198: the handle must be an IconButton — a bare Icon has no pointer
        // consumer, so reorderable's draggableHandle() never gets ACTION_DOWN.
        IconButton(
            onClick = {},
            modifier = dragHandleModifier.size(32.dp),
        ) {
            Icon(
                imageVector = AppIcons.DragHandle,
                contentDescription = stringResource(R.string.model_group_detail_drag_to_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp),
            )
        }
        ModelGroupGlyph(icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = AppIcons.Close,
                contentDescription = stringResource(R.string.agent_loop_section_remove),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

// ── T313 LazyList card helpers ────────────────────────────────────────────
//
// SectionCard / SectionDivider from SectionDesign are designed for
// Column-scoped sections, but the agent-loop section needs each row to
// stay a top-level LazyColumn item so ReorderableLazyListState (T186) can
// see it. These helpers paint the SectionDesign card visual on a per-row
// basis: cardRow() applies horizontal insets + surface fill + per-row
// corner clipping; SectionDividerInsetCard() draws the inner divider
// between consecutive rows so the painted run reads as one panel.

@Composable
private fun Modifier.cardRow(isFirst: Boolean, isLast: Boolean): Modifier {
    val shape = when {
        isFirst && isLast -> SectionDesign.CardShape
        isFirst -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
        isLast -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
        else -> RectangleShape
    }
    // Match SectionCard's inner Column vertical padding so first/last rows
    // get the same breathing room from the card edge as Sections 1 & 2.
    return this
        .padding(horizontal = SectionDesign.ScreenHorizontalPadding)
        .clip(shape)
        .background(SectionDesign.cardColor())
        .padding(
            top = if (isFirst) SectionDesign.CardInnerVerticalPadding else 0.dp,
            bottom = if (isLast) SectionDesign.CardInnerVerticalPadding else 0.dp,
        )
}

/** Divider between two cardRow rows. Painted on the same surface fill so
 *  it reads as an inset divider inside the card panel rather than a hard
 *  line floating on the page background. */
@Composable
private fun SectionDividerInsetCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SectionDesign.ScreenHorizontalPadding)
            .background(SectionDesign.cardColor()),
    ) {
        HorizontalDivider(
            modifier = Modifier.padding(start = SectionDesign.DividerStartInset),
            thickness = SectionDesign.DividerThickness,
            color = SectionDesign.dividerColor(),
        )
    }
}

/**
 * [T-android-modelgroup-modality-icons] One modality marker shown after a Model
 * Group title. `kind` is the modality string ("image"/"audio"/"video"/"pdf"/
 * "text") and `isOutput` distinguishes a generation output from an accepted
 * input. Ports iOS ModelGroupsView.GroupRow.topModalities /
 * modalityIcon (commits 7caa580a + e0a7cd5f).
 */
private data class GroupModalityMarker(val kind: String, val isOutput: Boolean)

/**
 * Distinctiveness ranking, most distinctive first — mirrors iOS
 * `modalityPriority`. `text` input is intentionally absent (universal noise);
 * `text` output ranks last (implied for every model, only surfaces when a group
 * has nothing more distinctive). Transcription (audio-in) outranks other inputs
 * so Whisper-style groups get flagged even though their output is plain text.
 */
private val GROUP_MODALITY_PRIORITY: List<GroupModalityMarker> = listOf(
    GroupModalityMarker("video", isOutput = true),
    GroupModalityMarker("image", isOutput = true),
    GroupModalityMarker("audio", isOutput = true),
    GroupModalityMarker("audio", isOutput = false),
    GroupModalityMarker("video", isOutput = false),
    GroupModalityMarker("image", isOutput = false),
    GroupModalityMarker("pdf", isOutput = false),
    GroupModalityMarker("text", isOutput = true),
)

/**
 * The group's top-2 most distinctive modalities across every member model's
 * inputs AND outputs, in priority order. Aggregates raw model modality lists
 * (Android convention — no capability inference); a null/empty outputModalities
 * counts as text output (iOS treats text-out as universal). Mirrors iOS
 * `GroupRow.topModalities`.
 */
private fun groupTopModalities(
    group: ModelGroup,
    config: com.openminis.app.data.model.ProviderConfig,
): List<GroupModalityMarker> {
    val inputs = mutableSetOf<String>()
    val outputs = mutableSetOf<String>()
    for (entryId in group.memberEntryIds) {
        val model = config.modelEntries.find { it.id == entryId }?.model ?: continue
        model.inputModalities.orEmpty().forEach { inputs.add(it.lowercase()) }
        val out = model.outputModalities.orEmpty()
        if (out.isEmpty()) outputs.add("text") else out.forEach { outputs.add(it.lowercase()) }
    }
    return GROUP_MODALITY_PRIORITY.filter { marker ->
        if (marker.isOutput) marker.kind in outputs else marker.kind in inputs
    }.take(2)
}

/**
 * Icon + tint + a11y label for one [GroupModalityMarker], reusing the glyph
 * convention from ProviderDetailScreen.ModalityIconsRow: output/generation
 * modalities use the primary tint + "generate"-style glyph; input modalities
 * use the muted onSurfaceVariant tint. Renders nothing for unknown combos.
 */
@Composable
private fun GroupModalityIcon(marker: GroupModalityMarker) {
    val outputTint = MaterialTheme.colorScheme.primary
    val inputTint = MaterialTheme.colorScheme.onSurfaceVariant
    val size = Modifier.size(14.dp)
    val (vector, labelRes, tint) = when {
        marker.isOutput && marker.kind == "video" -> Triple(AppIcons.MovieCreation, R.string.modeldetail_video_output, outputTint)
        marker.isOutput && marker.kind == "image" -> Triple(AppIcons.AddPhotoAlternate, R.string.modeldetail_image_output, outputTint)
        marker.isOutput && marker.kind == "audio" -> Triple(AppIcons.VolumeUp, R.string.modelgroup_speech_output, outputTint)
        marker.isOutput && marker.kind == "text" -> Triple(AppIcons.Article, R.string.modelgroup_text_generation, outputTint)
        marker.kind == "audio" -> Triple(AppIcons.Mic, R.string.modelgroup_speech_transcription, inputTint)
        marker.kind == "video" -> Triple(AppIcons.Videocam, R.string.modeldetail_video_input, inputTint)
        marker.kind == "image" -> Triple(AppIcons.Image, R.string.modeldetail_image_input, inputTint)
        marker.kind == "pdf" -> Triple(AppIcons.InsertDriveFile, R.string.modeldetail_pdf_input, inputTint)
        else -> return
    }
    Icon(imageVector = vector, contentDescription = stringResource(labelRes), modifier = size, tint = tint)
}

/** A single group row inside the Groups section card. Built as a plain
 *  Composable (not a ListItem) so it inherits the card's surface color
 *  cleanly without ListItem's container override. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupRow(
    group: ModelGroup,
    config: com.openminis.app.data.model.ProviderConfig,
    onClick: () -> Unit,
    /**
     * [T-android-modelgroup-reorder] When non-null, a leading drag handle is
     * rendered carrying this modifier (ReorderableItem.draggableHandle).
     * Explicit handle rather than long-press-anywhere: the row already owns
     * tap (open detail) and horizontal swipe (delete), and this matches
     * AgentLoopRow's affordance in the section below.
     */
    dragHandleModifier: Modifier? = null,
) {
    // [T-modelgroups-member-marks] The row used to spend a third line listing
    // up to three member names ("GPT-5, o4-mini, Claude Sonnet 4.6 +2"), which
    // was truncated by the next long model name and answered the wrong
    // question: at this level the user is deciding WHICH group to open, and a
    // group is told apart by the vendors it draws on, not by an exhaustive
    // roster. The stack below shows that in one 18dp strip, and the full list
    // is still one tap away inside the group.
    val memberProviderTypes = group.memberEntryIds
        .mapNotNull { entryId ->
            val instanceId = config.modelEntries
                .find { it.id == entryId }
                ?.providerInstanceId
                ?: return@mapNotNull null
            config.instances.find { it.id == instanceId }?.providerType
        }
        .distinct()
        .take(3)
    val isPrimary = config.defaultPrimaryGroupId == group.id
    val isSub = config.defaultSubGroupId == group.id
    val strategyLabel = when (group.strategy) {
        RoutingStrategy.fallback -> stringResource(R.string.model_group_detail_fallback)
        RoutingStrategy.loadBalance -> stringResource(R.string.model_group_detail_load_balance)
    }
    // [T-disabled-provider-via-group-android] Count members whose provider
    // instance is currently enabled — that's what the runtime resolver
    // will actually consider. When every member sits behind a disabled
    // provider, surface a warning so the user understands why the group
    // appears empty in chat.
    val enabledInstanceIds = config.instances.filter { it.isEnabled }.map { it.id }.toSet()
    val totalMembers = group.memberEntryIds.size
    val enabledMembers = group.memberEntryIds.count { entryId ->
        config.modelEntries.find { it.id == entryId }?.providerInstanceId in enabledInstanceIds
    }
    val allDisabled = totalMembers > 0 && enabledMembers == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = SectionDesign.RowHorizontalPadding,
                vertical = SectionDesign.RowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dragHandleModifier != null) {
            // T198 (same as AgentLoopRow): the handle must be an IconButton —
            // a bare Icon has no pointer consumer, so draggableHandle() would
            // never receive ACTION_DOWN/MOVE.
            IconButton(
                onClick = {},
                modifier = dragHandleModifier.size(36.dp),
            ) {
                Icon(
                    imageVector = AppIcons.DragHandle,
                    contentDescription = stringResource(R.string.model_group_detail_drag_to_reorder),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
        }
        ModelGroupGlyph(AppIcons.Layers)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                // [T-android-modelgroup-modality-icons] Mark the group's top-2
                // most distinctive modalities (inputs + outputs) right after the
                // title, in priority order, for at-a-glance "what is this group
                // for". Ports iOS ModelGroupsView (7caa580a + e0a7cd5f).
                groupTopModalities(group, config).forEach { marker ->
                    GroupModalityIcon(marker)
                }
                if (isPrimary) BadgeLabel("Primary", MaterialTheme.colorScheme.primary)
                if (isSub) BadgeLabel("Sub", MaterialTheme.colorScheme.tertiary)
                if (allDisabled) {
                    BadgeLabel(
                        stringResource(R.string.model_group_no_usable_models_badge),
                        MaterialTheme.colorScheme.error,
                    )
                }
            }
            // [T-disabled-provider-via-group-android] Surface "M of N
            // disabled" when any member's provider is off so the user
            // doesn't have to drill into the detail page to learn that
            // the group isn't fully usable. Total count stays prominent
            // because it's still the source of truth for what's in the
            // group; the parenthetical reports disabled count.
            val disabledCount = totalMembers - enabledMembers
            // [T-modelgroups-role-subtitle] 副标题先说「这个组替 App 干什么」，
            // 没有角色时才退回「这个组内部怎么路由」。
            //
            // 原因：列表这一层用户要做的判断是「要不要打开它」，而路由策略
            // （Fallback / Load balance）是进去之后才关心的事——一个刚建的空组
            // 也会写着 Fallback，那句话对「该点哪个」没有任何帮助。反过来，
            // 「这个组是语音输入在用的那一个」直接决定用户敢不敢动它。
            //
            // 只列没有徽章的三种绑定：主/子模型已经有同名徽章挂在标题后面，
            // 副标题再写一遍就是同一句话说两次。语音输入、语音输出、视觉这三
            // 个绑定此前在列表页完全不可见，只能点进详情页的下拉框里一个个翻，
            // 所以它们才是这里真正缺的信息。
            val bindingRoles = buildList {
                if (config.voiceInputGroupId == group.id) {
                    add(stringResource(R.string.model_groups_voice_input))
                }
                if (config.voiceOutputGroupId == group.id) {
                    add(stringResource(R.string.model_groups_voice_output))
                }
                if (config.visionGroupId == group.id) {
                    add(stringResource(R.string.model_groups_vision))
                }
            }
            // 有多重绑定时最多写两个：一个组同时是语音输入又是视觉组，说明它
            // 被复用得很重，这件事值得知道；第三个开始只是把一行字挤到省略号。
            val metaTail = if (bindingRoles.isNotEmpty()) {
                bindingRoles.take(2).joinToString(" / ")
            } else {
                strategyLabel
            }
            // 数量永远第一位：「3 个模型」是这一行最先被读到的信息，后面的角色
            // 或策略都是对它的注解。禁用数是附加警告，放最后，不抢主句。
            val subtitleText = buildString {
                append(
                    stringResource(
                        R.string.model_groups_row_meta,
                        totalMembers,
                        metaTail,
                    ),
                )
                if (disabledCount > 0) {
                    append(" · ")
                    append(
                        stringResource(
                            R.string.model_groups_row_disabled,
                            disabledCount,
                        ),
                    )
                }
            }
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = if (allDisabled) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (memberProviderTypes.isNotEmpty()) {
            GroupMemberMarkStack(memberProviderTypes)
            Spacer(Modifier.width(6.dp))
        }
        Icon(
            AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * [T-modelgroups-member-marks] Up to three overlapping brand marks, one per
 * vendor the group draws on.
 *
 * Overlap, not spacing: three marks at 6dp apart read as three separate items
 * competing with the chevron for the row's right edge, while a 6dp overlap
 * reads as one stack — "these together". The 1dp surface ring around each mark
 * is what keeps the overlapping shapes legible instead of a smear of colour,
 * the same trick iOS uses for avatar stacks.
 */
@Composable
private fun GroupMemberMarkStack(types: List<com.openminis.app.data.model.ProviderType>) {
    Row(
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        types.forEach { type ->
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(1.dp),
                contentAlignment = Alignment.Center,
            ) {
                ProviderBrandMark(type, size = 15.dp)
            }
        }
    }
}