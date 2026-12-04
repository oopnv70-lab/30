package com.example.kbuilder.core

/**
 * 编译目标：AOSP 预置分支或用户添加的自定义源码。
 * 下载、探测、编译、产物路径都按 source + dir 定位，不再绑定枚举。
 */
data class CompileTarget(
    val id: String,
    val label: String,
    val source: String,
    val dir: String,
    val usesLlvm: Boolean,
    /** 对应 /root/toolchains/<id> 的分支目录名；自定义源码没有隔离工具链时为空。 */
    val toolchainId: String?,
)
