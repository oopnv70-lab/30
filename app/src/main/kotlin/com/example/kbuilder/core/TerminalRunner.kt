package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/** 在容器内执行用户输入的命令。用于首页的 Linux 终端。 */
class TerminalRunner(private val context: Context) {

    fun run(rootfs: File, command: String, timeoutSeconds: Long = 120): Result<String> = runCatching {
        check(ContainerManager.shellExists(rootfs)) { "容器未安装或缺少 shell" }

        // 命令写进脚本执行，避免引号/特殊字符在 su -c 层被二次解析
        val script = File(rootfs, "tmp/kb-term.sh")
        script.parentFile?.mkdirs()
        // chroot 会继承宿主环境变量，不重置 PATH 的话容器内 which/ls 全部找不到
        script.writeText(
            "#!/bin/sh\n" +
                "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin\n" +
                "export HOME=/root\n" +
                "cd /root 2>/dev/null || cd /\n" +
                "$command\n",
        )

        val process = ProcessBuilder(
            "su", "-c",
            "chroot '${rootfs.absolutePath}' /bin/sh /tmp/kb-term.sh",
        ).redirectErrorStream(true).start()

        val output = StringBuilder()
        val reader = Thread {
            process.inputStream.bufferedReader().use { buffered ->
                buffered.lineSequence().forEach { line ->
                    synchronized(output) {
                        if (output.length < 200_000) output.appendLine(line)
                    }
                }
            }
        }
        reader.start()

        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor()
        }
        reader.join(2_000)

        synchronized(output) { output.toString().trimEnd() }
    }
}
