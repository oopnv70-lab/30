package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * 无 root 时通过 PRoot 进入容器。
 *
 * 二进制以 lib*.so 形式随 APK 分发，装在 nativeLibraryDir（只读、可执行）；
 * App 私有目录在 Android 10+ 禁止 exec，所以这里只建符号链接，实际执行的是 nativeLibraryDir 里的文件。
 * loader 由 PROOT_LOADER 在运行期指定，避免把包名路径写死在二进制里。
 */
class PRootLauncher(private val context: Context) {

    data class Result(val exitCode: Int, val output: String, val timedOut: Boolean)

    private val binDir = File(context.filesDir, "bin")
    private val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
    private val tmpDir = File(context.cacheDir, "proot-tmp")

    fun isAvailable(): Boolean =
        File(nativeLibDir, PROOT_LIB).exists() && File(nativeLibDir, LOADER_LIB).exists()

    fun run(rootfs: File, command: String, timeoutSeconds: Long = 300): Result {
        val proot = prepare()
        tmpDir.mkdirs()

        val process = ProcessBuilder(
            proot.absolutePath,
            "-0",
            "-r", rootfs.absolutePath,
            "-w", "/root",
            "/bin/sh", "-c", command,
        ).apply {
            environment()["PROOT_LOADER"] = File(nativeLibDir, LOADER_LIB).absolutePath
            environment()["PROOT_TMP_DIR"] = tmpDir.absolutePath
            redirectErrorStream(true)
        }.start()

        val output = StringBuilder()
        val reader = Thread {
            process.inputStream.bufferedReader().use { buffered ->
                buffered.lineSequence().forEach { line ->
                    synchronized(output) {
                        if (output.length < MAX_OUTPUT_CHARS) output.appendLine(line)
                    }
                }
            }
        }
        reader.start()

        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor()
        }
        reader.join(2_000)

        val text = synchronized(output) { output.toString().trimEnd() }
        return Result(
            exitCode = if (finished) process.exitValue() else -1,
            output = text,
            timedOut = !finished,
        )
    }

    private fun prepare(): File {
        binDir.mkdirs()
        link("proot", File(nativeLibDir, PROOT_LIB))
        link("loader", File(nativeLibDir, LOADER_LIB))
        return File(binDir, "proot")
    }

    private fun link(name: String, target: File): File {
        check(target.exists()) { "缺少 $name（nativeLibraryDir 里没有 ${target.name}）" }
        target.setExecutable(true, false)

        val link = File(binDir, name)
        Files.deleteIfExists(link.toPath())
        return runCatching {
            Files.createSymbolicLink(link.toPath(), target.toPath())
            link
        }.getOrElse {
            // 部分文件系统不支持符号链接，退回复制
            target.copyTo(link, overwrite = true)
            link.setExecutable(true, false)
            link
        }
    }

    private companion object {
        const val PROOT_LIB = "libproot.so"
        const val LOADER_LIB = "libproot_loader.so"
        const val MAX_OUTPUT_CHARS = 200_000
    }
}
