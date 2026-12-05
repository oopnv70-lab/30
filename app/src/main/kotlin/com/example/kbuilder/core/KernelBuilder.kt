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
 * 编译目标可以是 AOSP 预置分支，也可以是用户添加的自定义 git 源码。
 */
class KernelBuilder(private val context: Context) {

    data class Options(
        val defconfig: String,
        val target: BuildTarget,
        val jobs: Int,
        val disableLto: Boolean,
        /** 外置构建钩子：defconfig 之后、编译之前执行，用于集成 root 管理器/SUSFS/KPM 等。 */
        val hookScript: File?,
        /** 构建步骤卡片（按顺序执行）；非空时忽略 hookScript。 */
        val steps: List<BuildStep> = emptyList(),
        /** pahole 最低版本编码（1.26 → 126），由目标分支决定。 */
        val paholeMinimum: Int = 125,
    )

    data class Outcome(val output: String, val artifact: File)

    enum class SourceProbe { READY, MISSING, PROBE_FAILED }

    /** 源码准备结果：首次打包快照时不删原目录，避免误删用户手动放入的源码。 */
    enum class PrepareResult { READY_FROM_ARCHIVE, READY_FIRST_TIME, FAILED }

    @Volatile
    private var process: Process? = null

    fun sourceDir(target: CompileTarget): File =
        File(KbuildPaths.hostDir(target.source, target.dir))

    /**
     * 源码压缩包落点：/var/kb-archives/<分类>/<目录>.tar.gz，与源码目录结构同构。
     * 分级避免「分类-目录」扁平拼接在名称含 - 时的歧义，也不随工作目录删除。
     */
    fun sourceArchive(rootfs: File, target: CompileTarget): File =
        File(rootfs, "var/kb-archives/${target.source}/${target.dir}.tar.gz")

    private fun archiveInContainer(target: CompileTarget): String =
        "/var/kb-archives/${target.source}/${target.dir}.tar.gz"

    /** 旧版扁平包路径，仅用于首次迁移。 */
    private fun legacyArchiveInContainer(target: CompileTarget): String =
        "/var/kb-archives/${target.source}-${target.dir}.tar.gz"

    /**
     * 编译前准备干净源码，避免二次编译时 out/、已打补丁、改过的配置互相污染：
     * - 已有压缩包：清空工作目录后重新解压
     * - 无压缩包但有源码：首次使用，把当前源码保存为压缩包
     * - 都没有：失败
     */
    fun prepareSource(
        rootfs: File,
        target: CompileTarget,
        onLine: (String) -> Unit,
    ): PrepareResult {
        val innerDir = KbuildPaths.innerDir(target.source, target.dir)
        val arch = archiveInContainer(target)
        val legacy = legacyArchiveInContainer(target)
        val script = """
            #!/bin/sh
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            mkdir -p "/var/kb-archives/${target.source}"
            # 旧版扁平快照迁移到分级目录（仅首次）
            if [ ! -s "$arch" ] && [ -s "$legacy" ]; then
              mv "$legacy" "$arch" && echo "==> 已迁移旧源码快照到分级目录"
            fi
            if [ -s "$arch" ]; then
              echo "==> 使用已保存的源码包，重建干净工作目录"
              find "$innerDir" -mindepth 1 -maxdepth 1 -exec rm -rf {} + 2>/dev/null || true
              tar -xzf "$arch" -C "$innerDir" || { echo "错误：源码包解压失败"; exit 1; }
            elif [ -f "$innerDir/Makefile" ] || [ -f "$innerDir/kernel/Makefile" ]; then
              echo "==> 首次使用：正在保存源码快照（体积较大，耗时数分钟）"
              tar -czf "$arch" -C "$innerDir" . || { echo "错误：源码打包失败"; exit 1; }
              echo "==> 源码快照已保存，后续编译都从干净副本开始"
            else
              echo "错误：没有可用的源码，也没有已保存的源码快照"
              exit 3
            fi
            echo "PREPARE_OK"
        """.trimIndent()
        val (exit, lines) = execute(rootfs, target, script, onLine)
        if (exit != 0) return PrepareResult.FAILED
        val createdSnapshot = lines.any { it.contains("首次使用") }
        return if (createdSnapshot) PrepareResult.READY_FIRST_TIME else PrepareResult.READY_FROM_ARCHIVE
    }

