package com.example.kbuilder.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.net.HttpURLConnection
import java.net.URL

/**
 * 并发探测各镜像的响应时间，用于下载前选最快的源。
 * 测的是归档地址的 HEAD 响应耗时；不支持 HEAD 的 gitiles 回退到 ?format=JSON。
 */
class MirrorSpeedTester {

    data class Result(val mirrorId: String, val latencyMs: Long?, val error: String?)

    suspend fun testAll(branch: KernelBranch): List<Result> = coroutineScope {
        KernelSources.mirrors
            .map { mirror -> async(Dispatchers.IO) { testOne(mirror, branch) } }
            .awaitAll()
            .sortedBy { it.latencyMs ?: Long.MAX_VALUE }
    }

    private fun testOne(mirror: KernelMirror, branch: KernelBranch): Result {
        // 支持 tarball 的源测归档地址；不支持的源测它实际使用的 clone 端点
        val probeUrl = if (mirror.supportsArchive) {
            KernelSources.archiveUrl(mirror, Toolchains.ackBranch(branch))
        } else {
            "${mirror.baseUrl}/info/refs?service=git-upload-pack"
        }
        val started = System.nanoTime()
        val connection = open(probeUrl, head = true)
        return try {
            val code = connection.responseCode
            if (code in 200..399) {
                Result(mirror.id, (System.nanoTime() - started) / 1_000_000, null)
            } else {
                fallback(mirror, started)
            }
        } catch (e: Exception) {
            fallback(mirror, started)
        } finally {
            connection.disconnect()
        }
    }

    private fun fallback(mirror: KernelMirror, started: Long): Result {
        val connection = open("${mirror.baseUrl}/?format=JSON", head = false)
        return try {
            connection.inputStream.use { it.readBytes() }
            Result(mirror.id, (System.nanoTime() - started) / 1_000_000, null)
        } catch (e: Exception) {
            Result(mirror.id, null, e.message ?: e.javaClass.simpleName)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, head: Boolean): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = if (head) "HEAD" else "GET"
            connectTimeout = 6_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "kbuilder-speedtest")
        }
}
