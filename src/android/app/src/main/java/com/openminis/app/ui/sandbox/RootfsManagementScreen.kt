package com.openminis.app.ui.sandbox

import com.openminis.app.ui.components.MinisTopBarIconButton
import com.openminis.app.R
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.theme.AppIcons

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootfsManagementScreen(
    onBack: () -> Unit,
    onBrowseFiles: () -> Unit,
    onMirrorCategoryClick: (MirrorCategory) -> Unit = {},
    viewModel: RootfsManagementViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showResetDialog by remember { mutableStateOf(false) }
    var showResetBackupDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refresh(context)
    }

    // [backup-paper] Was `surfaceContainerLowest` — an iOS-style page ground a
    // hair below `surface`, so the sections read as raised pads. The paper
    // language has no raised pads: the page and the cards are the same tone, and
    // a 0.5dp hairline is what separates them.
    val pageBg = MaterialTheme.colorScheme.surface
    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(stringResource(R.string.rootfs_management_title)) },
                navigationIcon = {
                    // [T-topbar-icon-scale] 顶部栏图标统一 20dp 字形 / 40dp 点击区。
                    MinisTopBarIconButton(
                        onClick = onBack,
                        icon = AppIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.common_back),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBg),
            )
        },
        containerColor = pageBg,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(pageBg)
                .verticalScroll(rememberScrollState()),
        ) {

            // --- Status section ---
            SettingsSection(header = stringResource(R.string.rootfs_status_section)) {
                SettingsRow(
                    title = stringResource(R.string.rootfs_installed_label),
                    showChevron = false,
                    showDivider = state.isInstalled,
                    trailing = {
                        // [backup-paper] Installed is ink; only the missing case
                        // keeps a colour, and it is the app's one signal colour.
                        Icon(
                            if (state.isInstalled) AppIcons.CheckBox else AppIcons.Cancel,
                            contentDescription = null,
                            tint = if (state.isInstalled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
                if (state.isInstalled) {
                    SettingsRow(
                        title = stringResource(R.string.rootfs_size_label),
                        showChevron = false,
                        showDivider = true,
                        trailing = {
                            if (state.rootfsSize > 0) {
                                Text(
                                    Formatter.formatFileSize(context, state.rootfsSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            }
                        },
                    )
                    SettingsRow(
                        title = stringResource(R.string.rootfs_path_label),
                        subtitle = state.rootfsPath,
                        showChevron = false,
                        showDivider = false,
                    )
                }
            }

            if (state.isInstalled) {
                // --- Browse section ---
                SettingsSection(header = stringResource(R.string.rootfs_browse_section)) {
                    SettingsRow(
                        title = stringResource(R.string.rootfs_browse_files_label),
                        icon = AppIcons.Folder,
                        onClick = onBrowseFiles,
                        showDivider = false,
                    )
                }

                // --- Mirrors section ---
                SettingsSection(header = stringResource(R.string.rootfs_mirrors_section)) {
                    MirrorsSectionView(onNavigate = onMirrorCategoryClick)
                }
            }

            // --- Container Network section ---
            // [T-container-network-dns] (OpenMinis#396) Shown before install too:
            // the install itself writes resolv.conf through the same setting.
            SettingsSection(header = stringResource(R.string.rootfs_network_section)) {
                ContainerNetworkSection()
            }

            // --- Actions section ---
            SettingsSection(header = stringResource(R.string.rootfs_actions_section)) {
                if (!state.isInstalled) {
                    SettingsRow(
                        title = stringResource(R.string.rootfs_install_label),
                        icon = AppIcons.Download,
                        onClick = if (state.isProcessing) null else {
                            { viewModel.install(context) }
                        },
                        showDivider = false,
                    )
                } else {
                    SettingsRow(
                        title = stringResource(R.string.rootfs_reset_label),
                        subtitle = stringResource(R.string.rootfs_reset_description),
                        icon = AppIcons.Refresh,
                        onClick = if (state.isProcessing) null else {
                            { showResetDialog = true }
                        },
                        showDivider = true,
                    )
                    SettingsRow(
                        title = stringResource(R.string.rootfs_reset_backup_label),
                        subtitle = stringResource(R.string.rootfs_reset_backup_description),
                        icon = AppIcons.Archive,
                        onClick = if (state.isProcessing) null else {
                            { showResetBackupDialog = true }
                        },
                        showDivider = state.hasBackup,
                    )
                }

                if (state.hasBackup) {
                    SettingsRow(
                        title = stringResource(R.string.rootfs_restore_label),
                        subtitle = stringResource(R.string.rootfs_restore_description),
                        icon = AppIcons.Restore,
                        onClick = if (!state.isProcessing && state.isInstalled) {
                            { viewModel.restoreBackup(context) }
                        } else null,
                        showDivider = false,
                    )
                }
            }

            // --- Progress / Result ---
            if (state.isProcessing) {
                SettingsSection(header = stringResource(R.string.rootfs_progress_section)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = state.statusMessage,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        state.installProgress?.let { p ->
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { p },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            state.resultMessage?.let { msg ->
                SettingsSection(header = stringResource(R.string.rootfs_result_section)) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        // [backup-paper] "It worked" is ink; only a failure
                        // spends the signal colour.
                        color = if (state.lastOperationSuccess) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            // --- Info section ---
            SettingsSection(header = stringResource(R.string.rootfs_info_section)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.rootfs_about_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    // These two paragraphs were hard-coded English while the
                    // matching strings sat unused in strings.xml (translated in
                    // all 23 locales), so this section was the one place the page
                    // stayed English after a language switch.
                    Text(
                        text = stringResource(R.string.rootfs_about_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.rootfs_about_operations),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // --- Dialogs ---
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.rootfs_reset_confirm_title)) },
            text = { Text(stringResource(R.string.rootfs_reset_confirm_message)) },
            confirmButton = {
                MinisTextButton(onClick = {
                    showResetDialog = false
                    viewModel.resetRootfs(context, keepUserData = false)
                }) {
                    // Was a bare English "Reset" in an otherwise localized
                    // dialog. The action's own label already exists in all 23
                    // locales, so it needs no new key.
                    Text(
                        stringResource(R.string.rootfs_reset_label),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    if (showResetBackupDialog) {
        AlertDialog(
            onDismissRequest = { showResetBackupDialog = false },
            title = { Text(stringResource(R.string.rootfs_reset_backup_confirm_title)) },
            text = {
                Text(stringResource(R.string.rootfs_reset_backup_confirm_message))
            },
            confirmButton = {
                MinisTextButton(onClick = {
                    showResetBackupDialog = false
                    viewModel.resetRootfs(context, keepUserData = true)
                }) {
                    Text(stringResource(R.string.rootfs_reset_backup_confirm_button), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showResetBackupDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
