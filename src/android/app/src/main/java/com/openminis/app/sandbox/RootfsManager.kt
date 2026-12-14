package com.openminis.app.sandbox

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Uri
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Observable state for rootfs installation. Mirrors the conceptual iOS
 * `downloadRootfs(progress:)` contract: discrete phases with a 0..1 fraction
 * during the long-running extract step. Neither platform actually downloads
 * the rootfs from the network today — it ships bundled as an asset — so
 * "progress" tracks asset-stream consumption (compressed bytes) instead of
 * HTTP transfer. The fraction semantics are identical from the UI's viewpoint.
 */
sealed class RootfsInstallState {
    object Idle : RootfsInstallState()
    object Preparing : RootfsInstallState()
    /** progress in 0f..1f, based on compressed asset bytes consumed. */
    data class Extracting(val progress: Float) : RootfsInstallState()
    object Finalizing : RootfsInstallState()
    object Installed : RootfsInstallState()
    data class Failed(val error: String) : RootfsInstallState()
}

/**
 * Manages Alpine Linux rootfs installation and PRoot binary extraction.
 * Corresponds to iOS RootfsManager.swift.
 */
class RootfsManager private constructor(private val context: Context) {

    private val distroPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val downloadHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val _activeDistroFlow = MutableStateFlow(loadActiveDistro())
    val activeDistroFlow: StateFlow<LinuxDistro> = _activeDistroFlow.asStateFlow()

    var activeDistro: LinuxDistro
        get() = _activeDistroFlow.value
        private set(value) {
            distroPrefs.edit().putString(KEY_ACTIVE_DISTRO, value.id).apply()
            _activeDistroFlow.value = value
            _installState.value = if (isInstalled) RootfsInstallState.Installed else RootfsInstallState.Idle
        }

    var activeMirror: DistroMirror
        get() = DistroMirror.fromId(distroPrefs.getString(KEY_APT_MIRROR, DistroMirror.TUNA.id))
        set(value) {
            distroPrefs.edit().putString(KEY_APT_MIRROR, value.id).apply()
        }

    var customDistroLabel: String?
        get() = distroPrefs.getString(KEY_CUSTOM_DISTRO_LABEL, null)
        private set(value) {
            distroPrefs.edit().putString(KEY_CUSTOM_DISTRO_LABEL, value).apply()
        }

    private fun loadActiveDistro(): LinuxDistro {
        val saved = distroPrefs.getString(KEY_ACTIVE_DISTRO, LinuxDistro.ALPINE.id)
        val distro = LinuxDistro.fromId(saved)
        // Guard against stale selection if the non-builtin distro directory was deleted
        return if (distro == LinuxDistro.ALPINE || isDistroDirValid(distro.rootfsDir(context.filesDir))) {
            distro
        } else {
            LinuxDistro.ALPINE
        }
    }

    val rootfsDir: File
        get() = activeDistro.rootfsDir(context.filesDir)

    val prootBinary: File = File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    private val archFile: File get() = File(rootfsDir, ".arch")

    val isInstalled: Boolean
        get() = isDistroDirValid(rootfsDir)

    fun isDistroInstalled(distro: LinuxDistro): Boolean =
        isDistroDirValid(distro.rootfsDir(context.filesDir))

    private fun isDistroDirValid(dir: File): Boolean {
        if (!dir.exists()) return false
        val arch = File(dir, ".arch")
        if (arch.exists() && arch.readText().trim() == ARCH) return true
        // Backward compatibility: accept existing rootfs if bin/sh exists
        return File(dir, "bin/sh").exists() || File(dir, "usr/bin/sh").exists()
    }

    suspend fun getDistroSize(distro: LinuxDistro): Long = withContext(Dispatchers.IO) {
        val dir = distro.rootfsDir(context.filesDir)
        if (!dir.exists()) return@withContext 0L
        calculateDirSize(dir)
    }

    /**
     * Observable install progress. UI layers (OnboardingScreen,
     * RootfsManagementScreen) bind this and render a progress bar during
     * `installIfNeeded()` / `reset()`. Emits `Installed` on success and
     * `Failed` on error so callers can surface retry affordances.
     */
    private val _installState = MutableStateFlow<RootfsInstallState>(
        if (isInstalled) RootfsInstallState.Installed else RootfsInstallState.Idle
    )
    val installState: StateFlow<RootfsInstallState> = _installState.asStateFlow()

    /**
     * Install Alpine rootfs from assets if not already present.
     * Extracts alpine-minirootfs.tar.gz using manual POSIX tar parsing.
     * Progress is published to [installState] (Preparing → Extracting(f) →
     * Finalizing → Installed / Failed).
     */
    suspend fun installIfNeeded() = withContext(Dispatchers.IO) {
        if (isInstalled) {
            Log.d(TAG, "Rootfs already installed at $rootfsDir (${activeDistro.id})")
            _installState.value = RootfsInstallState.Installed
            return@withContext
        }

        // Fall back to built-in Alpine if the selected non-builtin distro directory disappeared
        if (activeDistro != LinuxDistro.ALPINE) {
            activeDistro = LinuxDistro.ALPINE
            if (isInstalled) {
                _installState.value = RootfsInstallState.Installed
                return@withContext
            }
        }

        installAlpineFromAssets()
    }

