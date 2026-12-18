package com.openminis.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.openminis.app.R
import com.openminis.app.ui.theme.AppIcons

/**
 * Detail screen for a single shared folder. Mirrors the iOS Folder Details
 * screen — what the folder is, where it lives, and two actions: browse it, or
 * copy its path.
 *
 * [storage-paper] The iOS hero card is gone: a 46dp gradient tile with a white
 * glyph, a coloured access pill, and three columns of centred stats is a
 * different design language from every other settings page. The same facts are
 * now three ordinary value rows (access / kind / source) in one card, and the
 * two actions are an ordinary rows card. Nothing here needed to be a hero —
 * the title bar already says which folder this is.
 *
 * The iOS-only "Show in Files app" toggle stays unported (Android has no
 * DocumentsProvider mechanism wired up in this version).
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
        title = stringResource(folder.nameRes),
        onBack = onBack,
    ) {
        SettingsSection {
            SettingsValueRow(
                title = stringResource(R.string.shared_folder_meta_permission),
                value = stringResource(
                    if (folder.writable) R.string.shared_folder_permission_rw
                    else R.string.shared_folder_permission_ro,
                ),
            )
            SettingsValueRow(
                title = stringResource(R.string.shared_folder_meta_type),
                value = stringResource(R.string.shared_folder_meta_type_value),
            )
            SettingsValueRow(
                title = stringResource(R.string.shared_folder_meta_source),
                value = stringResource(R.string.shared_folder_meta_source_value),
                showDivider = false,
            )
        }

        SettingsSection {
            SettingsRow(
                title = stringResource(R.string.shared_folder_browse_files),
                subtitle = folder.linuxPath,
                icon = AppIcons.Folder,
                onClick = onBrowseFiles,
            )
            SettingsRow(
                title = stringResource(R.string.shared_folder_copy_path),
                onClick = {
                    clipboard.setText(AnnotatedString(folder.linuxPath))
                    Toast.makeText(context, copiedLabel, Toast.LENGTH_SHORT).show()
                },
                showChevron = false,
                showDivider = false,
                trailing = {
                    Text(
                        text = stringResource(R.string.common_copy),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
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
