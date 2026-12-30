package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.R
import com.openminis.app.config.ConfigRisk
import com.openminis.app.config.confirm.ConfigConfirmationGate
import com.openminis.app.config.confirm.PendingConfigChange
import com.openminis.app.config.confirm.PendingConfigChangeItem
import com.openminis.app.agent.SoulStore
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisTextButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow

/**
 * Root-level confirmation dialog for every minis-config write.
 * Mirrors iOS `ConfigConfirmSheet`. Mounted in [com.openminis.app.MainActivity]
 * so it shows over any active screen. Bound to
 * [ConfigConfirmationGate.pending].
 *
 * When all pending items target `soul.*` persona fields, renders the visual
 * [SoulConfigConfirmSheet] (before/after identity preview + readable toggles).
 */
@Composable
fun ConfigConfirmDialogHost() {
    val pending by ConfigConfirmationGate.pending.collectAsState()
    val change = pending ?: return
    val isSoulOnly = change.items.isNotEmpty() && change.items.all { it.path.startsWith("soul.") }
    if (isSoulOnly) {
        SoulConfigConfirmSheet(change)
    } else {
        ConfigConfirmDialog(change)
    }
}

@Composable
private fun SoulConfigConfirmSheet(change: PendingConfigChange) {
    val workingItems = remember(change.id) {
        mutableStateListOf<PendingConfigChangeItem>().also { it.addAll(change.items) }
    }
    LaunchedEffect(change.id) {
        workingItems.clear()
        workingItems.addAll(change.items)
    }

    val currentSoul by SoulStore.cachedMetadata.collectAsState()
    val approvedItems = workingItems.filter { it.isApproved }
    val approvedCount = approvedItems.size

    // Live projected identity based on currently toggled items
    val nextName = approvedItems.lastOrNull { it.path == "soul.name" }
        ?.newDisplay?.trim()?.removeSurrounding("\"")?.ifBlank { null }
        ?: currentSoul.name.ifBlank { "Minis" }
    val nextIcon = approvedItems.lastOrNull { it.path == "soul.icon" }
        ?.newDisplay?.trim()?.removeSurrounding("\"")
        ?: currentSoul.icon
    val nextStyle = approvedItems.lastOrNull { it.path == "soul.style" }
        ?.newDisplay?.trim()?.removeSurrounding("\"")
        ?: currentSoul.style

    val hairline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)
    val wash4 = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)

    SoulPaperSheet(
        title = "确认更新助手人格",
        subtitle = "助手依据对话提议了 ${workingItems.size} 项修改",
        onDismiss = { ConfigConfirmationGate.userReject() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Before -> After live visual comparison card (Scene 06 Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.75.dp, hairline, RoundedCornerShape(13.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Before
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(wash4)
                        .border(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.075f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoulIconGlyph(icon = currentSoul.icon, sizeDp = 28.dp, emojiSp = 20.sp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSoul.name.ifBlank { "Minis" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentSoul.style.ifBlank { "默认风格" },
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Icon(
                    imageVector = AppIcons.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp),
                )

                // After
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SoulIconGlyph(
                        icon = nextIcon,
                        sizeDp = 28.dp,
                        emojiSp = 20.sp,
                        knockoutColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nextName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = nextStyle.ifBlank { "默认风格" },
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Per-item readable toggle rows inside a unified paper card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.75.dp, hairline, RoundedCornerShape(13.dp)),
            ) {
                workingItems.forEachIndexed { idx, item ->
                    val (glyphSpec, glyphTint, friendlyTitle) = when (item.path) {
                        "soul.name" -> Triple(SettingsGlyphs.Persona, SettingsTints.orange, "助手名称")
                        "soul.icon" -> Triple(SettingsGlyphs.Photo, SettingsTints.indigo, "助手形象")
                        "soul.style" -> Triple(SettingsGlyphs.ChatDots, SettingsTints.green, "回复风格")
                        "soul.lang" -> Triple(SettingsGlyphs.Sliders, SettingsTints.blue, "回复语言")
                        "soul.body" -> Triple(SettingsGlyphs.Doc, SettingsTints.gray, "性格指令正文")
                        else -> Triple(SettingsGlyphs.Persona, SettingsTints.blue, item.displayName)
                    }
                    val oldPretty = formatSoulConfirmValue(item.path, item.oldDisplay)
                    val newPretty = formatSoulConfirmValue(item.path, item.newDisplay)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (item.isApproved) 1f else 0.48f)
                            .clickable {
                                workingItems[idx] = item.copy(isApproved = !item.isApproved)
                            }
                            .padding(horizontal = 13.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsGlyphView(spec = glyphSpec, tint = glyphTint, size = 20.dp)
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = friendlyTitle,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            SettingsSwitch(
                                checked = item.isApproved,
                                onCheckedChange = { checked ->
                                    workingItems[idx] = item.copy(isApproved = checked)
                                },
                            )
                        }
                        if (!item.isApproved) {
                            Text(
                                text = "已取消勾选，将保留当前设定",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.padding(start = 29.dp),
                            )
                        } else {
                            Row(
                                modifier = Modifier.padding(start = 29.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (oldPretty.isNotEmpty() && item.path != "soul.body") {
                                    Text(
                                        text = oldPretty,
                                        fontSize = 12.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = newPretty,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (idx < workingItems.lastIndex) {
                        SettingsHairline(startInset = 13.dp)
                    }
                }
            }

            // Bottom confirm/reject buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MinisOutlinedButton(
                    onClick = { ConfigConfirmationGate.userReject() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("全部拒绝")
                }
                MinisButton(
                    onClick = { ConfigConfirmationGate.userApprove(workingItems.toList()) },
                    modifier = Modifier.weight(1.5f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (approvedCount == 0) "全部拒绝" else "应用已选 ($approvedCount 项)")
                }
            }
        }
    }
}

private fun formatSoulConfirmValue(path: String, raw: String): String {
    val clean = raw.trim().removeSurrounding("\"")
    return when (path) {
        "soul.icon" -> SoulAvatarCatalog.describeIcon(clean)
        "soul.lang" -> when (clean) {
            "zh" -> "中文"
            "en" -> "English"
            "auto", "" -> "自动语言"
            else -> clean
        }
        "soul.style" -> clean.ifBlank { "未设置" }
        "soul.body" -> if (clean.length > 48) clean.take(48) + "…" else clean.ifBlank { "清空正文" }
        else -> clean.ifBlank { "未设置" }
    }
}

@Composable
private fun ConfigConfirmDialog(change: PendingConfigChange) {
    // Local copy so per-row toggles update immediately even though the
    // underlying [PendingConfigChange] is immutable.
    val workingItems = remember(change.id) {
        mutableStateListOf<PendingConfigChangeItem>().also { it.addAll(change.items) }
    }
    LaunchedEffect(change.id) {
        workingItems.clear()
        workingItems.addAll(change.items)
    }

    val approvedCount = workingItems.count { it.isApproved }
    val localize = rememberReadableLocalizer()
    // [T-config-readable] Batch summary: the readable sentences of the rows
    // still switched on, grouped by the record they touch. Updates live as
    // rows are toggled.
    val summaryLines = if (workingItems.size > 1) configSummaryLines(workingItems, localize) else emptyList()

    AlertDialog(
        onDismissRequest = { /* force explicit Apply / Cancel */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        title = {
            // [T-config-confirm-i18n] iOS ConfigConfirmSheet keys "Confirm %lld
            // changes" / "Confirm change"; no plural variants there either.
            Text(
                if (workingItems.size > 1) {
                    stringResource(R.string.config_confirm_title_many, workingItems.size)
                } else {
                    stringResource(R.string.config_confirm_title_one)
                },
            )
        },
        text = {
            Column {
                if (!change.caption.isNullOrEmpty()) {
                    Text(
                        text = change.caption,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(workingItems, key = { it.id }) { item ->
                        ConfirmRow(
                            item = item,
                            localize = localize,
                            onToggle = { newValue ->
                                val idx = workingItems.indexOfFirst { it.id == item.id }
                                if (idx >= 0) {
                                    workingItems[idx] = workingItems[idx].copy(isApproved = newValue)
                                }
                            },
                        )
                    }
                    if (summaryLines.isNotEmpty()) {
                        item(key = "readable-summary") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.config_audit_summary_header),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                summaryLines.forEach { line ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(8.dp))
                                        Text(text = line, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val applyText = stringResource(
                if (approvedCount == 0) R.string.config_confirm_reject_all else R.string.config_confirm_apply,
            )
            MinisTextButton(
                onClick = { ConfigConfirmationGate.userApprove(workingItems.toList()) },
                enabled = workingItems.isNotEmpty(),
            ) {
                Text(applyText)
            }
        },
        dismissButton = {
            MinisTextButton(onClick = { ConfigConfirmationGate.userReject() }) {
                Text(stringResource(R.string.config_confirm_cancel))
            }
        },
    )
}

@Composable
private fun ConfirmRow(
    item: PendingConfigChangeItem,
    localize: (String) -> String?,
    onToggle: (Boolean) -> Unit,
) {
    // [perm-paper] Each pending change used to sit on a filled `surfaceVariant`
    // block — a grey sticker inside an already-surface dialog. On paper the row
    // is delimited by a hairline instead, the same way every settings card is.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f),
                shape = RoundedCornerShape(10.dp),
            )
            .padding(10.dp)
            // A switched-off row fades, as on iOS (opacity 0.45).
            .alpha(if (item.isApproved) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VerbBadge(item.verb)
            Spacer(Modifier.width(6.dp))
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.weight(1f))
            SettingsSwitch(
                checked = item.isApproved,
                onCheckedChange = onToggle,
            )
        }
        Text(
            text = item.path,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.Top) {
            if (item.oldDisplay.isNotEmpty()) {
                Text(
                    text = item.oldDisplay,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = AppIcons.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            if (item.newDisplay.isNotEmpty()) {
                Text(
                    text = item.newDisplay,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = riskColor(item.risk),
                    maxLines = 2,
                )
            }
        }
        // [T-config-readable] What the raw values above mean, in words, set
        // apart from them by a hairline. Both appear only together, so a row
        // without readable text never shows a stray line.
        val readable = item.readable?.displayText(localize).orEmpty()
        if (readable.isNotEmpty()) {
            ConfigReadableDivider()
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(top = 2.dp)) {
                Icon(
                    imageVector = AppIcons.Chat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp).height(14.dp).width(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = readable,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        when (item.risk) {
            ConfigRisk.DESTRUCTIVE -> RiskHint(
                text = stringResource(R.string.config_confirm_risk_destructive),
                color = MaterialTheme.colorScheme.error,
                icon = AppIcons.Warning,
            )
            // iOS: exclamationmark.circle for a sensitive change. On paper a
            // sensitive change warns in ink, so the only hue left in the sheet
            // means "this deletes something".
            ConfigRisk.SENSITIVE -> RiskHint(
                text = stringResource(R.string.config_confirm_risk_sensitive),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                icon = AppIcons.ErrorOutline,
            )
            else -> Unit
        }
    }
}

/**
 * [perm-paper] The verb chip used to be a filled iOS badge — green for add,
 * blue for show, purple for revert, white text on saturated colour, five hues in
 * a list whose only real distinction is "does this remove something or not".
 * Now it is an ink chip: quiet mono uppercase, and red only for the verbs that
 * take something away.
 */
@Composable
private fun VerbBadge(verb: String) {
    val destructive = verb.lowercase() in setOf("remove", "delete")
    val ink = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    }
    Box(
        modifier = Modifier
            .background(ink.copy(alpha = 0.09f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = verb.uppercase(),
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
            ),
            color = ink,
        )
    }
}

@Composable
private fun RiskHint(text: String, color: Color, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.height(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

@Composable
private fun riskColor(risk: ConfigRisk): Color = when (risk) {
    ConfigRisk.DESTRUCTIVE -> MaterialTheme.colorScheme.error
    ConfigRisk.SENSITIVE -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    ConfigRisk.NORMAL -> MaterialTheme.colorScheme.onSurface
}
