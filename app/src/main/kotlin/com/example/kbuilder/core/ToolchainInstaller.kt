package com.example.kbuilder.core

import android.content.Context
import java.io.File

class ToolchainInstaller(private val context: Context) {

    fun isInstalled(branch: KernelBranch): Boolean =
        File(context.filesDir, "container/toolchain-${branch.id}.ready").exists()

    fun install(
        rootfs: File,
        distroId: String,
        branch: KernelBranch,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }

        val script = File(rootfs, "tmp/kb-install.sh")
        script.parentFile?.mkdirs()
        script.writeText(buildScript(distroId, branch))
        script.setExecutable(true, false)

        // chroot 需要 root；没有 root 时这里会失败，由上层提示
        val command = "chroot '${rootfs.absolutePath}' /bin/sh /tmp/kb-install.sh"
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()

        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach(onLine)
        }

        val exit = process.waitFor()
        check(exit == 0) { "安装脚本退出码 $exit" }

        val marker = File(context.filesDir, "container/toolchain-${branch.id}.ready")
        marker.parentFile?.mkdirs()
        marker.writeText("ok")
    }

    private fun buildScript(distroId: String, branch: KernelBranch): String {
        val packages = if (distroId == "ubuntu") {
            Toolchains.debianPackages(branch)
        } else {
            Toolchains.alpinePackages(branch)
        }
        val joined = packages.joinToString(" ")

        return if (distroId == "ubuntu") {
            """
            #!/bin/sh
            set -e
            export DEBIAN_FRONTEND=noninteractive
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            # chroot 不会继承宿主 DNS，不写 resolv.conf 就会解析失败
            mkdir -p /etc
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
            apt-get update -o Acquire::Retries=3
            apt-get install -y --no-install-recommends $joined
            echo "TOOLCHAIN_READY"
            """.trimIndent()
        } else {
            """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            # chroot 不会继承宿主 DNS，不写 resolv.conf 就会解析失败
            mkdir -p /etc
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
            apk add --no-cache $joined
            echo "TOOLCHAIN_READY"
            """.trimIndent()
        }
    }
}
