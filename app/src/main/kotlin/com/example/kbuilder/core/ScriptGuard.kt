package com.example.kbuilder.core

/**
 * 生成 shell 脚本后、交给 root 执行前的一道静态护栏。
 *
 * 容器内的 root 权力与宿主 root 等效；脚本一旦出现块设备操作，
 * 就可能直接写坏物理分区。这里只允许文件系统 / 包管理类命令。
 */
object ScriptGuard {

    private val forbiddenTokens = listOf(
        "dd ", "dd if=", "dd of=",
        "mkfs", "mke2fs", "f2fs", "format",
        "/dev/block", "/dev/block/", "by-name",
        "remount,rw", "remount rw",
        "flash_image", "fastboot",
        "parted", "sgdisk", "wipefs",
    )

    fun validate(script: String) {
        forbiddenTokens.forEach { token ->
            if (script.contains(token)) {
                error("脚本包含被禁止的操作（$token），已拒绝执行")
            }
        }
    }
}
