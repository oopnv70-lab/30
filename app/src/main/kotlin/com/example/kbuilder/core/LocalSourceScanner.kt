package com.example.kbuilder.core

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 扫描可编译的本地源码：
 * - 私有目录里的源码包：var/kb-archives/<分类>/<目录>.tar.gz（下载产物）
 * - 旧版解压目录：/data/local/tmp/kbuild/<分类>/<目录>（手动放入或旧数据）
 * 返回 (分类, 目录名)，排除 aosp（由 KernelBranch 管理）。
 */
object LocalSourceScanner {

    fun scan(rootfs: File): List<Pair<String, String>> {
        val fromArchives = runCatching {
            File(rootfs, "var/kb-archives").listFiles()
                ?.filter { it.isDirectory && it.name != KbuildPaths.SOURCE_AOSP }
                ?.flatMap { groupDir ->
                    groupDir.listFiles()
                        ?.filter { it.isFile && it.name.endsWith(".tar.gz") && !it.name.endsWith("-vendor.tar.gz") }
                        ?.map { groupDir.name to it.name.removeSuffix(".tar.gz") }
                        ?: emptyList()
                } ?: emptyList()
        }.getOrDefault(emptyList())
        return (fromArchives + scanLegacyDirs()).distinct()
    }

    private fun scanLegacyDirs(): List<Pair<String, String>> {
        val script = """
            for g in ${KbuildPaths.HOST_ROOT}/*/; do
              [ -d "${'$'}g" ] || continue
              gname=${'$'}(basename "${'$'}g")
              [ "${'$'}gname" = "${KbuildPaths.SOURCE_AOSP}" ] && continue
              [ "${'$'}gname" = "work" ] && continue
              for d in "${'$'}g"*/; do
                [ -d "${'$'}d" ] || continue
                if [ -f "${'$'}d/Makefile" ] || [ -f "${'$'}d/kernel/Makefile" ]; then
                  echo "${'$'}gname|${'$'}(basename "${'$'}d")"
                fi
              done
            done
        """.trimIndent()
        return runCatching {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return emptyList()
            }
            process.inputStream.bufferedReader().readLines()
                .map { it.trim() }
                .filter { it.contains('|') }
                .map { line ->
                    val parts = line.split('|', limit = 2)
                    parts[0] to parts[1]
                }
        }.getOrDefault(emptyList())
    }
}
