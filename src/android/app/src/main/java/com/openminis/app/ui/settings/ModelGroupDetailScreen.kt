package com.openminis.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.model.FallbackStrategy
import com.openminis.app.data.model.RoutingStrategy
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.provider.effectiveMaxThinkingLevel
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.components.MinisTopBarIconButton
import com.openminis.app.ui.components.SectionCard
import com.openminis.app.ui.components.SectionDesign
import com.openminis.app.ui.components.SectionDivider
import com.openminis.app.ui.components.SectionDividerInsetCard
import com.openminis.app.ui.components.SectionLabel
import com.openminis.app.ui.components.SectionNote
import com.openminis.app.ui.components.SwipeRowAction
import com.openminis.app.ui.components.SwipeRowActions
import com.openminis.app.ui.components.cardRow
import com.openminis.app.ui.theme.AppIcons
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Detail / edit screen for one ModelGroup.
 *
 * Same language as the Model Groups list it is reached from: one-line section
 * captions with a count, 56dp single-line rows, monochrome glyphs with no
 * containers, and a one-sentence note under each card. The page used to stack
 * five 17sp section headers with paragraph footers and an always-focused name
 * field at the top, which made a five-setting screen read like a form.
 *
 * Rows that must be reorderable stay top-level LazyColumn items, so the card
 * panel is painted per row with [cardRow]; everything static uses [SectionCard].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelGroupDetailScreen(
    groupId: String,
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
    onAddModels: () -> Unit,
) {
    val config by providerRepository.config.collectAsState()
    val group = config.modelGroups.find { it.id == groupId }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(group?.id) { mutableStateOf(group?.name.orEmpty()) }
    var strategy by remember(group?.id) { mutableStateOf(group?.strategy ?: RoutingStrategy.fallback) }
    var fallbackStrategy by remember(group?.id) {
        mutableStateOf(group?.fallbackStrategy ?: FallbackStrategy.default)
    }
    // T312 — Session Defaults, keyed on the group id so navigating to another
    // group rebuilds them from that group's persisted values (a config refresh
    // recomputes `group`, which must not clobber in-progress edits).
    var defaultThinkingLevel by remember(group?.id) {
        mutableStateOf(group?.defaultThinkingLevel)
    }
    var contextLimitTokens by remember(group?.id) {
        mutableStateOf(group?.contextLimitTokens)
    }
    var memberIds by remember(group?.memberEntryIds) {
        mutableStateOf(group?.memberEntryIds.orEmpty().toList())
    }
    var entryToRemove by remember { mutableStateOf<String?>(null) }
    // [T-quota-group-member-pill] Provider whose quota sheet is open.
    var quotaSheetInstanceId by remember { mutableStateOf<String?>(null) }
    var showThinkingPicker by remember { mutableStateOf(false) }
    var showContextPicker by remember { mutableStateOf(false) }

    if (group == null) {
        onBack()
        return
    }

    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        val fromIdx = memberIds.indexOf(fromKey)
        val toIdx = memberIds.indexOf(toKey)
        if (fromIdx < 0 || toIdx < 0) return@rememberReorderableLazyListState
        val next = memberIds.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
        memberIds = next
        providerRepository.updateGroup(group.copy(memberEntryIds = next.toMutableList()))
    }

    // [T-android-thinking-level-arch] The group's thinking CEILING is the
    // highest level any reasoning-capable member supports — max(), not min():
    // a non-reasoning member reports OFF and would collapse the picker to
    // nothing, and even among reasoning members min() hid the tiers the
    // strongest model supports. The per-request clamp still caps to the actual
    // model at send time, so offering the true ceiling is safe.
    val groupMaxThinkingLevel = remember(group.memberEntryIds, config.modelEntries) {
        group.memberEntryIds
            .mapNotNull { entryId ->
                config.modelEntries.find { it.id == entryId }?.effectiveMaxThinkingLevel
            }
            .filter { it != ThinkingLevel.OFF }
            .maxByOrNull { it.rank }
            ?: ThinkingLevel.XHIGH
    }
    val thinkingCases = ThinkingLevel.entries
        .filter { it != ThinkingLevel.OFF && it.rank <= groupMaxThinkingLevel.rank }

    fun persistMembers(next: List<String>) {
        memberIds = next
        providerRepository.updateGroup(group.copy(memberEntryIds = next.toMutableList()))
    }

    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(group.name, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    MinisTopBarIconButton(
                        onClick = onBack,
                        icon = AppIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.model_group_detail_back),
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(SectionDesign.screenBackgroundColor()),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        ) {
            item("top_gap") { Spacer(Modifier.height(SectionDesign.FirstSectionTopGap)) }

            // ── Name ────────────────────────────────────────────────────
            // No SectionLabel here: the card's only row is already labelled
            // "Name", and stacking a header with the same word over it made the
            // page open with "名称 / 名称 · 日常". Settings starts a card without
            // a header the same way.
            item("name_card") {
                SectionCard {
                    DetailValueRow(
                        label = stringResource(R.string.model_group_detail_name),
                        value = group.name,
                        onClick = {
                            renameDraft = group.name
                            showRenameDialog = true
                        },
                    )
                }
            }

            // ── Routing strategy ────────────────────────────────────────
            item("strategy_gap") {
                Spacer(Modifier.height(SectionDesign.SectionTopGap))
            }
            item("strategy_label") {
                SectionLabel(stringResource(R.string.model_group_detail_routing_strategy))
            }
            item("strategy_card") {
                SectionCard {
                    DetailChoiceRow(
                        label = stringResource(R.string.model_group_detail_fallback),
                        selected = strategy == RoutingStrategy.fallback,
                        onClick = {
                            strategy = RoutingStrategy.fallback
                            providerRepository.updateGroup(
                                group.copy(strategy = RoutingStrategy.fallback),
                            )
                        },
                    )
                    SectionDivider(12.dp)
                    DetailChoiceRow(
                        label = stringResource(R.string.model_group_detail_load_balance),
                        selected = strategy == RoutingStrategy.loadBalance,
                        onClick = {
                            strategy = RoutingStrategy.loadBalance
                            providerRepository.updateGroup(
                                group.copy(strategy = RoutingStrategy.loadBalance),
                            )
                        },
                    )
                }
            }
            item("strategy_note") {
                SectionNote(
                    text = stringResource(
                        when (strategy) {
                            RoutingStrategy.fallback -> R.string.model_group_detail_strategy_note_fallback
                            RoutingStrategy.loadBalance -> R.string.model_group_detail_strategy_note_balance
                        },
                    ),
                )
            }

            // ── Fallback trigger (only when the strategy falls back) ────
            if (strategy == RoutingStrategy.fallback) {
                item("trigger_gap") { Spacer(Modifier.height(SectionDesign.SectionTopGap)) }
                item("trigger_label") {
                    SectionLabel(stringResource(R.string.model_group_detail_fallback_trigger))
                }
                item("trigger_card") {
                    SectionCard {
                        DetailChoiceRow(
                            label = stringResource(R.string.common_default),
                            selected = fallbackStrategy == FallbackStrategy.default,
                            onClick = {
                                fallbackStrategy = FallbackStrategy.default
                                providerRepository.updateGroup(
                                    group.copy(fallbackStrategy = FallbackStrategy.default),
                                )
                            },
                        )
                        SectionDivider(12.dp)
                        DetailChoiceRow(
                            label = stringResource(R.string.model_group_detail_always),
                            selected = fallbackStrategy == FallbackStrategy.always,
                            onClick = {
                                fallbackStrategy = FallbackStrategy.always
                                providerRepository.updateGroup(
                                    group.copy(fallbackStrategy = FallbackStrategy.always),
                                )
                            },
                        )
                    }
                }
                item("trigger_note") {
                    SectionNote(
                        text = stringResource(
                            when (fallbackStrategy) {
                                FallbackStrategy.default -> R.string.model_group_detail_trigger_note_default
                                FallbackStrategy.always -> R.string.model_group_detail_trigger_note_always
                            },
                        ),
                    )
                }
            }

            // ── Members ─────────────────────────────────────────────────
            item("members_gap") { Spacer(Modifier.height(SectionDesign.SectionTopGap)) }
            item("members_label") {
                SectionLabel(
                    text = stringResource(R.string.model_group_detail_models),
                    trailing = stringResource(
                        R.string.model_groups_group_count,
                        memberIds.size,
                    ),
                )
            }

            if (memberIds.isEmpty()) {
                item("members_empty") {
                    SectionCard { DetailMembersEmpty(onAddModels = onAddModels) }
                }
            } else {
                itemsIndexed(memberIds, key = { _, id -> id }) { index, entryId ->
                    // [T-android-provider-voice] System voice sentinels aren't
                    // persisted entries — resolve them to virtual entries so the
                    // default Voice Input/Output members render normally instead
                    // of as stale rows.
                    val entry = config.modelEntries.find { it.id == entryId }
                        ?: com.openminis.app.data.model.SystemVoiceEntries.resolve(entryId)

                    ReorderableItem(reorderState, key = entryId) { _ ->
                        Column {
                            if (index != 0) SectionDividerInsetCard(46.dp)
                            Box(
                                modifier = Modifier.cardRow(
                                    isFirst = index == 0,
                                    isLast = false,
                                ),
                            ) {
                                SwipeRowActions(
                                    actions = listOf(
                                        SwipeRowAction(
                                            label = stringResource(R.string.model_group_detail_remove_from_group),
                                            icon = AppIcons.Delete,
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            onClick = { entryToRemove = entryId },
                                        ),
                                    ),
                                ) {
                                    val dragHandle = Modifier.then(
                                        with(this@ReorderableItem) { Modifier.draggableHandle() },
                                    )
                                    if (entry == null) {
                                        // Stale member: the id no longer resolves to
                                        // any ModelEntry. Keep it visible so the user
                                        // can swipe it out instead of silently losing it.
                                        MemberRow(
                                            title = stringResource(R.string.model_group_detail_stale_member),
                                            subtitle = entryId,
                                            subtitleTint = MaterialTheme.colorScheme.error,
                                            dimmed = false,
                                            dragHandleModifier = dragHandle,
                                        )
                                    } else {
                                        val instance = config.instances
                                            .find { it.id == entry.providerInstanceId }
                                        val providerDisabled = instance?.isEnabled == false
                                        // [T-android-model-absence-grace] The provider
                                        // stopped listing this model; the entry is kept
                                        // through the grace window, so say why the row is
                                        // dimmed rather than letting it look normal.
                                        val notListed = entry.isUnavailableFromProvider
                                        MemberRow(
                                            title = entry.model.displayName,
                                            subtitle = when {
                                                providerDisabled -> listOfNotNull(
                                                    instance?.label,
                                                    stringResource(R.string.model_group_detail_provider_disabled),
                                                ).joinToString(" · ")
                                                notListed -> listOfNotNull(
                                                    instance?.label,
                                                    stringResource(R.string.model_not_listed_by_provider),
                                                ).joinToString(" · ")
                                                else -> instance?.label
                                            },
                                            subtitleTint = if (providerDisabled || notListed) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                null
                                            },
                                            dimmed = providerDisabled || notListed,
                                            dragHandleModifier = dragHandle,
                                            trailing = if (instance != null && !providerDisabled) {
                                                {
                                                    // [T-quota-group-member-pill] This page
                                                    // has no other route to the provider's
                                                    // quota, so the pill lives on the row.
                                                    com.openminis.app.ui.quota.ModelQuotaMemberPill(
                                                        instanceId = entry.providerInstanceId,
                                                        modelId = entry.model.id,
                                                    ) {
                                                        quotaSheetInstanceId = entry.providerInstanceId
                                                    }
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item("members_add") {
                    Column {
                        SectionDividerInsetCard(46.dp)
                        Box(modifier = Modifier.cardRow(isFirst = false, isLast = true)) {
                            DetailActionRow(
                                label = stringResource(R.string.model_group_detail_add_models),
                                onClick = onAddModels,
                            )
                        }
                    }
                }
            }

            // ── Session defaults ────────────────────────────────────────
            item("defaults_gap") { Spacer(Modifier.height(SectionDesign.SectionTopGap)) }
            item("defaults_label") {
                SectionLabel(stringResource(R.string.model_group_detail_session_defaults))
            }
            item("defaults_card") {
                SectionCard {
                    val reasoningEnabled = defaultThinkingLevel != null
                    DetailSwitchRow(
                        label = stringResource(R.string.model_group_detail_enable_reasoning),
                        checked = reasoningEnabled,
                        onCheckedChange = { on ->
                            // iOS parity: ON defaults to MEDIUM, OFF clears to null.
                            val newLevel = if (on) ThinkingLevel.MEDIUM else null
                            defaultThinkingLevel = newLevel
                            providerRepository.updateGroup(
                                group.copy(defaultThinkingLevel = newLevel),
                            )
                        },
                    )
                    if (reasoningEnabled) {
                        SectionDivider(12.dp)
                        DetailValueRow(
                            label = stringResource(R.string.model_group_detail_intensity),
                            value = thinkingLevelLabel(defaultThinkingLevel ?: ThinkingLevel.MEDIUM),
                            onClick = { showThinkingPicker = true },
                        )
                    }
                    SectionDivider(12.dp)
                    val contextEnabled = contextLimitTokens != null
                    DetailSwitchRow(
                        label = stringResource(R.string.model_group_detail_limit_context_window),
                        checked = contextEnabled,
                        onCheckedChange = { on ->
                            if (on) {
                                // Restore the last user-picked value verbatim,
                                // defaulting to 100K for a first activation.
                                val restored = group.lastContextLimitTokens ?: 100_000
                                contextLimitTokens = restored
                                providerRepository.updateGroup(
                                    group.copy(
                                        contextLimitTokens = restored,
                                        lastContextLimitTokens = restored,
                                    ),
                                )
                            } else {
                                // Stash the value before nulling the limit so the
                                // toggle can restore it, even after navigating away.
                                val stash = contextLimitTokens
                                contextLimitTokens = null
                                providerRepository.updateGroup(
                                    group.copy(
                                        contextLimitTokens = null,
                                        lastContextLimitTokens = stash
                                            ?: group.lastContextLimitTokens,
                                    ),
                                )
                            }
                        },
                    )
                    if (contextEnabled) {
                        SectionDivider(12.dp)
                        DetailValueRow(
                            label = stringResource(R.string.model_group_detail_max_context),
                            value = contextLimitLabel(contextLimitTokens),
                            onClick = { showContextPicker = true },
                        )
                    }
                }
            }
            item("defaults_note") {
                SectionNote(stringResource(R.string.model_group_detail_defaults_note))
            }

            // ── Destructive ─────────────────────────────────────────────
            item("delete_gap") { Spacer(Modifier.height(SectionDesign.SectionTopGap)) }
            item("delete_card") {
                SectionCard {
                    DetailDestructiveRow(
                        label = stringResource(R.string.model_group_detail_delete_group),
                        onClick = { showDeleteDialog = true },
                    )
                }
            }
        }
    }

    quotaSheetInstanceId?.let { id ->
        com.openminis.app.ui.quota.QuotaDetailSheet(
            instanceId = id,
            onDismiss = { quotaSheetInstanceId = null },
            halfHeight = false,
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.model_group_detail_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(stringResource(R.string.model_group_detail_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotEmpty() && trimmed != group.name) {
                            providerRepository.updateGroup(group.copy(name = trimmed))
                        }
                        showRenameDialog = false
                    },
                    enabled = renameDraft.isNotBlank(),
                ) {
                    Text(stringResource(R.string.common_save))
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showThinkingPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        MinisBottomSheet(
            onDismissRequest = { showThinkingPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.model_group_detail_intensity),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
                thinkingCases.forEach { level ->
                    DetailPickerRow(
                        label = thinkingLevelLabel(level),
                        selected = defaultThinkingLevel == level,
                        onClick = {
                            defaultThinkingLevel = level
                            providerRepository.updateGroup(
                                group.copy(defaultThinkingLevel = level),
                            )
                            showThinkingPicker = false
                        },
                    )
                }
            }
        }
    }

    if (showContextPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        MinisBottomSheet(
            onDismissRequest = { showContextPicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.model_group_detail_max_context),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                )
                CONTEXT_LIMIT_PRESETS.forEach { tokens ->
                    DetailPickerRow(
                        label = formatPresetLabel(tokens),
                        selected = contextLimitTokens == tokens,
                        onClick = {
                            contextLimitTokens = tokens
                            providerRepository.updateGroup(
                                group.copy(
                                    contextLimitTokens = tokens,
                                    lastContextLimitTokens = tokens,
                                ),
                            )
                            showContextPicker = false
                        },
                    )
                }
                DetailPickerRow(
                    label = stringResource(R.string.model_group_detail_unlimited),
                    selected = contextLimitTokens == CONTEXT_LIMIT_UNLIMITED_SENTINEL,
                    onClick = {
                        contextLimitTokens = CONTEXT_LIMIT_UNLIMITED_SENTINEL
                        providerRepository.updateGroup(
                            group.copy(
                                contextLimitTokens = CONTEXT_LIMIT_UNLIMITED_SENTINEL,
                                lastContextLimitTokens = CONTEXT_LIMIT_UNLIMITED_SENTINEL,
                            ),
                        )
                        showContextPicker = false
                    },
                )
            }
        }
    }

    // Confirm remove model from group
    entryToRemove?.let { removingId ->
        val removingEntry = config.modelEntries.find { it.id == removingId }
        AlertDialog(
            onDismissRequest = { entryToRemove = null },
            title = { Text(stringResource(R.string.model_group_detail_remove_model)) },
            text = {
                val name = removingEntry?.model?.displayName
                    ?: stringResource(R.string.model_group_detail_remove_this_model_fallback)
                Text(stringResource(R.string.model_group_detail_remove_named_model_confirm, name))
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        persistMembers(memberIds.filterNot { it == removingId })
                        entryToRemove = null
                    },
                ) {
                    Text(
                        stringResource(R.string.common_remove),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { entryToRemove = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    // Confirm delete group
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.model_group_detail_delete_group)) },
            text = {
                Text(stringResource(R.string.model_group_detail_delete_named_group_confirm, group.name))
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        providerRepository.removeGroup(groupId)
                        showDeleteDialog = false
                        onBack()
                    },
                ) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

// ── Row primitives ────────────────────────────────────────────────────────

/** Label left, current value right, chevron. 52dp, one line — same row rhythm
 *  as [SettingsValueRow] so this page reads as part of Settings. */
@Composable
private fun DetailValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
            modifier = Modifier.size(14.dp),
        )
    }
}

/** One option of a mutually exclusive pair. The tick replaces a radio control:
 *  two rows need a state, not a second visual language. 20dp boxed tick in the
 *  accent colour, identical to [SettingsChoiceRow]. */
@Composable
private fun DetailChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = AppIcons.CheckBox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Switch row: the whole row is the hit target, not just the thumb.
 *  [SettingsSwitch] keeps Material's 48dp interaction floor from inflating
 *  the row, so it stays level with the 52dp rows around it. */
@Composable
private fun DetailSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        SettingsSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A model inside the group: drag handle, glyph, name, provider, quota.
 *  Text metrics follow [SettingsRow] (14.5sp medium title, 11.5sp caption at
 *  α.62) so the member list has the same weight as every other settings card. */
@Composable
private fun MemberRow(
    title: String,
    subtitle: String?,
    subtitleTint: Color?,
    dimmed: Boolean,
    dragHandleModifier: Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.45f else 1f)
            .heightIn(min = 52.dp)
            .padding(start = 6.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // T198: the handle must be an IconButton — a bare Icon has no pointer
        // consumer, so draggableHandle() would never receive ACTION_DOWN.
        IconButton(onClick = {}, modifier = dragHandleModifier.size(34.dp)) {
            Icon(
                imageVector = AppIcons.DragHandle,
                contentDescription = stringResource(R.string.model_group_detail_drag_to_reorder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(2.dp))
        Icon(
            imageVector = AppIcons.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = subtitleTint
                        ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** Centred empty state that owns the only action available at this point. */
@Composable
private fun DetailMembersEmpty(onAddModels: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = AppIcons.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.model_group_detail_no_members_title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = stringResource(R.string.model_group_detail_no_members_desc),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        MinisButton(
            onClick = onAddModels,
            // 46dp, not the 48dp [MinisButton] default: this button sits INSIDE a
            // card, where every other element is measured against the 52dp row
            // and the 6dp card inset. At 48 it reads as a page-level primary
            // action that happens to be boxed, not as the card's last row.
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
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
                text = stringResource(R.string.model_group_detail_add_models),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** "＋ Label ›" row that closes the members card. The plus sits in a 22dp box so
 *  its label lands on the same x as a [SettingsRow] title with a leading icon. */
@Composable
private fun DetailActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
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
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
            modifier = Modifier.size(14.dp),
        )
    }
}

/** Destructive row: same anatomy as every other row, text in the error colour.
 *  A full-width red button gave the most dangerous action on the page the
 *  heaviest visual weight. */
@Composable
private fun DetailDestructiveRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
    }
}

/** One choice inside a bottom sheet: label + filled check disc, as on the
 *  model-group picker one screen up. */
@Composable
private fun DetailPickerRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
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
                    .background(MaterialTheme.colorScheme.onSurface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

// ── Labels and limits ─────────────────────────────────────────────────────

@Composable
private fun thinkingLevelLabel(level: ThinkingLevel): String = when (level) {
    ThinkingLevel.LOW -> stringResource(R.string.model_group_detail_thinking_low)
    ThinkingLevel.MEDIUM -> stringResource(R.string.model_group_detail_thinking_medium)
    ThinkingLevel.HIGH -> stringResource(R.string.model_group_detail_thinking_high)
    ThinkingLevel.XHIGH -> stringResource(R.string.model_group_detail_thinking_xhigh)
    ThinkingLevel.MAX -> stringResource(R.string.model_group_detail_thinking_max)
    ThinkingLevel.ULTRA -> stringResource(R.string.model_group_detail_thinking_ultra)
    ThinkingLevel.OFF -> stringResource(R.string.model_group_detail_thinking_low)
}

/**
 * Context cap ladder (port of iOS `ContextLimitSlider`, fa77f493): a fixed
 * 100K–1M set of stops plus "Unlimited", decoupled from member-model metadata.
 * That field is unreliable (image-output / router models report no window and
 * fall through to the 128K heuristic), and the per-model limit is already
 * enforced at request time via `min(groupLimit, modelLimit)`.
 *
 * [CONTEXT_LIMIT_UNLIMITED_SENTINEL] maps to `Int.MAX_VALUE`; the runtime
 * consumer treats anything that large as "no override".
 */
private const val CONTEXT_LIMIT_UNLIMITED_SENTINEL: Int = Int.MAX_VALUE

private val CONTEXT_LIMIT_PRESETS = (100_000..1_000_000 step 100_000).toList()

private fun formatPresetLabel(tokens: Int): String =
    if (tokens >= 1_000_000) "${tokens / 1_000_000}M" else "${tokens / 1_000}K"

@Composable
private fun contextLimitLabel(tokens: Int?): String = when {
    tokens == null -> stringResource(R.string.model_group_detail_unlimited)
    tokens >= CONTEXT_LIMIT_UNLIMITED_SENTINEL -> stringResource(R.string.model_group_detail_unlimited)
    CONTEXT_LIMIT_PRESETS.contains(tokens) -> formatPresetLabel(tokens)
    else -> "${tokens / 1000}K"
}
