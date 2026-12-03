package com.example.kbuilder.core

import android.content.Context
import java.io.File

class ToolchainInstaller(private val context: Context) {

    companion object {
        private const val TOOLCHAIN_DIR = "root/toolchains"
    }

    @Volatile
    private var process: Process? = null

    fun isInstalled(rootfs: File, branch: KernelBranch): Boolean =
        File(rootfs, "$TOOLCHAIN_DIR/${branch.id}/.installed").exists()

    /** 取消当前安装并清理未完成的目录。 */
    fun cancel(rootfs: File, branches: List<KernelBranch>) {
        process?.destroyForcibly()
        process = null
        ProcessGuard.cleanStale(rootfs)
        branches.forEach { branch ->
            if (!isInstalled(rootfs, branch)) {
                File(rootfs, "$TOOLCHAIN_DIR/${branch.id}").deleteRecursively()
            }
        }
    }

    fun install(
        rootfs: File,
        distroId: String,
        branches: List<KernelBranch>,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }
        check(branches.isNotEmpty()) { "没有选择要安装的内核分支" }

        ProcessGuard.cleanStale(rootfs)

        val script = File(rootfs, "tmp/kb-install.sh")
        script.parentFile?.mkdirs()
        script.writeText(buildScript(distroId, branches))
        script.setExecutable(true, false)

        // chroot 需要 root；没有 root 时这里会失败，由上层提示
        val command = "chroot '${rootfs.absolutePath}' /bin/sh /tmp/kb-install.sh"
        val p = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        process = p

        p.inputStream.bufferedReader().useLines { lines ->
            lines.forEach(onLine)
        }

        val exit = p.waitFor()
        process = null
        ProcessGuard.cleanStale(rootfs)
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

        return header + "\n" + branchBlocks(distroId, branches) + "\necho \"TOOLCHAIN_READY\""
    }

    private fun branchBlocks(distroId: String, branches: List<KernelBranch>): String {
        val total = branches.size
        return branches.mapIndexed { index, branch ->
            val step = index + 1
            val dir = "/root/toolchains/${branch.id}"
            val packages = if (distroId == "ubuntu") {
                Toolchains.debianPackages(branch).joinToString(" ")
            } else {
                Toolchains.alpinePackages(branch).joinToString(" ")
            }
            val installCommand = if (distroId == "ubuntu") {
                """
                |apt-get update -o Acquire::Retries=3
                |apt-get install -y --no-install-recommends $packages
                """.trimMargin()
            } else {
                """
                |mkdir -p $dir
                |cp /etc/apk/repositories $dir/ 2>/dev/null || true
                |apk --root $dir --initdb add --no-cache $packages
                """.trimMargin()
            }

            """
            |if [ -f $dir/.installed ]; then
            |  echo "PROGRESS $step/$total 跳过 ${branch.label}（已安装）"
            |else
            |  echo "PROGRESS $step/$total 开始 ${branch.label}"
            |$installCommand
            |  mkdir -p $dir
            |  touch $dir/.installed
            |  echo "PROGRESS $step/$total 完成 ${branch.label}"
            |fi
            """.trimMargin()
        }.joinToString("\n")
    }
}
