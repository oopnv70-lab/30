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
            # 5.10 等老内核脚本调用 python；Alpine 等只提供 python3，补一个软链
            if ! command -v python >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1; then
              ln -sf "${'$'}(command -v python3)" /usr/local/bin/python
            fi
            # chroot 不会继承宿主 DNS，不写 resolv.conf 就会解析失败
            printf 'nameserver 223.5.5.5\nnameserver 119.29.29.29\nnameserver 1.1.1.1\n' > /etc/resolv.conf
            # 上次安装被中断时，容器内的 apt/dpkg 进程可能仍在运行并持有锁：先清掉
            pkill -f 'apt-get' >/dev/null 2>&1 || true
            pkill -f 'dpkg' >/dev/null 2>&1 || true
            sleep 1
            rm -f /var/lib/dpkg/lock-frontend /var/lib/dpkg/lock \
              /var/cache/apt/archives/lock /var/lib/apt/lists/lock 2>/dev/null || true
            if command -v dpkg >/dev/null 2>&1; then
              dpkg --configure -a >/dev/null 2>&1 || true
            fi

            # pahole 版本不足时源码编译安装（6.12/6.18 需要 >=1.27，1.26 仍有 4096 上限）
            ensure_pahole() {
              need="${'$'}1"
              prefix="${'$'}2"
              if [ -n "${'$'}prefix" ] && [ -x "${'$'}prefix/usr/bin/pahole" ]; then
                cur=${'$'}("${'$'}prefix/usr/bin/pahole" --version 2>/dev/null | sed -E 's/v([0-9]+)\.([0-9]+).*/\1\2/')
              else
                cur=${'$'}(pahole --version 2>/dev/null | sed -E 's/v([0-9]+)\.([0-9]+).*/\1\2/')
              fi
              if [ -n "${'$'}cur" ] && [ "${'$'}cur" -ge "${'$'}need" ]; then
                echo "pahole 版本 ${'$'}cur 满足要求（>= ${'$'}need）"
                return 0
              fi
              echo "pahole 版本不足（${'$'}{cur:-未安装} < ${'$'}need），源码编译安装"
              if command -v apt-get >/dev/null 2>&1; then
                apt-get install -y cmake git libbpf-dev libelf-dev libdw-dev zlib1g-dev build-essential >/dev/null 2>&1 || true
              elif command -v apk >/dev/null 2>&1; then
                apk add --no-cache cmake git libbpf-dev elfutils-dev zlib-dev build-base >/dev/null 2>&1 || true
              fi
              rm -rf /tmp/dwarves /tmp/dwarves-src.tar.gz /tmp/dwarves-*
              : > /tmp/pahole-fetch.log
              # 浅克隆失败多为 GitHub 连接抖动：重试三次，仍失败则退回 tarball 下载
              for attempt in 1 2 3; do
                rm -rf /tmp/dwarves
                if git clone --depth 1 --branch v1.27 https://github.com/acmel/dwarves.git /tmp/dwarves >>/tmp/pahole-fetch.log 2>&1; then
                  break
                fi
                echo "pahole 源码克隆失败（第 ${'$'}attempt 次）"
                sleep 2
              done
              if [ ! -f /tmp/dwarves/CMakeLists.txt ]; then
                rm -rf /tmp/dwarves
                for url in \
                  https://codeload.github.com/acmel/dwarves/tar.gz/refs/tags/v1.27 \
                  https://github.com/acmel/dwarves/archive/refs/tags/v1.27.tar.gz ; do
                  rm -rf /tmp/dwarves /tmp/dwarves-src.tar.gz /tmp/dwarves-*/
                  if command -v aria2c >/dev/null 2>&1; then
                    aria2c -x4 -s4 -m3 --retry-wait=2 -o dwarves-src.tar.gz -d /tmp "${'$'}url" >>/tmp/pahole-fetch.log 2>&1 || true
                  else
                    curl -fL --retry 3 --connect-timeout 15 -o /tmp/dwarves-src.tar.gz "${'$'}url" >>/tmp/pahole-fetch.log 2>&1 || true
                  fi
                  if [ -s /tmp/dwarves-src.tar.gz ]; then
                    # 部分环境（PRoot）不支持 chmod，tar 会报错但内容完整，这里不看退出码
                    tar -xzf /tmp/dwarves-src.tar.gz -C /tmp >>/tmp/pahole-fetch.log 2>&1 || true
                    src=${'$'}(find /tmp -maxdepth 1 -type d -name 'dwarves-*' | head -n 1)
                    if [ -n "${'$'}src" ] && [ -f "${'$'}src/CMakeLists.txt" ]; then
                      mv "${'$'}src" /tmp/dwarves
                      break
                    fi
                  fi
                done
              fi
              if [ ! -f /tmp/dwarves/CMakeLists.txt ]; then
                echo "错误：pahole 源码下载失败"
                tail -n 5 /tmp/pahole-fetch.log 2>/dev/null || true
                return 1
              fi
              mkdir -p /tmp/dwarves/build
              cd /tmp/dwarves/build || return 1
              # 静态链接 libdwarves*,避免装完缺 libdwarves_emit.so.1 之类的库路径问题
              if cmake -DCMAKE_BUILD_TYPE=Release -DBUILD_SHARED_LIBS=OFF .. >/dev/null 2>&1 && \
                 make -j2 >/dev/null 2>&1 && make install >/dev/null 2>&1; then
                rc=0
              else
                rc=1
              fi
              ldconfig 2>/dev/null || true
              cd / >/dev/null 2>&1
              rm -rf /tmp/dwarves
              if [ "${'$'}rc" -ne 0 ]; then
                echo "错误：pahole 编译安装失败"
                return 1
              fi
              newver=${'$'}(/usr/local/bin/pahole --version 2>&1 | head -1)
              echo "pahole 已安装：${'$'}newver"
              if [ -z "${'$'}newver" ] || ! /usr/local/bin/pahole --version >/dev/null 2>&1; then
                echo "错误：pahole 安装后无法运行（缺少依赖库）"
                return 1
              fi
              return 0
            }
        """.trimIndent()

        return header + "\n" + branchBlocks(distroId, branches) + "\necho \"TOOLCHAIN_READY\""
    }

    private fun branchBlocks(distroId: String, branches: List<KernelBranch>): String {
        val total = branches.size
        return branches.mapIndexed { index, branch ->
            val step = index + 1
            val dir = "/root/toolchains/${branch.id}"
            val packages = if (distroId != "alpine") {
                Toolchains.debianPackages(branch).joinToString(" ")
            } else {
                Toolchains.alpinePackages(branch).joinToString(" ")
            }
            val installCommand = if (distroId != "alpine") {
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

            val paholeNeed = Toolchains.paholeMinimum(branch)
            val paholePrefix = if (distroId == "alpine") "$dir" else ""

            """
            |echo "PROGRESS $step/$total 开始 ${branch.label}"
            |$installCommand
            |ensure_pahole $paholeNeed "$paholePrefix" || echo "警告：pahole 未达到 $paholeNeed，编译该分支会失败"
            |pahole --version 2>/dev/null || true
            |mkdir -p $dir
            |touch $dir/.installed
            |echo "PROGRESS $step/$total 完成 ${branch.label}"
            """.trimMargin()
        }.joinToString("\n")
    }
}
