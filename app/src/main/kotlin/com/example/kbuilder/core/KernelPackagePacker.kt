package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 「不打包 AnyKernel3」时使用：把内核产物与相关文件打成一个普通 zip。 */
object KernelPackagePacker {

    fun packPlain(context: Context, artifact: File, label: String): File {
        check(artifact.isFile) { "找不到内核产物：${artifact.absolutePath}" }

        val outputDir = File(context.getExternalFilesDir(null), "outputs").apply { mkdirs() }
        val safeLabel = label.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "kernel" }
        val out = File(outputDir, "Kernel-$safeLabel-${System.currentTimeMillis()}.zip")

        ZipOutputStream(out.outputStream().buffered()).use { zos ->
            zos.putNextEntry(ZipEntry(artifact.name))
            artifact.inputStream().use { it.copyTo(zos) }
            zos.closeEntry()

            // out/System.map 与 out/.config 是编译现场文件，能拿到就一并放入
            val outDir = artifact.parentFile?.parentFile?.parentFile?.parentFile
            if (outDir != null) {
                listOf("System.map", ".config").forEach { name ->
                    val file = File(outDir, name)
                    if (file.isFile) {
                        zos.putNextEntry(ZipEntry(name))
                        file.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        }

        check(out.isFile && out.length() > 0) { "普通压缩包创建失败" }
        return out
    }
}
