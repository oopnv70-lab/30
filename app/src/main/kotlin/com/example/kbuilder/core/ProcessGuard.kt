package com.example.kbuilder.core

import java.io.File

/**
 * 清理残留进程与挂载点。
 *
 * 之前的 apt/git 进程卡在 DNS 或下载里时不会退出，会一直持有 dpkg 锁；
 * 下次再操作就会报 lock-frontend 被占用。每次操作前后都跑一遍这里。
 */
object ProcessGuard {

    fun cleanStale(rootfs: File) {
        val path = rootfs.absolutePath
        val bindRoot = "$path${KbuildPaths.INNER_ROOT}"
        val command = buildString {
            append("pkill -f 'chroot $path' >/dev/null 2>&1 || true; ")
            append("pkill -f 'chroot $path/' >/dev/null 2>&1 || true; ")
            // bind 点是 $path/root/kbuild/<source>/<branch>，只 umount 根不生效，逐个解绑
            append("for d in '$bindRoot'/*/*; do [ -d \"\${'$'}d\" ] && umount \"\${'$'}d\" >/dev/null 2>&1 || true; done; ")
            append("umount '$bindRoot' >/dev/null 2>&1 || true; ")
            append("true")
        }
        runCatching {
            ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
                .waitFor()
        }
    }
}
