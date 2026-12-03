package com.example.kbuilder.core

enum class KernelFamily(val label: String) {
    FAMILY_4("4.x"),
    FAMILY_5("5.x"),
    FAMILY_6("6.x"),
}

/**
 * 内核分支粒度：同一代际下不同小版本的工具链需求不同，必须分开选择。
 * 4.x 走 GCC 路线，5.x/6.x 走 LLVM；6.x 开 BTF 时需要 pahole。
 */
enum class KernelBranch(
    val id: String,
    val label: String,
    val family: KernelFamily,
    val usesLlvm: Boolean,
    val needsPahole: Boolean,
) {
    K4_9("4.9", "4.9", KernelFamily.FAMILY_4, false, false),
    K4_14("4.14", "4.14", KernelFamily.FAMILY_4, false, false),
    K4_19("4.19", "4.19", KernelFamily.FAMILY_4, false, false),
    K5_4("5.4", "5.4", KernelFamily.FAMILY_5, true, false),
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
            "libssl-dev", "libelf-dev", "libncurses-dev",
            "python3", "perl", "rsync", "git", "gnupg", "ccache",
            "zip", "unzip", "xz-utils", "lz4", "zstd", "cpio", "device-tree-compiler", "kmod",
            "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl", "aria2",
            "ca-certificates",
        )
        return base + extras(branch)
    }

    /** 把 4.9 / 6.6 这类内核版本映射到 Android common kernel 的分支名。 */
    fun ackBranch(branch: KernelBranch): String = when (branch) {
        KernelBranch.K4_9 -> "android-4.9"
        KernelBranch.K4_14 -> "android-4.14"
        KernelBranch.K4_19 -> "android-4.19"
        KernelBranch.K5_4 -> "android-5.4"
        KernelBranch.K5_10 -> "android12-5.10"
        KernelBranch.K5_15 -> "android13-5.15"
        KernelBranch.K6_1 -> "android14-6.1"
        KernelBranch.K6_6 -> "android15-6.6"
        KernelBranch.K6_12 -> "android16-6.12"
    }

    fun branchesOf(family: KernelFamily): List<KernelBranch> =
        KernelBranch.entries.filter { it.family == family }
}
