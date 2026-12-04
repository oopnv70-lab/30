package com.example.kbuilder.core

/**
 * 内核源码落点约定。宿主侧目录 App 进程无权直接读（SELinux），一律经由 root 访问；
 * 容器内通过 bind mount 挂到 INNER_ROOT 下同名目录。
 */
object KbuildPaths {

    const val HOST_ROOT = "/data/local/tmp/kbuild"
    const val INNER_ROOT = "/root/kbuild"

    /** 分支 id（如 5.10）转目录名（5_10）。 */
    fun dirName(branchId: String): String = branchId.replace('.', '_')

    fun hostDir(branchId: String): String = "$HOST_ROOT/${dirName(branchId)}"

    fun innerDir(branchId: String): String = "$INNER_ROOT/${dirName(branchId)}"
}
