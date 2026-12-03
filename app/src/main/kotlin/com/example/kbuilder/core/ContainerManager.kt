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
}
