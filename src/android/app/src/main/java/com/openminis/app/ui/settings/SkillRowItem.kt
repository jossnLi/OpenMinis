package com.openminis.app.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.repository.SkillRepository
import com.openminis.app.ui.theme.AppIcons

/**
 * Shared list row for a single skill — used by both [SkillsManagementScreen]
 * and the in-chat Skills-in-Session sheet so visual rhythm, official icons,
 * and dual-zone separator stay identical across both surfaces.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SkillRowItem(
    name: String,
    description: String,
    importSource: SkillRepository.ImportSource,
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    sourceUrl: String? = null,
    subtitleOverride: String? = null,
) {
    val brand = resolveSkillBrandIcon(
        name = name,
        sourceUrl = sourceUrl,
        importSource = importSource,
    )
    val subText = subtitleOverride ?: buildString {
        append(skillSourceShortLabel(importSource, sourceUrl))
        if (description.isNotBlank()) {
            append(" · ")
            append(description)
        }
    }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .then(
                    when {
                        onClick != null && onLongClick != null ->
                            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                        onClick != null -> Modifier.clickable(onClick = onClick)
                        else -> Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExtensionBrandGlyph(
                icon = brand.icon,
                isMonochrome = brand.isMonochrome,
                size = 20.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subText,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            ExtensionDualSwitchTrailing(
                checked = isEnabled,
                onCheckedChange = onToggle,
                showChevron = onClick != null,
            )
        }

        if (showDivider) {
            SettingsHairline(startInset = 44.dp)
        }
    }
}

internal fun skillSourceShortLabel(
    source: SkillRepository.ImportSource,
    sourceUrl: String? = null,
): String {
    val u = sourceUrl.orEmpty().lowercase()
    return when {
        u.contains("anthropics") -> "Anthropic 官方"
        u.contains("claude") -> "Claude 生态"
        source == SkillRepository.ImportSource.URL -> "GitHub 来源"
        source == SkillRepository.ImportSource.FILE -> "本地导入"
        source == SkillRepository.ImportSource.BUNDLED -> "内置技能"
        source == SkillRepository.ImportSource.SESSION -> "会话生成"
        else -> "技能"
    }
}

/**
 * Source-of-truth mapping for the small badge icon next to a skill's name.
 */
fun sourceIconAndColor(source: SkillRepository.ImportSource): Pair<ImageVector, Color> = when (source) {
    SkillRepository.ImportSource.URL -> AppIcons.Link to Color(0xFF007AFF)
    SkillRepository.ImportSource.FILE -> AppIcons.Description to Color(0xFFFF9500)
    SkillRepository.ImportSource.BUNDLED -> AppIcons.Archive to Color(0xFF34C759)
    SkillRepository.ImportSource.SESSION -> AppIcons.ChatBubble to Color(0xFFAF52DE)
}
