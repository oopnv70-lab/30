package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

enum class BuildTarget(val fileName: String) {
    IMAGE("Image"),
    IMAGE_GZ("Image.gz"),
    IMAGE_GZ_DTB("Image.gz-dtb"),
}

/**
 * 在容器里 native 编译内核（宿主与目标同为 arm64，不需要交叉工具链）。
 * 4.x 用发行版 gcc，5.x/6.x 用 LLVM=1。
 */
class KernelBuilder(private val context: Context) {

    data class Options(
        val defconfig: String,
        val target: BuildTarget,
        val jobs: Int,
        val disableLto: Boolean,
    )
    data class Outcome(val output: String, val artifact: File)

    @Volatile
    private var process: Process? = null

    fun sourceDir(branch: KernelBranch): File =
        File(KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, branch.id))

    enum class SourceProbe { READY, MISSING, PROBE_FAILED }

    /**
     * 源码就绪判定：根目录有 Makefile。App 进程无权读 /data/local/tmp，必须走 root。
     * 授权弹窗没点完会超时——按探测失败算，不能把存在的源码误判成不存在。
     */
    fun probeSource(branch: KernelBranch): SourceProbe = try {
        val process = ProcessBuilder(
            "su", "-c",
            "test -f '${KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, branch.id)}/Makefile'",
        ).start()
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            SourceProbe.PROBE_FAILED
        } else if (process.exitValue() == 0) {
            SourceProbe.READY
        } else {
            SourceProbe.MISSING
        }
    } catch (e: Exception) {
        SourceProbe.PROBE_FAILED
    }

    /** 一条 root 命令批量探测全部分支，返回源码已就绪的分支 id 集合。 */
    fun readyBranches(): Set<String> {
        val checks = KernelBranch.entries.joinToString(" ") { branch ->
            "test -f '${KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, branch.id)}/Makefile' && echo '${branch.id}';"
        }
        return runCatching {
            val process = ProcessBuilder("su", "-c", checks)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return@runCatching emptySet()
            }
            process.inputStream.bufferedReader()
                .readLines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun cancel(rootfs: File) {
        process?.destroyForcibly()
        process = null
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "pkill -f 'make O=out' >/dev/null 2>&1 || true; " +
                    "pkill -f 'chroot ${rootfs.absolutePath}' >/dev/null 2>&1 || true",
            ).start().waitFor()
        }
        ProcessGuard.cleanStale(rootfs)
    }

    fun scanDefconfigs(rootfs: File, branch: KernelBranch): Result<List<String>> = runCatching {
        val script = """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            cd ${KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, branch.id)}
            ls arch/arm64/configs/*_defconfig 2>/dev/null || true
        """.trimIndent()

        val (_, lines) = execute(rootfs, branch, script) {}
        lines.mapNotNull { line ->
            line.trim().substringAfterLast('/').takeIf { it.endsWith("_defconfig") }
        }.distinct()
            .sorted()
            // 上游 defconfig 是极简配置（无法启动 Android），GKI 分支必须优先展示官方配置
            .sortedBy { it != "gki_defconfig" }
    }

    fun build(
        rootfs: File,
        branch: KernelBranch,
        options: Options,
        onLine: (String) -> Unit,
    ): Result<Outcome> = runCatching {
        check(options.defconfig.isNotBlank()) { "请选择或填写 defconfig" }
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }
        check(sourceDir(branch).isDirectory) { "源码尚未下载" }

        ProcessGuard.cleanStale(rootfs)

        val (exit, lines) = execute(rootfs, branch, buildScript(branch, options), onLine)

        ProcessGuard.cleanStale(rootfs)
        check(exit == 0) { "编译退出码 $exit" }

        val artifact = File(sourceDir(branch), "out/arch/arm64/boot/${options.target.fileName}")
        check(artifact.exists()) { "编译结束但找不到产物：${artifact.absolutePath}" }
        Outcome(lines.joinToString("\n"), artifact)
    }

    private fun buildScript(branch: KernelBranch, options: Options): String {
        val llvm = if (branch.usesLlvm) "LLVM=1 LLVM_IAS=1" else ""
        val ltoBlock = if (options.disableLto) {
            """
            |# Full LTO 在手机内存上极易 OOM；禁用后可编完，但产物与官方 GKI 二进制不完全一致
            |./scripts/config --file out/.config -d LTO_CLANG_FULL -d LTO_CLANG_THIN -e LTO_NONE
            |make O=out ARCH=arm64 $llvm olddefconfig
            """.trimMargin()
        } else {
            ""
        }
        return """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            export TMPDIR=/tmp
            export TERM=dumb
            # 按分支隔离的工具链（Alpine 用 apk --root 装到这里）；有就优先于系统工具
            TOOLCHAIN=/root/toolchains/${branch.id}
            if [ -d "${'$'}TOOLCHAIN/usr/bin" ]; then
              export PATH="${'$'}TOOLCHAIN/usr/bin:${'$'}TOOLCHAIN/bin:${'$'}PATH"
              export LD_LIBRARY_PATH="${'$'}TOOLCHAIN/usr/lib:${'$'}TOOLCHAIN/lib"
              echo "==> 使用分支工具链 ${'$'}TOOLCHAIN"
            else
              echo "==> 使用系统工具链"
            fi
            mkdir -p /etc
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\n' > /etc/resolv.conf
            cd ${KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, branch.id)}
            mkdir -p out
            echo "==> 配置 ${options.defconfig}"
            make O=out ARCH=arm64 $llvm ${options.defconfig}
            $ltoBlock
            echo "==> 编译 ${options.target.fileName}（-j${options.jobs}）"
            make O=out ARCH=arm64 $llvm -j${options.jobs} ${options.target.fileName}
            echo "BUILD_OK"
        """.trimIndent()
    }

    private fun execute(
        rootfs: File,
        branch: KernelBranch,
        innerScript: String,
        onLine: (String) -> Unit,
    ): Pair<Int, List<String>> {
        val inner = File(rootfs, "tmp/kb-build-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(innerScript)
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-build-outer.sh")
        outer.writeText(outerScript(rootfs, branch))
        outer.setExecutable(true, false)

        val p = ProcessBuilder("su", "-c", "sh '${outer.absolutePath}'")
            .redirectErrorStream(true)
            .start()
        process = p

        val lines = mutableListOf<String>()
        p.inputStream.bufferedReader().useLines { sequence ->
            sequence.forEach { line ->
                lines += line
                onLine(line)
            }
        }

        val exit = p.waitFor()
        process = null
        return exit to lines
    }

    private fun outerScript(rootfs: File, branch: KernelBranch): String {
        val hostDir = KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, branch.id)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, branch.id)}"
        return """
            #!/bin/sh
            ROOTFS='${rootfs.absolutePath}'
            HOST='$hostDir'
            BIND='$bindDir'
            pkill -f "chroot ${'$'}ROOTFS" >/dev/null 2>&1 || true
            umount "${'$'}BIND" >/dev/null 2>&1 || true
            mkdir -p "${'$'}HOST" "${'$'}BIND" "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc"
            mount --bind /dev "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
            mount -t devpts devpts "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
            mount -t proc proc "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
            mount --bind "${'$'}HOST" "${'$'}BIND" >/dev/null 2>&1 || echo "bind 失败，源码将不可见"
            chroot "${'$'}ROOTFS" /bin/sh /tmp/kb-build-inner.sh
            CODE=${'$'}?
            umount "${'$'}BIND" >/dev/null 2>&1 || true
            umount "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
            umount "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
            umount "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
            exit ${'$'}CODE
        """.trimIndent()
    }
}
