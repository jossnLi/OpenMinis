package com.openminis.app.ui.sandbox

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

private fun distroBrandColor(distro: LinuxDistro): Color = when (distro) {
    LinuxDistro.ALPINE -> Color(0xFF0D597F)
    LinuxDistro.UBUNTU -> Color(0xFFE95420)
    LinuxDistro.DEBIAN -> Color(0xFFA80030)
    LinuxDistro.CUSTOM -> Color(0xFF475569)
}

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
    var showMaintenanceSheet by remember { mutableStateOf(false) }
    var showAboutExpanded by remember { mutableStateOf(false) }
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
                actions = {
                    IconButton(onClick = { showMaintenanceSheet = true }) {
                        Icon(AppIcons.MoreVert, contentDescription = "维护操作")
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
            // --- 1. Active Environment Cockpit Card ---
            ActiveDistroCockpitCard(
                activeDistro = state.activeDistro,
                isInstalled = state.isInstalled,
                rootfsSize = state.rootfsSize,
                rootfsPath = state.rootfsPath,
                customLabel = state.distros.firstOrNull { it.distro == LinuxDistro.CUSTOM }?.customLabel,
                distros = state.distros,
                onBrowseFiles = onBrowseFiles,
                onOpenMaintenance = { showMaintenanceSheet = true },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            // --- 2. Operation Feedback Banner ---
            AnimatedVisibility(
                visible = state.resultMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                state.resultMessage?.let { msg ->
                    val ok = state.lastOperationSuccess
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (ok) {
                            Color(0xFF16A34A).copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
                        },
                        border = BorderStroke(
                            0.5.dp,
                            if (ok) Color(0xFF16A34A).copy(alpha = 0.30f) else MaterialTheme.colorScheme.error.copy(alpha = 0.30f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (ok) Color(0xFF16A34A) else MaterialTheme.colorScheme.error),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // --- Global progress section (for reset / built-in alpine extract) ---
            AnimatedVisibility(visible = state.isProcessing && state.processingDistro == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = state.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        state.installProgress?.let { p ->
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { p },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }
            }

            // --- 3. Linux Distributions Card Stack ---
            SectionHeaderLabel(
                title = "LINUX 发行版",
                trailing = "${state.distros.count { it.isInstalled }} / ${state.distros.size} 已就绪",
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                state.distros.forEach { item ->
                    DistroModernCard(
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
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // --- 4. APT Mirror Segmented Control (when Ubuntu / Debian installed or active) ---
            val hasAptDistro = state.distros.any {
                (it.distro == LinuxDistro.UBUNTU || it.distro == LinuxDistro.DEBIAN) && it.isInstalled
            } || state.activeDistro == LinuxDistro.UBUNTU || state.activeDistro == LinuxDistro.DEBIAN

            if (hasAptDistro) {
                SectionHeaderLabel(
                    title = "APT 软件源镜像",
                    trailing = "Ubuntu / Debian",
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SegmentedMirrorControl(
                            selected = state.activeMirror,
                            enabled = !state.isProcessing,
                            onSelect = { viewModel.selectMirror(context, it) },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "切换后自动更新容器内 /etc/apt/sources.list，并附带 Android 系统受信任 CA 证书校验",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // --- 5. Alpine Mirrors & Container DNS ---
            if (state.isInstalled && state.activeDistro == LinuxDistro.ALPINE) {
                SettingsSection(header = stringResource(R.string.rootfs_mirrors_section)) {
                    MirrorsSectionView(onNavigate = onMirrorCategoryClick)
                }
            }

            SectionHeaderLabel(
                title = stringResource(R.string.rootfs_network_section),
                trailing = "DNS 解析",
            )
            ContainerNetworkSection()
            Spacer(modifier = Modifier.height(6.dp))

            // --- 6. Compact About / Info Accordion ---
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showAboutExpanded = !showAboutExpanded },
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            AppIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.rootfs_about_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (showAboutExpanded) "收起" else "展开",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    AnimatedVisibility(visible = showAboutExpanded) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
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
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }

    // --- Maintenance Bottom Sheet (Reset / Backup / Restore) ---
    if (showMaintenanceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMaintenanceSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "当前容器维护",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
                Text(
                    text = "针对当前激活环境（${state.activeDistro.displayName}）执行目录重置或 /root 数据恢复",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Column {
                        if (!state.isInstalled) {
                            SettingsRow(
                                title = stringResource(R.string.rootfs_install_label),
                                onClick = {
                                    showMaintenanceSheet = false
                                    if (!state.isProcessing) viewModel.install(context)
                                },
                                showChevron = false,
                                showDivider = false,
                                trailing = {
                                    Text(
                                        text = "安装",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                            )
                        } else {
                            SettingsRow(
                                title = stringResource(R.string.rootfs_reset_label),
                                subtitle = stringResource(R.string.rootfs_reset_description),
                                onClick = {
                                    showMaintenanceSheet = false
                                    if (!state.isProcessing) showResetDialog = true
                                },
                                showChevron = false,
                                showDivider = true,
                                trailing = {
                                    Text(
                                        text = "重置",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                            )
                            SettingsRow(
                                title = stringResource(R.string.rootfs_reset_backup_label),
                                subtitle = stringResource(R.string.rootfs_reset_backup_description),
                                onClick = {
                                    showMaintenanceSheet = false
                                    if (!state.isProcessing) showResetBackupDialog = true
                                },
                                showChevron = false,
                                showDivider = state.hasBackup,
                                trailing = {
                                    Text(
                                        text = "重置并备份",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                            )
                        }

                        if (state.hasBackup) {
                            SettingsRow(
                                title = stringResource(R.string.rootfs_restore_label),
                                subtitle = stringResource(R.string.rootfs_restore_description),
                                onClick = {
                                    showMaintenanceSheet = false
                                    if (!state.isProcessing && state.isInstalled) {
                                        viewModel.restoreBackup(context)
                                    }
                                },
                                showChevron = false,
                                showDivider = false,
                                trailing = {
                                    Text(
                                        text = "恢复",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                },
                            )
                        }
                    }
                }
            }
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
private fun SectionHeaderLabel(
    title: String,
    trailing: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.4.sp,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun ActiveDistroCockpitCard(
    activeDistro: LinuxDistro,
    isInstalled: Boolean,
    rootfsSize: Long,
    rootfsPath: String,
    customLabel: String?,
    distros: List<DistroItemState>,
    onBrowseFiles: () -> Unit,
    onOpenMaintenance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val brandColor = distroBrandColor(activeDistro)
    val installedWithSizes = distros.filter { it.isInstalled && it.sizeBytes > 0L }
    val totalBytes = installedWithSizes.sumOf { it.sizeBytes }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, brandColor.copy(alpha = 0.24f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            brandColor.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(16.dp),
        ) {
            Column {
                // Header row: Official emblem + Name + Running pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DistroOfficialBadge(distro = activeDistro, size = 48.dp)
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
                                fontWeight = FontWeight.Bold,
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isInstalled) Color(0xFF16A34A) else MaterialTheme.colorScheme.error,
                                            ),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isInstalled) "运行中" else "未就绪",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isInstalled) Color(0xFF15803D) else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${activeDistro.versionLabel} · 包管理: ${activeDistro.packageManager}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Multi-distro storage allocation bar
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    AppIcons.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "容器存储总计",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = when {
                                    totalBytes > 0L -> Formatter.formatFileSize(context, totalBytes)
                                    rootfsSize > 0L -> Formatter.formatFileSize(context, rootfsSize)
                                    else -> "计算中..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        if (installedWithSizes.isNotEmpty() && totalBytes > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            ) {
                                installedWithSizes.forEach { item ->
                                    val ratio = (item.sizeBytes.toFloat() / totalBytes.toFloat()).coerceAtLeast(0.05f)
                                    Box(
                                        modifier = Modifier
                                            .weight(ratio)
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(distroBrandColor(item.distro)),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(7.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                installedWithSizes.forEach { item ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(distroBrandColor(item.distro)),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${item.distro.id.replaceFirstChar { it.uppercase() }} ${Formatter.formatFileSize(context, item.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = rootfsPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Bottom quick actions
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isInstalled) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onBrowseFiles),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 9.dp),
                            ) {
                                Icon(
                                    AppIcons.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "浏览根目录",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenMaintenance),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
                        ) {
                            Text(
                                text = "重置与备份",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DistroModernCard(
    item: DistroItemState,
    isProcessingAny: Boolean,
    isThisProcessing: Boolean,
    processingPhase: String,
    processingProgress: Float?,
    onSwitch: () -> Unit,
    onDownload: () -> Unit,
    onImportLocal: () -> Unit,
    onUninstall: () -> Unit,
) {
    val context = LocalContext.current
    val distro = item.distro
    val brandColor = distroBrandColor(distro)

    val borderColor by animateColorAsState(
        targetValue = if (item.isActive) {
            brandColor.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        label = "distroCardBorder",
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (item.isActive) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(if (item.isActive) 1.2.dp else 0.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                enabled = item.isInstalled && !item.isActive && !isProcessingAny,
                onClick = onSwitch,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                DistroOfficialBadge(distro = distro, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (distro == LinuxDistro.CUSTOM && !item.customLabel.isNullOrBlank()) {
                                item.customLabel
                            } else {
                                distro.displayName
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (distro.isBuiltIn) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = "内置",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val meta = buildString {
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
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Inline compact action pills on the trailing side
                if (!isThisProcessing) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            item.isActive -> {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF16A34A).copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "当前启用",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF15803D),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            item.isInstalled -> {
                                Button(
                                    onClick = onSwitch,
                                    enabled = !isProcessingAny,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp),
                                ) {
                                    Text("启用", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                            distro != LinuxDistro.CUSTOM -> {
                                Button(
                                    onClick = onDownload,
                                    enabled = !isProcessingAny,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier.height(30.dp),
                                ) {
                                    Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("下载", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        // Secondary icon pills (Import local / Uninstall)
                        if (!distro.isBuiltIn && !item.isInstalled) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isProcessingAny, onClick = onImportLocal),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        AppIcons.Upload,
                                        contentDescription = "导入本地归档",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        } else if (!distro.isBuiltIn && item.isInstalled) {
                            if (distro == LinuxDistro.CUSTOM) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isProcessingAny, onClick = onImportLocal),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            AppIcons.Upload,
                                            contentDescription = "替换本地归档",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isProcessingAny, onClick = onUninstall),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        AppIcons.Delete,
                                        contentDescription = "卸载",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = distro.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 52.dp),
            )

            // Smooth download/extract progress bar
            AnimatedVisibility(visible = isThisProcessing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                ) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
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
                                fontWeight = FontWeight.SemiBold,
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
        }
    }
}

@Composable
private fun SegmentedMirrorControl(
    selected: DistroMirror,
    enabled: Boolean,
    onSelect: (DistroMirror) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
        ) {
            DistroMirror.entries.forEach { mirror ->
                val isSelected = selected == mirror
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = enabled) { onSelect(mirror) },
                ) {
                    Text(
                        text = when (mirror) {
                            DistroMirror.TUNA -> "清华 TUNA"
                            DistroMirror.USTC -> "中科大 USTC"
                            DistroMirror.OFFICIAL -> "官方源"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    )
                }
            }
        }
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
    val bgColor = distroBrandColor(distro)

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