    /**
     * 执行 AnyKernel3 打包卡之后的步骤（打包完成、清理工作目录之前）。
     * 这些卡片在刷机包生成之后运行，适合做签名、校验、分发的收尾动作。
     */
    fun runPostPackSteps(
        rootfs: File,
        target: CompileTarget,
        steps: List<BuildStep>,
        onLine: (String) -> Unit,
    ): Boolean {
        val compileIndex = steps.indexOfFirst { it.isCompile }
        val ak3Index = steps.indexOfFirst { it.isAk3 }
        if (compileIndex < 0 || ak3Index < 0 || ak3Index < compileIndex) return true
        val post = steps.drop(ak3Index + 1)
            .filter { it.kind != "sukisu" && it.scriptPath != null }
        val runnable = post.filter { File(it.scriptPath!!).isFile }
        if (runnable.isEmpty()) return true
        runnable.forEach { step ->
            val file = File(step.scriptPath!!)
            ScriptGuard.validate(file.readText())
            file.copyTo(File(rootfs, "tmp/kb-step-${step.id}.sh"), overwrite = true)
        }
        val script = buildString {
            appendLine("#!/bin/sh")
            appendLine("set -e")
            appendLine("export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin")
            appendLine("cd \"${KbuildPaths.innerDir(target.source, target.dir)}\"")
            appendLine("if [ ! -f Makefile ] && [ -f kernel/Makefile ]; then cd kernel; fi")
            runnable.forEach { step ->
                appendLine("echo \"==> 打包后步骤：${step.label}\"")
                appendLine("sh /tmp/kb-step-${step.id}.sh")
            }
        }
        val (exit, _) = execute(rootfs, target, script, onLine)
        return exit == 0
    }

