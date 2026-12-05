package com.openminis.app.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openminis.app.R
import com.openminis.app.ui.theme.AppIcons

/**
 * Settings → Shared Folders. Mirrors iOS SharedFoldersView.
 *
 * Three fixed entries — Shared (R/W), Skills (read-only), Memory (read-only) —
 * exposing the first-class /var/minis/{shared,skills,memory} dirs to a native
 * browse UI. Skills and Memory are agent-tool-maintained and intentionally
 * read-only here so the user doesn't desync them by hand.
 *
 * [storage-paper] One grouped card of SettingsRow, like the rest of Settings:
 * each entry used to sit on its own raised, tonal card with a 28dp glyph in a
 * brand colour (blue / purple / pink), which made three plain directories look
 * like three different products. The glyph is now one ink at 72%, the access
 * level is a neutral chip rather than a green/orange light, and the path is the
 * row's subtitle.
 */
@Composable
fun SharedFoldersScreen(
    onBack: () -> Unit,
    onFolderClick: (folderId: String) -> Unit,
) {
    val entries = SharedFolderRegistry.entries

    SettingsScaffold(
        title = stringResource(R.string.shared_folders_title),
        onBack = onBack,
    ) {
        SettingsSection(
            footer = stringResource(R.string.shared_folders_info_banner),
        ) {
            entries.forEachIndexed { i, folder ->
                SettingsRow(
                    title = stringResource(folder.nameRes),
                    subtitle = folder.linuxPath,
                    icon = folder.icon,
                    onClick = { onFolderClick(folder.id) },
                    trailing = { AccessBadge(writable = folder.writable) },
                    showDivider = i < entries.lastIndex,
                )
            }
        }
    }
}

/**
 * Access level, as a chip in the same ink as the text around it. Green for
 * writable and orange for read-only said "good" and "warning" about something
 * that is neither — a read-only Skills folder is correct, not a problem.
 */
@Composable
private fun AccessBadge(writable: Boolean) {
    val textRes = if (writable) R.string.mount_badge_rw else R.string.mount_badge_readonly
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}

internal data class SharedFolderEntry(
    val id: String,
    val nameRes: Int,
    val linuxPath: String,
    val writable: Boolean,
    val icon: ImageVector,
)

internal object SharedFolderRegistry {
    val entries: List<SharedFolderEntry> = listOf(
        SharedFolderEntry(
            id = "shared",
            nameRes = R.string.shared_folder_name_shared,
            linuxPath = "/var/minis/shared",
            writable = true,
            icon = AppIcons.Folder,
        ),
        SharedFolderEntry(
            id = "skills",
            nameRes = R.string.shared_folder_name_skills,
            linuxPath = "/var/minis/skills",
            writable = false,
            // A sparkle said "magic"; this folder is just where skill packages
            // live, and the backup categories already use Dashboard for Skills.
            icon = AppIcons.Dashboard,
        ),
        SharedFolderEntry(
            id = "memory",
            nameRes = R.string.shared_folder_name_memory,
            linuxPath = "/var/minis/memory",
            writable = false,
            icon = AppIcons.Memory,
        ),
    )

    fun find(id: String): SharedFolderEntry? = entries.firstOrNull { it.id == id }
}
