package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/** 源码分类：决定源码落在 kbuild/<分类>/<名称>/，名称可中文或英文。 */
data class SourceGroup(val id: String, val label: String)

object SourceGroups {

    private const val FILE = "source-groups.txt"

    val builtin = listOf(
        SourceGroup(KbuildPaths.SOURCE_AOSP, "原生安卓"),
        SourceGroup(KbuildPaths.SOURCE_CUSTOM, "自定义"),
    )

    fun load(context: Context): List<SourceGroup> {
        val file = File(context.filesDir, FILE)
        if (!file.exists()) return emptyList()
        return file.readLines().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size < 2 || parts[0].isBlank()) {
                null
            } else {
                SourceGroup(parts[0].trim(), parts[1].trim())
            }
        }
    }

    fun save(context: Context, group: SourceGroup) {
        val all = load(context).filter { it.id != group.id } + group
        val file = File(context.filesDir, FILE)
        file.parentFile?.mkdirs()
        file.writeText(all.joinToString("\n") { "${it.id}|${it.label}" })
    }

    /** 内置 + 用户新增，按 id 去重。 */
    fun all(context: Context): List<SourceGroup> =
        (builtin + load(context)).distinctBy { it.id }

    /** 扫描 kbuild 下实际存在的分类目录（含用户手动创建的），需要 root。 */
    fun scan(context: Context): List<String> {
        return runCatching {
            val process = ProcessBuilder("su", "-c", "ls -1 ${KbuildPaths.HOST_ROOT} 2>/dev/null")
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return emptyList()
            }
            process.inputStream.bufferedReader()
                .readLines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith(".") }
        }.getOrDefault(emptyList())
    }
}
