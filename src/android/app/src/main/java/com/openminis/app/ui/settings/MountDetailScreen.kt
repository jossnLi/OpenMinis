package com.openminis.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openminis.app.R
import com.openminis.app.data.MountedFoldersStore
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.theme.AppIcons
import kotlinx.coroutines.launch

/**
 * Detail/edit screen for a single mounted folder. Mirrors iOS
 * MountDetailView (external case only). Allows renaming, toggling
 * the user soft-lock on writes, opening the in-app file browser
 * (placeholder toast for T219-2), and unmounting with confirmation.
 *
 * Save is enabled only when there are pending changes AND the new
 * name is valid.
 *
 * [storage-paper] The orange 36dp glyph tile is gone; what the mount points at
 * is now two value rows (mount path, source), which is the same information
 * without a second, larger identity block at the top of an edit form. Unmount
 * moved into its own card as a centred error-coloured line, so it cannot be hit
 * while reaching for Browse.
 */
@Composable
fun MountDetailScreen(
    store: MountedFoldersStore,
    mountId: String,
    onBack: () -> Unit,
    onBrowseFiles: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val entries by store.entries.collectAsState()
    val entry = entries.firstOrNull { it.id == mountId }

    if (entry == null) {
        // Entry was removed (e.g. unmount + back-stack pop race). Pop out.
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var nameText by remember(entry.id) { mutableStateOf(entry.name) }
    var allowWrite by remember(entry.id) { mutableStateOf(entry.userAllowWrite) }
    var showUnmountConfirm by remember { mutableStateOf(false) }

    val nameTrimmed = nameText.trim()
    val nameChanged = nameTrimmed != entry.name
    val nameValid = isValidMountName(nameText)
    val allowWriteChanged = allowWrite != entry.userAllowWrite
    val hasChanges = nameChanged || allowWriteChanged
    val canSave = hasChanges && (!nameChanged || nameValid)

    SettingsScaffold(
        title = stringResource(R.string.mount_detail_title),
        onBack = onBack,
        actions = {
            MinisTextButton(
                enabled = canSave,
                onClick = {
                    scope.launch {
                        if (nameChanged) store.rename(entry.id, nameTrimmed)
                        if (allowWriteChanged) store.setUserAllowWrite(entry.id, allowWrite)
                        onBack()
                    }
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
    ) {
        SettingsSection {
            SettingsValueRow(
                title = stringResource(R.string.mount_detail_mount_path),
                value = "/var/minis/mounts/${entry.name}",
            )
            SettingsValueRow(
                title = stringResource(R.string.mount_detail_source),
                value = entry.sourceDisplayName.ifEmpty {
                    stringResource(R.string.mount_path_unavailable)
                },
                showDivider = false,
            )
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(20.dp))
            SectionTextField(
                rowLabel = stringResource(R.string.mount_add_name_label),
                value = nameText,
                onValueChange = { nameText = it },
                singleLine = true,
                isError = nameChanged && !nameValid,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (nameChanged && !nameValid) {
                    stringResource(R.string.mount_detail_name_invalid)
                } else {
                    stringResource(R.string.mount_add_name_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (nameChanged && !nameValid) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        SettingsSection {
            SettingsSwitchRow(
                title = stringResource(R.string.mount_add_allow_writes),
                subtitle = stringResource(R.string.mount_add_allow_writes_desc),
                checked = allowWrite,
                onCheckedChange = { allowWrite = it },
                // Disable when the OS-level grant itself isn't writable.
                enabled = entry.isWritable,
                showDivider = false,
            )
        }

        SettingsSection {
            SettingsRow(
                title = stringResource(R.string.mount_detail_browse_files),
                icon = AppIcons.Folder,
                onClick = onBrowseFiles,
                showDivider = false,
            )
        }

        SettingsSection {
            SettingsDestructiveRow(
                title = stringResource(R.string.mount_unmount_confirm),
                onClick = { showUnmountConfirm = true },
            )
        }
    }

    if (showUnmountConfirm) {
        AlertDialog(
            onDismissRequest = { showUnmountConfirm = false },
            title = { Text(stringResource(R.string.mount_unmount_title)) },
            text = { Text(stringResource(R.string.mount_unmount_message)) },
            confirmButton = {
                MinisTextButton(onClick = {
                    showUnmountConfirm = false
                    scope.launch {
                        store.remove(entry.id)
                        onBack()
                    }
                }) {
                    Text(
                        stringResource(R.string.mount_unmount_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showUnmountConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
