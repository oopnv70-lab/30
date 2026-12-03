package com.example.kbuilder.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class ContainerInstaller(private val context: Context) {

    companion object {
        private const val ALPINE_BRANCH = "v3.24"
        private const val ALPINE_VERSION = "3.24.0"
        private const val BASE_URL =
            "https://dl-cdn.alpinelinux.org/alpine/$ALPINE_BRANCH/releases/aarch64"
        private const val ROOTFS_NAME = "alpine-minirootfs-$ALPINE_VERSION-aarch64.tar.gz"
    }

    suspend fun install(onProgress: (Float, String) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rootfs = ContainerManager.rootfsDir(context)
                if (rootfs.exists()) {
                    rootfs.deleteRecursively()
                }

                val archive = File(context.cacheDir, ROOTFS_NAME)
                val checksum = File(context.cacheDir, "$ROOTFS_NAME.sha256")

                onProgress(0f, "下载校验文件")
                download("$BASE_URL/$ROOTFS_NAME.sha256", checksum) { _, _ -> }

                onProgress(0f, "下载 rootfs")
                download("$BASE_URL/$ROOTFS_NAME", archive) { received, total ->
                    val fraction = if (total > 0) received.toFloat() / total else 0f
                    onProgress(fraction, "下载 rootfs ${received / 1024 / 1024} MB")
                }

                onProgress(1f, "校验 SHA-256")
                val expected = checksum.readText().trim().substringBefore(' ').lowercase()
                val actual = sha256(archive)
                check(expected == actual) { "SHA-256 不匹配" }

                onProgress(1f, "解压 rootfs")
                extract(archive, rootfs)

                archive.delete()
                checksum.delete()
                onProgress(1f, "容器已就绪")
            }
        }

    private fun download(url: String, destination: File, onProgress: (Long, Long) -> Unit) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        connection.inputStream.use { input ->
            val total = connection.contentLengthLong
            destination.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var received = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    received += read
                    onProgress(received, total)
                }
            }
        }
        connection.disconnect()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun extract(archive: File, target: File) {
        val symlinks = mutableListOf<Pair<File, String>>()
        val hardlinks = mutableListOf<Pair<File, String>>()

        target.mkdirs()
        TarArchiveInputStream(GzipCompressorInputStream(archive.inputStream().buffered())).use { tar ->
            var entry: TarArchiveEntry? = tar.nextEntry
            while (entry != null) {
                val output = File(target, entry.name)
                when {
                    entry.isDirectory -> output.mkdirs()

                    entry.isSymbolicLink -> symlinks += output to entry.linkName
                    entry.isLink -> hardlinks += output to entry.linkName

                    else -> {
                        output.parentFile?.mkdirs()
                        output.outputStream().use { stream -> tar.copyTo(stream) }
                        if ((entry.mode and 0b001_000_000) != 0) {
                            output.setExecutable(true, false)
                        }
                    }
                }
                entry = tar.nextEntry
            }
        }

        // 链接目标可能在后面才出现，所以解压结束后统一处理
        symlinks.forEach { (link, name) ->
            val created = runCatching {
                java.nio.file.Files.createSymbolicLink(
                    link.toPath(),
                    java.nio.file.Paths.get(name),
                )
            }
            if (created.isFailure) {
                val source = File(target, name)
                if (source.exists() && !source.isDirectory) {
                    link.parentFile?.mkdirs()
                    source.copyTo(link, overwrite = true)
                    link.setExecutable(true, false)
                }
            }
        }

        hardlinks.forEach { (link, name) ->
            val source = File(target, name)
            if (source.exists() && !source.isDirectory) {
                link.parentFile?.mkdirs()
                source.copyTo(link, overwrite = true)
            }
        }
    }
}
