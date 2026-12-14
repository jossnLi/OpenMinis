package com.openminis.app.ui.sandbox

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.openminis.app.R
import com.openminis.app.sandbox.DistroMirror
import com.openminis.app.sandbox.LinuxDistro
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.MinisTopBar
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.theme.AppIcons
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
    var pendingUninstallDistro by remember { mutableStateOf<LinuxDistro?>(null) }
    var pendingImportTarget by remember { mutableStateOf<LinuxDistro?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        val target = pendingImportTarget
        pendingImportTarget = null
        if (uri != null && target != null) {
            viewModel.importLocalRootfs(context, target, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refresh(context)
    }

    val pageBg = MaterialTheme.colorScheme.surface
    Scaffold(
        topBar = {
            MinisTopBar(
                title = { Text(stringResource(R.string.rootfs_management_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(AppIcons.ArrowLeft, contentDescription = stringResource(R.string.common_back))
                    }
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
            // --- Active Distro Hero Overview Card ---
            ActiveDistroOverviewCard(
                activeDistro = state.activeDistro,
                isInstalled = state.isInstalled,
                rootfsSize = state.rootfsSize,
                rootfsPath = state.rootfsPath,
                customLabel = state.distros.firstOrNull { it.distro == LinuxDistro.CUSTOM }?.customLabel,
                onBrowseFiles = onBrowseFiles,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )

            // --- Result Banner (if any) ---
            state.resultMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.lastOperationSuccess) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.lastOperationSuccess) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            // --- Linux Distributions Catalog ---
            SettingsSection(header = "Linux 发行版") {
                val distros = state.distros
                distros.forEachIndexed { index, item ->
                    DistroListRow(
                        item = item,
                        isProcessingAny = state.isProcessing,
                        isThisProcessing = state.isProcessing && state.processingDistro == item.distro,
                        processingPhase = state.processingPhase,
                        processingProgress = state.processingProgress,
                        onSwitch = { viewModel.switchDistro(context, item.distro) },
                        onDownload = { viewModel.installDistroOnline(context, item.distro) },
                        onImportLocal = {
                            pendingImportTarget = item.distro
                            importLauncher.launch(arrayOf("*/*"))
                        },
                        onUninstall = { pendingUninstallDistro = item.distro },
                        showDivider = index < distros.lastIndex,
                    )
                }
            }

            // --- APT Software Source Mirror (for Ubuntu / Debian) ---
            val hasAptDistro = state.distros.any {
                (it.distro == LinuxDistro.UBUNTU || it.distro == LinuxDistro.DEBIAN) && it.isInstalled
            } || state.activeDistro == LinuxDistro.UBUNTU || state.activeDistro == LinuxDistro.DEBIAN

            if (hasAptDistro) {
                SettingsSection(header = "APT 软件源镜像 (Ubuntu / Debian)") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "用于 apt-get 下载软件与在线拉取 Rootfs 归档",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DistroMirror.entries.forEach { mirror ->
                                val selected = state.activeMirror == mirror
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        },
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !state.isProcessing) {
                                            viewModel.selectMirror(context, mirror)
                                        },
                                ) {
                                    Text(
                                        text = when (mirror) {
                                            DistroMirror.TUNA -> "清华 TUNA"
                                            DistroMirror.USTC -> "中科大 USTC"
                                            DistroMirror.OFFICIAL -> "官方源"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }
                    }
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

                // --- Alpine Mirrors section ---
                if (state.activeDistro == LinuxDistro.ALPINE) {
                    SettingsSection(header = stringResource(R.string.rootfs_mirrors_section)) {
                        MirrorsSectionView(onNavigate = onMirrorCategoryClick)
                    }
                }
            }

            // --- Container Network section ---
            SettingsSection(header = stringResource(R.string.rootfs_network_section)) {
                ContainerNetworkSection()
            }

            // --- Actions section (Reset / Restore for active environment) ---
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

            // --- Global progress section (for reset / built-in alpine extract) ---
            if (state.isProcessing && state.processingDistro == null) {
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

            // --- Info section ---
            SettingsSection(header = stringResource(R.string.rootfs_info_section)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.rootfs_about_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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

            Spacer(modifier = Modifier.height(24.dp))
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
            text = { Text(stringResource(R.string.rootfs_reset_backup_confirm_message)) },
            confirmButton = {
                MinisTextButton(onClick = {
                    showResetBackupDialog = false
                    viewModel.resetRootfs(context, keepUserData = true)
                }) {
                    Text(
                        stringResource(R.string.rootfs_reset_backup_confirm_button),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { showResetBackupDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    pendingUninstallDistro?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingUninstallDistro = null },
            title = { Text("卸载 ${target.displayName}") },
            text = { Text("将删除该发行版的根目录及所有已安装软件包与数据，并释放磁盘空间。确认继续吗？") },
            confirmButton = {
                MinisTextButton(onClick = {
                    pendingUninstallDistro = null
                    viewModel.uninstallDistro(context, target)
                }) {
                    Text("确认卸载", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { pendingUninstallDistro = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActiveDistroOverviewCard(
    activeDistro: LinuxDistro,
    isInstalled: Boolean,
    rootfsSize: Long,
    rootfsPath: String,
    customLabel: String?,
    onBrowseFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                DistroOfficialBadge(distro = activeDistro, size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (activeDistro == LinuxDistro.CUSTOM && !customLabel.isNullOrBlank()) {
                                customLabel
                            } else {
                                activeDistro.displayName
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isInstalled) {
                                Color(0xFF16A34A).copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                            },
                        ) {
                            Text(
                                text = if (isInstalled) "运行中" else "未就绪",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isInstalled) Color(0xFF15803D) else MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${activeDistro.versionLabel} · 包管理器: ${activeDistro.packageManager}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (rootfsSize > 0L) {
                            "占用空间 ${Formatter.formatFileSize(context, rootfsSize)}"
                        } else {
                            "正在计算目录大小..."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = rootfsPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isInstalled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onBrowseFiles,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            AppIcons.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("浏览目录", fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DistroListRow(
    item: DistroItemState,
    isProcessingAny: Boolean,
    isThisProcessing: Boolean,
    processingPhase: String,
    processingProgress: Float?,
    onSwitch: () -> Unit,
    onDownload: () -> Unit,
    onImportLocal: () -> Unit,
    onUninstall: () -> Unit,
    showDivider: Boolean,
) {
    val context = LocalContext.current
    val distro = item.distro

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            DistroOfficialBadge(distro = distro, size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (distro == LinuxDistro.CUSTOM && !item.customLabel.isNullOrBlank()) {
                            item.customLabel
                        } else {
                            distro.displayName
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (distro.isBuiltIn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = "内置",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (item.isActive) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF16A34A).copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = "当前启用",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF15803D),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = buildString {
                    append(distro.versionLabel)
                    if (item.isInstalled && item.sizeBytes > 0L) {
                        append(" · ")
                        append(Formatter.formatFileSize(context, item.sizeBytes))
                    } else if (!item.isInstalled) {
                        append(" · ")
                        append(distro.estimatedSizeLabel)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = distro.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Progress bar when downloading or extracting this distro
        AnimatedVisibility(visible = isThisProcessing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = processingPhase.ifBlank { "正在处理..." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    if (processingProgress != null) {
                        Text(
                            text = "${(processingProgress * 100).toInt().coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (processingProgress != null) {
                    LinearProgressIndicator(
                        progress = { processingProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }
        }

        // Action buttons row
        if (!isThisProcessing) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (item.isInstalled) {
                    if (!item.isActive) {
                        Button(
                            onClick = onSwitch,
                            enabled = !isProcessingAny,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("切换启用", fontSize = 12.5.sp)
                        }
                    }
                    if (!distro.isBuiltIn) {
                        OutlinedButton(
                            onClick = onUninstall,
                            enabled = !isProcessingAny,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(AppIcons.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("卸载", fontSize = 12.5.sp)
                        }
                    }
                    if (distro == LinuxDistro.CUSTOM) {
                        OutlinedButton(
                            onClick = onImportLocal,
                            enabled = !isProcessingAny,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(AppIcons.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("替换归档", fontSize = 12.5.sp)
                        }
                    }
                } else {
                    if (distro != LinuxDistro.CUSTOM) {
                        Button(
                            onClick = onDownload,
                            enabled = !isProcessingAny,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (distro.isBuiltIn) "安装内置" else "在线下载",
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    if (!distro.isBuiltIn) {
                        OutlinedButton(
                            onClick = onImportLocal,
                            enabled = !isProcessingAny,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(AppIcons.Upload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("导入本地归档", fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }

    if (showDivider) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(start = 64.dp),
        )
    }
}

/**
 * Vector Canvas badge rendering official brand emblems for Alpine, Ubuntu, Debian, and Custom Linux.
 */
@Composable
fun DistroOfficialBadge(
    distro: LinuxDistro,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val bgColor = when (distro) {
        LinuxDistro.ALPINE -> Color(0xFF0D597F)
        LinuxDistro.UBUNTU -> Color(0xFFE95420)
        LinuxDistro.DEBIAN -> Color(0xFFA80030)
        LinuxDistro.CUSTOM -> Color(0xFF334155)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            when (distro) {
                LinuxDistro.ALPINE -> {
                    // Alpine dual snow-capped peaks emblem
                    val strokeW = w * 0.11f
                    val path = Path().apply {
                        moveTo(w * 0.08f, h * 0.78f)
                        lineTo(w * 0.36f, h * 0.24f)
                        lineTo(w * 0.54f, h * 0.56f)
                        lineTo(w * 0.68f, h * 0.34f)
                        lineTo(w * 0.92f, h * 0.78f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                LinuxDistro.UBUNTU -> {
                    // Ubuntu Circle of Friends: outer ring + 3 nodes at 0°, 120°, 240°
                    val ringRadius = w * 0.30f
                    val ringStroke = w * 0.12f
                    drawCircle(
                        color = Color.White,
                        radius = ringRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = ringStroke),
                    )
                    val nodeOrbit = w * 0.39f
                    val nodeRadius = w * 0.115f
                    val anglesDeg = listOf(-60.0, 60.0, 180.0)
                    for (deg in anglesDeg) {
                        val rad = deg * PI / 180.0
                        val nx = cx + (nodeOrbit * cos(rad)).toFloat()
                        val ny = cy + (nodeOrbit * sin(rad)).toFloat()
                        // Subtle notch ring behind node
                        drawCircle(
                            color = bgColor,
                            radius = nodeRadius * 1.45f,
                            center = Offset(nx, ny),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = nodeRadius,
                            center = Offset(nx, ny),
                        )
                    }
                }

                LinuxDistro.DEBIAN -> {
                    // Debian iconic swirl curve
                    val strokeW = w * 0.115f
                    val swirl = Path().apply {
                        moveTo(cx + w * 0.06f, cy + h * 0.02f)
                        cubicTo(
                            cx - w * 0.05f, cy - h * 0.12f,
                            cx + w * 0.18f, cy - h * 0.22f,
                            cx + w * 0.24f, cy - h * 0.04f,
                        )
                        cubicTo(
                            cx + w * 0.31f, cy + h * 0.20f,
                            cx - w * 0.08f, cy + h * 0.36f,
                            cx - w * 0.28f, cy + h * 0.12f,
                        )
                        cubicTo(
                            cx - w * 0.44f, cy - h * 0.12f,
                            cx - w * 0.20f, cy - h * 0.44f,
                            cx + w * 0.16f, cy - h * 0.40f,
                        )
                        cubicTo(
                            cx + w * 0.42f, cy - h * 0.36f,
                            cx + w * 0.44f, cy + h * 0.06f,
                            cx + w * 0.22f, cy + h * 0.32f,
                        )
                        cubicTo(
                            cx + w * 0.06f, cy + h * 0.48f,
                            cx - w * 0.20f, cy + h * 0.46f,
                            cx - w * 0.26f, cy + h * 0.42f,
                        )
                    }
                    drawPath(
                        path = swirl,
                        color = Color.White,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                LinuxDistro.CUSTOM -> {
                    // Minimalist terminal prompt >_
                    val strokeW = w * 0.115f
                    val prompt = Path().apply {
                        moveTo(w * 0.18f, h * 0.28f)
                        lineTo(w * 0.44f, h * 0.50f)
                        lineTo(w * 0.18f, h * 0.72f)
                    }
                    drawPath(
                        path = prompt,
                        color = Color.White,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.52f, h * 0.72f),
                        end = Offset(w * 0.84f, h * 0.72f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
