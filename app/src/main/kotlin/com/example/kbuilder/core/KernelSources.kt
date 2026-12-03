package com.example.kbuilder.core

/**
 * 镜像站规则：把 android.googlesource.com 整体替换成镜像前缀，路径保持不变。
 */
data class KernelMirror(
    val id: String,
    val name: String,
    val baseUrl: String,
    val note: String,
)

object KernelSources {

    val mirrors = listOf(
        KernelMirror(
            id = "official",
            name = "Android 官方",
            baseUrl = "https://android.googlesource.com/kernel/common",
            note = "直连 Google，海外网络最快",
        ),
        KernelMirror(
            id = "tuna",
            name = "清华 TUNA",
            baseUrl = "https://mirrors.tuna.tsinghua.edu.cn/git/AOSP/kernel/common",
            note = "国内镜像，同步 AOSP",
        ),
        KernelMirror(
            id = "ustc",
            name = "中科大",
            baseUrl = "https://mirrors.ustc.edu.cn/aosp/kernel/common",
            note = "国内镜像，每日同步",
        ),
        KernelMirror(
            id = "sustech",
            name = "南科大",
            baseUrl = "https://mirrors.sustech.edu.cn/AOSP/kernel/common",
            note = "国内镜像",
        ),
        KernelMirror(
            id = "github",
            name = "GitHub 镜像",
            baseUrl = "https://github.com/aosp-mirror/kernel_common",
            note = "海外镜像，aosp-mirror 组织",
        ),
    )

    val default: KernelMirror = mirrors.first()

    fun find(id: String?): KernelMirror = mirrors.firstOrNull { it.id == id } ?: default

    /**
     * tarball 地址：GitHub 用 codeload 的 archive 路径，gitiles 类镜像用 +archive。
     * 两者解压后的目录层级不同，下载器会按 mirror.id 区分。
     */
    fun archiveUrl(mirror: KernelMirror, ackBranch: String): String = when (mirror.id) {
        "github" -> "https://github.com/aosp-mirror/kernel_common/archive/refs/heads/$ackBranch.tar.gz"
        else -> "${mirror.baseUrl}/+archive/refs/heads/$ackBranch.tar.gz"
    }
}
