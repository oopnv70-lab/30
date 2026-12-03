package com.example.kbuilder.core

/**
 * 按内核代际划分的工具链组合：老内核走 GCC 路线，新内核用 LLVM=1。
 * Alpine 仓库里的 clang 版本是固定的，这里只能控制装不装 LLVM 与额外工具。
 */
enum class ToolchainProfile(val id: String) {
    KERNEL_4X("4x"),
    KERNEL_5X("5x"),
    KERNEL_6X("6x"),
}

object Toolchains {

    private val basePackages = listOf(
        "build-base", "make", "bc", "bison", "flex",
        "openssl-dev", "elfutils-dev", "ncurses-dev", "linux-headers",
        "python3", "perl", "rsync", "git", "gnupg", "ccache",
        "zip", "unzip", "xz", "lz4", "zstd", "cpio", "dtc", "kmod",
        "bash", "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl",
    )

    private val llvmPackages = listOf("clang", "lld", "llvm")

    /** 6.x 内核开 BTF 时需要 dwarves（pahole）。 */
    private fun extras(profile: ToolchainProfile): List<String> = when (profile) {
        ToolchainProfile.KERNEL_4X -> emptyList()
        ToolchainProfile.KERNEL_5X -> llvmPackages
        ToolchainProfile.KERNEL_6X -> llvmPackages + listOf("dwarves")
    }

    fun alpinePackages(profile: ToolchainProfile): List<String> =
        basePackages + extras(profile)

    fun debianPackages(profile: ToolchainProfile): List<String> {
        val base = listOf(
            "build-essential", "make", "bc", "bison", "flex",
            "libssl-dev", "libelf-dev", "libncurses-dev",
            "python3", "perl", "rsync", "git", "gnupg", "ccache",
            "zip", "unzip", "xz-utils", "lz4", "zstd", "cpio", "device-tree-compiler", "kmod",
            "coreutils", "findutils", "grep", "sed", "gawk", "tar", "curl",
        )
        return base + extras(profile)
    }
}
