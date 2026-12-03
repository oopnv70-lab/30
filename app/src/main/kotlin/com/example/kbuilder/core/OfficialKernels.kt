package com.example.kbuilder.core

/**
 * 官方内核源码：默认走 Android 的 kernel/common（GKI），厂商源码后续再补。
 */
data class KernelSource(
    val displayName: String,
    val repoUrl: String,
    val defaultBranch: String,
)

object OfficialKernels {
    val androidCommon = KernelSource(
        displayName = "Android 官方内核（kernel/common）",
        repoUrl = "https://android.googlesource.com/kernel/common",
        defaultBranch = "android-mainline",
    )

    val default: KernelSource = androidCommon
}
