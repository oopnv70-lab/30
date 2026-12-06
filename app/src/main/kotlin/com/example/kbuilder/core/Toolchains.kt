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
    K5_4("5.4", "5.4", KernelFamily.FAMILY_5, true, true),
    K5_10("5.10", "5.10", KernelFamily.FAMILY_5, true, true),
    K5_15("5.15", "5.15", KernelFamily.FAMILY_5, true, true),
    K6_1("6.1", "6.1", KernelFamily.FAMILY_6, true, true),
    K6_6("6.6", "6.6", KernelFamily.FAMILY_6, true, true),
    K6_12("6.12", "6.12", KernelFamily.FAMILY_6, true, true),
    K6_18("6.18", "6.18", KernelFamily.FAMILY_6, true, true),
}

object Toolchains {

    private val basePackages = listOf(
        "build-base", "make", "bc", "bison", "flex",
        "openssl-dev", "elfutils-dev", "ncurses-dev", "linux-headers",
        "python3", "python-is-python3", "perl", "rsync", "git", "gnupg", "ccache",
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
            "libssl-dev", "libelf-dev", "libncurses-dev", "libdw-dev",
            "python3", "perl", "rsync", "git", "gnupg", "ccache",
            "zip", "unzip", "xz-utils", "lz4", "zstd", "cpio", "device-tree-compiler", "kmod",
            "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl", "aria2",
            "ca-certificates",
        )
        // 发行版仓库的 dwarves 只有 1.25；需要 ≥1.26 的分支直接走源码编译，
        // 不先装 1.25 再升级（那是白装一次）。
        val extras = if (!branch.usesLlvm) {
            emptyList()
        } else if (branch.needsPahole && paholeMinimum(branch) >= 127) {
            llvmPackages
        } else if (branch.needsPahole) {
            llvmPackages + listOf("dwarves")
        } else {
            llvmPackages
        }
        return base + extras
    }

    /** 把 4.9 / 6.6 这类内核版本映射到 Android common kernel 的分支名。 */
    fun ackBranch(branch: KernelBranch): String = when (branch) {
        KernelBranch.K5_4 -> "android12-5.4"
        KernelBranch.K5_10 -> "android12-5.10"
        KernelBranch.K5_15 -> "android13-5.15"
        KernelBranch.K6_1 -> "android14-6.1"
        KernelBranch.K6_6 -> "android15-6.6"
        KernelBranch.K6_12 -> "android16-6.12"
        KernelBranch.K6_18 -> "android17-6.18"
    }

    fun branchesOf(family: KernelFamily): List<KernelBranch> =
        KernelBranch.entries.filter { it.family == family }

    /**
     * 各分支对 pahole 的最低要求（1.27 → 127）。
     * 6.12 的 GKI 配置 per-CPU 变量会超过 4096 硬上限；移除该上限的是 pahole 1.27（1.26 仍有限制），必须 ≥1.27；
     * 6.1/6.6/5.x 用发行版自带的 1.25 即可（pahole-flags.sh 只用到 ≥125 分支）。
     */
    fun paholeMinimum(branch: KernelBranch): Int = when (branch) {
        KernelBranch.K6_12, KernelBranch.K6_18 -> 127
        else -> 125
    }
}