    /** 一键删除某源码：工作目录 + 源码快照（含旧版扁平包）。 */
    fun deleteSource(rootfs: File, target: CompileTarget) {
        val hostDir = KbuildPaths.hostDir(target.source, target.dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(target.source, target.dir)}"
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "umount '$bindDir' >/dev/null 2>&1 || true; rm -rf '$hostDir'",
            ).start().waitFor(60, TimeUnit.SECONDS)
        }
        runCatching {
            File(rootfs, "var/kb-archives/${target.source}/${target.dir}.tar.gz").delete()
            File(rootfs, "var/kb-archives/${target.source}-${target.dir}.tar.gz").delete()
        }
    }

    /** 编译结束后删除工作目录（保留压缩包），下次从干净副本重建。 */
    fun cleanupSource(rootfs: File, target: CompileTarget) {
        val hostDir = KbuildPaths.hostDir(target.source, target.dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(target.source, target.dir)}"
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "umount '$bindDir' >/dev/null 2>&1 || true; rm -rf '$hostDir'",
            ).start().waitFor(30, TimeUnit.SECONDS)
        }
    }

    /** 读取源码根 Makefile 的 VERSION/PATCHLEVEL/SUBLEVEL，返回如 "6.6.30"。 */
    fun detectVersion(target: CompileTarget): String? {
        val base = KbuildPaths.hostDir(target.source, target.dir)
        // AOSP 风格包内核在 kernel/ 子目录；依次尝试
        val cmd = "BASE=\"$base\"; MF=\"\$BASE/Makefile\"; " +
            "[ -f \"\$MF\" ] || MF=\"\$BASE/kernel/Makefile\"; " +
            "awk '/^VERSION[ ]*=/{v=\$3} /^PATCHLEVEL[ ]*=/{p=\$3} " +
            "/^SUBLEVEL[ ]*=/{s=\$3} END{if(v!=\"\")print v\".\"p\".\"s}' \"\$MF\" 2>/dev/null"
        return runCatching {
            val process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return null
            }
            process.inputStream.bufferedReader().readText().trim().ifBlank { null }
        }.getOrNull()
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

    /**
     * 源码就绪判定：根目录有 Makefile。App 进程无权读 /data/local/tmp，必须走 root。
     * 授权弹窗没点完会超时——按探测失败算，不能把存在的源码误判成不存在。
     */
    fun probeSource(rootfs: File, target: CompileTarget): SourceProbe = try {
        val base = KbuildPaths.hostDir(target.source, target.dir)
        val arch = sourceArchive(rootfs, target).absolutePath
        val process = ProcessBuilder(
            "su", "-c",
            "if [ -f '$arch' ] || [ -f '$base/Makefile' ] || [ -f '$base/kernel/Makefile' ]; then exit 0; else exit 1; fi",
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

    /** 一条 root 命令批量探测全部目标，返回源码已就绪的目标 id 集合。 */
    fun readyTargets(rootfs: File, targets: List<CompileTarget>): Set<String> {
        if (targets.isEmpty()) return emptySet()
        val checks = targets.joinToString(" ") { target ->
            val d = KbuildPaths.hostDir(target.source, target.dir)
            val a = sourceArchive(rootfs, target).absolutePath
            "{ [ -f '$a' ] || [ -f '$d/Makefile' ] || [ -f '$d/kernel/Makefile' ]; } && echo '${target.id}';"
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

    fun scanDefconfigs(rootfs: File, target: CompileTarget): Result<List<String>> = runCatching {
        val script = """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            cd "${KbuildPaths.innerDir(target.source, target.dir)}"
            if [ ! -f Makefile ] && [ -f kernel/Makefile ]; then
              cd kernel
            fi
            ls arch/arm64/configs/*_defconfig 2>/dev/null || true
        """.trimIndent()

        val (_, lines) = execute(rootfs, target, script) {}
        lines.mapNotNull { line ->
            line.trim().substringAfterLast('/').takeIf { it.endsWith("_defconfig") }
        }.distinct()
            .sorted()
            // 上游 defconfig 是极简配置（无法启动 Android），GKI 分支必须优先展示官方配置
            .sortedBy { it != "gki_defconfig" }
    }

    fun build(
        rootfs: File,
        target: CompileTarget,
        options: Options,
        onLine: (String) -> Unit,
    ): Result<Outcome> = runCatching {
        check(options.defconfig.isNotBlank()) { "请选择或填写 defconfig" }
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }
        check(sourceDir(target).isDirectory) { "源码尚未下载" }

        val hook = options.hookScript?.takeIf { it.isFile }
        if (hook != null) {
            // 红线：交给 root 执行的脚本必须先过块设备静态检查
            ScriptGuard.validate(hook.readText())
            hook.copyTo(File(rootfs, "tmp/kb-hook.sh"), overwrite = true)
        }
        options.steps.forEach { step ->
            val path = step.scriptPath ?: return@forEach
            val file = File(path)
            if (!file.isFile) return@forEach
            ScriptGuard.validate(file.readText())
            file.copyTo(File(rootfs, "tmp/kb-step-${step.id}.sh"), overwrite = true)
        }

        ProcessGuard.cleanStale(rootfs)

        val (exit, lines) = execute(rootfs, target, buildScript(target, options), onLine)

        ProcessGuard.cleanStale(rootfs)
        // 完整日志落盘，放到外部私有目录，便于用户用文件管理器取出
        val logDir = context.getExternalFilesDir(null) ?: context.filesDir
        val logFile = File(logDir, "build-log.txt")
        runCatching { logFile.writeText(lines.joinToString("\n")) }
        check(exit == 0) { "编译退出码 $exit（完整日志：${logFile.absolutePath}）" }

        val artifact = listOf(
            File(sourceDir(target), "out/arch/arm64/boot/${options.target.fileName}"),
            File(sourceDir(target), "kernel/out/arch/arm64/boot/${options.target.fileName}"),
        ).firstOrNull { it.exists() }
            ?: error("编译结束但找不到产物：${options.target.fileName}")
        Outcome(lines.joinToString("\n"), artifact)
    }

    private fun buildScript(target: CompileTarget, options: Options): String {
        val llvm = if (target.usesLlvm) "LLVM=1 LLVM_IAS=1" else ""
        // 5.10 的 Makefile 里 PYTHON 默认是 python（老写法），新发行版只提供 python3，必须显式覆盖
        val py = "PYTHON=python3"
        val paholeLabel = "1." + (options.paholeMinimum % 100)
        val toolchain = target.toolchainId?.let { "/root/toolchains/$it" }.orEmpty()
        val sukisuBlock = if (options.steps.any { it.kind == "sukisu" }) {
            """
            |# 集成 SukiSU Nova（KernelSU 分支）：链接到 drivers/kernelsu 并启用 CONFIG_KSU
            |if [ ! -d drivers/kernelsu ]; then
            |  echo "==> 集成 SukiSU"
            |  git clone --depth=1 https://github.com/SukiSU-Nova/SukiSU-Nova.git KernelSU
            |  ln -sfn ../KernelSU/kernel drivers/kernelsu
            |  grep -q kernelsu drivers/Makefile || echo "obj-${'$'}(CONFIG_KSU) += kernelsu/" >> drivers/Makefile
            |  grep -q 'drivers/kernelsu/Kconfig' drivers/Kconfig || sed -i '/endmenu/i source "drivers/kernelsu/Kconfig"' drivers/Kconfig
            |fi
            |./scripts/config --file out/.config -e KSU
            |make O=out ARCH=arm64 $llvm olddefconfig
            """.trimMargin()
        } else {
            ""
        }
        val ltoBlock = if (options.disableLto) {
            """
            |# LTO 在手机内存上极易 OOM；5.4 只有 LTO_CLANG 单选项，5.10+ 是 FULL/THIN 拆分，按实际配置判断
            |if grep -q '^CONFIG_LTO_CLANG=' out/.config 2>/dev/null; then
            |  ./scripts/config --file out/.config -d LTO_CLANG -d THINLTO
            |elif grep -q '^CONFIG_LTO_CLANG_FULL=' out/.config 2>/dev/null || grep -q '^CONFIG_LTO_CLANG_THIN=' out/.config 2>/dev/null; then
            |  ./scripts/config --file out/.config -d LTO_CLANG_FULL -d LTO_CLANG_THIN -e LTO_NONE
            |fi
            |make O=out ARCH=arm64 $llvm olddefconfig
            """.trimMargin()
        } else {
            ""
        }
        val hookBlock = """
            |if [ -f /tmp/kb-hook.sh ]; then
            |  echo "==> 执行外置构建脚本"
            |  sh /tmp/kb-hook.sh
            |fi
            """.trimMargin()
        // 编译卡可在任意位置：它之前的卡片在编译前执行，之后的卡片在编译完成后执行
        val compileIndex = options.steps.indexOfFirst { it.isCompile }
            .let { if (it < 0) options.steps.size else it }
        fun stepBlock(step: BuildStep, allowSukisu: Boolean): String? = when {
            step.kind == "sukisu" && allowSukisu -> sukisuBlock
            step.scriptPath != null ->
                "echo \"==> 执行构建步骤：${step.label}\"\nsh /tmp/kb-step-${step.id}.sh"
            else -> null
        }
        val preStepsBlock = if (options.steps.isNotEmpty()) {
            options.steps.take(compileIndex)
                .mapNotNull { stepBlock(it, allowSukisu = true) }
                .joinToString("\n")
        } else {
            ""
        }
        val ak3Index = options.steps.indexOfFirst { it.isAk3 }
        val afterBuildBlock = if (options.steps.isNotEmpty()) {
            // 编译后、打包前的卡片：截止到 AnyKernel3 卡（打包卡之后的卡在打包完成后执行）
            val end = if (ak3Index > compileIndex) ak3Index else options.steps.size
            val post = options.steps.subList(
                (compileIndex + 1).coerceAtMost(options.steps.size),
                end.coerceAtMost(options.steps.size),
            )
            val ignoredSukisu = post.any { it.kind == "sukisu" }
            val scripts = post.filterNot { it.kind == "sukisu" }
                .mapNotNull { stepBlock(it, allowSukisu = false) }
                .joinToString("\n")
            val ak3Warning = when {
                ak3Index >= 0 && ak3Index < compileIndex ->
                    "echo \"警告：AnyKernel3 打包卡位于编译之前，位置无效，打包仍在编译完成后执行\""
                options.steps.count { it.isAk3 } > 1 ->
                    "echo \"警告：存在多张 AnyKernel3 打包卡，只有第一张生效，其余忽略\""
                else -> ""
            }
            listOf(
                ak3Warning,
                if (ignoredSukisu) {
                    "echo \"警告：编译后的 SukiSU 卡片已忽略（SukiSU 必须在编译前集成）\""
                } else {
                    ""
                },
                scripts,
            ).filter { it.isNotBlank() }.joinToString("\n")
        } else {
            ""
        }
        val scopeBlocks = if (options.steps.isNotEmpty()) preStepsBlock else hookBlock + sukisuBlock
        return """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            export TMPDIR=/tmp
            export TERM=dumb
            # 按分支隔离的工具链（Alpine 用 apk --root 装到这里）；有就优先于系统工具
            TOOLCHAIN='$toolchain'
            if [ -n "${'$'}TOOLCHAIN" ] && [ -d "${'$'}TOOLCHAIN/usr/bin" ]; then
              export PATH="${'$'}TOOLCHAIN/usr/bin:${'$'}TOOLCHAIN/bin:${'$'}PATH"
              export LD_LIBRARY_PATH="${'$'}TOOLCHAIN/usr/lib:${'$'}TOOLCHAIN/lib"
              echo "==> 使用分支工具链 ${'$'}TOOLCHAIN"
            else
              echo "==> 使用系统工具链"
            fi
            mkdir -p /etc
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\n' > /etc/resolv.conf
            cd "${KbuildPaths.innerDir(target.source, target.dir)}"
            if [ ! -f Makefile ] && [ -f kernel/Makefile ]; then
              echo "==> 内核源码位于 kernel/ 子目录"
              cd kernel
            fi
            mkdir -p out
            if [ ! -d arch/arm64/configs ]; then
              echo "错误：源码缺少 arch/arm64/configs，可能不是内核源码根目录"
              ls -la . 2>/dev/null | head -10 || true
              exit 1
            fi
            DEFCONFIG=${options.defconfig}
            if [ ! -f "arch/arm64/configs/${'$'}DEFCONFIG" ]; then
              if [ -f arch/arm64/configs/gki_defconfig ]; then
                DEFCONFIG=gki_defconfig
              elif [ -f arch/arm64/configs/defconfig ]; then
                DEFCONFIG=defconfig
              else
                # 厂商内核常把配置放在 vendor/ 子目录或自定义名字下，取第一个 *defconfig
                FOUND=${'$'}(find arch/arm64/configs -type f -name '*defconfig' 2>/dev/null | head -1)
                if [ -n "${'$'}FOUND" ]; then
                  DEFCONFIG=${'$'}{FOUND#arch/arm64/configs/}
                  echo "==> 未找到 gki_defconfig/defconfig，改用 ${'$'}DEFCONFIG"
                else
                  echo "错误：arch/arm64/configs 下没有可用的 defconfig"
                  find arch/arm64/configs -type f 2>/dev/null | head -20
                  exit 1
                fi
              fi
            fi
            echo "==> 配置 ${'$'}DEFCONFIG"
            make O=out ARCH=arm64 $llvm $py ${'$'}DEFCONFIG
            # 6.12+ 的 scripts/gendwarfksyms 链接 -ldw（elfutils libdw），dwarf.h 由 libdw-dev 提供
            if [ ! -f /usr/include/dwarf.h ]; then
              echo "==> 缺少 dwarf.h，尝试自动安装 libdw-dev"
              if command -v apt-get >/dev/null 2>&1; then
                apt-get update >/dev/null 2>&1 || true
                apt-get install -y libdw-dev || echo "警告：libdw-dev 安装失败"
              elif command -v apk >/dev/null 2>&1; then
                apk add --no-cache elfutils-dev || echo "警告：elfutils-dev 安装失败"
              fi
            fi
            # pahole 版本校验：1.26 在前置的工具链安装阶段装好，这里只检查不自动编译
            if ! command -v pahole >/dev/null 2>&1; then
              echo "错误：缺少 pahole，请在设置页重新安装本分支的编译工具"
              exit 1
            fi
            PAHOLE_VER=${'$'}(pahole --version 2>/dev/null | sed -E 's/v([0-9]+)\.([0-9]+).*/\1\2/')
            if [ "${'$'}{PAHOLE_VER:-0}" -lt ${options.paholeMinimum} ]; then
              echo "错误：pahole 版本不足（当前 ${'$'}{PAHOLE_VER:-未知}，需要 ${paholeLabel} 或更高）"
              echo "请在设置页重新安装本分支的编译工具后再编译"
              exit 1
            fi
            $scopeBlocks
            $ltoBlock
            echo "==> 编译 ${options.target.fileName}（-j${options.jobs}）"
            make O=out ARCH=arm64 $llvm $py -j${options.jobs} ${options.target.fileName}
            $afterBuildBlock
            echo "BUILD_OK"
        """.trimIndent()
    }

    private fun execute(
        rootfs: File,
        target: CompileTarget,
        innerScript: String,
        onLine: (String) -> Unit,
    ): Pair<Int, List<String>> {
        val inner = File(rootfs, "tmp/kb-build-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(innerScript)
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-build-outer.sh")
        outer.writeText(outerScript(rootfs, target))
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

    private fun outerScript(rootfs: File, target: CompileTarget): String {
        val hostDir = KbuildPaths.hostDir(target.source, target.dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(target.source, target.dir)}"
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
