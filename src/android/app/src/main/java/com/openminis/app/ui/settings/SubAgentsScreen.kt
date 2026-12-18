package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.MinisApp
import com.openminis.app.R
import com.openminis.app.data.model.SubAgentDefinition
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.data.model.SubAgentLimits
import com.openminis.app.data.model.SubAgentRoster
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.provider.effectiveMaxThinkingLevel
import com.openminis.app.tools.AgentToolSwitch

/** [T-sub-agents-v1] Sentinel id for a definition being created. */
internal const val DRAFT_AGENT_ID = "__new__"

/**
 * [T-sub-agents-v1] Settings › Sub Agents — the roster the main model delegates
 * to by name.
 *
 * Port of iOS HelperSettingsView. The list is the disclosure order the model
 * sees, and the built-in is always first and cannot be deleted, so the roster
 * can never be empty — `subagent_task.agent` always has at least one valid
 * value.
 */
@Composable
fun SubAgentsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val repo = remember { (context.applicationContext as MinisApp).providerRepository }
    // Re-read on every recomposition rather than caching: an edit made on the
    // detail screen must be visible on the way back, and the roster is bounded
    // at 10 so re-normalising is free.
    var generation by remember { mutableStateOf(0) }
    val roster = remember(generation) { repo.subAgents }

    // [T-android-subagent-settings-parity] This page OWNS the agents switch,
    // matching iOS HelperSettingsView: one place to look, no cross-reference to
    // keep in sync with Settings > Tools.
    var agentsEnabled by remember { mutableStateOf(AgentToolSwitch.AGENTS.isEnabled(context)) }

    SettingsScaffold(title = stringResource(R.string.sub_agents_title), onBack = onBack) {
        SettingsSection(footer = stringResource(R.string.agent_settings_allow_footer)) {
            // [T-paper-subagents] SettingsSwitchRow carries the second line too:
            // its `subtitle` slot exists for exactly this, so the row no longer
            // needs a local copy of the component that drifted to 16dp padding
            // and bodyLarge type while the shared row used 12dp and 14.5.
            SettingsSwitchRow(
                title = stringResource(R.string.sub_agents_title),
                subtitle = SubAgentDefinition.TOOL_NAME,
                checked = agentsEnabled,
                onCheckedChange = {
                    agentsEnabled = it
                    AgentToolSwitch.AGENTS.setEnabled(context, it)
                },
                showDivider = false,
            )
        }
        // Dimmed but still editable when the switch is off: off means "not
        // offered to the model", not "cannot be configured" — the same rule the
        // other tool switches follow. Matches iOS's .opacity(enabled ? 1 : 0.5).
        Column(Modifier.alpha(if (agentsEnabled) 1f else 0.5f)) {
        SettingsSection(
            header = stringResource(R.string.sub_agents_list_header),
            footer = stringResource(R.string.sub_agents_list_footer),
        ) {
            roster.forEachIndexed { i, def ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SubAgentRosterRow(
                            name = def.displayName(context),
                            isBuiltIn = def.isBuiltIn,
                            description = def.displayDescription(context),
                            modelLabel = def.modelGroupId?.let { repo.group(it)?.name }
                                ?: stringResource(R.string.sub_agent_model_auto),
                            onClick = { onOpen(def.id) },
                            showDivider = i < roster.lastIndex,
                        )
                    }
                    // [T-android-subagent-settings-parity] Order IS meaningful:
                    // it is the order the roster is disclosed to the model, so
                    // iOS exposes drag-to-reorder. Up/down buttons instead of a
                    // drag handle because this screen is a plain settings list,
                    // not the reorderable LazyColumn Model Groups is built on —
                    // the capability is what matters, and the repo API
                    // (reorderSubAgents) already existed with no caller.
                    //
                    // The built-in is pinned to index 0 by normalize(), so it
                    // can neither move nor be displaced by the row below it.
                    if (roster.size > 1 && !def.isBuiltIn) {
                        // [T-paper-subagents] 48dp M3 icon buttons put two grey
                        // discs at the card edge and read as buttons on a page
                        // that has none. These are 30dp targets with an 18dp
                        // ink chevron — the same "glyph, no container" rule the
                        // rest of settings follows — dimmed to 22% when the
                        // move is not possible.
                        RosterArrow(
                            up = true,
                            enabled = i > 1,
                            label = stringResource(R.string.sub_agents_move_up),
                            onClick = { move(repo, roster, i, i - 1); generation++ },
                        )
                        RosterArrow(
                            up = false,
                            enabled = i < roster.lastIndex,
                            label = stringResource(R.string.sub_agents_move_down),
                            onClick = { move(repo, roster, i, i + 1); generation++ },
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
        if (roster.size < SubAgentLimits.MAX_COUNT) {
            SettingsSection {
                SettingsRow(
                    title = stringResource(R.string.sub_agents_add),
                    onClick = {
                        // [T-sub-agents-v1] Nothing is persisted yet: a
                        // nameless definition is dropped by normalize (the name
                        // is the tool schema's enum value), so writing one here
                        // and reading the roster back would lose the row the
                        // editor is about to open. The editor persists on the
                        // first valid save instead.
                        onOpen(DRAFT_AGENT_ID)
                    },
                    showChevron = false,
                    showDivider = false,
                    trailing = {
                        Text(
                            text = stringResource(R.string.common_add),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }
        } else {
            SettingsSection {
                Text(
                    stringResource(R.string.sub_agents_limit_reached, SubAgentLimits.MAX_COUNT),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }
        }
    }
}

/**
 * [T-sub-agents-v1] One definition's editor.
 *
 * The built-in's name and description are read-only: they are the tool-schema
 * enum value and the roster text the model reads, and both are canonical
 * English restored on every load. Its model and instructions ARE editable —
 * those are the user's own choices.
 */
@Composable
fun SubAgentDetailScreen(agentId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { (context.applicationContext as MinisApp).providerRepository }
    val isDraft = agentId == DRAFT_AGENT_ID
    val original = remember(agentId) {
        if (isDraft) {
            SubAgentDefinition(name = "", description = "", sortOrder = repo.subAgents.size)
        } else {
            repo.subAgent(agentId)
        }
    }
    if (original == null) {
        // Deleted from another screen while this one was open.
        SettingsScaffold(title = stringResource(R.string.sub_agents_title), onBack = onBack) {}
        return
    }

    var name by remember(agentId) { mutableStateOf(original.name) }
    var description by remember(agentId) { mutableStateOf(original.description) }
    var instructions by remember(agentId) { mutableStateOf(original.instructions) }
    var groupId by remember(agentId) { mutableStateOf(original.modelGroupId) }
    var thinking by remember(agentId) { mutableStateOf(original.thinkingLevelOverride) }
    var error by remember(agentId) { mutableStateOf<String?>(null) }

    val groups = remember { repo.config.value.modelGroups.toList() }
    val nameTaken = stringResource(R.string.sub_agent_name_taken)
    val nameRequired = stringResource(R.string.sub_agent_name_required)

    // [T-paper-name-field] Returns whether the write went through. The screen's
    // only save affordance is the back arrow, so a rejected name used to set
    // `error` and then leave the page anyway — the warning was never seen and
    // the draft was silently dropped.
    fun persist(): Boolean {
        if (original.isBuiltIn) {
            // Name and description are fixed; only the user's own fields move.
            repo.upsertSubAgent(
                original.copy(
                    instructions = instructions,
                    modelGroupId = groupId,
                    thinkingLevelOverride = thinking,
                ),
            )
            error = null
            return true
        }
        val trimmed = name.trim()
        if (trimmed.isEmpty()) { error = nameRequired; return false }
        // The name is an identifier the model emits, so a duplicate would make
        // resolution ambiguous — first match wins and the user cannot tell why.
        val clash = repo.subAgents.any {
            it.id != original.id && SubAgentRoster.nameKey(it.name) == SubAgentRoster.nameKey(trimmed)
        }
        if (clash) { error = nameTaken; return false }
        error = null
        repo.upsertSubAgent(
            original.copy(
                name = trimmed,
                description = description.trim(),
                instructions = instructions,
                modelGroupId = groupId,
                thinkingLevelOverride = thinking,
            ),
        )
        return true
    }

    SettingsScaffold(
        title = original.displayName(context).ifEmpty { stringResource(R.string.sub_agents_title) },
        // Only leave once the write lands: a blank or duplicate name keeps the
        // user here with the field marked, instead of closing and losing it.
        onBack = { if (persist()) onBack() },
    ) {
        if (original.isBuiltIn) {
            SettingsSection(footer = stringResource(R.string.sub_agent_builtin_note)) {
                SettingsValueRow(
                    title = stringResource(R.string.sub_agent_name),
                    value = original.displayName(context),
                    showDivider = false,
                )
            }
        } else {
            // [T-paper-name-field] Was SectionTextField(rowLabel = …): a label
            // on the left with a right-aligned caret, which on an EMPTY field
            // parked the caret against the right border inside a tall blank
            // card and looked broken. It is the same field as 描述 below now —
            // label above, 4% wash box, text starting at the left edge — so a
            // first-time user sees where to type.
            SettingsSection(footer = error) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SettingsTextArea(
                        label = stringResource(R.string.sub_agent_name),
                        value = name,
                        // Typing clears the warning: it is only ever about the
                        // name being empty or taken, so leaving it up while the
                        // user fixes it kept the field red the whole time.
                        onValueChange = { name = it; if (error != null) error = null },
                        singleLine = true,
                        maxLength = SubAgentLimits.NAME_MAX_LENGTH,
                        isError = error != null,
                        placeholder = stringResource(R.string.sub_agent_name_hint),
                    )
                    FieldCounter(name.length, SubAgentLimits.NAME_MAX_LENGTH, Modifier.padding(end = 12.dp))
                }
            }
            SettingsSection(footer = stringResource(R.string.sub_agent_description_footer)) {
                Column(Modifier.padding(bottom = 8.dp)) {
                    SettingsTextArea(
                        label = stringResource(R.string.sub_agent_description),
                        value = description,
                        onValueChange = { description = it },
                        minLines = 2,
                        maxLength = SubAgentLimits.DESCRIPTION_MAX_LENGTH,
                    )
                    FieldCounter(description.length, SubAgentLimits.DESCRIPTION_MAX_LENGTH, Modifier.padding(end = 12.dp))
                }
            }
        }

        // [T-android-subagent-settings-parity] Two footers, as iOS has: the
        // built-in's instructions are the default for EVERY delegation that
        // names no agent, while a custom agent's apply only to itself. Without
        // saying so, a user would reasonably read the built-in's box as a
        // global prefix — it deliberately is not.
        SettingsSection(
            footer = stringResource(
                if (original.isBuiltIn) R.string.sub_agent_instructions_footer_builtin
                else R.string.sub_agent_instructions_footer,
            ),
        ) {
            Column(Modifier.padding(bottom = 8.dp)) {
                SettingsTextArea(
                    label = stringResource(R.string.sub_agent_instructions),
                    value = instructions,
                    onValueChange = { instructions = it },
                    minLines = 3,
                    maxLength = SubAgentLimits.INSTRUCTIONS_MAX_LENGTH,
                )
                FieldCounter(instructions.length, SubAgentLimits.INSTRUCTIONS_MAX_LENGTH, Modifier.padding(end = 12.dp))
            }
        }

        SettingsSection(
            header = stringResource(R.string.sub_agent_model),
            footer = stringResource(R.string.sub_agent_model_footer),
        ) {
            SettingsChoiceRow(
                title = stringResource(R.string.sub_agent_model_auto),
                selected = groupId == null,
                onSelect = { groupId = null; persist() },
            )
            groups.forEachIndexed { i, g ->
                SettingsChoiceRow(
                    title = g.name,
                    selected = groupId == g.id,
                    onSelect = { groupId = g.id; persist() },
                    showDivider = i < groups.lastIndex,
                )
            }
        }

        // [T-subagent-thinking-override] Same shape as a Model Group's Session
        // Defaults: a switch for "set one at all", then an intensity picker.
        SettingsSection(
            header = stringResource(R.string.sub_agent_reasoning),
            footer = stringResource(
                if (thinking == null) R.string.sub_agent_reasoning_footer_off
                else R.string.sub_agent_reasoning_footer_on,
            ),
        ) {
            val on = thinking != null
            SettingsSwitchRow(
                title = stringResource(R.string.sub_agent_reasoning_override),
                checked = on,
                onCheckedChange = { enabled ->
                    thinking = if (enabled) (thinking ?: ThinkingLevel.MEDIUM) else null
                    persist()
                },
                // [T-paper-icons] A reasoning override is a dial on effort;
                // the brain glyph was unreadable at 22dp and the chip read as hardware.
                icon = AppIcons.Speed,
                showDivider = on,
            )
            if (on) {
                // Ceiling from the pinned group's reasoning-capable members,
                // derived as ModelGroupDetailScreen derives it so the two lists
                // agree. On Auto there is no group to ask — the delegating model
                // picks one per task — so every tier is offered and the request
                // path clamps per model as it already does.
                val entries = remember { repo.config.value.modelEntries.toList() }
                val ceiling = remember(groupId, entries) {
                    val members = groupId?.let { gid -> groups.find { it.id == gid } }?.memberEntryIds
                    if (members == null) {
                        ThinkingLevel.ULTRA
                    } else {
                        members.mapNotNull { entryId ->
                            entries.find { it.id == entryId }?.effectiveMaxThinkingLevel
                        }.filter { it != ThinkingLevel.OFF }.maxByOrNull { it.rank }
                            ?: ThinkingLevel.XHIGH
                    }
                }
                val labelFor: @Composable (ThinkingLevel) -> String = { level ->
                    when (level) {
                        ThinkingLevel.LOW -> stringResource(R.string.model_group_detail_thinking_low)
                        ThinkingLevel.MEDIUM -> stringResource(R.string.model_group_detail_thinking_medium)
                        ThinkingLevel.HIGH -> stringResource(R.string.model_group_detail_thinking_high)
                        ThinkingLevel.XHIGH -> stringResource(R.string.model_group_detail_thinking_xhigh)
                        ThinkingLevel.MAX -> stringResource(R.string.model_group_detail_thinking_max)
                        ThinkingLevel.ULTRA -> stringResource(R.string.model_group_detail_thinking_ultra)
                        ThinkingLevel.OFF -> stringResource(R.string.model_group_detail_thinking_low)
                    }
                }
                val cases = ThinkingLevel.entries
                    .filter { it != ThinkingLevel.OFF && it.rank <= ceiling.rank }
                    .map { it to labelFor(it) }
                // [T-paper-subagents] M3's SingleChoiceSegmentedButtonRow is
                // gone: it draws its own filled track, its own 32% outline and
                // a per-segment check icon slot, none of which is on this page.
                // SettingsSegmented is the same control the Appearance page
                // uses, and its 13sp label fits six segments on a phone — the
                // old 10sp downgrade existed only to pay for M3's icon slot.
                Text(
                    text = stringResource(R.string.model_group_detail_intensity),
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp),
                )
                SettingsSegmented(
                    items = cases.map { it.second },
                    // A saved level above the current ceiling is not in the
                    // list; land on the top rather than pass -1 and have no
                    // pill highlighted.
                    selectedIndex = cases.indexOfFirst { it.first == thinking }
                        .let { if (it >= 0) it else cases.lastIndex },
                    onSelect = { index ->
                        thinking = cases[index].first
                        persist()
                    },
                )
            }
        }

        if (!original.isBuiltIn && !isDraft) {
            // [T-paper-destructive-row] Same as the provider page: the delete
            // action gets a card of its own so it can never be hit on the way
            // to a setting, and it is red text rather than a red-tinted row.
            SettingsSection { SettingsDestructiveRow(title = stringResource(R.string.sub_agent_delete), onClick = { repo.deleteSubAgent(agentId); onBack() }) }
        }
    }
}

/**
 * [T-android-subagent-settings-parity] `count/limit` under a bounded field,
 * as iOS shows.
 *
 * These limits are not arbitrary: the roster goes into the main conversation's
 * system prompt on EVERY turn, so description length is a recurring per-request
 * cost. Silently truncating at the limit (which onValueChange already does)
 * leaves the user wondering where their text went; showing the count is what
 * makes the ceiling legible before they hit it.
 */
@Composable
private fun FieldCounter(count: Int, limit: Int, modifier: Modifier = Modifier) {
    Text(
        "$count/$limit",
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        modifier = modifier.fillMaxWidth().padding(top = 4.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.End,
    )
}

/**
 * [T-android-subagent-settings-parity] Swap two roster entries and persist.
 *
 * Guarded rather than trusting the caller's enabled-state: index 0 is the
 * built-in, which normalize() pins to the front, so a move that would displace
 * it is silently a no-op instead of a write the loader would undo on the next
 * read.
 */
private fun move(
    repo: ProviderRepository,
    roster: List<SubAgentDefinition>,
    from: Int,
    to: Int,
) {
    if (from !in roster.indices || to !in roster.indices) return
    if (from == 0 || to == 0) return
    val ids = roster.map { it.id }.toMutableList()
    ids.add(to, ids.removeAt(from))
    repo.reorderSubAgents(ids)
}

/**
 * [T-android-subagent-page-parity] One roster row, laid out like iOS's.
 *
 * `SettingsValueRow` cannot express this: iOS puts a "Built-in" chip INLINE
 * with the name (so the undeletable entry is identifiable at a glance) and
 * stacks the model label as a third line under the description, rather than
 * putting it on the right where a value normally goes. Android was rendering
 * the model as a trailing value and dropping the chip entirely, so the
 * built-in looked like any other row until you opened it and found the name
 * field read-only.
 */
@Composable
private fun SubAgentRosterRow(
    name: String,
    isBuiltIn: Boolean,
    description: String,
    modelLabel: String,
    onClick: () -> Unit,
    showDivider: Boolean,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                AppIcons.Groups,
                contentDescription = null,
                // [T-appearance-ink-icons] One ink for every glyph: the helper
                // accent colour this used to take made one row blue-adjacent
                // while every other icon on the page was ink.
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                name,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isBuiltIn) {
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.sub_agent_builtin_badge),
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    style = LocalTextStyle.current.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    // [T-paper-subagents] Ink wash, not a pastel role: the badge
                    // is a label, so it is the smallest possible mark at the
                    // page's own colour, not a second accent.
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                            RoundedCornerShape(50),
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        if (description.isNotEmpty()) {
            Text(
                description,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 34.dp, top = 2.dp),
            )
        }
        Text(
            modelLabel,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            maxLines = 1,
            modifier = Modifier.padding(start = 34.dp, top = 2.dp),
        )
    }
    if (showDivider) {
        SettingsHairline(startInset = 46.dp)
    }
}

/**
 * [T-paper-subagents] One reorder target.
 *
 * A 30dp box around an 18dp chevron: the touch floor is the box, the ink is the
 * glyph, and nothing is drawn at rest. `enabled = false` drops the ink to 22%
 * rather than colouring it, so a row at the top of the roster looks like a row
 * at the top of the roster instead of like a disabled control.
 */
@Composable
private fun RosterArrow(
    up: Boolean,
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (up) AppIcons.KeyboardArrowUp else AppIcons.KeyboardArrowDown,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.5f else 0.2f),
            modifier = Modifier.size(18.dp),
        )
    }
}