    suspend fun installAlpineFromAssets() = withContext(Dispatchers.IO) {
        val alpineDir = LinuxDistro.ALPINE.rootfsDir(context.filesDir)
        try {
            _installState.value = RootfsInstallState.Preparing
            Log.i(TAG, "Installing Alpine rootfs...")

            if (alpineDir.exists()) {
                alpineDir.deleteRecursively()
            }
            alpineDir.mkdirs()

            val assetName = try {
                context.assets.open(ROOTFS_ASSET).close()
                ROOTFS_ASSET
            } catch (_: java.io.FileNotFoundException) {
                ROOTFS_ASSET_TAR
            }

            val assetTotal: Long = try {
                context.assets.openFd(assetName).use { it.length }
            } catch (_: Exception) { 0L }

            _installState.value = RootfsInstallState.Extracting(0f)

            context.assets.open(assetName).use { rawAsset ->
                val progressStream = ProgressInputStream(rawAsset, assetTotal) { fraction ->
                    _installState.value = RootfsInstallState.Extracting(fraction)
                }
                if (assetName.endsWith(".gz")) {
                    GZIPInputStream(progressStream).use { gzipStream ->
                        extractTar(gzipStream, alpineDir)
                    }
                } else {
                    extractTar(progressStream, alpineDir)
                }
            }

            _installState.value = RootfsInstallState.Finalizing
            prepareRootfsDir(alpineDir, LinuxDistro.ALPINE, activeMirror)

            context.getSharedPreferences("mirror_settings", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("rootfs.freshInstall", true)
                .apply()

            Log.i(TAG, "Alpine rootfs installation complete")
            _installState.value = RootfsInstallState.Installed
        } catch (t: Throwable) {
            Log.e(TAG, "Rootfs installation failed", t)
            _installState.value = RootfsInstallState.Failed(t.message ?: t.javaClass.simpleName)
            throw t
        }
    }

    /**
     * Download and install [distro] (Ubuntu 24.04 / Debian 12) from mirrors with progress callbacks.
     */
    suspend fun installDistroOnline(
        distro: LinuxDistro,
        mirror: DistroMirror = activeMirror,
        onProgress: (phase: String, progress: Float?) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        if (distro == LinuxDistro.ALPINE) {
            installAlpineFromAssets()
            return@withContext
        }
        require(distro == LinuxDistro.UBUNTU || distro == LinuxDistro.DEBIAN) {
            "Online download is not supported for ${distro.displayName}"
        }

        val tmpArchive = File(context.cacheDir, "distro-download-${distro.id}.tmp")
        val stagingDir = File(context.cacheDir, "distro-staging-${distro.id}")
        try {
            onProgress("正在解析镜像地址...", null)
            val urls = resolveDownloadUrls(distro, mirror)
            var downloaded = false
            var lastError: Throwable? = null

            for (url in urls) {
                try {
                    Log.i(TAG, "Trying distro download: $url")
                    onProgress("正在下载 ${distro.displayName}...", 0f)
                    downloadFileWithProgress(url, tmpArchive) { frac ->
                        onProgress("正在下载 ${distro.displayName}...", frac * 0.6f)
                    }
                    downloaded = true
                    break
                } catch (t: Throwable) {
                    Log.w(TAG, "Download failed from $url: ${t.message}")
                    lastError = t
                    tmpArchive.delete()
                }
            }

            if (!downloaded || !tmpArchive.exists() || tmpArchive.length() == 0L) {
                throw IllegalStateException(
                    "无法从镜像站拉取 ${distro.displayName}：${lastError?.message ?: "网络请求失败"}。也可点击「导入本地归档」安装。"
                )
            }

            onProgress("正在解压 ${distro.displayName} 根文件系统...", 0.6f)
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            val archiveTotal = tmpArchive.length()
            tmpArchive.inputStream().use { fileIn ->
                val progressStream = ProgressInputStream(fileIn, archiveTotal) { frac ->
                    onProgress("正在解压 ${distro.displayName}...", 0.6f + frac * 0.38f)
                }
                extractArchiveAuto(progressStream, stagingDir)
            }

            onProgress("正在初始化环境与软件源...", 0.99f)
            validateExtractedRootfs(stagingDir)

            val targetDir = distro.rootfsDir(context.filesDir)
            targetDir.parentFile?.mkdirs()
            if (targetDir.exists()) targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                stagingDir.copyRecursively(targetDir, overwrite = true)
                stagingDir.deleteRecursively()
            }

            prepareRootfsDir(targetDir, distro, mirror)
            activeMirror = mirror
            activeDistro = distro
            applyDefaultMountOverlay()
            Log.i(TAG, "Installed ${distro.displayName} at $targetDir")
        } finally {
            tmpArchive.delete()
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    /**
     * Import a local .tar.gz / .tar.xz / .tar rootfs archive for [distro].
     */
    suspend fun importLocalRootfs(
        distro: LinuxDistro,
        uri: Uri,
        displayFileName: String? = null,
        mirror: DistroMirror = activeMirror,
        onProgress: (phase: String, progress: Float?) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "distro-import-${distro.id}")
        try {
            onProgress("正在读取本地归档...", null)
            if (stagingDir.exists()) stagingDir.deleteRecursively()
            stagingDir.mkdirs()

            val totalSize = try {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
            } catch (_: Exception) { 0L }

            val rawStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("无法打开所选归档文件")
            rawStream.use { input ->
                val progressStream = ProgressInputStream(input, totalSize.coerceAtLeast(0L)) { frac ->
                    onProgress("正在解压本地归档...", frac)
                }
                extractArchiveAuto(progressStream, stagingDir)
            }

            onProgress("正在校验并写入配置...", 0.99f)
            validateExtractedRootfs(stagingDir)

            val targetDir = distro.rootfsDir(context.filesDir)
            targetDir.parentFile?.mkdirs()
            if (targetDir.exists()) targetDir.deleteRecursively()
            if (!stagingDir.renameTo(targetDir)) {
                stagingDir.copyRecursively(targetDir, overwrite = true)
                stagingDir.deleteRecursively()
            }

            if (distro == LinuxDistro.CUSTOM && !displayFileName.isNullOrBlank()) {
                customDistroLabel = displayFileName
            }
            prepareRootfsDir(targetDir, distro, mirror)
            activeDistro = distro
            applyDefaultMountOverlay()
            Log.i(TAG, "Imported local rootfs into ${distro.id} ($targetDir)")
        } finally {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    /**
     * Switch the active Linux distribution. Target distro must already be installed.
     */
    suspend fun switchDistro(distro: LinuxDistro) = withContext(Dispatchers.IO) {
        if (!isDistroInstalled(distro)) {
            if (distro == LinuxDistro.ALPINE) {
                installAlpineFromAssets()
            } else {
                throw IllegalStateException("${distro.displayName} 尚未安装")
            }
        }
        activeDistro = distro
        refreshDns()
        applyDefaultMountOverlay()
        Log.i(TAG, "Switched active distro to ${distro.id}")
    }

    /**
     * Uninstall a non-built-in Linux distribution and reclaim its storage.
     */
    suspend fun uninstallDistro(distro: LinuxDistro) = withContext(Dispatchers.IO) {
        require(!distro.isBuiltIn) { "内置 ${distro.displayName} 不可卸载，请使用重置功能" }
        val dir = distro.rootfsDir(context.filesDir)
        if (activeDistro == distro) {
            activeDistro = LinuxDistro.ALPINE
            if (!isDistroInstalled(LinuxDistro.ALPINE)) {
                installAlpineFromAssets()
            }
        }
        if (dir.exists()) {
            dir.deleteRecursively()
        }
        if (distro == LinuxDistro.CUSTOM) {
            customDistroLabel = null
        }
        Log.i(TAG, "Uninstalled distro ${distro.id}")
    }

    /**
     * Update apt mirror preference and rewrite sources for installed Ubuntu / Debian distros.
     */
    suspend fun applyAptMirror(mirror: DistroMirror) = withContext(Dispatchers.IO) {
        activeMirror = mirror
        listOf(LinuxDistro.UBUNTU, LinuxDistro.DEBIAN).forEach { distro ->
            val dir = distro.rootfsDir(context.filesDir)
            if (isDistroDirValid(dir)) {
                writeAptConfigAndMirrors(dir, distro, mirror)
            }
        }
    }

    private fun prepareRootfsDir(targetDir: File, distro: LinuxDistro, mirror: DistroMirror) {
        File(targetDir, ".arch").writeText(ARCH)
        val minisSubdirs = listOf("attachments", "offloads", "workspace", "skills", "memory", "shared", "mounts")
        for (subdir in minisSubdirs) {
            File(targetDir, "var/minis/$subdir").mkdirs()
        }
        File(targetDir, "opt/bin").mkdirs()
        writeResolvConfInto(targetDir)

        if (distro == LinuxDistro.UBUNTU || distro == LinuxDistro.DEBIAN) {
            writeAptConfigAndMirrors(targetDir, distro, mirror)
        }
    }

    /**
     * Export Android system trusted X.509 root CA certificates into the guest rootfs
     * (/etc/ssl/certs/ca-certificates.crt and /etc/ssl/cert.pem) when missing or empty.
     * Minimal base images such as Ubuntu Base do not ship `ca-certificates` pre-installed,
     * which would otherwise prevent `apt`, `curl`, and `git` from verifying HTTPS mirrors.
     */
    private fun ensureCaCertificatesInto(targetDir: File) {
        val caBundle = File(targetDir, "etc/ssl/certs/ca-certificates.crt")
        if (caBundle.exists() && caBundle.length() > 10_000L) return

        runCatching {
            val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            tmf.init(null as KeyStore?)
            val x509Tm = tmf.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
                ?: return
            val issuers = x509Tm.acceptedIssuers
            if (issuers.isEmpty()) return

            val pem = buildString {
                for (cert in issuers) {
                    val encoded = Base64.encodeToString(cert.encoded, Base64.NO_WRAP)
                    appendLine("-----BEGIN CERTIFICATE-----")
                    var i = 0
                    while (i < encoded.length) {
                        val end = minOf(i + 64, encoded.length)
                        appendLine(encoded.substring(i, end))
                        i = end
                    }
                    appendLine("-----END CERTIFICATE-----")
                }
            }

            caBundle.parentFile?.mkdirs()
            caBundle.writeText(pem)

            val certPem = File(targetDir, "etc/ssl/cert.pem")
            if (!certPem.exists() || certPem.length() == 0L) {
                certPem.parentFile?.mkdirs()
                certPem.writeText(pem)
            }
            Log.i(TAG, "[CA] Exported ${issuers.size} system CA certificates to ${caBundle.absolutePath}")
        }.onFailure { t ->
            Log.w(TAG, "[CA] Failed to export system CA certificates: ${t.message}")
        }
    }

    private fun writeAptConfigAndMirrors(targetDir: File, distro: LinuxDistro, mirror: DistroMirror) {
        ensureCaCertificatesInto(targetDir)

        // Required under PRoot so apt does not drop privileges to _apt user (fails on Android untrusted_app)
        val aptConfDir = File(targetDir, "etc/apt/apt.conf.d").apply { mkdirs() }
        File(aptConfDir, "99proot-sandbox").writeText(
            buildString {
                appendLine("APT::Sandbox::User \"root\";")
                appendLine("Acquire::https::CaInfo \"/etc/ssl/certs/ca-certificates.crt\";")
            }
        )
        File(targetDir, "var/lib/apt/lists/partial").mkdirs()
        File(targetDir, "var/cache/apt/archives/partial").mkdirs()

        val etcApt = File(targetDir, "etc/apt").apply { mkdirs() }
        when (distro) {
            LinuxDistro.UBUNTU -> {
                val sourcesList = """
                    deb ${mirror.ubuntuPortsUrl} noble main restricted universe multiverse
                    deb ${mirror.ubuntuPortsUrl} noble-updates main restricted universe multiverse
                    deb ${mirror.ubuntuPortsUrl} noble-backports main restricted universe multiverse
                    deb ${mirror.ubuntuPortsUrl} noble-security main restricted universe multiverse
                """.trimIndent() + "\n"
                File(etcApt, "sources.list").writeText(sourcesList)
                // Ubuntu 24.04 ships DEB822 ubuntu.sources; remove/disable it so sources.list takes effect cleanly
                val deb822 = File(etcApt, "sources.list.d/ubuntu.sources")
                if (deb822.exists()) deb822.delete()
            }
            LinuxDistro.DEBIAN -> {
                val sourcesList = """
                    deb ${mirror.debianArchiveUrl} bookworm main contrib non-free non-free-firmware
                    deb ${mirror.debianArchiveUrl} bookworm-updates main contrib non-free non-free-firmware
                    deb ${mirror.debianSecurityUrl} bookworm-security main contrib non-free non-free-firmware
                """.trimIndent() + "\n"
                File(etcApt, "sources.list").writeText(sourcesList)
                val deb822 = File(etcApt, "sources.list.d/debian.sources")
                if (deb822.exists()) deb822.delete()
            }
            else -> Unit
        }
    }

    private fun validateExtractedRootfs(dir: File) {
        val hasShell = File(dir, "bin/sh").exists() ||
            File(dir, "usr/bin/sh").exists() ||
            File(dir, "bin/bash").exists() ||
            File(dir, "usr/bin/bash").exists()
        if (!hasShell) {
            throw IllegalStateException("归档中未检测到有效的 Linux 根目录（缺少 /bin/sh 或 /usr/bin/sh）")
        }
    }

    private fun resolveDownloadUrls(distro: LinuxDistro, mirror: DistroMirror): List<String> {
        val result = mutableListOf<String>()
        if (distro == LinuxDistro.UBUNTU) {
            for (indexUrl in DistroDownloadCatalog.ubuntuIndexUrls(mirror)) {
                val discovered = tryDiscoverHref(
                    indexUrl,
                    Regex("""href="(ubuntu-base-24\.04[^"]*-base-arm64\.tar\.gz)"""")
                )
                if (discovered != null) {
                    result.add(indexUrl + discovered)
                }
            }
        } else if (distro == LinuxDistro.DEBIAN) {
            for (indexUrl in DistroDownloadCatalog.lxcDebianIndexUrls(mirror)) {
                val buildTag = tryDiscoverLatestDir(indexUrl)
                if (buildTag != null) {
                    result.add("${indexUrl}${buildTag}rootfs.tar.xz")
                }
            }
        }
        result.addAll(DistroDownloadCatalog.candidateUrls(distro, mirror))
        return result.distinct()
    }

    private fun tryDiscoverHref(indexUrl: String, pattern: Regex): String? = runCatching {
        val req = Request.Builder().url(indexUrl).build()
        downloadHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            pattern.findAll(body).map { it.groupValues[1] }.lastOrNull()
        }
    }.getOrNull()

    private fun tryDiscoverLatestDir(indexUrl: String): String? = runCatching {
        val req = Request.Builder()
            .url(indexUrl)
            .header("User-Agent", "OpenMinis-Android/1.0")
            .build()
        downloadHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            Regex("""href="(\d{8}_\d{2}(?::|%3A|%3a)\d{2}/)"""")
                .findAll(body)
                .map { it.groupValues[1] }
                .lastOrNull()
        }
    }.getOrNull()

    private fun downloadFileWithProgress(
        url: String,
        dest: File,
        onProgress: (Float) -> Unit,
    ) {
        val req = Request.Builder().url(url).build()
        downloadHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val body = resp.body ?: throw IllegalStateException("Empty response body")
            val total = body.contentLength()
            var read = 0L
            var lastPct = -1
            dest.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(16384)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        read += n
                        if (total > 0) {
                            val pct = ((read * 100) / total).toInt().coerceIn(0, 99)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct / 100f)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun extractArchiveAuto(input: InputStream, targetDir: File) {
        val buffered = BufferedInputStream(input, 65536)
        buffered.mark(16)
        val magic = ByteArray(6)
        val n = buffered.read(magic)
        buffered.reset()

        val isGzip = n >= 2 && magic[0] == 0x1f.toByte() && magic[1] == 0x8b.toByte()
        val isXz = n >= 6 &&
            magic[0] == 0xfd.toByte() && magic[1] == 0x37.toByte() &&
            magic[2] == 0x7a.toByte() && magic[3] == 0x58.toByte() &&
            magic[4] == 0x5a.toByte() && magic[5] == 0x00.toByte()

        when {
            isGzip -> GZIPInputStream(buffered).use { extractTar(it, targetDir) }
            isXz -> XZInputStream(buffered).use { extractTar(it, targetDir) }
            else -> extractTar(buffered, targetDir)
        }
    }

    /** Directory containing extracted native libraries (read-only, executable). */
    val nativeLibDir: File = File(context.applicationInfo.nativeLibraryDir)

    /**
     * Verify PRoot binary is available in the native library directory.
     */
    suspend fun installProotIfNeeded() = withContext(Dispatchers.IO) {
        if (!prootBinary.exists() || !prootBinary.canExecute()) {
            throw IllegalStateException(
                "PRoot binary not found at $prootBinary. " +
                "It should be auto-extracted from jniLibs."
            )
        }

        // No libtalloc staging: deps/build_proot.sh links talloc statically
        // (the binary carries no DT_NEEDED for libtalloc.so), so there is no
        // shared object to version-rename. Older builds shipped libtalloc.so
        // in jniLibs and copied it here as libtalloc.so.2.

        Log.d(TAG, "PRoot binary available at $prootBinary")
    }

    /**
     * Reset rootfs. Optionally keeps user data (/root).
     * Returns the backup directory if keepUserData is true, null otherwise.
     */
    suspend fun reset(keepUserData: Boolean = false): File? = withContext(Dispatchers.IO) {
        var backupDir: File? = null

        if (keepUserData) {
            val rootHome = File(rootfsDir, "root")
            if (rootHome.exists()) {
                backupDir = File(context.cacheDir, "rootfs-backup-root")
                backupDir.deleteRecursively()
                rootHome.copyRecursively(backupDir, overwrite = true)
            }
        }

        rootfsDir.deleteRecursively()
        installIfNeeded()

        // Restore user data
        if (backupDir != null && backupDir.exists()) {
            val rootHome = File(rootfsDir, "root")
            backupDir.copyRecursively(rootHome, overwrite = true)
            backupDir.deleteRecursively()
        }

        backupDir
    }

    /**
     * Calculate the total size of the rootfs directory in bytes.
     */
    suspend fun getRootfsSize(): Long = withContext(Dispatchers.IO) {
        if (!rootfsDir.exists()) return@withContext 0L
        calculateDirSize(rootfsDir)
    }

    /**
     * Restore user data from a backup directory into /root.
     */
    suspend fun restoreUserData(backupDir: File) = withContext(Dispatchers.IO) {
        if (!backupDir.exists()) return@withContext
        val rootHome = File(rootfsDir, "root")
        rootHome.mkdirs()
        backupDir.copyRecursively(rootHome, overwrite = true)
        backupDir.deleteRecursively()
        Log.i(TAG, "User data restored from $backupDir")
    }

    /**
     * [T-android-storage-symlink-inflation] Third copy of the sizing walk —
     * routed through the shared one instead of keeping a following variant
     * alive here.
     *
     * This was hand-rolled recursion over `listFiles()`, and both `isDirectory`
     * and `length()` RESOLVE symlinks: a link to a directory was descended into
     * and its whole subtree counted again (once per link pointing at it), and a
     * link to a file was counted as a second copy of the target. That is the
     * same defect 754e65eac fixed in `SessionStorage.directorySize` and
     * `DebugRPCHandler.dirSize`, and missing it here is why the "Rootfs 管理"
     * screen still read 40.25 GB after the Storage screen had been corrected —
     * two screens sizing the same directory and disagreeing by an order of
     * magnitude.
     *
     * It was also the only one of the three with no cycle protection: a
     * `a/loop -> a` symlink recursed until StackOverflowError rather than
     * merely over-counting.
     */
    private fun calculateDirSize(dir: File): Long =
        com.openminis.app.data.session.SessionStorage.directorySize(dir)

    /**
     * Ensure session-specific directories exist on the host filesystem.
     */
    fun ensureSessionDirs(sessionId: String) {
        val sessionBase = File(context.filesDir, "minis-sessions/$sessionId")
        val subdirs = listOf("attachments", "offloads", "workspace", "browser")
        for (subdir in subdirs) {
            File(sessionBase, subdir).mkdirs()
        }
    }

    /**
     * Read system DNS servers and search domains from ConnectivityManager,
     * then write resolv.conf into the Alpine rootfs.
     * Mirrors iOS ISHKernel.configureDns / refreshDns.
     * Falls back to 8.8.8.8 / 8.8.4.4 if no system DNS available.
     */
    fun refreshDns() {
        if (!rootfsDir.exists()) return
        writeResolvConfInto(rootfsDir)
    }

    private fun writeResolvConfInto(targetDir: File) {
        if (!targetDir.exists()) return

        val plan = ContainerDns.plan(context)
        if (plan is ContainerDns.Plan.Custom) {
            Log.i(TAG, "[DNS] custom mode: ${plan.servers.joinToString(", ")}")
            writeResolvConfFile(targetDir, ContainerDns.customResolvConf(plan.servers))
            return
        }

        val resolvConf = StringBuilder()

        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val linkProps: LinkProperties? = if (network != null) cm.getLinkProperties(network) else null

            if (linkProps != null) {
                val domains = linkProps.domains
                if (!domains.isNullOrBlank()) {
                    resolvConf.append("search $domains\n")
                    Log.i(TAG, "[DNS] search domains: $domains")
                }

                val dnsServers = linkProps.dnsServers
                if (dnsServers.isNotEmpty()) {
                    for (server in dnsServers) {
                        val addr = server.hostAddress ?: continue
                        resolvConf.append("nameserver $addr\n")
                        Log.i(TAG, "[DNS] system server: $addr")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "[DNS] Failed to read system DNS: ${e.message}")
        }

        if (!resolvConf.contains("nameserver")) {
            Log.i(TAG, "[DNS] no system DNS — using fallback: 8.8.8.8, 8.8.4.4")
            resolvConf.append("nameserver 8.8.8.8\n")
            resolvConf.append("nameserver 8.8.4.4\n")
        }

        writeResolvConfFile(targetDir, resolvConf.toString())
    }

    private fun writeResolvConfFile(targetDir: File, content: String) {
        try {
            val file = File(targetDir, "etc/resolv.conf")
            file.parentFile?.mkdirs()
            file.writeText(content)
            Log.i(TAG, "[DNS] resolv.conf updated in ${targetDir.name}:\n$content")
        } catch (e: Exception) {
            Log.e(TAG, "[DNS] Failed to write resolv.conf: ${e.message}")
        }
    }

    /**
     * Copy every file under `assets/default_mount/` into the rootfs, preserving
     * the directory layout. Mirrors iOS RootfsManager.applyDefaultMountOverlay
     * (src/ios/iSH/RootfsManager.swift:153-225) — runs on every boot so shipping
     * updated profile scripts / URL wrappers with an app release just works.
     *
     * Files under `bin` / `sbin` paths get the execute bit set. Existing files
     * are overwritten so users see the latest shipped version even if they
     * previously edited the file — matching iOS behavior.
     *
     * No-op when the asset dir is missing or the rootfs hasn't been extracted.
     */
    suspend fun applyDefaultMountOverlay() = withContext(Dispatchers.IO) {
        if (!rootfsDir.exists()) {
            Log.d(TAG, "[DefaultMount] rootfs missing, skipping overlay")
            return@withContext
        }

        // Ensure CA certificates and PRoot apt sandbox config exist for Ubuntu / Debian
        if (activeDistro == LinuxDistro.UBUNTU || activeDistro == LinuxDistro.DEBIAN) {
            ensureCaCertificatesInto(rootfsDir)
            val aptConf = File(rootfsDir, "etc/apt/apt.conf.d/99proot-sandbox")
            if (!aptConf.exists()) {
                aptConf.parentFile?.mkdirs()
                aptConf.writeText(
                    buildString {
                        appendLine("APT::Sandbox::User \"root\";")
                        appendLine("Acquire::https::CaInfo \"/etc/ssl/certs/ca-certificates.crt\";")
                    }
                )
            }
        }

        // [T-git-createobject-rename] #409: before any shell can run git,
        // repair the invalid core.createObject an older minis.sh wrote.
        migrateSystemGitConfig()

        // AssetManager.list() returns an empty array for both "leaf file" and
        // "missing path", so probe for children before recursing — otherwise
        // a missing overlay dir would be mistaken for a single leaf file.
        val rootEntries = try {
            context.assets.list(DEFAULT_MOUNT_ASSET)
        } catch (t: Throwable) {
            null
        }
        if (rootEntries.isNullOrEmpty()) {
            Log.d(TAG, "[DefaultMount] no default_mount assets found, skipping overlay")
            return@withContext
        }

        val startNs = System.nanoTime()
        var fileCount = 0
        try {
            fileCount = copyAssetDir(DEFAULT_MOUNT_ASSET, rootfsDir)
        } catch (t: Throwable) {
            Log.w(TAG, "[DefaultMount] overlay failed: ${t.message}", t)
            return@withContext
        }

        // Mirror iOS removeExternallyManagedMarker() — drop PEP 668 marker so
        // `pip install` Just Works inside this embedded Alpine rootfs even
        // when the shipped pip.conf isn't being read (e.g. pip invoked with
        // --isolated or via a venv). Safe: this is a single-tenant sandbox.
        val markerRemoved = removeExternallyManagedMarker()

        // [T-mcp-cli-readonly-android] Make the shipped minis-mcp-cli Python lib
        // read-only inside the guest so a user can't `vi`-tamper the bundled
        // scripts (mirrors iOS #707). Scoped to /usr/local/lib/minis-mcp-cli/
        // ONLY — the wrapper at /usr/local/bin/minis-mcp-cli stays executable +
        // writable (app-managed). Re-applied on every boot AFTER the copy; the
        // copyAssetDir leaf-copy above re-opens read-only files writable first,
        // so the next app-upgrade overlay still overwrites cleanly.
        val lockedCount = lockMcpCliLibReadOnly()

        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        Log.i(TAG, "[DefaultMount] Done. $fileCount file(s) overlaid, $markerRemoved EXTERNALLY-MANAGED marker(s) removed, $lockedCount minis-mcp-cli lib path(s) locked read-only in %.1fms".format(elapsedMs))
    }

    /**
     * [T-mcp-cli-readonly-android] Set the `/usr/local/lib/minis-mcp-cli/`
     * subtree read-only for the guest: directories 0555 (read+execute, no
     * write), files 0444 (read-only). Java's File API has no octal chmod, so
     * we use setWritable(false, false) + setReadable(true, false)
     * (+ setExecutable(true, false) on dirs) — the `false` ownerOnly arg makes
     * the permission apply to all users, matching the setReadable style used
     * for libtalloc above. Returns the number of paths adjusted; 0 if the lib
     * dir is absent. Idempotent — the pre-copy unlock in copyAssetDir keeps the
     * upgrade path working across boots.
     */
    private fun lockMcpCliLibReadOnly(): Int {
        val libDir = File(rootfsDir, "usr/local/lib/minis-mcp-cli")
        if (!libDir.isDirectory) return 0
        var count = 0
        // walkBottomUp so child files are locked before their parent dir loses
        // write — dir mode doesn't gate chmod of already-visited children, but
        // bottom-up keeps the intent clear and avoids any traversal surprise.
        for (f in libDir.walkBottomUp()) {
            f.setWritable(false, false)
            f.setReadable(true, false)
            if (f.isDirectory) f.setExecutable(true, false)
            count++
        }
        return count
    }

    /**
     * Remove the PEP 668 EXTERNALLY-MANAGED marker file from every
     * `usr/lib/python3*` directory in the rootfs. Mirrors iOS
     * RootfsManager.removeExternallyManagedMarker (src/ios/iSH/RootfsManager.swift:228-239).
     * Returns the number of markers removed.
     */
    /**
     * [T-git-createobject-rename] openminis/openminis#409: older builds ran
     * `git config --system core.createObject copy` from minis.sh. `copy` is
     * not a valid value, so every git command in the sandbox died with
     * "invalid mode for object creation". Removes that line from the guest's
     * /etc/gitconfig on the host side (no shell needed). Everything else in
     * the file is kept byte for byte; running it again changes nothing.
     * Returns the number of lines removed.
     */
    private fun migrateSystemGitConfig(): Int = migrateGitConfigFile(File(rootfsDir, "etc/gitconfig"))

    private fun removeExternallyManagedMarker(): Int {
        val usrLib = File(rootfsDir, "usr/lib")
        val children = usrLib.listFiles() ?: return 0
        var removed = 0
        for (entry in children) {
            if (!entry.name.startsWith("python3")) continue
            val marker = File(entry, "EXTERNALLY-MANAGED")
            if (marker.exists() && marker.delete()) {
                Log.i(TAG, "[DefaultMount] Removed EXTERNALLY-MANAGED from ${entry.name}")
                removed++
            }
        }
        return removed
    }

    /**
     * Recursively copy an assets path into [targetBase]. Returns the number of
     * regular files written. Files under /bin/, /sbin/, /usr/bin/, /usr/sbin/,
     * /usr/local/bin/, /usr/local/sbin/ get the execute bit set.
     */
    private fun copyAssetDir(assetPath: String, targetBase: File, prefix: String = ""): Int {
        val entries = context.assets.list(assetPath) ?: return 0
        if (entries.isEmpty()) {
            // Leaf: asset is a file. Copy it.
            val dest = File(targetBase, prefix)
            dest.parentFile?.mkdirs()
            // [T-mcp-cli-readonly-android] A prior boot may have set this file
            // (and its dir) read-only — the minis-mcp-cli lib subtree, locked
            // below. Re-open both writable before overwriting, otherwise an app
            // upgrade can't replace the shipped file: truncating an existing
            // file needs write on the FILE, and creating a new one needs write
            // on the PARENT DIR. No-op when already writable / not yet present.
            dest.parentFile?.setWritable(true, true)
            if (dest.exists()) dest.setWritable(true, true)
            context.assets.open(assetPath).use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            if (isUnderBinDir(prefix)) {
                dest.setExecutable(true, false)
            }
            return 1
        }
        var count = 0
        for (name in entries) {
            val childAsset = "$assetPath/$name"
            val childPrefix = if (prefix.isEmpty()) name else "$prefix/$name"
            count += copyAssetDir(childAsset, targetBase, childPrefix)
        }
        return count
    }

    private fun isUnderBinDir(relativePath: String): Boolean {
        val normalized = "/$relativePath"
        return BIN_DIR_PREFIXES.any { normalized.startsWith(it) }
    }

    // --- POSIX tar extraction ---

    /**
     * Extract a POSIX tar stream into the target directory.
     * Handles regular files, directories, and symlinks.
     * Does not depend on any external library.
     */
    internal fun extractTar(input: InputStream, targetDir: File) {
        val header = ByteArray(512)
        var pendingLongName: String? = null
        var pendingLongLink: String? = null
        var paxPath: String? = null
        var paxLinkPath: String? = null

        while (true) {
            val bytesRead = readFully(input, header)
            if (bytesRead < 512) break

            // Check for end-of-archive (two consecutive zero blocks)
            if (header.all { it == 0.toByte() }) break

            val rawName = extractString(header, 0, 100)
            val modeOctal = extractString(header, 100, 8)
            val sizeOctal = extractString(header, 124, 12)
            val typeFlag = header[156].toInt().toChar()
            val rawLinkName = extractString(header, 157, 100)
            val mode = modeOctal.trim().toIntOrNull(8) ?: 0
            val size = sizeOctal.trim().toLongOrNull(8) ?: 0L

            // Handle GNU long name ('L'), GNU long link ('K'), and PAX extended header ('x')
            if (typeFlag == 'L' || typeFlag == 'K' || typeFlag == 'x') {
                val payload = readEntryBytes(input, size)
                val text = String(payload, Charsets.UTF_8).trimEnd('\u0000', '\n')
                when (typeFlag) {
                    'L' -> pendingLongName = text
                    'K' -> pendingLongLink = text
                    'x' -> {
                        val (pPath, pLink) = parsePaxHeader(payload)
                        if (pPath != null) paxPath = pPath
                        if (pLink != null) paxLinkPath = pLink
                    }
                }
                continue
            }

            // Skip global PAX header ('g')
            if (typeFlag == 'g') {
                if (size > 0) {
                    val blocks = (size + 511) / 512 * 512
                    skipFully(input, blocks)
                }
                continue
            }

            val prefix = extractString(header, 345, 155)
            val ustarName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val fullName = (paxPath ?: pendingLongName ?: ustarName).trimStart('/')
            val linkName = paxLinkPath ?: pendingLongLink ?: rawLinkName

            pendingLongName = null
            pendingLongLink = null
            paxPath = null
            paxLinkPath = null

            if (fullName.isEmpty() || fullName == ".") {
                if (size > 0 && typeFlag != '0' && typeFlag != '\u0000') {
                    val blocks = (size + 511) / 512 * 512
                    skipFully(input, blocks)
                }
                continue
            }

            val outFile = File(targetDir, fullName)

            when (typeFlag) {
                '5', 'D' -> {
                    outFile.mkdirs()
                }
                '2' -> {
                    outFile.parentFile?.mkdirs()
                    try {
                        java.nio.file.Files.deleteIfExists(outFile.toPath())
                        java.nio.file.Files.createSymbolicLink(
                            outFile.toPath(),
                            java.nio.file.Paths.get(linkName)
                        )
                    } catch (_: Exception) {
                        Log.w(TAG, "Failed to create symlink: $fullName -> $linkName")
                    }
                }
                '0', '\u0000' -> {
                    outFile.parentFile?.mkdirs()
                    if (outFile.exists() && java.nio.file.Files.isSymbolicLink(outFile.toPath())) {
                        outFile.delete()
                    }
                    outFile.outputStream().use { output ->
                        var remaining = size
                        val buf = ByteArray(8192)
                        while (remaining > 0) {
                            val toRead = minOf(buf.size.toLong(), remaining).toInt()
                            val n = input.read(buf, 0, toRead)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            remaining -= n
                        }
                    }
                    if (mode and 0b001_001_001 != 0) {
                        outFile.setExecutable(true, false)
                    }
                    val remainder = (size % 512).toInt()
                    if (remainder != 0) {
                        skipFully(input, (512 - remainder).toLong())
                    }
                    continue
                }
                '1' -> {
                    outFile.parentFile?.mkdirs()
                    val linkTarget = File(targetDir, linkName.trimStart('/'))
                    if (linkTarget.exists()) {
                        linkTarget.copyTo(outFile, overwrite = true)
                    }
                }
                else -> {
                    // Unknown type, skip data
                }
            }

            if (typeFlag != '0' && typeFlag != '\u0000' && size > 0) {
                val blocks = (size + 511) / 512 * 512
                skipFully(input, blocks)
            }
        }
    }

    private fun readEntryBytes(input: InputStream, size: Long): ByteArray {
        if (size <= 0L || size > 1024 * 1024) {
            if (size > 0) skipFully(input, (size + 511) / 512 * 512)
            return ByteArray(0)
        }
        val data = ByteArray(size.toInt())
        readFully(input, data)
        val remainder = (size % 512).toInt()
        if (remainder != 0) {
            skipFully(input, (512 - remainder).toLong())
        }
        return data
    }

    private fun parsePaxHeader(payload: ByteArray): Pair<String?, String?> {
        var path: String? = null
        var linkPath: String? = null
        val text = String(payload, Charsets.UTF_8)
        for (line in text.lineSequence()) {
            val spaceIdx = line.indexOf(' ')
            if (spaceIdx <= 0) continue
            val kv = line.substring(spaceIdx + 1)
            val eqIdx = kv.indexOf('=')
            if (eqIdx <= 0) continue
            val key = kv.substring(0, eqIdx)
            val value = kv.substring(eqIdx + 1)
            when (key) {
                "path" -> path = value
                "linkpath" -> linkPath = value
            }
        }
        return path to linkPath
    }

    internal fun extractString(header: ByteArray, offset: Int, length: Int): String {
        val end = minOf(offset + length, header.size)
        var actualEnd = offset
        for (i in offset until end) {
            if (header[i] == 0.toByte()) break
            actualEnd = i + 1
        }
        return String(header, offset, actualEnd - offset, Charset.forName("UTF-8"))
    }

    internal fun readFully(input: InputStream, buf: ByteArray): Int {
        var offset = 0
        while (offset < buf.size) {
            val n = input.read(buf, offset, buf.size - offset)
            if (n < 0) return offset
            offset += n
        }
        return offset
    }

    internal fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        val buf = ByteArray(8192)
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val n = input.read(buf, 0, toRead)
            if (n < 0) break
            remaining -= n
        }
    }

    /**
     * InputStream wrapper that reports cumulative bytes read as a 0..1 fraction.
     * Throttles updates so each +1% bump emits at most once. Designed to wrap
     * the asset stream (not the gzip stream) so progress is monotonic against
     * a size we can cheaply know up front.
     */
    private class ProgressInputStream(
        inner: InputStream,
        private val total: Long,
        private val onProgress: (Float) -> Unit,
    ) : FilterInputStream(inner) {
        private var read: Long = 0
        private var lastReportedPercent: Int = -1

        override fun read(): Int {
            val b = super.read()
            if (b >= 0) { read += 1; publish() }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) { read += n; publish() }
            return n
        }

        override fun skip(n: Long): Long {
            val skipped = super.skip(n)
            if (skipped > 0) { read += skipped; publish() }
            return skipped
        }

        private fun publish() {
            if (total <= 0) return
            val pct = ((read * 100) / total).toInt().coerceIn(0, 99)
            if (pct != lastReportedPercent) {
                lastReportedPercent = pct
                onProgress(pct / 100f)
            }
        }
    }

    companion object {
        private const val TAG = "RootfsManager"

        /** [T-git-createobject-rename] Apply [migrateGitConfigText] to [file] in place; 0 when it is absent. */
        internal fun migrateGitConfigFile(file: File): Int {
            if (!file.isFile) return 0
            return try {
                val (migrated, removed) = migrateGitConfigText(file.readText())
                if (removed > 0) {
                    val tmp = File(file.parentFile, "${file.name}.minis-tmp")
                    tmp.writeText(migrated)
                    if (!tmp.renameTo(file)) {
                        file.writeText(migrated)
                        tmp.delete()
                    }
                    Log.i(TAG, "[GitConfigMigration] removed $removed invalid core.createObject line(s) from /etc/gitconfig")
                }
                removed
            } catch (t: Throwable) {
                Log.w(TAG, "[GitConfigMigration] failed: ${t.message}")
                0
            }
        }

        /**
         * [T-git-createobject-rename] The /etc/gitconfig text with every
         * invalid `createObject` entry of a `[core]` section removed, and how
         * many lines went.
         *
         * - The section name and the key are matched case-insensitively, as
         *   Git does.
         * - The value is valid only if it is exactly `link` or `rename`: Git
         *   compares the value case-sensitively (anything else, a missing
         *   value included, is fatal).
         * - Quotes and trailing `#` / `;` comments are ignored when reading
         *   the value.
         * - Other sections, other keys, comments, blank lines and the line
         *   endings are kept as they are. An emptied `[core]` header is kept
         *   too (harmless).
         */
        internal fun migrateGitConfigText(text: String): Pair<String, Int> {
            val lines = text.split("\n")
            val out = ArrayList<String>(lines.size)
            var inCore = false
            var removed = 0
            val header = Regex("""^\s*\[\s*([A-Za-z0-9.-]+)(\s+"[^"]*")?\s*]\s*([#;].*)?$""")
            val entry = Regex("""^\s*createobject\s*(=(.*))?$""", RegexOption.IGNORE_CASE)
            for (line in lines) {
                val bare = line.removeSuffix("\r")
                val h = header.find(bare)
                if (h != null) {
                    inCore = h.groupValues[1].equals("core", ignoreCase = true) && h.groupValues[2].isEmpty()
                    out += line
                    continue
                }
                if (inCore) {
                    val e = entry.find(bare)
                    if (e != null && gitConfigValue(e.groupValues[2], e.groupValues[1].isNotEmpty()) !in VALID_CREATE_OBJECT) {
                        removed++
                        continue
                    }
                }
                out += line
            }
            return (if (removed == 0) text else out.joinToString("\n")) to removed
        }

        private val VALID_CREATE_OBJECT = setOf("link", "rename")

        /** A git-config value without quotes or a trailing comment; null when the key has no `=`. */
        private fun gitConfigValue(raw: String, hasEquals: Boolean): String? {
            if (!hasEquals) return null
            val sb = StringBuilder()
            var quoted = false
            for (c in raw) {
                when {
                    c == '"' -> quoted = !quoted
                    !quoted && (c == '#' || c == ';') -> break
                    else -> sb.append(c)
                }
            }
            return sb.toString().trim()
        }
        private const val ARCH = "aarch64"
        private const val PREFS_NAME = "sandbox_distro_prefs"
        private const val KEY_ACTIVE_DISTRO = "active_distro"
        private const val KEY_APT_MIRROR = "apt_mirror"
        private const val KEY_CUSTOM_DISTRO_LABEL = "custom_distro_label"
        private const val ROOTFS_ASSET = "alpine-minirootfs.tar.gz"
        private const val ROOTFS_ASSET_TAR = "alpine-minirootfs.tar"
        private const val PROOT_ASSET = "proot-aarch64"
        private const val DEFAULT_MOUNT_ASSET = "default_mount"

        /**
         * Rootfs paths whose contents must be executable. Matches iOS
         * RootfsManager.swift:199 byte-for-byte so the same overlay tree
         * produces identical file modes on both platforms.
         */
        private val BIN_DIR_PREFIXES = listOf(
            "/bin/",
            "/sbin/",
            "/usr/bin/",
            "/usr/sbin/",
            "/usr/local/bin/",
            "/usr/local/sbin/",
        )

        @Volatile
        private var instance: RootfsManager? = null

        fun getInstance(context: Context): RootfsManager {
            return instance ?: synchronized(this) {
                instance ?: RootfsManager(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
