package com.example.kbuilder.core

import android.content.Context
import java.io.File

enum class DownloadMode { STANDARD, FAST }

class KernelDownloader(private val context: Context) {

    fun download(
        rootfs: File,
        mirror: KernelMirror,
        branch: KernelBranch,
        mode: DownloadMode,
        onLine: (String) -> Unit,
    ): Result<File> = runCatching {
        check(rootfs.isDirectory) { "容器尚未部署" }
        check(File(rootfs, "bin/sh").exists()) { "容器缺少 /bin/sh" }

        val dirName = "kbuild/${branch.id.replace('.', '_')}"
        val ackBranch = Toolchains.ackBranch(branch)

        val script = File(rootfs, "tmp/kb-fetch.sh")
        script.parentFile?.mkdirs()
        script.writeText(
            preamble() + if (mode == DownloadMode.FAST) {
                fastBody(dirName, ackBranch, mirror)
            } else {
                standardBody(dirName, ackBranch, mirror)
            },
        )
        script.setExecutable(true, false)

        val command = "chroot '${rootfs.absolutePath}' /bin/sh /tmp/kb-fetch.sh"
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()

        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach(onLine)
        }

        val exit = process.waitFor()
        check(exit == 0) { "下载脚本退出码 $exit" }

        File(rootfs, "root/$dirName").also {
            check(it.isDirectory) { "源码目录不存在：$it" }
        }
    }

    /** 所有下载脚本共用的前置：DNS、CA 证书，缺证书时降级为不校验并打印警告。 */
    private fun preamble(): String = """
        #!/bin/sh
        set -e
        export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
        mkdir -p /etc
        printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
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
        """.trimIndent() + "\n"

    private fun standardBody(dir: String, ackBranch: String, mirror: KernelMirror): String = """
        mkdir -p /root/kbuild
        cd /root/kbuild
        rm -rf "$dir"
        git ${'$'}SSL_VERIFY clone --depth=1 --single-branch -b "$ackBranch" "${mirror.baseUrl}" "$dir"
        echo "CLONE_READY"
        """.trimIndent()

    private fun fastBody(dir: String, ackBranch: String, mirror: KernelMirror): String {
        val url = KernelSources.archiveUrl(mirror, ackBranch)
        // GitHub 的 tarball 带一层 <repo>-<branch> 目录，gitiles 的 +archive 没有
        val strip = if (mirror.id == "github") "--strip-components=1" else ""
        return """
            mkdir -p /root/kbuild
            cd /root/kbuild
            rm -rf "$dir" /tmp/kb.tar.gz
            if command -v aria2c >/dev/null 2>&1; then
              aria2c -x16 -s16 -k1M --allow-overwrite=true --auto-file-renaming=false ${'$'}CERT_FLAG -o /tmp/kb.tar.gz "$url"
            else
              echo "aria2 不可用，回退单流下载"
              curl -fL --retry 3 -o /tmp/kb.tar.gz "$url"
            fi
            mkdir -p "$dir"
            tar -xzf /tmp/kb.tar.gz -C "$dir" $strip
            rm -f /tmp/kb.tar.gz
            echo "FAST_READY"
            """.trimIndent()
    }
}
