package com.example.kbuilder.core

/**
 * 内核源码落点约定。宿主侧目录 App 进程无权直接读（SELinux），一律经由 root 访问；
 * 容器内通过 bind mount 挂到 INNER_ROOT 下同名目录。
 *
 * 结构：HOST_ROOT/<源码类型>/<目录名>/，如 /data/local/tmp/kbuild/aosp/6_6。
 * 类型：aosp（预置分支）与 custom（用户手动添加的任意仓库）。
 */
object KbuildPaths {

    const val HOST_ROOT = "/data/local/tmp/kbuild"
    const val INNER_ROOT = "/root/kbuild"

    /** 编译时临时解压目录（不分级，编译结束无论成败都删除）。 */
    const val WORK_HOST = "$HOST_ROOT/work"
    const val WORK_INNER = "$INNER_ROOT/work"

    const val SOURCE_AOSP = "aosp"
    const val SOURCE_CUSTOM = "custom"

    /** 分支 id（如 5.10）转目录名（5_10）。 */
    fun dirName(branchId: String): String = branchId.replace('.', '_')

    /** dir 为已规范化目录名（如 6_6 或自定义源目录名）。 */
    fun hostDir(source: String, dir: String): String = "$HOST_ROOT/$source/$dir"

    fun innerDir(source: String, dir: String): String = "$INNER_ROOT/$source/$dir"
}
