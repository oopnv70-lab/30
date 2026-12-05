package com.example.kbuilder.core

import android.content.Context
import java.io.File

enum class DownloadMode { STANDARD, FAST }

class KernelDownloader(private val context: Context) {

    @Volatile
    private var process: Process? = null

    /** 停止当前下载并删除已下载的源码，避免下次冲突。 */
    fun cancel(rootfs: File, branch: KernelBranch) {
        process?.destroyForcibly()
        process = null

        val dir = KbuildPaths.dirName(branch.id)
        val hostDir = KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, dir)}"
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "pkill -f 'chroot ${rootfs.absolutePath}' >/dev/null 2>&1 || true; " +
                    "umount '$bindDir' >/dev/null 2>&1 || true; " +
                    "rm -rf '$hostDir' '$bindDir'",
            ).start().waitFor()
        }
        ProcessGuard.cleanStale(rootfs)
    }

    /** 自定义源码下载的取消与清理。 */
    fun cancelCustom(rootfs: File, name: String, group: String) {
        process?.destroyForcibly()
        process = null

        val hostDir = KbuildPaths.hostDir(group, name)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(group, name)}"
        runCatching {
            ProcessBuilder(
                "su", "-c",
                "pkill -f 'chroot ${rootfs.absolutePath}' >/dev/null 2>&1 || true; " +
                    "umount '$bindDir' >/dev/null 2>&1 || true; " +
                    "rm -rf '$hostDir' '$bindDir'",
            ).start().waitFor()
        }
        ProcessGuard.cleanStale(rootfs)
    }

    fun download(
        rootfs: File,
        mirror: KernelMirror,
        branch: KernelBranch,
        mode: DownloadMode,
        onLine: (String) -> Unit,
    ): Result<File> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }

        ProcessGuard.cleanStale(rootfs)

        val dir = KbuildPaths.dirName(branch.id)
        val hostDir = KbuildPaths.hostDir(KbuildPaths.SOURCE_AOSP, dir)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, dir)}"

        val inner = File(rootfs, "tmp/kb-fetch-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(innerScript(mirror, branch, mode, dir))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-fetch-outer.sh")
        outer.writeText(outerScript(rootfs, hostDir, bindDir))
        outer.setExecutable(true, false)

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
        check(exit == 0) { "下载脚本退出码 $exit" }

        File(hostDir).also {
            check(it.isDirectory) { "源码目录不存在：$hostDir" }
        }
    }

    /** 用户自定义 git 源码：按用户填写的仓库与分支 clone 到 kbuild/custom/<name>。 */
    fun downloadCustom(
        rootfs: File,
        source: CustomSource,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }

        ProcessGuard.cleanStale(rootfs)

        val hostDir = KbuildPaths.hostDir(source.group, source.name)
        val bindDir = "${rootfs.absolutePath}${KbuildPaths.innerDir(source.group, source.name)}"

        val inner = File(rootfs, "tmp/kb-fetch-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(customInnerScript(source))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-fetch-outer.sh")
        outer.writeText(outerScript(rootfs, hostDir, bindDir))
        outer.setExecutable(true, false)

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
        check(exit == 0) { "下载脚本退出码 $exit" }
        check(File(hostDir, "Makefile").exists()) { "下载完成但源码目录没有 Makefile" }
    }

    /**
     * 外层脚本由 root 在宿主上执行：清理残留进程、绑定 /data/local/tmp 目录、再 chroot 执行内层脚本，
     * 结束后无论如何都解绑。
     */
    private fun outerScript(rootfs: File, hostDir: String, bindDir: String): String = """
        #!/bin/sh
        ROOTFS='${rootfs.absolutePath}'
        HOST='$hostDir'
        BIND='$bindDir'
        pkill -f "chroot ${'$'}ROOTFS" >/dev/null 2>&1 || true
        umount "${'$'}BIND" >/dev/null 2>&1 || true
        # 上次中断留下的源码会和新下载冲突，先清掉
        if [ -d "${'$'}HOST" ] && [ -n "${'$'}(ls -A "${'$'}HOST" 2>/dev/null)" ]; then
          echo "检测到残留源码，正在清理：${'$'}HOST"
          rm -rf "${'$'}HOST"
        fi
        mkdir -p "${'$'}HOST" "${'$'}(dirname "${'$'}BIND")" "${'$'}BIND" "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc"
        # git 需要 /dev/urandom 才肯创建 pack 临时文件
        mount --bind /dev "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        mount -t devpts devpts "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        mount -t proc proc "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        if mount --bind "${'$'}HOST" "${'$'}BIND" >/dev/null 2>&1; then
          echo "源码目录：${'$'}HOST（已绑定进容器）"
        else
          echo "bind mount 失败，源码将留在容器内目录"
        fi
        chroot "${'$'}ROOTFS" /bin/sh /tmp/kb-fetch-inner.sh
        CODE=${'$'}?
        umount "${'$'}BIND" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        exit ${'$'}CODE
        """.trimIndent()

    /** 容器内公共准备：DNS、CA 证书、工目录清空。 */
    private fun innerPreamble(innerDir: String): String = """
        #!/bin/sh
        set -e
        export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
        mkdir -p /etc
        printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
        if [ ! -e /dev/urandom ]; then
          echo "警告：容器缺少 /dev/urandom，git 可能无法创建临时文件"
        fi
        if [ ! -s /etc/ssl/certs/ca-certificates.crt ]; then
          if command -v apk >/dev/null 2>&1; then
            apk add --no-cache ca-certificates >/dev/null 2>&1 || true
          elif command -v apt-get >/dev/null 2>&1; then
            apt-get update >/dev/null 2>&1 || true
            apt-get install -y ca-certificates >/dev/null 2>&1 || true
          fi
        fi
        if [ -s /etc/ssl/certs/ca-certificates.crt ]; then
          SSL_VERIFY=''
          CERT_FLAG=''
        else
          echo "警告：容器缺少 CA 证书，本次临时关闭 HTTPS 校验"
          SSL_VERIFY='-c http.sslVerify=false'
          CERT_FLAG='--check-certificate=false'
        fi
        mkdir -p "$innerDir"
        cd "$innerDir"
        find . -mindepth 1 -maxdepth 1 ! -name 'kb.tar.gz.part' -exec rm -rf {} + 2>/dev/null || true
        """.trimIndent()

    private fun innerScript(
        mirror: KernelMirror,
        branch: KernelBranch,
        mode: DownloadMode,
        dir: String,
    ): String {
        val ackBranch = Toolchains.ackBranch(branch)
        val preamble = innerPreamble(KbuildPaths.innerDir(KbuildPaths.SOURCE_AOSP, dir))

        val body = if (mode == DownloadMode.FAST && mirror.supportsArchive) {
            val url = KernelSources.archiveUrl(mirror, ackBranch)
            val strip = if (mirror.id == "github") "--strip-components=1" else ""
            """
            |# aria2 的 -o 是相对 --dir（默认 cwd）的文件名，写绝对路径会被拼进下载目录；
            |# 用纯文件名下到当前目录（bind 后即宿主 kbuild/<分支>），-c 断点续传，超时/低速自动重试
            |if command -v aria2c >/dev/null 2>&1; then
            |  aria2c -x16 -s16 -k1M -c --allow-overwrite=true --auto-file-renaming=false \
            |    --connect-timeout=15 --timeout=60 --max-tries=3 --retry-wait=5 \
            |    ${'$'}CERT_FLAG -o kb.tar.gz.part "$url"
            |else
            |  echo "aria2 不可用，回退单流下载"
            |  curl -fL --retry 3 --retry-delay 5 --connect-timeout 15 \
            |    --speed-limit 1024 --speed-time 60 -C - -o kb.tar.gz.part "$url"
            |fi
            |tar -xzf kb.tar.gz.part -C . $strip
            |rm -f kb.tar.gz.part
            |test -f ./Makefile || { echo "解压完成但未找到 Makefile，包可能不完整"; exit 1; }
            |echo "FAST_READY"
            """.trimMargin()
        } else {
            val fallbackNote = if (mode == DownloadMode.FAST) {
                // 国内镜像不支持 +archive，硬走 tarball 只会 404；回退 clone 并提示
                "echo \"该镜像不支持 tarball，已回退 git clone（多线程下载仅官方/GitHub 支持）\"\n"
            } else {
                ""
            }
            fallbackNote + """
            |# 低速超过 60 秒自动断开，避免卡死无反馈；--progress 让非 tty 也能看到进度
            |git ${'$'}SSL_VERIFY -c http.lowSpeedLimit=1000 -c http.lowSpeedTime=60 \
            |  clone --progress --depth=1 --single-branch -b "$ackBranch" "${mirror.baseUrl}" .
            |test -f ./Makefile || { echo "clone 完成但未找到 Makefile"; exit 1; }
            |echo "CLONE_READY"
            """.trimMargin()
        }

        return preamble + "\n" + body
    }

    private fun customInnerScript(source: CustomSource): String {
        val preamble = innerPreamble(
            KbuildPaths.innerDir(source.group, source.name),
        )
        if (source.type == "archive") {
            return preamble + "\n" + """
                |# 动态直链：跟随重定向下载（-L），按文件头识别格式；支持最多两层压缩
                |ARCHIVE=source.part
                |curl -fL --retry 3 --retry-delay 5 --connect-timeout 15 \
                |  --speed-limit 1024 --speed-time 60 -C - -o "${'$'}ARCHIVE" "${source.url}" \
                |  -w "重定向后地址：%{url_effective}（HTTP %{http_code}）\n"
                |extract_any() {
                |  f="${'$'}1"
                |  MAGIC=${'$'}(head -c 4 "${'$'}f" | od -An -tx1 | tr -d ' \n')
                |  echo "文件头：${'$'}MAGIC"
                |  case "${'$'}MAGIC" in
                |    504b0304*)
                |      if command -v unzip >/dev/null 2>&1; then
                |        unzip -o -q "${'$'}f" -d .
                |      else
                |        busybox unzip -o -q "${'$'}f" -d .
                |      fi ;;
                |    1f8b*) tar -xzf "${'$'}f" -C . ;;
                |    fd377a58*) tar -xJf "${'$'}f" -C . ;;
                |    28b52ffd*) tar --zstd -xf "${'$'}f" -C . ;;
                |    *) tar -xf "${'$'}f" -C . ;;
                |  esac
                |}
                |lift_makefile() {
                |  d=${'$'}(find . -maxdepth 5 -name Makefile \
                |    -not -path '*/Documentation/*' -not -path '*/tools/*' \
                |    -not -path '*/external/*' -not -path '*/vendor/*' | head -n1 | xargs -r dirname)
                |  if [ -n "${'$'}d" ] && [ "${'$'}d" != "." ]; then
                |    for f in "${'$'}d"/* "${'$'}d"/.[!.]*; do [ -e "${'$'}f" ] && mv "${'$'}f" .; done
                |    rm -rf "${'$'}d"
                |  fi
                |}
                |extract_any "${'$'}ARCHIVE"
                |rm -f "${'$'}ARCHIVE"
                |# AOSP 风格源码包：内核源码在 kernel/（或 common/、linux/）子目录
                |if [ ! -f ./Makefile ]; then
                |  for sub in kernel common linux; do
                |    if [ -f "./${'$'}sub/Makefile" ]; then
                |      echo "内核源码位于 ${'$'}sub/，移动到当前目录"
                |      for f in "./${'$'}sub"/* "./${'$'}sub"/.[!.]*; do [ -e "${'$'}f" ] && mv "${'$'}f" .; done
                |      rm -rf "${'$'}sub" external vendor
                |      break
                |    fi
                |  done
                |fi
                |# 第一层：套了目录就把含 Makefile 的目录内容上移
                |if [ ! -f ./Makefile ]; then lift_makefile; fi
                |# 第二层：包里还套着压缩包（如 Code_Opensource/Code_Opensource.tar.gz）就再解一次
                |if [ ! -f ./Makefile ]; then
                |  inner=${'$'}(find . -maxdepth 3 -type f \
                |    \( -name '*.tar.gz' -o -name '*.tgz' -o -name '*.zip' \
                |       -o -name '*.tar.xz' -o -name '*.tar.zst' \) | head -n1)
                |  if [ -n "${'$'}inner" ]; then
                |    echo "发现内层压缩包：${'$'}inner"
                |    extract_any "${'$'}inner"
                |    rm -f "${'$'}inner"
                |    lift_makefile
                |  fi
                |fi
                |test -f ./Makefile || { echo "解压完成但未找到 Makefile"; exit 1; }
                |echo "ARCHIVE_READY"
            """.trimMargin()
        }
        val branch = source.branch.trim()
        val branchArg = if (branch.isNotEmpty()) "-b \"$branch\"" else ""
        return preamble + "\n" + """
            |# 自定义源码：只允许用户显式给出的仓库，不拼接任何外部输入
            |git ${'$'}SSL_VERIFY -c http.lowSpeedLimit=1000 -c http.lowSpeedTime=60 \
            |  clone --progress --depth=1 --single-branch $branchArg "${source.url}" .
            |test -f ./Makefile || { echo "clone 完成但未找到 Makefile"; exit 1; }
            |echo "CLONE_READY"
        """.trimMargin()
    }
}
