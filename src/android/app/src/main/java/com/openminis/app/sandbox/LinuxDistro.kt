package com.openminis.app.sandbox

import java.io.File

/**
 * Supported Linux distributions for the Android PRoot sandbox.
 */
enum class LinuxDistro(
    val id: String,
    val displayName: String,
    val versionLabel: String,
    val packageManager: String,
    val description: String,
    val estimatedSizeLabel: String,
    val isBuiltIn: Boolean,
) {
    ALPINE(
        id = "alpine",
        displayName = "Alpine Linux",
        versionLabel = "3.21.3 · arm64",
        packageManager = "apk",
        description = "极简轻量容器内核，随应用内置，开箱即用",
        estimatedSizeLabel = "约 8 MB",
        isBuiltIn = true,
    ),
    UBUNTU(
        id = "ubuntu",
        displayName = "Ubuntu 24.04 LTS",
        versionLabel = "Noble Numbat · arm64",
        packageManager = "apt / glibc",
        description = "完整 glibc 与 apt 生态，兼容主流二进制与开发工具",
        estimatedSizeLabel = "约 32 MB",
        isBuiltIn = false,
    ),
    DEBIAN(
        id = "debian",
        displayName = "Debian 12",
        versionLabel = "Bookworm · arm64",
        packageManager = "apt / glibc",
        description = "稳定可靠的通用 Linux 基础环境",
        estimatedSizeLabel = "约 90 MB",
        isBuiltIn = false,
    ),
    CUSTOM(
        id = "custom",
        displayName = "自定义发行版",
        versionLabel = "本地 Rootfs · arm64",
        packageManager = "sh",
        description = "通过本地 .tar.gz / .tar.xz / .tar 归档导入",
        estimatedSizeLabel = "按归档大小",
        isBuiltIn = false,
    );

    /**
     * Host directory storing this distro's rootfs.
     * Alpine keeps the legacy "alpine-rootfs" directory to preserve existing user data.
     */
    fun rootfsDir(filesDir: File): File =
        if (this == ALPINE) File(filesDir, "alpine-rootfs")
        else File(filesDir, "rootfs/$id")

    companion object {
        fun fromId(id: String?): LinuxDistro =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALPINE
    }
}

/**
 * Software package mirror presets for Ubuntu / Debian apt sources and rootfs downloads.
 */
enum class DistroMirror(
    val id: String,
    val label: String,
    val ubuntuPortsUrl: String,
    val debianArchiveUrl: String,
    val debianSecurityUrl: String,
) {
    TUNA(
        id = "tuna",
        label = "清华大学 TUNA",
        ubuntuPortsUrl = "https://mirrors.tuna.tsinghua.edu.cn/ubuntu-ports",
        debianArchiveUrl = "https://mirrors.tuna.tsinghua.edu.cn/debian",
        debianSecurityUrl = "https://mirrors.tuna.tsinghua.edu.cn/debian-security",
    ),
    USTC(
        id = "ustc",
        label = "中科大 USTC",
        ubuntuPortsUrl = "https://mirrors.ustc.edu.cn/ubuntu-ports",
        debianArchiveUrl = "https://mirrors.ustc.edu.cn/debian",
        debianSecurityUrl = "https://mirrors.ustc.edu.cn/debian-security",
    ),
    OFFICIAL(
        id = "official",
        label = "官方源",
        ubuntuPortsUrl = "https://ports.ubuntu.com/ubuntu-ports",
        debianArchiveUrl = "https://deb.debian.org/debian",
        debianSecurityUrl = "https://deb.debian.org/debian-security",
    );

    companion object {
        fun fromId(id: String?): DistroMirror =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TUNA
    }
}

/**
 * Download candidates and directory index discovery URLs for online rootfs installation.
 */
internal object DistroDownloadCatalog {

    fun candidateUrls(distro: LinuxDistro, mirror: DistroMirror): List<String> = when (distro) {
        LinuxDistro.UBUNTU -> buildList {
            when (mirror) {
                DistroMirror.TUNA -> {
                    add("https://mirrors.tuna.tsinghua.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.2-base-arm64.tar.gz")
                    add("https://mirrors.tuna.tsinghua.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.1-base-arm64.tar.gz")
                }
                DistroMirror.USTC -> {
                    add("https://mirrors.ustc.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.2-base-arm64.tar.gz")
                    add("https://mirrors.ustc.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.1-base-arm64.tar.gz")
                }
                DistroMirror.OFFICIAL -> Unit
            }
            add("https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.2-base-arm64.tar.gz")
            add("https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.1-base-arm64.tar.gz")
        }
        LinuxDistro.DEBIAN -> buildList {
            // Static snapshot fallbacks if directory listing is temporarily unavailable
            add("https://mirrors.tuna.tsinghua.edu.cn/lxc-images/images/debian/bookworm/arm64/default/20261213_05%3A24/rootfs.tar.xz")
            add("https://images.linuxcontainers.org/images/debian/bookworm/arm64/default/20261213_05%3A24/rootfs.tar.xz")
        }
        LinuxDistro.ALPINE, LinuxDistro.CUSTOM -> emptyList()
    }

    fun ubuntuIndexUrls(mirror: DistroMirror): List<String> = buildList {
        when (mirror) {
            DistroMirror.TUNA -> add("https://mirrors.tuna.tsinghua.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/")
            DistroMirror.USTC -> add("https://mirrors.ustc.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/")
            DistroMirror.OFFICIAL -> Unit
        }
        add("https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/")
    }

    fun lxcDebianIndexUrls(mirror: DistroMirror): List<String> = buildList {
        when (mirror) {
            DistroMirror.TUNA -> add("https://mirrors.tuna.tsinghua.edu.cn/lxc-images/images/debian/bookworm/arm64/default/")
            DistroMirror.USTC -> {
                add("https://mirrors.tuna.tsinghua.edu.cn/lxc-images/images/debian/bookworm/arm64/default/")
                add("https://mirrors.ustc.edu.cn/lxc-images/images/debian/bookworm/arm64/default/")
            }
            DistroMirror.OFFICIAL -> Unit
        }
        add("https://images.linuxcontainers.org/images/debian/bookworm/arm64/default/")
    }
}
