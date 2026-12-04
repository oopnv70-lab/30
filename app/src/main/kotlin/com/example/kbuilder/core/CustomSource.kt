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
) {
    fun toTarget(): CompileTarget =
        CompileTarget("$group:$name", name, group, name, true, null)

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
                    )
                }
            }
        }

        fun save(context: Context, source: CustomSource) {
            val all = load(context).filter { it.name != source.name } + source
            val file = File(context.filesDir, FILE)
            file.parentFile?.mkdirs()
            file.writeText(
                all.joinToString("\n") { "${it.name}|${it.url}|${it.branch}|${it.type}|${it.group}" },
            )
        }
    }
}
