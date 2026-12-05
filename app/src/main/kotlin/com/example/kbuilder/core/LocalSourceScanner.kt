package com.example.kbuilder.core

import java.util.concurrent.TimeUnit

/**
 * 扫描 kbuild 下已存在但未登记的本地源码目录（排除 aosp，它由 KernelBranch 管理），
 * 返回 (分类, 目录名)。用于把手动放进 kbuild 的厂商源码纳入编译列表。
 */
object LocalSourceScanner {

    fun scan(): List<Pair<String, String>> {
        val script = """
            for g in ${KbuildPaths.HOST_ROOT}/*/; do
              [ -d "${'$'}g" ] || continue
              gname=${'$'}(basename "${'$'}g")
              [ "${'$'}gname" = "${KbuildPaths.SOURCE_AOSP}" ] && continue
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
