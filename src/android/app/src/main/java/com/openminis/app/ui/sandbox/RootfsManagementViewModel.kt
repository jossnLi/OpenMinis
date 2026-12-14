package com.openminis.app.ui.sandbox

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openminis.app.sandbox.DistroMirror
import com.openminis.app.sandbox.LinuxDistro
import com.openminis.app.sandbox.RootfsInstallState
import com.openminis.app.sandbox.RootfsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DistroItemState(
    val distro: LinuxDistro,
    val isInstalled: Boolean,
    val isActive: Boolean,
    val sizeBytes: Long = 0L,
    val customLabel: String? = null,
)

data class RootfsManagementUiState(
    val isInstalled: Boolean = false,
    val isProcessing: Boolean = false,
    val statusMessage: String = "",
    val resultMessage: String? = null,
    val lastOperationSuccess: Boolean = false,
    val rootfsSize: Long = 0L,
    val rootfsPath: String = "",
    val hasBackup: Boolean = false,
    /** Current install phase + 0..1 progress (null when not installing). */
    val installProgress: Float? = null,
    val activeDistro: LinuxDistro = LinuxDistro.ALPINE,
    val activeMirror: DistroMirror = DistroMirror.TUNA,
    val distros: List<DistroItemState> = emptyList(),
    val processingDistro: LinuxDistro? = null,
    val processingPhase: String = "",
    val processingProgress: Float? = null,
)

class RootfsManagementViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(RootfsManagementUiState())
    val uiState: StateFlow<RootfsManagementUiState> = _uiState.asStateFlow()

    private var backupDir: File? = null
    private var progressJob: Job? = null

    private fun observeInstallProgress(manager: RootfsManager) {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            manager.installState.collect { state ->
                when (state) {
                    is RootfsInstallState.Preparing -> _uiState.value = _uiState.value.copy(
                        statusMessage = "正在准备安装...",
                        installProgress = 0f,
                    )
                    is RootfsInstallState.Extracting -> _uiState.value = _uiState.value.copy(
                        statusMessage = "正在解压 Rootfs...",
                        installProgress = state.progress,
                    )
                    is RootfsInstallState.Finalizing -> _uiState.value = _uiState.value.copy(
                        statusMessage = "正在初始化环境配置...",
                        installProgress = 1f,
                    )
                    is RootfsInstallState.Idle,
                    is RootfsInstallState.Installed,
                    is RootfsInstallState.Failed -> Unit
                }
            }
        }
    }

    fun refresh(context: Context) {
        val manager = RootfsManager.getInstance(context)
        val active = manager.activeDistro
        val installed = manager.isInstalled
        val path = manager.rootfsDir.absolutePath
        val customLabel = manager.customDistroLabel

        val quickItems = LinuxDistro.entries.map { distro ->
            DistroItemState(
                distro = distro,
                isInstalled = manager.isDistroInstalled(distro),
                isActive = distro == active,
                sizeBytes = 0L,
                customLabel = if (distro == LinuxDistro.CUSTOM) customLabel else null,
            )
        }

        _uiState.value = _uiState.value.copy(
            isInstalled = installed,
            rootfsPath = path,
            hasBackup = backupDir?.exists() == true,
            activeDistro = active,
            activeMirror = manager.activeMirror,
            distros = quickItems,
        )

        viewModelScope.launch {
            val activeSize = if (installed) manager.getRootfsSize() else 0L
            val sizedItems = LinuxDistro.entries.map { distro ->
                val distroInstalled = manager.isDistroInstalled(distro)
                DistroItemState(
                    distro = distro,
                    isInstalled = distroInstalled,
                    isActive = distro == manager.activeDistro,
                    sizeBytes = if (distroInstalled) manager.getDistroSize(distro) else 0L,
                    customLabel = if (distro == LinuxDistro.CUSTOM) manager.customDistroLabel else null,
                )
            }
            _uiState.value = _uiState.value.copy(
                rootfsSize = activeSize,
                distros = sizedItems,
            )
        }
    }

    fun install(context: Context) {
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            processingDistro = LinuxDistro.ALPINE,
            statusMessage = "正在安装内置 Alpine Rootfs...",
            processingPhase = "正在解压内置 Alpine Rootfs...",
            resultMessage = null,
            installProgress = 0f,
            processingProgress = 0f,
        )

        val manager = RootfsManager.getInstance(context)
        observeInstallProgress(manager)
        viewModelScope.launch {
            try {
                manager.installIfNeeded()
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    lastOperationSuccess = true,
                    resultMessage = "Alpine Linux 安装完成",
                    installProgress = null,
                    processingProgress = null,
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    lastOperationSuccess = false,
                    resultMessage = "安装失败：${e.message}",
                    installProgress = null,
                    processingProgress = null,
                )
            }
        }
    }

    fun installDistroOnline(context: Context, distro: LinuxDistro) {
        if (distro == LinuxDistro.ALPINE) {
            install(context)
            return
        }
        val manager = RootfsManager.getInstance(context)
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            processingDistro = distro,
            processingPhase = "正在连接镜像站...",
            processingProgress = 0f,
            resultMessage = null,
        )

        viewModelScope.launch {
            try {
                manager.installDistroOnline(distro, manager.activeMirror) { phase, progress ->
                    _uiState.value = _uiState.value.copy(
                        processingPhase = phase,
                        processingProgress = progress,
                    )
                }
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    processingProgress = null,
                    lastOperationSuccess = true,
                    resultMessage = "${distro.displayName} 已安装并设为当前运行环境",
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    processingProgress = null,
                    lastOperationSuccess = false,
                    resultMessage = "${distro.displayName} 安装失败：${e.message}",
                )
            }
        }
    }

    fun importLocalRootfs(context: Context, distro: LinuxDistro, uri: Uri) {
        val manager = RootfsManager.getInstance(context)
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            processingDistro = distro,
            processingPhase = "正在读取本地归档...",
            processingProgress = 0f,
            resultMessage = null,
        )

        viewModelScope.launch {
            try {
                val fileName = withContext(Dispatchers.IO) { queryDisplayName(context, uri) }
                manager.importLocalRootfs(distro, uri, fileName, manager.activeMirror) { phase, progress ->
                    _uiState.value = _uiState.value.copy(
                        processingPhase = phase,
                        processingProgress = progress,
                    )
                }
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    processingProgress = null,
                    lastOperationSuccess = true,
                    resultMessage = "已导入 ${fileName ?: distro.displayName} 并切换至该环境",
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    processingProgress = null,
                    lastOperationSuccess = false,
                    resultMessage = "导入失败：${e.message}",
                )
            }
        }
    }

    fun switchDistro(context: Context, distro: LinuxDistro) {
        val manager = RootfsManager.getInstance(context)
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            processingDistro = distro,
            processingPhase = "正在切换运行环境...",
            processingProgress = null,
            resultMessage = null,
        )
        viewModelScope.launch {
            try {
                manager.switchDistro(distro)
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    lastOperationSuccess = true,
                    resultMessage = "已切换至 ${distro.displayName}，新建终端和命令将使用该环境",
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    lastOperationSuccess = false,
                    resultMessage = "切换失败：${e.message}",
                )
            }
        }
    }

    fun uninstallDistro(context: Context, distro: LinuxDistro) {
        val manager = RootfsManager.getInstance(context)
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            processingDistro = distro,
            processingPhase = "正在清理 ${distro.displayName}...",
            resultMessage = null,
        )
        viewModelScope.launch {
            try {
                manager.uninstallDistro(distro)
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    lastOperationSuccess = true,
                    resultMessage = "已卸载 ${distro.displayName} 并释放存储空间",
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    processingDistro = null,
                    processingPhase = "",
                    lastOperationSuccess = false,
                    resultMessage = "卸载失败：${e.message}",
                )
            }
        }
    }

    fun selectMirror(context: Context, mirror: DistroMirror) {
        val manager = RootfsManager.getInstance(context)
        viewModelScope.launch {
            try {
                manager.applyAptMirror(mirror)
                _uiState.value = _uiState.value.copy(
                    activeMirror = mirror,
                    lastOperationSuccess = true,
                    resultMessage = "已切换软件源为 ${mirror.label}",
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    lastOperationSuccess = false,
                    resultMessage = "更新软件源失败：${e.message}",
                )
            }
        }
    }

    fun resetRootfs(context: Context, keepUserData: Boolean) {
        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            statusMessage = if (keepUserData) "正在备份 /root 并重置..." else "正在重置当前 Rootfs...",
            resultMessage = null,
            installProgress = 0f,
        )

        val manager = RootfsManager.getInstance(context)
        observeInstallProgress(manager)
        viewModelScope.launch {
            try {
                val backup = manager.reset(keepUserData)

                backupDir = backup
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    lastOperationSuccess = true,
                    hasBackup = backup != null && backup.exists(),
                    resultMessage = if (keepUserData) {
                        "Rootfs 已重置并保留 /root 备份"
                    } else {
                        "Rootfs 重置完成"
                    },
                    installProgress = null,
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    lastOperationSuccess = false,
                    resultMessage = "重置失败：${e.message}",
                    installProgress = null,
                )
            }
        }
    }

    fun restoreBackup(context: Context) {
        val backup = backupDir
        if (backup == null || !backup.exists()) {
            _uiState.value = _uiState.value.copy(
                resultMessage = "没有可恢复的 /root 备份",
                lastOperationSuccess = false,
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            isProcessing = true,
            statusMessage = "正在恢复用户数据...",
            resultMessage = null,
        )

        val manager = RootfsManager.getInstance(context)
        viewModelScope.launch {
            try {
                manager.restoreUserData(backup)

                backupDir = null
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    lastOperationSuccess = true,
                    hasBackup = false,
                    resultMessage = "用户数据恢复成功",
                )
                refresh(context)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    lastOperationSuccess = false,
                    resultMessage = "恢复失败：${e.message}",
                )
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
}
