package com.example.kbuilder.core

/**
 * 内核源码落点约定。宿主侧目录 App 进程无权直接读（SELinux），一律经由 root 访问；
 * 容器内通过 bind mount 挂到 INNER_ROOT 下同名目录。
 *
 * 结构：HOST_ROOT/<源码类型>/<分支>/，如 /data/local/tmp/kbuild/aosp/6_6。
 * 目前只有 AOSP 通用源码；厂商源码将来以新的类型目录平级扩展（oneplus / xiaomi ...）。
 */
object KbuildPaths {

    const val HOST_ROOT = "/data/local/tmp/kbuild"
    const val INNER_ROOT = "/root/kbuild"

    /** 源码类型：AOSP 通用源码。 */
    const val SOURCE_AOSP = "aosp"

    /** 分支 id（如 5.10）转目录名（5_10）。 */
    fun dirName(branchId: String): String = branchId.replace('.', '_')

    fun hostDir(source: String, branchId: String): String =
        "$HOST_ROOT/$source/${dirName(branchId)}"

    fun innerDir(source: String, branchId: String): String =
        "$INNER_ROOT/$source/${dirName(branchId)}"
}
