package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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

/**
 * Shared list row for a single skill — used by both [SkillsManagementScreen]
 * (Settings → Skills) and the in-chat Skills-in-Session sheet so the visual
 * rhythm stays identical across both surfaces.
 *
 * Layout:
 *   ┌──────────────────────────────────────────────────────────┐
 *   │ name [src-icon]                       [switch] [chevron] │
 *   │ description (up to 2 lines, tertiary text)               │
 *   └──────────────────────────────────────────────────────────┘
 *
 * Pass [onClick] to make the row navigate (a chevron is then shown). Pass
 * [onLongClick] only alongside [onClick]; when it is null the row keeps its
 * plain clickable.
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
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        onClick != null && onLongClick != null ->
                            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                        onClick != null -> Modifier.clickable(onClick = onClick)
                        else -> Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name,
                        // [T-chat-paper-sheet] Row copy on the same ramp as
                        // every other settings row — bodyLarge (16sp) was a
                        // card title sitting among 14.5sp rows.
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // [T-chat-paper-sheet] One ink for the source mark, as
                    // everywhere else in settings: the four iOS hues (blue /
                    // orange / green / purple) were the last colours on a
                    // monochrome card, and the glyph shape already says where
                    // the skill came from.
                    val (badgeIcon, _) = sourceIconAndColor(importSource)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        description,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            SettingsSwitch(
                checked = isEnabled,
                onCheckedChange = onToggle,
            )

            if (onClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    AppIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        if (showDivider) {
            SettingsHairline(startInset = 12.dp)
        }
    }
}

/**
 * Source-of-truth mapping for the small badge icon next to a skill's name.
 * Kept here (rather than duplicated in each screen) so badge colors and icons
 * stay consistent between Settings and the in-chat sheet.
 */
fun sourceIconAndColor(source: SkillRepository.ImportSource): Pair<ImageVector, Color> = when (source) {
    SkillRepository.ImportSource.URL -> AppIcons.Link to Color(0xFF007AFF)
    SkillRepository.ImportSource.FILE -> AppIcons.Description to Color(0xFFFF9500)
    SkillRepository.ImportSource.BUNDLED -> AppIcons.Archive to Color(0xFF34C759)
    SkillRepository.ImportSource.SESSION -> AppIcons.ChatBubble to Color(0xFFAF52DE)
}
