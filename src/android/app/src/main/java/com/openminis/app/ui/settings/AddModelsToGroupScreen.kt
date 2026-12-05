package com.openminis.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.components.PickerModalityFilter
import com.openminis.app.ui.components.SectionDesign
import com.openminis.app.ui.components.SectionDividerInsetCard
import com.openminis.app.ui.components.SectionLabel
import com.openminis.app.ui.components.SectionNote
import com.openminis.app.ui.components.cardRow
import com.openminis.app.ui.components.modalityBadges
import com.openminis.app.ui.components.rememberModelEntryPickerSections
import com.openminis.app.ui.theme.AppIcons
import androidx.compose.material3.ButtonDefaults

/**
 * Add models to a group.
 *
 * Rebuilt on the same language as the group list and the group detail: one
 * centred top-bar title, sections announced by a 11.5sp label with a count,
 * cards that are outlined regions of the paper, and 52dp single-line rows.
 *
 * Two deliberate departures from the picker this screen used to share with the
 * chat model sheet:
 *
 *  - no per-provider collapse. A disclosure bubble on every provider header was
 *    the only chrome in the list that did not carry a decision; at 52dp a long
 *    provider (Azure, ~39 voices) is a scroll, and search is one tap away from
 *    the top of the page.
 *  - no per-row quick-test bolt. Selection is the only thing this screen is for,
 *    and a second icon on every row competed with it (the bolt is also the glyph
 *    the design explicitly rejected). Quick test still lives on the provider
 *    detail page, where a model is inspected rather than ticked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddModelsToGroupScreen(
    groupId: String,
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
) {
    val config by providerRepository.config.collectAsState()
    val group = config.modelGroups.find { it.id == groupId }

    if (group == null) {
        onBack()
        return
    }

    val existingIds = group.memberEntryIds.toSet()
    // [T-android-provider-voice] Voice-scoped picker: when the target group is
    // bound as the Voice Input/Output group, scope the shared picker by
    // modality (ASR = audio-in, TTS = audio-out). Modality filtering + System
    // virtual entry injection live inside modelEntryPickerItems (mirrors iOS
    // UnifiedModelPicker effectivePreferModality / candidateEntries).
    val modalityFilter = when (groupId) {
        config.voiceInputGroupId -> PickerModalityFilter.AUDIO_INPUT
        config.voiceOutputGroupId -> PickerModalityFilter.AUDIO_OUTPUT
        // [T-android-vision-group] Vision Group picker: only image-capable models.
        config.visionGroupId -> PickerModalityFilter.IMAGE_INPUT
        else -> null
    }
    val availableEntries = config.modelEntries.filter {
        !it.isHidden && it.id !in existingIds
    }

    val searchQuery = remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    val confirm = {
        if (selectedIds.isNotEmpty()) {
            providerRepository.updateGroup(
                group.copy(memberEntryIds = (group.memberEntryIds + selectedIds).toMutableList()),
            )
        }
        onBack()
        Unit
    }

    Scaffold(
        topBar = {
            MinisTopBar(
                title = {
                    Text(
                        text = stringResource(R.string.model_group_detail_add_models),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            AppIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.model_group_detail_back),
                        )
                    }
                },
            )
        },
        bottomBar = {
            AddModelsConfirmBar(
                count = selectedIds.size,
                onClick = confirm,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        // Resolved here (Composable context) — LazyListScope below can't call
        // stringResource. Localizes the injected System provider section label.
        val systemProviderLabel = stringResource(R.string.voice_provider_system)
        val searchSections = rememberModelEntryPickerSections(
            instances = config.instances,
            availableEntries = availableEntries,
            searchQuery = searchQuery.value,
            modalityFilter = modalityFilter,
            excludeIds = existingIds,
            systemProviderLabel = systemProviderLabel,
        )
        val sections = searchSections.sections

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            item("__search__") {
                AddModelsSearchField(
                    query = searchQuery.value,
                    onQueryChange = { searchQuery.value = it },
                )
            }

            if (sections.isEmpty()) {
                item("__empty__") {
                    Text(
                        text = stringResource(
                            if (searchQuery.value.isNotBlank()) {
                                R.string.add_models_to_group_no_match
                            } else {
                                R.string.add_models_to_group_all_in_group
                            },
                        ),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
                    )
                }
            } else {
                sections.forEachIndexed { sectionIndex, section ->
                    val instance = section.key
                    val entries = section.entries
                    val providerLabel = providerLabel(instance)

                    if (sectionIndex > 0) {
                        item("__gap_${instance.id}__") {
                            Spacer(Modifier.height(SectionDesign.SectionTopGap))
                        }
                    }
                    item("__label_${instance.id}__") {
                        SectionLabel(
                            text = providerLabel,
                            trailing = stringResource(
                                R.string.add_models_to_group_section_count,
                                entries.size,
                            ),
                        )
                    }

                    itemsIndexed(
                        entries,
                        key = { _, entry -> "entry_${instance.id}_${entry.id}" },
                    ) { index, entry ->
                        val isFirst = index == 0
                        val isLast = index == entries.lastIndex
                        val isSelected = entry.id in selectedIds
                        Column {
                            if (!isFirst) SectionDividerInsetCard(12.dp)
                            Box(modifier = Modifier.cardRow(isFirst = isFirst, isLast = isLast)) {
                                AddModelsRow(
                                    title = entry.model.displayName,
                                    detail = modelDetail(entry.model.id, entry.model),
                                    selected = isSelected,
                                    onToggle = {
                                        selectedIds = if (isSelected) {
                                            selectedIds - entry.id
                                        } else {
                                            selectedIds + entry.id
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (selectedIds.isNotEmpty()) {
                item("__note__") {
                    SectionNote(stringResource(R.string.add_models_to_group_selected_note))
                }
            }

            // [T-picker-search-cap] Say when a search was truncated.
            if (searchQuery.value.isNotBlank() && searchSections.truncated) {
                item("__capped__") {
                    Text(
                        text = stringResource(
                            R.string.model_picker_search_capped,
                            searchSections.shown,
                            searchSections.totalMatches,
                        ),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

/** Paper-coloured search field: same box as the Settings root page's search. */
@Composable
private fun AddModelsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    Row(
        modifier = Modifier
            .padding(top = 8.dp, start = 16.dp, end = 16.dp, bottom = 4.dp)
            .fillMaxWidth()
            .height(38.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape = shape,
            )
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.add_models_to_group_search_models),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = stringResource(R.string.add_models_to_group_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/** One selectable model. 52dp, title + id/badges caption, tick at the end. */
@Composable
private fun AddModelsRow(
    title: String,
    detail: String,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (selected) {
                AppIcons.CheckBox
            } else {
                AppIcons.RadioButtonUnchecked
            },
            contentDescription = null,
            tint = if (selected) {
                // Warm ink, not the accent: the tick is a state, and a blue mark
                // was the only saturated thing on an otherwise monochrome page.
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
            },
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Bottom action: the only way selection leaves this screen. */
@Composable
private fun AddModelsConfirmBar(count: Int, onClick: () -> Unit) {
    val enabled = count > 0
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            MinisButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                shape = RoundedCornerShape(12.dp),
                colors = if (enabled) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                },
                elevation = null,
            ) {
                Text(
                    text = if (enabled) {
                        stringResource(R.string.add_models_to_group_add_count, count)
                    } else {
                        stringResource(R.string.model_group_detail_add_models)
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun providerLabel(instance: ProviderInstance): String =
    instance.label.ifEmpty { instance.providerType.displayName }

/** Caption under a model name: the raw id, then its non-text modalities. */
private fun modelDetail(id: String, model: com.openminis.app.data.model.LLMModel): String {
    val badges = modalityBadges(model)
    return if (badges.isEmpty()) id else "$id · ${badges.joinToString("/")}"
}



