package com.example.kbuilder.core

import android.content.Context
import java.io.File

class KernelDownloader(private val context: Context) {

    fun download(
        rootfs: File,
        mirror: KernelMirror,
        branch: KernelBranch,
        onLine: (String) -> Unit,
    ): Result<File> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }

        val dirName = "kbuild/${branch.id.replace('.', '_')}"
        val ackBranch = Toolchains.ackBranch(branch)

        val script = File(rootfs, "tmp/kb-clone.sh")
        script.parentFile?.mkdirs()
        script.writeText(
            """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            mkdir -p /root/kbuild
            cd /root/kbuild
            rm -rf "$dirName"
            git clone --depth=1 --single-branch -b "$ackBranch" "${mirror.baseUrl}" "$dirName"
            echo "CLONE_READY"
            """.trimIndent(),
        )
        script.setExecutable(true, false)

        val command = "chroot '${rootfs.absolutePath}' /bin/sh /tmp/kb-clone.sh"
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()

        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach(onLine)
        }

        val exit = process.waitFor()
        check(exit == 0) { "git clone 退出码 $exit" }

        File(rootfs, "root/$dirName").also {
            check(it.isDirectory) { "克隆目录不存在：$it" }
        }
    }
}
