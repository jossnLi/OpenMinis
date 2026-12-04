package com.openminis.app.ui.settings

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R

/**
 * Detail screen for a single shared folder. Mirrors the iOS Folder Details
 * screen — a hero card (coloured glyph, name, R/W badge, sandbox path, three
 * static facts) and two actions: browse the directory, or copy its path.
 *
 * The page renders through the shared settings primitives (56dp title bar,
 * 13dp grouped cards, 52dp rows) instead of a one-off Material
 * Scaffold/TopAppBar, so it matches every other settings sub-page. The iOS-only
 * "Show in Files app" toggle stays unported (Android has no DocumentsProvider
 * mechanism wired up in this version).
 */
@Composable
fun SharedFolderDetailScreen(
    folderId: String,
    onBack: () -> Unit,
    onBrowseFiles: () -> Unit,
) {
    val folder = SharedFolderRegistry.find(folderId)
    if (folder == null) {
        // Unknown id — pop out so we never render an empty/broken detail.
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedLabel = stringResource(R.string.shared_folder_path_copied)

    SettingsScaffold(
        title = stringResource(R.string.shared_folder_detail_title),
        onBack = onBack,
        centerTitle = true,
    ) {
        Spacer(Modifier.height(6.dp))
        FolderHeroCard(folder = folder)

        SettingsSection {
            SettingsRow(
                title = stringResource(R.string.shared_folder_browse_files),
                icon = AppIcons.Folder,
                iconColor = folder.iconColor,
                onClick = onBrowseFiles,
            )
            SettingsRow(
                title = stringResource(R.string.shared_folder_copy_path),
                icon = AppIcons.ContentCopy,
                iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = {
                    clipboard.setText(AnnotatedString(folder.linuxPath))
                    Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
                },
                showDivider = false,
            )
        }

        Text(
            text = stringResource(R.string.shared_folder_detail_footer),
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        )
    }
}

/**
 * Hero card: 46dp gradient glyph block, name + access badge, the sandbox path in
 * monospace, then a hairline and three centred facts. The facts are static
 * properties of the entry (permission / kind / source) rather than a directory
 * scan — the detail screen never blocks on I/O just to fill a card.
 */
@Composable
private fun FolderHeroCard(folder: SharedFolderEntry) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(lerp(folder.iconColor, Color.White, 0.18f), folder.iconColor),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = folder.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(folder.nameRes),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(7.dp))
                    AccessBadge(writable = folder.writable)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = folder.linuxPath,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(15.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        )
        Spacer(Modifier.height(13.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            MetaCell(
                value = stringResource(
                    if (folder.writable) R.string.shared_folder_permission_rw
                    else R.string.shared_folder_permission_ro,
                ),
                label = stringResource(R.string.shared_folder_meta_permission),
                modifier = Modifier.weight(1f),
            )
            MetaDivider()
            MetaCell(
                value = stringResource(R.string.shared_folder_meta_type_value),
                label = stringResource(R.string.shared_folder_meta_type),
                modifier = Modifier.weight(1f),
            )
            MetaDivider()
            MetaCell(
                value = stringResource(R.string.shared_folder_meta_source_value),
                label = stringResource(R.string.shared_folder_meta_source),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MetaCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            maxLines = 1,
        )
    }
}

@Composable
private fun MetaDivider() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    )
}

@Composable
private fun AccessBadge(writable: Boolean) {
    val (textRes, color) = if (writable) {
        R.string.mount_badge_rw to Color(0xFF1FA971)
    } else {
        R.string.mount_badge_readonly to Color(0xFFE9A23B)
    }
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = color.copy(alpha = 0.12f),
        contentColor = color,
    ) {
        Text(
            text = stringResource(textRes),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
        )
    }
}
