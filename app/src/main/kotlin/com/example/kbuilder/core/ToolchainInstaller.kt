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

    /** 卸载某个分支的工具链（删除隔离目录与完成标记）。 */
    fun uninstall(rootfs: File, branch: KernelBranch) {
        File(rootfs, "$TOOLCHAIN_DIR/${branch.id}").deleteRecursively()
    }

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
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }
        check(branches.isNotEmpty()) { "没有选择要安装的内核分支" }

        ProcessGuard.cleanStale(rootfs)

        // 上次中途失败/被杀可能留下未完成目录，先清掉再装（已完成的跳过）
        branches.filter { !isInstalled(rootfs, it) }.forEach { branch ->
            File(rootfs, "$TOOLCHAIN_DIR/${branch.id}").deleteRecursively()
        }

        val inner = File(rootfs, "tmp/kb-install-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(innerScript(distroId, branches))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-install-outer.sh")
        outer.writeText(outerScript(rootfs))
        outer.setExecutable(true, false)

        // chroot 需要 root；没有 root 时这里会失败，由上层提示
        val p = ProcessBuilder("su", "-c", "sh '${outer.absolutePath}'")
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

    /**
     * 外层脚本：挂载 /dev、/dev/pts、/proc 后再 chroot。
     * 缺 /dev/pts 时 dpkg 会报 "Is /dev/pts mounted?"，debconf 也无法初始化。
     */
    private fun outerScript(rootfs: File): String = """
        #!/bin/sh
        ROOTFS='${rootfs.absolutePath}'
        pkill -f "chroot ${'$'}ROOTFS" >/dev/null 2>&1 || true
        mkdir -p "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc" "${'$'}ROOTFS/tmp"
        mount --bind /dev "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        mount -t devpts devpts "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        mount -t proc proc "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        chroot "${'$'}ROOTFS" /bin/sh /tmp/kb-install-inner.sh
        CODE=${'$'}?
        umount "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        exit ${'$'}CODE
        """.trimIndent()

    private fun innerScript(distroId: String, branches: List<KernelBranch>): String {
        val header = """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            # 宿主 TMPDIR 在 chroot 内不存在，必须指向容器内的 /tmp
            export TMPDIR=/tmp
            export TERM=dumb
            export DEBIAN_FRONTEND=noninteractive
            mkdir -p /etc /tmp /dev/pts
            # chroot 不会继承宿主 DNS，不写 resolv.conf 就会解析失败
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
            if command -v dpkg >/dev/null 2>&1; then
              dpkg --configure -a >/dev/null 2>&1 || true
            fi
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
                |dpkg --configure -a >/dev/null 2>&1 || true
                """.trimMargin()
            } else {
                """
                |mkdir -p $dir
                |cp /etc/apk/repositories $dir/ 2>/dev/null || true
                |apk --root $dir --initdb add --no-cache $packages
                """.trimMargin()
            }

            """
            |echo "PROGRESS $step/$total 开始 ${branch.label}"
            |$installCommand
            |mkdir -p $dir
            |touch $dir/.installed
            |echo "PROGRESS $step/$total 完成 ${branch.label}"
            """.trimMargin()
        }.joinToString("\n")
    }
}
