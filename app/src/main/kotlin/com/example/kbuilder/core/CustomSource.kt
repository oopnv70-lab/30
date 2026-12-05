package com.example.kbuilder.core

import android.content.Context
import java.io.File

/** 用户手动添加的内核源码（任意 git 仓库，如厂商内核）。 */
data class CustomSource(
    val name: String,
    val url: String,
    val branch: String,
    /** git：仓库 clone；archive：压缩包直链（动态重定向）。 */
    val type: String = "git",
    /** 所属源码分类（kbuild/<group>/<name>），默认 custom；可中文。 */
    val group: String = KbuildPaths.SOURCE_CUSTOM,
    /** 从源码根 Makefile 探测出的内核版本（如 6.6.30）；未探测时为 null。 */
    val version: String? = null,
) {
    fun toTarget(): CompileTarget {
        val major = version?.substringBefore('.')?.toIntOrNull()
        // 5.x/6.x 走 LLVM；4.x 及更早用 GCC；未探测到版本时按 LLVM 处理
        val usesLlvm = major == null || major >= 5
        val label = if (version != null) "$name ($version)" else name
        return CompileTarget("$group:$name", label, group, name, usesLlvm, null)
    }

    companion object {
        private const val FILE = "custom-sources.txt"

        fun load(context: Context): List<CustomSource> {
            val file = File(context.filesDir, FILE)
            if (!file.exists()) return emptyList()
            return file.readLines().mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size < 2 || parts[0].isBlank()) {
                    null
                } else {
                    CustomSource(
                        parts[0].trim(),
                        parts[1].trim(),
                        parts.getOrElse(2) { "" }.trim(),
                        parts.getOrElse(3) { "git" }.trim().ifBlank { "git" },
                        parts.getOrElse(4) { KbuildPaths.SOURCE_CUSTOM }.trim()
                            .ifBlank { KbuildPaths.SOURCE_CUSTOM },
                        parts.getOrElse(5) { "" }.trim().ifBlank { null },
                    )
                }
            }
        }

        fun remove(context: Context, source: CustomSource) {
            val all = load(context).filterNot { it.name == source.name && it.group == source.group }
            val file = File(context.filesDir, FILE)
            file.writeText(
                all.joinToString("\n") {
                    "${it.name}|${it.url}|${it.branch}|${it.type}|${it.group}|${it.version.orEmpty()}"
                },
            )
        }

        fun save(context: Context, source: CustomSource) {
            val all = load(context).filter { it.name != source.name } + source
            val file = File(context.filesDir, FILE)
            file.parentFile?.mkdirs()
            file.writeText(
                all.joinToString("\n") {
                    "${it.name}|${it.url}|${it.branch}|${it.type}|${it.group}|${it.version.orEmpty()}"
                },
            )
        }
    }
}
