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
        tag: String? = null,
        onLine: (String) -> Unit,
    ): Result<File> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }

        ProcessGuard.cleanStale(rootfs)

        val dir = KbuildPaths.dirName(branch.id)
        val inner = File(rootfs, "tmp/kb-fetch-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(innerScript(mirror, branch, mode, dir, tag))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-fetch-outer.sh")
        outer.writeText(outerScript(rootfs))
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
        val archive = File(rootfs, "var/kb-archives/${KbuildPaths.SOURCE_AOSP}/$dir.tar.gz")
        check(archive.isFile) { "源码包不存在：${archive.absolutePath}" }
        archive
    }

    /** 用户自定义 git 源码：按用户填写的仓库与分支 clone 到 kbuild/custom/<name>。 */
    /** 一加官方源码：同时拉内核仓库与配套 vendor 仓库（后者用于补齐符号链接目标）。 */
    fun downloadOnePlus(
        rootfs: File,
        kernel: OnePlusKernel,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }

        ProcessGuard.cleanStale(rootfs)

        val inner = File(rootfs, "tmp/kb-fetch-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(onePlusInnerScript(kernel))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-fetch-outer.sh")
        outer.writeText(outerScript(rootfs))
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
        val archive = File(rootfs, "var/kb-archives/oneplus/${kernel.id}.tar.gz")
        check(archive.isFile) { "源码包不存在：${archive.absolutePath}" }
    }

    fun downloadCustom(
        rootfs: File,
        source: CustomSource,
        onLine: (String) -> Unit,
    ): Result<Unit> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(ContainerManager.shellExists(rootfs)) { "容器缺少 shell" }

        ProcessGuard.cleanStale(rootfs)

        val inner = File(rootfs, "tmp/kb-fetch-inner.sh")
        inner.parentFile?.mkdirs()
        inner.writeText(customInnerScript(source))
        inner.setExecutable(true, false)

        val outer = File(context.filesDir, "kb-fetch-outer.sh")
        outer.writeText(outerScript(rootfs))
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
        val archive = File(rootfs, "var/kb-archives/${source.group}/${source.name}.tar.gz")
        check(archive.isFile) { "源码包不存在：${archive.absolutePath}" }
    }

    /**
     * 外层脚本由 root 在宿主上执行：清理残留进程、绑定 /data/local/tmp 目录、再 chroot 执行内层脚本，
     * 结束后无论如何都解绑。
     */
    /** 外层脚本：挂载 /dev 与 /proc 后 chroot 执行下载脚本，结束后解绑。 */
    private fun outerScript(rootfs: File): String = """
        #!/bin/sh
        ROOTFS='${rootfs.absolutePath}'
        pkill -f "chroot ${'$'}ROOTFS" >/dev/null 2>&1 || true
        mkdir -p "${'$'}ROOTFS/dev" "${'$'}ROOTFS/dev/pts" "${'$'}ROOTFS/proc" "${'$'}ROOTFS/tmp"
        mount --bind /dev "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        mount -t devpts devpts "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        mount -t proc proc "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        chroot "${'$'}ROOTFS" /bin/sh /tmp/kb-fetch-inner.sh
        CODE=${'$'}?
        umount "${'$'}ROOTFS/dev/pts" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/dev" >/dev/null 2>&1 || true
        umount "${'$'}ROOTFS/proc" >/dev/null 2>&1 || true
        exit ${'$'}CODE
    """.trimIndent()

    /** 容器内公共准备：DNS、CA 证书、临时目录。 */
    private fun innerPreamble(): String = """
        #!/bin/sh
        set -e
        export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
        mkdir -p /etc /tmp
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
    """.trimIndent()

    private fun innerScript(
        mirror: KernelMirror,
        branch: KernelBranch,
        mode: DownloadMode,
        dir: String,
        tag: String?,
    ): String {
        val ackBranch = Toolchains.ackBranch(branch)
        val arch = "/var/kb-archives/${KbuildPaths.SOURCE_AOSP}/$dir.tar.gz"
        val preamble = innerPreamble()

        val body = if (mode == DownloadMode.FAST && mirror.supportsArchive) {
            val url = KernelSources.archiveUrl(mirror, ackBranch, tag)
            """
            |# 下载到 /tmp 再移入私有目录；aria2 的 -o 是相对 --dir 的文件名，不能写绝对路径
            |mkdir -p "/var/kb-archives/${KbuildPaths.SOURCE_AOSP}"
            |if command -v aria2c >/dev/null 2>&1; then
            |  aria2c -x16 -s16 -k1M -c --allow-overwrite=true --auto-file-renaming=false \
            |    --connect-timeout=15 --timeout=60 --max-tries=3 --retry-wait=5 \
            |    ${'$'}CERT_FLAG --dir=/tmp -o kb-download.part "$url"
            |else
            |  echo "aria2 不可用，回退单流下载"
            |  curl -fL --retry 3 --retry-delay 5 --connect-timeout 15 \
            |    --speed-limit 1024 --speed-time 60 -C - -o /tmp/kb-download.part "$url"
            |fi
            |mv -f /tmp/kb-download.part "$arch"
            |MAGIC=${'$'}(head -c 4 "$arch" | od -An -tx1 | tr -d ' \n')
            |case "${'$'}MAGIC" in
            |  504b0304*) unzip -l "$arch" 2>/dev/null | grep -q Makefile ;;
            |  1f8b*) tar -tzf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
            |  fd377a58*) tar -tJf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
            |  28b52ffd*) tar --zstd -tf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
            |  *) tar -tf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
            |esac || { echo "错误：下载的源码包不完整（未找到 Makefile）"; rm -f "$arch"; exit 1; }
            |echo "ARCHIVE_READY"
            """.trimMargin()
        } else {
            val fallbackNote = if (mode == DownloadMode.FAST) {
                "echo \"该镜像不支持 tarball，已回退 git clone（多线程下载仅官方/GitHub 支持）\"\n"
            } else {
                ""
            }
            fallbackNote + """
            |mkdir -p "/var/kb-archives/${KbuildPaths.SOURCE_AOSP}"
            |rm -rf /tmp/kb-clone
            |git ${'$'}SSL_VERIFY -c http.lowSpeedLimit=1000 -c http.lowSpeedTime=60 \
            |  clone --progress --depth=1 --single-branch -b "${tag ?: ackBranch}" "${mirror.baseUrl}" /tmp/kb-clone
            |test -f /tmp/kb-clone/Makefile || { echo "clone 完成但未找到 Makefile"; rm -rf /tmp/kb-clone; exit 1; }
            |tar -czf "$arch" -C /tmp/kb-clone .
            |rm -rf /tmp/kb-clone
            |echo "ARCHIVE_READY"
            """.trimMargin()
        }

        return preamble + "\n" + body
    }

    private fun onePlusInnerScript(kernel: OnePlusKernel): String {
        val preamble = innerPreamble()
        val vendor = kernel.vendorArchiveUrl?.let {
            "download_one \"$it\" \"/var/kb-archives/oneplus/${kernel.id}-vendor.tar.gz\""
        } ?: "echo \"==> 该机型没有配套 vendor 仓库，跳过\""
        return preamble + "\n" + """
            |mkdir -p "/var/kb-archives/oneplus"
            |download_one() {
            |  url="${'$'}1"
            |  out="${'$'}2"
            |  echo "==> 下载 ${'$'}(basename "${'$'}out")"
            |  if command -v aria2c >/dev/null 2>&1; then
            |    if aria2c -c -x4 -s4 -k1M --allow-overwrite=true --auto-file-renaming=false \
            |      --summary-interval=5 --connect-timeout=15 --timeout=60 --max-tries=3 --retry-wait=5 \
            |      -d "${'$'}(dirname "${'$'}out")" -o "${'$'}(basename "${'$'}out")" "${'$'}url"; then
            |      return 0
            |    fi
            |    echo "aria2 下载失败，改用 curl 重试"
            |  fi
            |  curl -fL --retry 3 --retry-delay 5 --connect-timeout 15 \
            |    --speed-limit 1024 --speed-time 60 -C - -o "${'$'}out.part" "${'$'}url"
            |  mv -f "${'$'}out.part" "${'$'}out"
            |}
            |download_one "${kernel.archiveUrl}" "/var/kb-archives/oneplus/${kernel.id}.tar.gz"
            |$vendor
            |echo "ARCHIVE_READY"
        """.trimMargin()
    }

    private fun customInnerScript(source: CustomSource): String {
        val preamble = innerPreamble()
        val arch = "/var/kb-archives/${source.group}/${source.name}.tar.gz"
        if (source.type == "archive") {
            return preamble + "\n" + """
                |mkdir -p "/var/kb-archives/${source.group}"
                |# 动态直链：跟随重定向下载，按文件头校验（不解压）
                |curl -fL --retry 3 --retry-delay 5 --connect-timeout 15 \
                |  --speed-limit 1024 --speed-time 60 -C - -o /tmp/kb-download.part "${source.url}" \
                |  -w "重定向后地址：%{url_effective}（HTTP %{http_code}）\n"
                |mv -f /tmp/kb-download.part "$arch"
                |MAGIC=${'$'}(head -c 4 "$arch" | od -An -tx1 | tr -d ' \n')
                |case "${'$'}MAGIC" in
                |  504b0304*) unzip -l "$arch" 2>/dev/null | grep -q Makefile ;;
                |  1f8b*) tar -tzf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
                |  fd377a58*) tar -tJf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
                |  28b52ffd*) tar --zstd -tf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
                |  *) tar -tf "$arch" 2>/dev/null | grep -q 'Makefile${'$'}' ;;
                |esac || { echo "错误：压缩包内未找到 Makefile"; rm -f "$arch"; exit 1; }
                |echo "ARCHIVE_READY"
            """.trimMargin()
        }
        val branch = source.branch.trim()
        val branchArg = if (branch.isNotEmpty()) "-b \"$branch\"" else ""
        return preamble + "\n" + """
            |mkdir -p "/var/kb-archives/${source.group}"
            |rm -rf /tmp/kb-clone
            |git ${'$'}SSL_VERIFY -c http.lowSpeedLimit=1000 -c http.lowSpeedTime=60 \
            |  clone --progress --depth=1 --single-branch $branchArg "${source.url}" /tmp/kb-clone
            |test -f /tmp/kb-clone/Makefile || { echo "clone 完成但未找到 Makefile"; rm -rf /tmp/kb-clone; exit 1; }
            |tar -czf "$arch" -C /tmp/kb-clone .
            |rm -rf /tmp/kb-clone
            |echo "ARCHIVE_READY"
        """.trimMargin()
    }

}
