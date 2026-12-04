package com.example.kbuilder.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream

class ContainerInstaller(private val context: Context) {

    suspend fun install(
        distro: Distro,
        onProgress: (Float, String) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val rootfs = ContainerManager.rootfsDir(context)
            if (rootfs.exists()) {
                rootfs.deleteRecursively()
            }

            val archive = File(context.cacheDir, distro.archiveName)
            val checksumFile = File(context.cacheDir, "checksum-${distro.id}.txt")

            val expected = distro.checksumSha?.takeIf { it.isNotBlank() } ?: run {
                onProgress(0f, "下载校验文件")
                download(
                    checkNotNull(distro.checksumUrl) { "${distro.displayName} 没有校验地址" },
                    checksumFile,
                ) { _, _ -> }
                expectedHash(checksumFile.readText(), distro.archiveName)
                    ?: error("校验文件里找不到 ${distro.archiveName} 的哈希")
            }

            onProgress(0f, "下载 ${distro.displayName}")
            download(distro.archiveUrl, archive) { received, total ->
                val fraction = if (total > 0) received.toFloat() / total else 0f
                onProgress(
                    fraction,
                    "下载 ${distro.displayName} ${received / 1024 / 1024} MB",
                )
            }

            onProgress(1f, "校验文件")
            val algorithm = if (expected.length == 128) "SHA-512" else "SHA-256"
            check(expected.equals(hash(archive, algorithm), ignoreCase = true)) { "$algorithm 不匹配" }

            onProgress(1f, "解压 rootfs")
            extract(archive, rootfs)

            archive.delete()
            checksumFile.delete()

            ContainerManager.markInstalled(context, distro.id)
            onProgress(1f, "${distro.displayName} 已就绪")
        }
    }

    private fun expectedHash(text: String, archiveName: String): String? {
        // 兼容两种格式：`hash  filename`（.sha256）与 SHA256SUMS 的整表
        val fromTable = text.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.contains(archiveName) }
            ?.substringBefore(' ')
            ?.takeIf { it.length == 64 || it.length == 128 }
        if (fromTable != null) return fromTable

        return text.trim().substringBefore(' ').takeIf { it.length == 64 || it.length == 128 }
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

    private fun hash(file: File, algorithm: String): String {
        val digest = MessageDigest.getInstance(algorithm)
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

        val compressed = when {
            archive.name.endsWith(".tar.xz") -> XZCompressorInputStream(archive.inputStream().buffered())
            archive.name.endsWith(".tar.zst") -> ZstdCompressorInputStream(archive.inputStream().buffered())
            archive.name.endsWith(".tar.gz") || archive.name.endsWith(".tgz") ->
                GzipCompressorInputStream(archive.inputStream().buffered())
            else -> archive.inputStream().buffered()
        }

        target.mkdirs()
        TarArchiveInputStream(compressed).use { tar ->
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

        // 链接目标可能在后面才出现，解压结束后统一处理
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
