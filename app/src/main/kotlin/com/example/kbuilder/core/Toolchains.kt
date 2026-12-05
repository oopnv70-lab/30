package com.example.kbuilder.core

enum class KernelFamily(val label: String) {
    FAMILY_5("5.x"),
    FAMILY_6("6.x"),
}

/**
 * 内核分支粒度：同一代际下不同小版本的工具链需求不同，必须分开选择。
 * 5.x/6.x 走 LLVM；6.x 开 BTF 时需要 pahole。
 * 注：android-4.9/4.14/4.19/5.4 已从 kernel/common 下线（官方与 GitHub 镜像均 404，2026-12 实测），不再提供。
 */
enum class KernelBranch(
    val id: String,
    val label: String,
    val family: KernelFamily,
    val usesLlvm: Boolean,
    val needsPahole: Boolean,
) {
    K5_10("5.10", "5.10", KernelFamily.FAMILY_5, true, false),
    K5_15("5.15", "5.15", KernelFamily.FAMILY_5, true, false),
    K6_1("6.1", "6.1", KernelFamily.FAMILY_6, true, true),
    K6_6("6.6", "6.6", KernelFamily.FAMILY_6, true, true),
    K6_12("6.12", "6.12", KernelFamily.FAMILY_6, true, true),
}

object Toolchains {

    private val basePackages = listOf(
        "build-base", "make", "bc", "bison", "flex",
        "openssl-dev", "elfutils-dev", "ncurses-dev", "linux-headers",
        "python3", "perl", "rsync", "git", "gnupg", "ccache",
        "zip", "unzip", "xz", "lz4", "zstd", "cpio", "dtc", "kmod",
        "bash", "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl", "aria2",
        "ca-certificates",
    )

    private val llvmPackages = listOf("clang", "lld", "llvm")

    private fun extras(branch: KernelBranch): List<String> {
        if (!branch.usesLlvm) return emptyList()
        return if (branch.needsPahole) llvmPackages + listOf("dwarves") else llvmPackages
    }

    fun alpinePackages(branch: KernelBranch): List<String> = basePackages + extras(branch)

    fun debianPackages(branch: KernelBranch): List<String> {
        val base = listOf(
            "build-essential", "make", "bc", "bison", "flex",
            "libssl-dev", "libelf-dev", "libncurses-dev", "libdwarf-dev",
            "python3", "perl", "rsync", "git", "gnupg", "ccache",
            "zip", "unzip", "xz-utils", "lz4", "zstd", "cpio", "device-tree-compiler", "kmod",
            "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl", "aria2",
            "ca-certificates",
        )
        return base + extras(branch)
    }

    /** 把 4.9 / 6.6 这类内核版本映射到 Android common kernel 的分支名。 */
    fun ackBranch(branch: KernelBranch): String = when (branch) {
        KernelBranch.K5_10 -> "android12-5.10"
        KernelBranch.K5_15 -> "android13-5.15"
        KernelBranch.K6_1 -> "android14-6.1"
        KernelBranch.K6_6 -> "android15-6.6"
        KernelBranch.K6_12 -> "android16-6.12"
    }

    fun branchesOf(family: KernelFamily): List<KernelBranch> =
        KernelBranch.entries.filter { it.family == family }
}
