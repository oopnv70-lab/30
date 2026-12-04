package com.example.kbuilder.core

import android.content.Context
import java.io.File

enum class ContainerState {
    NOT_INSTALLED,
    READY,
    RUNNING,
}

object ContainerManager {
    private const val ROOTFS_DIR = "container/rootfs"
    private const val DISTRO_FILE = "container/distro"
    private const val CUSTOM_FILE = "container/custom.txt"
    private const val CUSTOM_ID = "custom"

    fun rootfsDir(context: Context): File = File(context.filesDir, ROOTFS_DIR)

    fun state(context: Context): ContainerState {
        val rootfs = rootfsDir(context)
        val hasShell = File(rootfs, "bin/sh").exists()
        return if (rootfs.isDirectory && hasShell) ContainerState.READY else ContainerState.NOT_INSTALLED
    }

    fun installedDistroId(context: Context): String? {
        val file = File(context.filesDir, DISTRO_FILE)
        return if (file.exists()) file.readText().trim().ifEmpty { null } else null
    }

    fun markInstalled(context: Context, distroId: String) {
        val file = File(context.filesDir, DISTRO_FILE)
        file.parentFile?.mkdirs()
        file.writeText(distroId)
    }

    fun customDistro(context: Context): Distro? {
        val file = File(context.filesDir, CUSTOM_FILE)
        if (!file.exists()) return null
        val lines = file.readLines()
        if (lines.size < 4) return null
        val url = lines[1].trim()
        if (url.isEmpty()) return null
        return Distro(
            id = CUSTOM_ID,
            displayName = lines[0].ifBlank { "自定义镜像" },
            archiveName = lines[3].ifBlank { url.substringAfterLast('/') },
            sizeMb = 0,
            libc = "自定义",
            archiveUrl = url,
            checksumSha = lines[2].trim(),
            note = "用户提供的镜像地址",
        )
    }

    fun saveCustomDistro(context: Context, distro: Distro) {
        val file = File(context.filesDir, CUSTOM_FILE)
        file.parentFile?.mkdirs()
        file.writeText(
            listOf(
                distro.displayName,
                distro.archiveUrl,
                distro.checksumSha.orEmpty(),
                distro.archiveName,
            ).joinToString("\n"),
        )
    }

    fun allDistros(context: Context): List<Distro> =
        Distros.all + listOfNotNull(customDistro(context))

    fun findDistro(context: Context, id: String?): Distro =
        allDistros(context).firstOrNull { it.id == id } ?: Distros.default
}
