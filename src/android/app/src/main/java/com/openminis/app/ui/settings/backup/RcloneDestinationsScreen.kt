package com.openminis.app.ui.settings.backup

import com.openminis.app.ui.theme.AppIcons
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.safeLaunchPicker
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openminis.app.backup.remote.RcloneBackendCatalog
import com.openminis.app.backup.remote.RcloneRemoteStore
import com.openminis.app.data.SafMountHelper
import com.openminis.app.ui.settings.SettingsScaffold
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsSwitch
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.i18n.uppercaseForDisplay
import com.openminis.app.ui.settings.SettingsSwitchRow

/**
 * [T-android-rclone-ui] Backup destinations — the Android peer of iOS
 * BackupDestinationPicker + RcloneAddServerView. Lists saved rclone remotes
 * (toggle on/off, remove) and hosts the add-server flow (pick backend → fill
 * connection fields → connect → browse/create a destination folder → save).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RcloneDestinationsScreen(onBack: () -> Unit) {
    val vm: RcloneDestinationsViewModel = viewModel()
    val remotes by vm.remotes.collectAsState()
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val browse by vm.browse.collectAsState()

    var adding by remember { mutableStateOf(false) }
    // [T-android-backup-dest-edit] The destination whose detail page is open.
    val detail = remember { DestinationDetailNav() }
    BackHandler(enabled = detail.isOpen) { detail.back(vm) }
    // Name of the destination saved by the last completed save, so the list
    // can confirm it. Cleared once acknowledged.
    var justSaved by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    // [T-android-backup-local-folder] Pick a folder on this device as a
    // destination. Unlike the mount picker in MountedFoldersScreen, ANY
    // document provider is accepted here — a backup is written with
    // ContentResolver, so it never needs a POSIX path, and rejecting
    // Drive/Dropbox would remove the case where a local destination is most
    // useful (an off-device copy with no server to configure).
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Without a PERSISTED grant the URI dies with this process, and the
        // next backup would fail on a destination the user believes is saved.
        // Refuse to save one we cannot hold on to.
        if (!SafMountHelper.handlePickerResult(context, uri)) {
            Toast.makeText(
                context,
                context.getString(R.string.backup_dest_local_folder_no_permission),
                Toast.LENGTH_LONG,
            ).show()
            return@rememberLauncherForActivityResult
        }
        val display = runCatching { SafMountHelper.treeDisplayPath(uri) }.getOrNull().orEmpty()
        justSaved = vm.addLocalFolder(uri.toString(), display)
    }

    SettingsScaffold(
        title = detail.title() ?: stringResource(R.string.backup_dest_title),
        onBack = { if (detail.isOpen) detail.back(vm) else onBack() },
    ) {
        if (detail.isOpen) {
            DestinationDetailContent(vm, detail)
            return@SettingsScaffold
        }

        if (browse != null) {
            // Returning to the list on success is the whole point: the form
            // used to stay put, so a successful save looked identical to one
            // that silently failed and users re-saved the same destination.
            FolderBrowser(vm) { savedName ->
                adding = false
                justSaved = savedName
            }
            return@SettingsScaffold
        }

        if (adding) {
            AddServerForm(
                vm = vm,
                onCancel = { adding = false },
            )
            return@SettingsScaffold
        }

        justSaved?.let { name ->
            Text(
                stringResource(R.string.backup_dest_saved_confirm, name),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        SettingsSection(
            header = stringResource(R.string.backup_dest_saved),
            footer = stringResource(R.string.backup_dest_footer),
        ) {
            if (remotes.isEmpty()) {
                Text(
                    stringResource(R.string.backup_dest_none),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                remotes.forEachIndexed { i, r ->
                    // [T-android-backup-dest-edit] Tapping the row opens the
                    // destination's detail page (rename, folder, connection,
                    // remove); the switch keeps its own on/off job.
                    SettingsRow(
                        title = r.name,
                        subtitle = stringResource(
                            R.string.backup_dest_row_subtitle,
                            // A local folder has no protocol to name, and
                            // "LOCAL-FOLDER" as a pseudo-protocol reads like a
                            // bug. Use the localized label instead.
                            if (RcloneRemoteStore.isLocalFolder(r.backend)) {
                                stringResource(R.string.backup_dest_kind_local_folder)
                            } else {
                                r.backend.uppercase()
                            },
                            r.path.trimStart('/'),
                        ),
                        onClick = {
                            vm.clearError()
                            detail.open(r.name)
                        },
                        trailing = {
                            SettingsSwitch(
                                checked = r.enabled,
                                onCheckedChange = { vm.setEnabled(r.name, it) },
                            )
                        },
                        showDivider = i < remotes.lastIndex,
                    )
                }
            }
        }

        Column(Modifier.padding(16.dp)) {
            MinisButton(
                onClick = { adding = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.backup_dest_add_server)) }

            // [T-android-backup-local-folder] Second, equal-weight entry point:
            // a destination can be a folder on this device, not only a server.
            // Outlined rather than filled so "Add Server…" stays the primary
            // action for the remote-backup case the screen was built for.
            Spacer(Modifier.height(8.dp))
            MinisOutlinedButton(
                onClick = { folderPicker.safeLaunchPicker(null, context, "RcloneDestinations") },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.backup_dest_add_local_folder)) }

            // [T-android-backup-dest-edit] No per-destination "Remove X"
            // buttons here any more: removing lives on the detail page, behind
            // a confirmation, as on iOS. One button per destination under the
            // list also read as removing them in bulk.

            error?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
// [T-android-restore-server-list] `internal`, not `private`: the
// Restore-from-Server list hosts this SAME form rather than growing a second
// copy of a 150-line screen with its own backend catalog, TLS opt-in and
// validation. One form, two hosts.
@Composable
internal fun AddServerForm(
    vm: RcloneDestinationsViewModel,
    onCancel: () -> Unit,
    // [T-android-connect-and-save] Does a successful connection END here, or
    // continue into the folder picker?
    //
    // For a BACKUP DESTINATION the folder is where files will be written, so
    // it has to be chosen — true.
    //
    // For a RESTORE SOURCE it is only where browsing starts, and the user
    // browses for the .minisbak afterwards regardless. Making them pick a
    // folder first asked a question whose answer did not matter, in a picker
    // that looked like it was saving something. Connect saves the server and
    // hands straight back — false.
    pickFolder: Boolean = true,
    /** Called with the saved name when [pickFolder] is false. */
    onSaved: (String) -> Unit = {},
) {
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val certificateRejected by vm.certificateRejected.collectAsState()

    var backendExpanded by remember { mutableStateOf(false) }
    var backend by remember { mutableStateOf(RcloneBackendCatalog.all.first()) }
    var displayName by remember { mutableStateOf("") }
    val fieldValues = remember { mutableStateMapOf<String, String>() }
    // [T-android-rclone-tls-timeout] Opt-in to trusting a self-signed
    // certificate. Not persisted here — it rides along to connectAndBrowse and
    // is stored with the remote only if the connection actually succeeds.
    var allowInsecureTLS by remember { mutableStateOf(false) }
    // Absolute path field — the SFTP-absolute-path lesson: always offer a
    // free-text path so a non-chrooted server can start anywhere, not just home.
    var startPath by remember { mutableStateOf("") }

    // NO verticalScroll here — SettingsScaffold already wraps its content in a
    // scrolling Column, and nesting a second verticalScroll gives this child an
    // infinite max-height constraint, which Compose throws on ("Vertically
    // scrollable component was measured with an infinity maximum height").
    // That crash fired every time "Add Server" was opened.
    Column(Modifier.padding(16.dp)) {
        // Backend picker
        ExposedDropdownMenuBox(
            expanded = backendExpanded,
            onExpandedChange = { backendExpanded = it },
        ) {
            OutlinedTextField(
                value = backend.title,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.backup_dest_server_type)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(backendExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = backendExpanded,
                onDismissRequest = { backendExpanded = false },
            ) {
                RcloneBackendCatalog.all.forEach { b ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.backup_dest_backend_label, b.title, b.subtitle)) },
                        onClick = {
                            backend = b; backendExpanded = false
                            fieldValues.clear()
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        SectionTextField(
            rowLabel = stringResource(R.string.backup_dest_display_name),
            value = displayName,
            onValueChange = { displayName = it },
            singleLine = true,
            enabled = !busy,
        )

        backend.fields.forEach { f ->
            Spacer(Modifier.height(8.dp))
            ServerFieldInput(
                field = f,
                value = fieldValues[f.key] ?: "",
                onValueChange = { fieldValues[f.key] = it },
                enabled = !busy,
            )
        }

        Spacer(Modifier.height(4.dp))
        SectionTextField(
            rowLabel = stringResource(R.string.backup_dest_start_path),
            value = startPath,
            onValueChange = { startPath = it },
            placeholder = stringResource(R.string.backup_dest_start_path_hint),
            singleLine = true,
            enabled = !busy,
        )

        // [T-android-rclone-tls-timeout] Shown ONLY after the server has been
        // refused on certificate grounds. A permanently visible "don't verify
        // certificates" switch sitting next to a password field invites turning
        // off a protection that was never in the way; surfacing it at the moment
        // it would actually help keeps the choice informed.
        if (certificateRejected) {
            Spacer(Modifier.height(16.dp))
            TrustCertificateRow(
                checked = allowInsecureTLS,
                onCheckedChange = { allowInsecureTLS = it },
                enabled = !busy,
            )
        }

        Spacer(Modifier.height(16.dp))
        val nameOk = displayName.trim().isNotEmpty() &&
            displayName.trim().all { it.isLetterOrDigit() || it == '-' || it == '_' }
        MinisButton(
            onClick = {
                vm.connectAndBrowse(
                    backend = backend.type,
                    displayName = displayName.trim(),
                    values = fieldValues.toMap(),
                    startPath = startPath.trim(),
                    allowInsecureTLS = allowInsecureTLS,
                    // [T-android-connect-and-save] Restore mode: a successful
                    // connection IS the confirmation, so persist it here and
                    // return. Nothing is saved when the connection fails —
                    // this runs only on success.
                    onConnected = if (pickFolder) null else {
                        { vm.saveConnected(onSaved) }
                    },
                )
            },
            enabled = !busy && nameOk,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) {
                // size(), not height() — see BackupAndRestoreScreen: an
                // unconstrained width falls back to the 40.dp default and
                // overflows the button.
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp), strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(
                    stringResource(
                        // "Connect" alone did not say what happens next, and
                        // what happened next differed by host.
                        if (pickFolder) R.string.backup_dest_connect
                        else R.string.backup_dest_connect_and_save,
                    ),
                )
            }
        }
        MinisOutlinedButton(
            onClick = onCancel,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text(stringResource(R.string.backup_dest_cancel)) }

        if (displayName.isNotEmpty() && !nameOk) {
            Text(
                stringResource(R.string.backup_dest_name_invalid),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * One connection field of a server form. Shared by [AddServerForm] and the
 * connection editor so the two cannot drift apart: same labels, same
 * "(optional)" marking, same masking of the secret.
 */
@Composable
internal fun ServerFieldInput(
    field: RcloneBackendCatalog.Field,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    label: String = if (field.isOptional) {
        stringResource(R.string.backup_dest_field_optional, field.label)
    } else {
        field.label
    },
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(field.placeholder) },
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (field.isSecret) PasswordVisualTransformation()
        else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The self-signed certificate opt-in, offered only after a TLS refusal. */
@Composable
internal fun TrustCertificateRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean) {
    SettingsSwitchRow(
        title = stringResource(R.string.backup_dest_trust_certificate),
        subtitle = stringResource(R.string.backup_dest_trust_certificate_warning),
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        showDivider = false,
    )
}

// [T-android-restore-server-list] internal for the same reason as
// [AddServerForm] — saving a destination goes through this folder step from
// either host.
/**
 * [T-android-folder-picker-ios-parity] One row of the folder picker: icon,
 * left-aligned label, optional right-aligned detail.
 *
 * Left-aligned deliberately. These rows were `Button`s, which centre their
 * content, so every folder name floated at a different x depending on its
 * length — there was no common edge to read down, and scanning the list meant
 * re-finding where each name began.
 */
@Composable
private fun FolderPickerRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    trailing: String? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // [backup-paper] One ink, like every other row in the app. The rows
            // were tinted with colorScheme.primary, so a folder list read as a
            // column of links rather than as the contents of one directory.
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                },
                modifier = Modifier.size(22.dp),
            )
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
            trailing?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        if (showDivider) {
            SettingsHairline(startInset = 16.dp)
        }
    }
}

