package com.example.kbuilder.core

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * 用官方 AnyKernel3 模板把内核镜像打成设备无关的刷机包。
 *
 * 兼容性策略（用户明确要求，不改分区、不锁机型）：
 * - do.devicecheck=0：不强制校验机型；
 * - BLOCK=boot、IS_SLOT_DEVICE=1、SLOT_SELECT=active：目标固定为 boot 分区（兼容 boot/LNX/android_boot 等别名），
 *   活动槽自动加后缀；显式固定刷活动槽，避免 AK3 在 /postinstall/tmp 存在时自动翻成 inactive；
 *   同时跳过 AK3 的 init_boot/vendor_boot 自动拆分，避免误刷 init_boot。
 *   探测失败 ak3-core.sh 会 abort，不会写错分区；
 * - do.systemless=0：不依赖 Magisk 环境，TWRP / 电脑端工具 / root 后 App 内刷入都可用。
 */
class AnyKernel3Packer(private val context: Context) {

    data class Packed(val zip: File)

    private val supportedImages = setOf(
        "Image", "Image.gz", "Image.gz-dtb",
        "Image.lz4", "Image.lz4-dtb", "Image.bz2", "Image.bz2-dtb",
        "Image.lzma", "Image.lzma-dtb", "Image.xz", "Image.xz-dtb",
        "zImage", "zImage-dtb",
    )

    fun pack(
        kernelImage: File,
        label: String,
        onProgress: (String) -> Unit,
    ): Result<Packed> = runCatching {
        check(kernelImage.isFile) { "找不到内核产物：${kernelImage.absolutePath}" }
        check(kernelImage.name in supportedImages) {
            "AnyKernel3 不支持 ${kernelImage.name}，请选择 Image / Image.gz / Image.gz-dtb"
        }

        val template = prepareTemplate(onProgress)
        val stage = File(context.cacheDir, "ak3-stage")
        stage.deleteRecursively()
        template.copyRecursively(stage, overwrite = true)
        installArm64Tools(stage)

        onProgress("写入通用 anykernel.sh")
        File(stage, "anykernel.sh").writeText(genericAnyKernel(label))

        onProgress("放入内核镜像 ${kernelImage.name}")
        kernelImage.copyTo(File(stage, kernelImage.name), overwrite = true)

        val outputDir = File(context.getExternalFilesDir(null), "outputs").apply { mkdirs() }
        val safeLabel = label.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "kernel" }
        val out = File(outputDir, "AnyKernel3-$safeLabel-${System.currentTimeMillis()}.zip")

