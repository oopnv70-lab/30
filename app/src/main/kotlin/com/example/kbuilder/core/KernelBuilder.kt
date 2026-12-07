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
        /** pahole 最低版本编码（1.27 → 127），由目标分支决定。 */
        val paholeMinimum: Int = 125,
        /** auto：按源码版本自动匹配；manual：使用 manualToolchainId（null=系统工具链）。 */
        val toolchainMode: String = "auto",
        val manualToolchainId: String? = null,
        /** 一加 COS/OOS16 补丁重复导出 test_task_ux 会导致无限重启，开启后编译前去重。 */
        val stripTestTaskUxExport: Boolean = false,
    )

    data class Outcome(val output: String, val artifact: File)

    enum class SourceProbe { READY, MISSING, PROBE_FAILED }

    /** 源码准备结果；工作目录统一在编译后删除。 */
    enum class PrepareResult { READY, FAILED }

    @Volatile
    private var process: Process? = null

    /** 编译时的临时源码目录（解压自私有目录的源码包），与来源分类无关。 */
    fun sourceDir(target: CompileTarget): File =
        File(KbuildPaths.WORK_HOST)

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
    /**
     * 编译前准备：把私有目录里的源码包解压到临时工作目录（不保留）。
     * 兼容旧数据：若没有源码包但旧解压目录存在，先打包成源码包再解压。
     */
    fun prepareSource(
        rootfs: File,
        target: CompileTarget,
        onLine: (String) -> Unit,
    ): PrepareResult {
        val work = KbuildPaths.WORK_INNER
        val arch = archiveInContainer(target)
        val legacy = legacyArchiveInContainer(target)
        val oldDir = KbuildPaths.innerDir(target.source, target.dir)
        val script = """
            #!/bin/sh
            set -e
            export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
            mkdir -p "/var/kb-archives/${target.source}"
            if [ ! -s "$arch" ] && [ -s "$legacy" ]; then
              mv "$legacy" "$arch" && echo "==> 已迁移旧源码快照到分级目录"
            fi

            extract_any() {
              f="${'$'}1"
              dest="${'$'}2"
              MAGIC=${'$'}(head -c 4 "${'$'}f" | od -An -tx1 | tr -d ' \n')
              case "${'$'}MAGIC" in
                504b0304*) unzip -o -q "${'$'}f" -d "${'$'}dest" ;;
                1f8b*) tar -xzf "${'$'}f" -C "${'$'}dest" ;;
                fd377a58*) tar -xJf "${'$'}f" -C "${'$'}dest" ;;
                28b52ffd*) tar --zstd -xf "${'$'}f" -C "${'$'}dest" ;;
                *) tar -xf "${'$'}f" -C "${'$'}dest" ;;
              esac
            }

            lift_makefile() {
              d=${'$'}(find . -maxdepth 5 -name Makefile \
                -not -path '*/Documentation/*' -not -path '*/tools/*' \
                -not -path '*/external/*' -not -path '*/vendor/*' | head -n1 | xargs -r dirname)
              if [ -n "${'$'}d" ] && [ "${'$'}d" != "." ]; then
                for f in "${'$'}d"/* "${'$'}d"/.[!.]*; do [ -e "${'$'}f" ] && mv "${'$'}f" .; done
                rm -rf "${'$'}d"
              fi
            }

            # work 是 bind 挂载点，不能删目录本身（Device or resource busy），只清空内容
            mkdir -p "$work"
            find "$work" -mindepth 1 -maxdepth 1 -exec rm -rf {} + 2>/dev/null || true
            if [ -s "$arch" ]; then
              echo "==> 解压源码包到临时目录"
              extract_any "$arch" "$work"
              # 一加：压缩包不带 vendor，从配套 vendor 包补齐（源码树里指向 vendor 的符号链接会用上）
              VARCH="/var/kb-archives/${target.source}/${target.dir}-vendor.tar.gz"
              if [ -s "${'$'}VARCH" ]; then
                echo "==> 解压一加 vendor 源码"
                rm -rf /tmp/kb-vendor-src
                mkdir -p /tmp/kb-vendor-src
                extract_any "${'$'}VARCH" /tmp/kb-vendor-src
                VSRC=${'$'}(find /tmp/kb-vendor-src -maxdepth 2 -type d -name vendor | head -n1)
                if [ -n "${'$'}VSRC" ]; then
                  mkdir -p "$work/vendor"
                  cp -a "${'$'}VSRC/." "$work/vendor/"
                fi
                rm -rf /tmp/kb-vendor-src
              fi
            elif [ -f "$oldDir/Makefile" ] || [ -f "$oldDir/kernel/Makefile" ]; then
              echo "==> 迁移旧源码目录：打包为源码包"
              tar -czf "$arch" -C "$oldDir" .
              extract_any "$arch" "$work"
            else
              echo "错误：没有源码包，也没有旧源码目录"
              exit 3
            fi
            cd "$work"
            # 只认内核顶层 Makefile（含 VERSION 行），避免把厂商/Android 顶层 Makefile 当成内核
            is_kernel_makefile() { grep -q '^VERSION' "${'$'}1" 2>/dev/null; }
            if [ ! -f ./Makefile ] || ! is_kernel_makefile ./Makefile; then
              KROOT=${'$'}(find . -maxdepth 6 -name Makefile \
                -not -path '*/Documentation/*' -not -path '*/tools/*' \
                -not -path '*/external/*' | while read f; do
                  if is_kernel_makefile "${'$'}f"; then
                    dir=${'$'}(dirname "${'$'}f")
                    if [ -d "${'$'}dir/arch" ] || [ -d "${'$'}dir/kernel" ]; then
                      echo "${'$'}dir"
                      break
                    fi
                  fi
                done | head -n1)
              if [ -n "${'$'}KROOT" ] && [ "${'$'}KROOT" != "." ]; then
                echo "==> 内核源码根：${'$'}KROOT，上移到根目录"
                for f in "${'$'}KROOT"/* "${'$'}KROOT"/.[!.]*; do [ -e "${'$'}f" ] && mv "${'$'}f" .; done
                rm -rf "${'$'}KROOT"
              fi
            fi
            # 一加源码的 kernel/oplus_* 等是指向 vendor/... 的符号链接，压缩包不携带 vendor，按实际位置修正
            find "$work" -type l 2>/dev/null | while read -r l; do
              t=${'$'}(readlink "${'$'}l")
              case "${'$'}t" in
                *vendor/*)
                  rel=${'$'}{t#*vendor/}
                  tgt="$work/vendor/${'$'}rel"
                  [ -e "${'$'}tgt" ] && ln -sfn "${'$'}(realpath --relative-to="${'$'}(dirname "${'$'}l")" "${'$'}tgt")" "${'$'}l"
                  ;;
              esac
            done
            if ! is_kernel_makefile ./Makefile; then
              echo "错误：未找到内核顶层 Makefile（缺少 VERSION 行）"
              echo "工作目录内容："
              ls -la | head -20
              echo "Makefile 头部（若存在）："
              head -10 Makefile 2>/dev/null || true
              exit 1
            fi
            echo "PREPARE_OK"
        """.trimIndent()
        val (exit, _) = execute(rootfs, target, script, onLine)
        return if (exit == 0) PrepareResult.READY else PrepareResult.FAILED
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
            appendLine("cd \"${KbuildPaths.WORK_INNER}\"")
            appendLine("if [ ! -f Makefile ] && [ -f kernel/Makefile ]; then cd kernel; fi")
            runnable.forEach { step ->
                appendLine("echo \"==> 打包后步骤：${step.label}\"")
                appendLine("sh /tmp/kb-step-${step.id}.sh")
            }
        }
        val (exit, _) = execute(rootfs, target, script, onLine)
        return exit == 0
    }

    /**
     * 一键删除源码：旧解压目录 + 私有目录里的源码包（含旧扁平包）+ 临时工作目录。
     * 返回 true 仅当旧目录与源码包都已不存在；删除命令失败或超时会返回 false。
     */
    fun deleteSource(rootfs: File, target: CompileTarget): Boolean {
        val oldDir = KbuildPaths.hostDir(target.source, target.dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(target.source, target.dir)}"
        val archive = File(rootfs, "var/kb-archives/${target.source}/${target.dir}.tar.gz")
        val legacy = File(rootfs, "var/kb-archives/${target.source}-${target.dir}.tar.gz")
        // 源码包由容器内的 root 下载，属主 root、目录 755，App 进程无权删除，必须走 su
        val cmd = "umount '$bindDir' >/dev/null 2>&1 || true; " +
            "rm -rf '$oldDir' '${archive.absolutePath}' '${legacy.absolutePath}' " +
            "'${KbuildPaths.WORK_HOST}' && echo KB_REMOVED"
        return runCatching {
            val process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText()
            val finished = process.waitFor(60, TimeUnit.SECONDS)
            if (!finished) process.destroyForcibly()
            finished && output.contains("KB_REMOVED") && !archive.exists() && !legacy.exists()
        }.getOrDefault(false)
    }

    /** 编译结束（无论成败）删除临时工作目录；私有目录里的源码包保留。 */
    fun cleanupSource(rootfs: File, target: CompileTarget) {
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.WORK_INNER}"
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "umount '$bindDir' >/dev/null 2>&1 || umount -l '$bindDir' >/dev/null 2>&1 || true; " +
                    "rm -rf '${KbuildPaths.WORK_HOST}'",
            ).start().waitFor(60, TimeUnit.SECONDS)
        }
    }

    /** 读取临时工作目录的源码版本（编译前解压后调用），返回如 "6.12.58"。 */
    fun detectVersion(): String? {
        val base = KbuildPaths.WORK_HOST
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
            cd "${KbuildPaths.WORK_INNER}"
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
        check(sourceDir(target).isDirectory) { "源码尚未解压，请先准备源码" }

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

        // 按解压出来的源码版本匹配工具链与 pahole 要求，而不是依赖来源标签
        val version = detectVersion()
        val branch = version?.let { v ->
            KernelBranch.entries.firstOrNull { v == it.id || v.startsWith("${it.id}.") }
        }
        val manual = options.toolchainMode == "manual"
        val toolchainId = if (manual) options.manualToolchainId else (branch?.id ?: target.toolchainId)
        val paholeMin = branch?.let { Toolchains.paholeMinimum(it) } ?: options.paholeMinimum
        // 手动指定且与识别版本不一致时只警告，不中止（识别可能失败或用户有特殊意图）
        val mismatchNote = if (manual && branch != null && toolchainId != null && toolchainId != branch.id) {
            "手动选择的工具链 $toolchainId 与源码版本 ${version ?: "未知"} 可能不匹配，继续编译"
        } else {
            ""
        }

        val (exit, lines) = execute(
            rootfs,
            target,
            buildScript(target, options, toolchainId, paholeMin, mismatchNote),
            onLine,
        )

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

    private fun buildScript(
        target: CompileTarget,
        options: Options,
        toolchainId: String?,
        paholeMinimum: Int,
        mismatchNote: String,
    ): String {
        val llvm = if (target.usesLlvm) "LLVM=1 LLVM_IAS=1" else ""
        // 5.10 的 Makefile 里 PYTHON 默认是 python（老写法），新发行版只提供 python3，必须显式覆盖
        val py = "PYTHON=python3"
        val paholeLabel = "1." + (paholeMinimum % 100)
        val toolchain = toolchainId?.let { "/root/toolchains/$it" }.orEmpty()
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
        // 一加 COS/OOS16 内核补丁重复导出 test_task_ux，刷入后开机 2 秒无限重启；去重只保留第一处
        val stripUxBlock = if (options.stripTestTaskUxExport) {
            """
            |UX_FILES=${'$'}(grep -rl 'EXPORT_SYMBOL_GPL(test_task_ux)' --include='*.c' . 2>/dev/null || true)
            |if [ -n "${'$'}UX_FILES" ]; then
            |  FIRST=1
            |  for f in ${'$'}UX_FILES; do
            |    if [ "${'$'}FIRST" = "1" ]; then
            |      awk '/EXPORT_SYMBOL_GPL\(test_task_ux\)/{n++; if(n>1) next} {print}' "${'$'}f" > "${'$'}f.kb.tmp" && mv "${'$'}f.kb.tmp" "${'$'}f"
            |      FIRST=0
            |    else
            |      sed -i '/EXPORT_SYMBOL_GPL(test_task_ux)/d' "${'$'}f"
            |    fi
            |    echo "==> 已去重 test_task_ux 导出：${'$'}f"
            |  done
            |fi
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
            ${if (mismatchNote.isNotBlank()) "echo \"警告：$mismatchNote\"" else ""}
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
            cd "${KbuildPaths.WORK_INNER}"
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
            if [ "${'$'}{PAHOLE_VER:-0}" -lt $paholeMinimum ]; then
              echo "错误：pahole 版本不足（当前 ${'$'}{PAHOLE_VER:-未知}，需要 ${paholeLabel} 或更高）"
              echo "请在设置页重新安装本分支的编译工具后再编译"
              exit 1
            fi
            $scopeBlocks
            $stripUxBlock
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
        val hostDir = KbuildPaths.WORK_HOST
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.WORK_INNER}"
        return """
            #!/bin/sh
            ROOTFS='${rootfs.absolutePath}'
            HOST='$hostDir'
            BIND='$bindDir'
            pkill -f "chroot ${'$'}ROOTFS" >/dev/null 2>&1 || true
            umount "${'$'}BIND" >/dev/null 2>&1 || umount -l "${'$'}BIND" >/dev/null 2>&1 || true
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