@Composable
internal fun FolderBrowser(vm: RcloneDestinationsViewModel, onSaved: (String) -> Unit) {
    val browse by vm.browse.collectAsState()
    val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState()
    val b = browse ?: return

    var showNewFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    Column(Modifier.padding(16.dp)) {
        // Section head, not a page title: the folder picker is one step of the
        // add flow, and it already sits under the flow's title bar.
        Text(
            text = stringResource(R.string.backup_dest_choose_folder).uppercaseForDisplay(),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
        )

        // [T-android-folder-picker-ios-parity] Path + New Folder on one line,
        // matching iOS: the path reads as a pill and the only action that
        // belongs to it — create a folder HERE — sits at the far end as an
        // icon. It used to be a full-width button far below the list, which
        // separated it from the path it acts on and cost a row of height.
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "/${b.path.trimStart('/')}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                // Truncate the FRONT: the deepest component is the one that
                // says where you are, and a long path's leading segments are
                // the least informative part to keep.
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            IconButton(onClick = { showNewFolder = true }, enabled = !busy) {
                Icon(
                    AppIcons.CreateNewFolder,
                    contentDescription = stringResource(R.string.backup_dest_new_folder),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                )
            }
        }

        // One card holding "up one level" and the folders, as on iOS — rather
        // than a stack of full-width outlined buttons, which gave every row
        // the visual weight of an action and left folder names centred.
        // [backup-paper] Paper card + hairline edge, the same container as
        // SettingsSection, instead of a translucent surfaceVariant slab that
        // read as a third material between the card and the page.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    0.5.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    RoundedCornerShape(13.dp),
                ),
        ) {
            // First row in the list, not a separate button above it: going up
            // is navigation of the same kind as going down.
            if (b.path.isNotEmpty()) {
                FolderPickerRow(
                    icon = AppIcons.NorthWest,
                    label = stringResource(R.string.backup_dest_up),
                    enabled = !busy,
                    showDivider = true,
                    onClick = { vm.navigateTo(b.path.substringBeforeLast('/', "")) },
                )
            }

            b.entries.forEachIndexed { i, entry ->
                FolderPickerRow(
                    icon = AppIcons.Folder,
                    label = entry.name,
                    enabled = !busy,
                    showDivider = i < b.entries.lastIndex,
                    // Right-hand column: when the backend reports one. Several
                    // do not for directories — see [RcloneBrowser.Entry].
                    trailing = entry.modified?.let { formatTimestamp(it) },
                    onClick = { vm.navigateTo(entry.path) },
                )
            }

            if (b.entries.isEmpty() && !busy) {
                Text(
                    stringResource(R.string.backup_dest_no_subfolders),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        MinisButton(
            // savePending only invokes this on success (the catch sets _error
            // instead), so leaving the form here cannot strand a failed save
            // on a screen the user has already been navigated away from.
            onClick = {
                // [T-android-backup-dest-edit] A saved destination being
                // re-pointed updates its path; a new one is added.
                if (b.existing) vm.applyFolder(b.path) { onSaved(it.name) }
                else vm.savePending(b.path) { onSaved(b.remote.name) }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.backup_dest_use_folder)) }

        MinisOutlinedButton(
            onClick = { vm.cancelPending() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text(stringResource(R.string.backup_dest_cancel)) }

        error?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    if (showNewFolder) {
        AlertDialog(
            onDismissRequest = { showNewFolder = false; newFolderName = "" },
            title = { Text(stringResource(R.string.backup_dest_new_folder_title)) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text(stringResource(R.string.backup_dest_folder_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                // Create is always rendered (greyed when empty) — an Android
                // AlertDialog button, unlike a SwiftUI alert action, is not
                // omitted when disabled, so the iOS "Create button missing"
                // trap (e747b6da1) cannot occur here.
                MinisTextButton(
                    onClick = {
                        vm.createFolder(newFolderName.trim())
                        showNewFolder = false; newFolderName = ""
                    },
                    enabled = newFolderName.trim().isNotEmpty(),
                ) { Text(stringResource(R.string.backup_dest_create)) }
            },
            dismissButton = {
                MinisTextButton(onClick = { showNewFolder = false; newFolderName = "" }) {
                    Text(stringResource(R.string.backup_dest_cancel))
                }
            },
        )
    }
}