        onProgress("组装 zip")
        zipDirectory(stage, out)
        verify(out)
        onProgress("刷机包已生成")
        Packed(out)
    }

    private fun prepareTemplate(onProgress: (String) -> Unit): File {
        val root = File(context.cacheDir, "ak3-template/AnyKernel3-master")
        if (File(root, "anykernel.sh").isFile) return root

        onProgress("下载 AnyKernel3 模板")
        val archive = File(context.cacheDir, "ak3-template.zip")
        val connection = (URL(TEMPLATE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "kbuilder")
        }
        connection.inputStream.use { input ->
            archive.outputStream().use { input.copyTo(it) }
        }
        connection.disconnect()

        val unpackRoot = File(context.cacheDir, "ak3-template")
        unpackRoot.deleteRecursively()
        unpackRoot.mkdirs()
        ZipFile(archive).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val target = File(unpackRoot, entry.name)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    }
                }
            }
        }
        archive.delete()
        check(File(root, "anykernel.sh").isFile) { "模板解压后缺少 anykernel.sh" }
        return root
    }

    private fun genericAnyKernel(label: String): String = """
        ### AnyKernel3 Ramdisk Mod Script
        ## osm0sis @ xda-developers (template), repacked by KBuilder

        ### AnyKernel setup
        properties() { '
        kernel.string=$label
        do.devicecheck=0
        do.modules=0
        do.systemless=0
        do.cleanup=1
        do.cleanuponabort=0
        device.name1=
        device.name2=
        device.name3=
        device.name4=
        device.name5=
        supported.versions=
        supported.patchlevels=
        supported.vendorpatchlevels=
        '; } # end properties

        ### AnyKernel install
        ## boot files attributes
        boot_attributes() {
        set_perm_recursive 0 0 755 644 ${'$'}RAMDISK/*;
        set_perm_recursive 0 0 750 750 ${'$'}RAMDISK/init* ${'$'}RAMDISK/sbin;
        } # end attributes

        # boot shell variables
        BLOCK=boot;
        IS_SLOT_DEVICE=1;
        SLOT_SELECT=active;
        RAMDISK_COMPRESSION=auto;
        PATCH_VBMETA_FLAG=auto;

        # import functions/variables and setup patching - see for reference (DO NOT REMOVE)
        . tools/ak3-core.sh;

        # GKI boot 只有 kernel、没有 ramdisk（ramdisk 在 init_boot/vendor_boot），
        # AK3 的 unpack_ramdisk 会报 No ramdisk found 并 abort；本包只替换 kernel，跳过
        unpack_ramdisk() { :; }

        # 只读检测 recovery 是否独立分区：独立则只写 boot；嵌入（在 boot ramdisk 内）也仅替换 kernel，ramdisk 原样
        RECOVERY_MODE=embedded;
        for p in /dev/block/bootdevice/by-name /dev/block/by-name /dev/block/platform/*/by-name; do
          if [ -e "${'$'}p/recovery" ] || [ -e "${'$'}p/recovery_a" ] || [ -e "${'$'}p/recovery_b" ]; then
            RECOVERY_MODE=independent;
            break;
          fi
        done
        ui_print " " "Recovery: ${'$'}RECOVERY_MODE";

        # boot install
        dump_boot;
        # 同时有 init_boot/vendor_kernel_boot 的设备（一加 Android 13+）：
        # AK3 会自动拆成多分区且优先选 init_boot，导致重打包 ramdisk 失败；这里跳过拆分，只刷 boot
        touch init_v4_setup vendor_v3_setup;
        write_boot;
    """.trimIndent()

    /**
     * 模板自带 tools 是 32 位 ARM ELF，纯 64 位 recovery（模拟器等）会直接报
     * "not executable: 32-bit ELF file"，这里用内置的 arm64 版本覆盖。
     */
    private fun installArm64Tools(stage: File) {
        val tools = File(stage, "tools").apply { mkdirs() }
        listOf("busybox", "magiskboot", "magiskpolicy").forEach { name ->
            val target = File(tools, name)
            context.assets.open("ak3-arm64/$name").use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
            target.setExecutable(true, false)
        }
    }

    private fun zipDirectory(dir: File, out: File) {
        ZipOutputStream(out.outputStream().buffered()).use { zos ->
            dir.walkTopDown().forEach { file ->
                val name = file.relativeTo(dir).invariantSeparatorsPath
                if (name.isEmpty()) return@forEach
                if (file.isDirectory) {
                    zos.putNextEntry(ZipEntry("$name/"))
                    zos.closeEntry()
                } else {
                    zos.putNextEntry(ZipEntry(name))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    private fun verify(zip: File) {
        ZipFile(zip).use { zf ->
            val names = zf.entries().asSequence().map { it.name }.toSet()
            check("anykernel.sh" in names) { "校验失败：缺少 anykernel.sh" }
            check("META-INF/com/google/android/update-binary" in names) { "校验失败：缺少 update-binary" }
            check(names.any { it.substringAfterLast('/') in supportedImages }) { "校验失败：缺少内核镜像" }
            check("LICENSE" in names) { "校验失败：缺少 AK3 许可文件" }
        }
    }

    private companion object {
        const val TEMPLATE_URL = "https://codeload.github.com/osm0sis/AnyKernel3/zip/refs/heads/master"
    }
}
