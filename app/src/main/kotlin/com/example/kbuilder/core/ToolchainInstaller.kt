package com.example.kbuilder.core

import android.content.Context
import java.io.File

class ToolchainInstaller(private val context: Context) {

    companion object {
        private const val TOOLCHAIN_DIR = "root/toolchains"
    }

    fun isInstalled(rootfs: File, branch: KernelBranch): Boolean =
        File(rootfs, "$TOOLCHAIN_DIR/${branch.id}/.installed").exists()

    fun install(
        rootfs: File,
        distroId: String,
        branches: List<KernelBranch>,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }
        check(branches.isNotEmpty()) { "没有选择要安装的内核分支" }

        val script = File(rootfs, "tmp/kb-install.sh")
        script.parentFile?.mkdirs()
        script.writeText(buildScript(distroId, branches))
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
    }

    private fun buildScript(distroId: String, branches: List<KernelBranch>): String {
        val header = """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            # chroot 不会继承宿主 DNS，不写 resolv.conf 就会解析失败
            mkdir -p /etc
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
        """.trimIndent()

        return if (distroId == "ubuntu") {
            ubuntuScript(header, branches)
        } else {
            alpineScript(header, branches)
        }
    }

    /**
     * Alpine 的 apk 支持 --root，每个内核分支各装到 /root/toolchains/<branch>，
     * 包数据库与文件互不干扰，代价是每个目录都有一份完整副本。
     */
    private fun alpineScript(header: String, branches: List<KernelBranch>): String {
        val body = branches.joinToString("\n") { branch ->
            val packages = Toolchains.alpinePackages(branch).joinToString(" ")
            """
            |echo "=== 安装 ${branch.label} ==="
            |mkdir -p /root/toolchains/${branch.id}
            |cp /etc/apk/repositories /root/toolchains/${branch.id}/ 2>/dev/null || true
            |apk --root /root/toolchains/${branch.id} --initdb add --no-cache $packages
            |touch /root/toolchains/${branch.id}/.installed
            |echo "=== ${branch.label} 完成 ==="
            """.trimMargin()
        }
        return "$header\n$body\necho \"TOOLCHAIN_READY\""
    }

    /**
     * Debian/Ubuntu 的 apt 不支持装到任意根目录，只能装进容器本身；
     * 多个分支会在同一环境里叠加安装，界面里会提示这一点。
     */
    private fun ubuntuScript(header: String, branches: List<KernelBranch>): String {
        val body = branches.joinToString("\n") { branch ->
            val packages = Toolchains.debianPackages(branch).joinToString(" ")
            """
            |echo "=== 安装 ${branch.label} ==="
            |apt-get update -o Acquire::Retries=3
            |apt-get install -y --no-install-recommends $packages
            |mkdir -p /root/toolchains/${branch.id}
            |touch /root/toolchains/${branch.id}/.installed
            |echo "=== ${branch.label} 完成 ==="
            """.trimMargin()
        }
        return "$header\n$body\necho \"TOOLCHAIN_READY\""
    }
}
