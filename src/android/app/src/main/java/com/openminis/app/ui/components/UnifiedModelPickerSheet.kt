package com.openminis.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.model.ModelEntry
import com.openminis.app.data.model.ModelGroup
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.RoutingStrategy
import com.openminis.app.data.model.SystemVoiceEntries
import com.openminis.app.data.model.SystemVoiceIds
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.speech.VoiceOutputState
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.MinisModalBottomSheet

/**
 * [T-android-unified-model-picker] Android counterpart of iOS UnifiedModelPicker,
 * rebuilt on the iOS 26 Liquid Glass sheet architecture:
 * - Uses [MinisModalBottomSheet] for glass elevation & translucency.
 * - Top scenario header + circular close icon button instead of orphan "Done" text.
 * - Integrated search field + segmented "All / Group" scope toggle.
 * - Left-aligned brand/voice vector icons and right-aligned Quick Test + standard ring checkmark,
 *   eliminating the previous colliding left check circle + logo and single-model card bloat.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UnifiedModelPickerSheet(
    providerRepository: ProviderRepository,
    title: String,
    modalityFilter: PickerModalityFilter,
    /** The bound group (iOS groupScope .single); null hides the section. */
    boundGroup: ModelGroup?,
    boundGroupName: String?,
    /** Current override entry id; null = follow the bound group. */
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    onEditGroups: (() -> Unit)? = null,
    onEditProvider: ((instanceId: String) -> Unit)? = null,
) {
    val config by providerRepository.config.collectAsState()
    var quickTestEntry by remember { mutableStateOf<ModelEntry?>(null) }
    var searchText by remember { mutableStateOf("") }
    var groupExpanded by remember { mutableStateOf(false) }

    val pickerContext = androidx.compose.ui.platform.LocalContext.current
    var systemVoices by remember {
        mutableStateOf(emptyList<com.openminis.app.speech.SystemTtsVoiceCatalog.SystemVoice>())
    }
    val pickedSystemVoice by com.openminis.app.speech.VoiceOutputState
        .systemVoiceName.collectAsState()
    androidx.compose.runtime.LaunchedEffect(modalityFilter) {
        if (modalityFilter == PickerModalityFilter.AUDIO_OUTPUT) {
            com.openminis.app.speech.VoiceOutputState.init(pickerContext)
            systemVoices = com.openminis.app.speech.SystemTtsVoiceCatalog.voices(pickerContext)
        }
    }

    var collapsedInstanceIds by remember { mutableStateOf(setOf<String>()) }
    var pickerScope by remember { mutableStateOf(PickerScope.ALL) }

    fun select(id: String?) {
        onSelect(id)
        onDismiss()
    }

    val query = rememberDebouncedQuery(searchText)
    fun matches(text: String): Boolean = query.isEmpty() || ModelSearch.score(text, query) > 0

    val activeGroupMemberId = remember(config, modalityFilter) {
        when (modalityFilter) {
            PickerModalityFilter.AUDIO_INPUT ->
                providerRepository.activeVoiceGroupMemberId(output = false)
            PickerModalityFilter.AUDIO_OUTPUT ->
                providerRepository.activeVoiceGroupMemberId(output = true)
            else -> null
        }
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardColor = if (isDark) {
        Color(0xFF1D222E).copy(alpha = 0.84f)
    } else {
        Color.White.copy(alpha = 0.86f)
    }
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }
    val cardShape = RoundedCornerShape(18.dp)

    MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .background(
                            color = ChatColors.secondaryText.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(2.dp),
                        ),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding(),
        ) {
            // 顶部重构 Header：左情景主标题 + 右水晶圆形关闭按钮（替代孤立蓝色「完成」）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!boundGroupName.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = boundGroupName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.10f)
                            else Color.Black.copy(alpha = 0.06f),
                        )
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.model_picker_done),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // 搜索栏 + 一体化分段胶囊并排布局
            val groupMemberIds = remember(boundGroup) {
                boundGroup?.memberEntryIds?.toSet() ?: emptySet()
            }
            val allScopedCount = remember(config, modalityFilter) {
                config.modelEntries.count { !it.isHidden && modalityFilter.matches(it.model) }
            }
            val groupScopedCount = remember(config, boundGroup) {
                groupMemberIds.count { id ->
                    config.modelEntries.any { it.id == id } ||
                        SystemVoiceEntries.resolve(id) != null
                }
            }

            val searchInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BasicTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.5.sp,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    interactionSource = searchInteraction,
                    decorationBox = { innerTextField ->
                        OutlinedTextFieldDefaults.DecorationBox(
                            value = searchText,
                            visualTransformation = VisualTransformation.None,
                            innerTextField = innerTextField,
                            placeholder = {
                                Text(
                                    stringResource(R.string.model_picker_search_placeholder),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            label = null,
                            leadingIcon = {
                                Icon(
                                    AppIcons.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            trailingIcon = {
                                if (searchText.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchText = "" },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            AppIcons.Close,
                                            contentDescription = stringResource(R.string.model_picker_search_clear),
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            enabled = true,
                            isError = false,
                            interactionSource = searchInteraction,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = cardBorderColor,
                                unfocusedContainerColor = cardColor,
                                focusedContainerColor = cardColor,
                            ),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                            container = {
                                OutlinedTextFieldDefaults.Container(
                                    enabled = true,
                                    isError = false,
                                    interactionSource = searchInteraction,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = cardBorderColor,
                                        unfocusedContainerColor = cardColor,
                                        focusedContainerColor = cardColor,
                                    ),
                                    shape = RoundedCornerShape(50),
                                )
                            },
                        )
                    },
                )
                if (boundGroup != null) {
                    PickerScopeSegmented(
                        allLabel = stringResource(R.string.model_picker_scope_all),
                        allCount = allScopedCount,
                        groupLabel = stringResource(R.string.model_picker_scope_group),
                        groupCount = groupScopedCount,
                        selectedScope = pickerScope,
                        onSelectScope = { pickerScope = it },
                        isDark = isDark,
                    )
                }
            }

            val unifiedPickerScrollGuard = rememberSheetScrollGuard()

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .nestedScroll(unifiedPickerScrollGuard),
            ) {
                // ── Model Groups card ──
                if (boundGroup != null && matches(boundGroupName ?: "")) {
                    item("group_card") {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(cardShape)
                                .background(cardColor)
                                .border(0.6.dp, cardBorderColor, cardShape),
                        ) {
                            val editTrailing: (@Composable () -> Unit)? =
                                if (onEditGroups == null) null else {
                                    {
                                        Text(
                                            text = stringResource(R.string.model_picker_groups_edit),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(end = 6.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable(onClick = onEditGroups)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            PickerSectionHeader(
                                stringResource(R.string.model_picker_groups_section),
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(end = 12.dp, top = 8.dp),
                                    ) {
                                        editTrailing?.invoke()
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                                )
                                                .clickable { groupExpanded = !groupExpanded },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                if (groupExpanded) AppIcons.KeyboardArrowUp
                                                else AppIcons.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                            )
                            val groupSelected =
                                selectedId == null ||
                                    boundGroup.memberEntryIds.contains(selectedId)
                            val routingLabel = when (boundGroup.routingStrategy) {
                                RoutingStrategy.fallback -> stringResource(R.string.model_group_detail_fallback)
                                RoutingStrategy.loadBalance -> stringResource(R.string.model_group_detail_load_balance)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { select(null) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF2353B8).copy(alpha = 0.11f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        AppIcons.Layers,
                                        contentDescription = null,
                                        tint = Color(0xFF2353B8),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            boundGroupName ?: "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = routingLabel,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF2353B8),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF2353B8).copy(alpha = 0.10f))
                                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        stringResource(
                                            R.string.voice_input_picker_group_models,
                                            boundGroup.memberEntryIds.count { id ->
                                                config.modelEntries.any { it.id == id } ||
                                                    SystemVoiceEntries.resolve(id) != null
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                SelectionMark(selected = groupSelected)
                            }
                            if (groupExpanded && pickerScope == PickerScope.ALL) {
                                val members = boundGroup.memberEntryIds.mapNotNull { id ->
                                    config.modelEntries.find { it.id == id }
                                        ?: SystemVoiceEntries.resolve(id)
                                }
                                members.forEach { entry ->
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    )
                                    val inst = config.instances.find { it.id == entry.providerInstanceId }
                                    val isActive = if (selectedId != null) {
                                        selectedId == entry.id
                                    } else {
                                        entry.id == activeGroupMemberId
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { select(entry.id) }
                                            .padding(start = 24.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        UnifiedRowIconBox(
                                            inst = inst,
                                            modelIdOrName = entry.model.id,
                                            customIconToken = entry.customIcon,
                                            isOfflineVoice = entry.model.id == SystemVoiceIds.SYSTEM_ASR_OFFLINE,
                                            isDark = isDark,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        FitOrWrapLine(
                                            modifier = Modifier.weight(1f),
                                            lead = {
                                                Text(
                                                    entry.model.displayName.ifBlank { entry.model.id },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            },
                                            tags = {
                                                if (isActive && selectedId == null) ModelActiveBadge()
                                            },
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        SelectionMark(selected = isActive)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }

                // 当切换到「分组」视图时：直接呈现有序回退链卡片（#1 首选 / #2 / #3），清晰对齐图 3 场景 8
                if (boundGroup != null && pickerScope == PickerScope.GROUP) {
                    val chainMembers = boundGroup.memberEntryIds
                        .mapNotNull { id ->
                            config.modelEntries.find { it.id == id }
                                ?: SystemVoiceEntries.resolve(id)
                        }
                        .filter { matches(it.model.displayName) || matches(it.baseModel.id) }
                    if (chainMembers.isNotEmpty()) {
                        item("group_chain_card") {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clip(cardShape)
                                    .background(cardColor)
                                    .border(0.6.dp, cardBorderColor, cardShape),
                            ) {
                                PickerSectionHeader(
                                    label = boundGroupName ?: stringResource(R.string.model_picker_groups_section),
                                )
                                chainMembers.forEachIndexed { idx, entry ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        )
                                    }
                                    val inst = config.instances.find { it.id == entry.providerInstanceId }
                                    val isActive = if (selectedId != null) {
                                        selectedId == entry.id
                                    } else {
                                        entry.id == activeGroupMemberId
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { select(entry.id) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        UnifiedRowIconBox(
                                            inst = inst,
                                            modelIdOrName = entry.model.id,
                                            customIconToken = entry.customIcon,
                                            isOfflineVoice = entry.model.id == SystemVoiceIds.SYSTEM_ASR_OFFLINE,
                                            isDark = isDark,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = "#${idx + 1}",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isActive) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(
                                                            if (isActive) Color(0xFF10B981).copy(alpha = 0.14f)
                                                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                                        )
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                )
                                                if (isActive && selectedId == null) ModelActiveBadge()
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = entry.model.displayName.ifBlank { entry.model.id },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            val badges = modalityBadges(entry.model)
                                            FitOrWrapLine(
                                                separator = if (badges.isNotEmpty()) {
                                                    { ModelRowSeparatorDot() }
                                                } else null,
                                                lead = {
                                                    val ctx = entry.model.contextWindowTokens
                                                    Text(
                                                        text = if (ctx > 0) "${entry.baseModel.id} · ${contextWindowLabel(ctx)}" else entry.baseModel.id,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                },
                                                tags = { badges.forEach { badge -> UnifiedModalityBadge(badge, modalityFilter) } },
                                            )
                                        }
                                        if (inst != null) {
                                            QuickTestIconButton(
                                                onClick = { quickTestEntry = entry },
                                                isDark = isDark,
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        SelectionMark(selected = isActive)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }

                // ── System card（补齐专属声波图标 + 右对齐圆环勾选）──
                val systemEntries = modalityFilter.systemEntries()
                    .filter { matches(it.model.displayName) }
                if (systemEntries.isNotEmpty() && pickerScope == PickerScope.ALL) {
                    item("system_card") {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(cardShape)
                                .background(cardColor)
                                .border(0.6.dp, cardBorderColor, cardShape),
                        ) {
                            PickerSectionHeader(stringResource(R.string.voice_input_picker_system))
                            systemEntries.forEachIndexed { i, entry ->
                                if (i > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    )
                                }
                                val isOffline = entry.model.id == SystemVoiceIds.SYSTEM_ASR_OFFLINE
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (modalityFilter == PickerModalityFilter.AUDIO_OUTPUT) {
                                                VoiceOutputState.setSystemVoice(null, null)
                                            }
                                            select(entry.id)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val systemInEffect =
                                        (if (selectedId != null) selectedId == entry.id
                                        else entry.id == activeGroupMemberId) &&
                                            (modalityFilter != PickerModalityFilter.AUDIO_OUTPUT ||
                                                pickedSystemVoice == null)
                                    UnifiedRowIconBox(
                                        inst = null,
                                        modelIdOrName = entry.model.id,
                                        customIconToken = null,
                                        isOfflineVoice = isOffline,
                                        isDark = isDark,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                entry.model.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (systemInEffect && selectedId == null) {
                                                Spacer(Modifier.width(6.dp))
                                                ModelActiveBadge()
                                            }
                                        }
                                        Text(
                                            systemEntrySubtitle(entry),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    SelectionMark(selected = systemInEffect)
                                }
                            }
                            if (modalityFilter == PickerModalityFilter.AUDIO_OUTPUT) {
                                systemVoices
                                    .filter { matches(it.label) }
                                    .forEach { v ->
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        )
                                        val sysId = systemEntries.firstOrNull()?.id
                                        val voiceSelected = selectedId == sysId && pickedSystemVoice == v.name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    VoiceOutputState.setSystemVoice(v.name, v.label)
                                                    select(sysId)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            UnifiedRowIconBox(
                                                inst = null,
                                                modelIdOrName = SystemVoiceIds.SYSTEM_TTS,
                                                customIconToken = null,
                                                isOfflineVoice = false,
                                                isDark = isDark,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(v.label, style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    v.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            SelectionMark(selected = voiceSelected)
                                        }
                                    }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                // ── Per-provider cards（对单模型服务商自动紧凑归并；多模型保持独立折叠卡；动作右置消除撞车）──
                val entriesByInstance = if (pickerScope == PickerScope.ALL) {
                    config.instances
                        .filter { it.isEnabled }
                        .mapNotNull { inst ->
                            val sectionEntries = com.openminis.app.data.repository.ModelEntryRanking
                                .sortedByReleaseRank(
                                    config.modelEntries.filter { e ->
                                        e.providerInstanceId == inst.id && !e.isHidden &&
                                            modalityFilter.matches(e.model)
                                    },
                                )
                            val entries = if (matches(inst.label.ifEmpty { inst.providerType.displayName })) sectionEntries
                                else ModelSearch.rank(sectionEntries, query)
                            if (entries.isEmpty()) null else inst to entries
                        }
                } else {
                    emptyList()
                }
                val singleModelProviders = entriesByInstance.filter { it.second.size == 1 }
                val multiModelProviders = entriesByInstance.filter { it.second.size > 1 }

                if (singleModelProviders.isNotEmpty()) {
                    item("compact_providers_card") {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(cardShape)
                                .background(cardColor)
                                .border(0.6.dp, cardBorderColor, cardShape),
                        ) {
                            singleModelProviders.forEachIndexed { idx, (inst, entries) ->
                                val entry = entries.first()
                                if (idx > 0) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                    )
                                }
                                val providerName = inst.label.ifEmpty { inst.providerType.displayName }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { select(entry.id) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    UnifiedRowIconBox(
                                        inst = inst,
                                        modelIdOrName = entry.model.id,
                                        customIconToken = entry.customIcon,
                                        isOfflineVoice = false,
                                        isDark = isDark,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = providerName,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (onEditProvider != null) {
                                                Text(
                                                    text = stringResource(R.string.model_picker_groups_edit),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .clickable { onEditProvider(inst.id) }
                                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            entry.model.displayName.ifBlank { entry.model.id },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        val badges = modalityBadges(entry.model)
                                        FitOrWrapLine(
                                            separator = if (badges.isNotEmpty()) {
                                                { ModelRowSeparatorDot() }
                                            } else null,
                                            lead = {
                                                val ctx = entry.model.contextWindowTokens
                                                Text(
                                                    text = if (ctx > 0) "${entry.baseModel.id} · ${contextWindowLabel(ctx)}" else entry.baseModel.id,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            tags = { badges.forEach { badge -> UnifiedModalityBadge(badge, modalityFilter) } },
                                        )
                                    }
                                    QuickTestIconButton(
                                        onClick = { quickTestEntry = entry },
                                        isDark = isDark,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    SelectionMark(selected = selectedId == entry.id)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }

                multiModelProviders.forEach { (inst, entries) ->
                    item("p_${inst.id}") {
                        val collapsed = collapsedInstanceIds.contains(inst.id)
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(cardShape)
                                .background(cardColor)
                                .border(0.6.dp, cardBorderColor, cardShape),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val providerName = inst.label.ifEmpty { inst.providerType.displayName }
                                Text(
                                    providerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                val selectedInSection = entries.count { e ->
                                    if (selectedId != null) e.id == selectedId
                                    else e.id == activeGroupMemberId
                                }
                                Text(
                                    text = stringResource(
                                        R.string.model_picker_section_count,
                                        selectedInSection,
                                        entries.size,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                if (onEditProvider != null) {
                                    val editLabel = stringResource(R.string.model_picker_edit_provider, providerName)
                                    Text(
                                        stringResource(R.string.model_picker_groups_edit),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onEditProvider(inst.id) }
                                            .semantics { contentDescription = editLabel }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                        .clickable {
                                            collapsedInstanceIds =
                                                if (collapsed) collapsedInstanceIds - inst.id
                                                else collapsedInstanceIds + inst.id
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (collapsed) AppIcons.KeyboardArrowDown
                                        else AppIcons.KeyboardArrowUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!collapsed) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp),
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                )
                                entries.forEachIndexed { i, entry ->
                                    if (i > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 62.dp, end = 14.dp),
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { select(entry.id) }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        UnifiedRowIconBox(
                                            inst = inst,
                                            modelIdOrName = entry.model.id,
                                            customIconToken = entry.customIcon,
                                            isOfflineVoice = false,
                                            isDark = isDark,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                entry.model.displayName.ifBlank { entry.model.id },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            val badges = modalityBadges(entry.model)
                                            FitOrWrapLine(
                                                separator = if (badges.isNotEmpty()) {
                                                    { ModelRowSeparatorDot() }
                                                } else null,
                                                lead = {
                                                    val ctx = entry.model.contextWindowTokens
                                                    Text(
                                                        text = if (ctx > 0) "${entry.baseModel.id} · ${contextWindowLabel(ctx)}" else entry.baseModel.id,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                },
                                                tags = { badges.forEach { badge -> UnifiedModalityBadge(badge, modalityFilter) } },
                                            )
                                        }
                                        QuickTestIconButton(
                                            onClick = { quickTestEntry = entry },
                                            isDark = isDark,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        SelectionMark(selected = selectedId == entry.id)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
                item("bottom_pad") { Spacer(Modifier.padding(12.dp)) }
            }
        }
    }

    quickTestEntry?.let { entry ->
        QuickTestSheet(
            entry = entry,
            providerRepository = providerRepository,
            onDismiss = { quickTestEntry = null },
        )
    }
}

@Composable
private fun PickerSectionHeader(
    label: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, top = 12.dp, bottom = 6.dp),
        )
        trailing?.invoke()
    }
}

/** 统一样式的标准圆环勾选图标，匹配全 App 交互规范。 */
@Composable
private fun SelectionMark(selected: Boolean) {
    if (selected) {
        Icon(
            imageVector = AppIcons.CheckBox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(21.dp),
        )
    } else {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(
                    width = 1.4.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f),
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
private fun UnifiedRowIconBox(
    inst: ProviderInstance?,
    modelIdOrName: String,
    customIconToken: String?,
    isOfflineVoice: Boolean,
    isDark: Boolean,
) {
    val bgTint = when {
        inst == null && isOfflineVoice -> Color(0xFF059669).copy(alpha = if (isDark) 0.18f else 0.11f)
        inst == null -> Color(0xFF2353B8).copy(alpha = if (isDark) 0.20f else 0.10f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color(0xFFF6F4EE)
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgTint),
        contentAlignment = Alignment.Center,
    ) {
        if (inst != null) {
            com.openminis.app.ui.theme.ModelVariantIcon(
                modelIdOrName = modelIdOrName,
                fallbackProviderType = inst.providerType,
                size = 22.dp,
                customIconToken = customIconToken,
                fallbackCustomIconToken = inst.customIcon,
            )
        } else {
            Icon(
                imageVector = AppIcons.RecordVoiceOver,
                contentDescription = null,
                tint = if (isOfflineVoice) Color(0xFF059669) else Color(0xFF2353B8),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun QuickTestIconButton(
    onClick: () -> Unit,
    isDark: Boolean,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.08f)
                else Color.Black.copy(alpha = 0.045f),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.Bolt,
            contentDescription = stringResource(R.string.quicktest_button),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
    }
}

@Composable
private fun UnifiedModalityBadge(
    badge: String,
    modalityFilter: PickerModalityFilter,
) {
    val highlight = badge == "audio" &&
        (modalityFilter == PickerModalityFilter.AUDIO_INPUT || modalityFilter == PickerModalityFilter.AUDIO_OUTPUT)
    Text(
        badge,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .background(
                if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
    )
}

private enum class PickerScope { ALL, GROUP }

@Composable
private fun PickerScopeSegmented(
    allLabel: String,
    allCount: Int,
    groupLabel: String,
    groupCount: Int,
    selectedScope: PickerScope,
    onSelectScope: (PickerScope) -> Unit,
    isDark: Boolean,
) {
    val trackBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.055f)
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(trackBg)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            Triple(PickerScope.ALL, allLabel, allCount),
            Triple(PickerScope.GROUP, groupLabel, groupCount),
        ).forEach { (scope, label, count) ->
            val selected = selectedScope == scope
            val pillBg = when {
                selected && isDark -> MaterialTheme.colorScheme.primary
                selected -> Color.White
                else -> Color.Transparent
            }
            val fgColor = when {
                selected && isDark -> Color.White
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(pillBg)
                    .clickable { onSelectScope(scope) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fgColor,
                    maxLines = 1,
                )
                Text(
                    text = count.toString(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = fgColor.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Subtitle for the injected System virtual rows, keyed on the model id. */
@Composable
private fun systemEntrySubtitle(entry: ModelEntry): String = when (entry.model.id) {
    SystemVoiceIds.SYSTEM_TTS -> stringResource(R.string.voice_system_tts_subtitle)
    SystemVoiceIds.SYSTEM_ASR_ONLINE -> stringResource(R.string.voice_system_online_subtitle)
    SystemVoiceIds.SYSTEM_ASR_OFFLINE -> stringResource(R.string.voice_system_offline_subtitle)
    else -> ""
}
