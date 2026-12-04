package com.example.kbuilder.core

/**
 * 镜像站规则：把 android.googlesource.com 整体替换成镜像前缀，路径保持不变。
 * supportsArchive：是否支持 tarball 直下（gitiles 的 +archive 或 codeload）。
 * 不支持的源只能走 git clone，快速模式会自动回退，避免 404。
 */
data class KernelMirror(
    val id: String,
    val name: String,
    val baseUrl: String,
    val note: String,
    val supportsArchive: Boolean = false,
)

object KernelSources {

    val mirrors = listOf(
        KernelMirror(
            id = "official",
            name = "Android 官方",
            baseUrl = "https://android.googlesource.com/kernel/common",
            note = "直连 Google，支持多线程 tarball",
            supportsArchive = true,
        ),
        KernelMirror(
            id = "tuna",
            name = "清华 TUNA",
            baseUrl = "https://mirrors.tuna.tsinghua.edu.cn/git/AOSP/kernel/common",
            note = "国内镜像，同步 AOSP，仅支持 git clone",
        ),
        KernelMirror(
            id = "ustc",
            name = "中科大",
            baseUrl = "https://mirrors.ustc.edu.cn/aosp/kernel/common",
            note = "国内镜像，每日同步，仅支持 git clone",
        ),
        KernelMirror(
            id = "github",
            name = "GitHub 镜像",
            baseUrl = "https://github.com/aosp-mirror/kernel_common",
            note = "海外镜像，支持多线程 tarball",
            supportsArchive = true,
        ),
    )

    val default: KernelMirror = mirrors.first()

    fun find(id: String?): KernelMirror = mirrors.firstOrNull { it.id == id } ?: default

    /**
     * tarball 地址：GitHub 用 codeload 的 archive 路径，gitiles 类镜像用 +archive。
     * 两者解压后的目录层级不同，下载器会按 mirror.id 区分。
     * 只对 supportsArchive 的镜像调用；其余源在 KernelDownloader 里回退 clone。
     */
    fun archiveUrl(mirror: KernelMirror, ackBranch: String): String = when (mirror.id) {
        "github" -> "https://github.com/aosp-mirror/kernel_common/archive/refs/heads/$ackBranch.tar.gz"
        else -> "${mirror.baseUrl}/+archive/refs/heads/$ackBranch.tar.gz"
    }
}
