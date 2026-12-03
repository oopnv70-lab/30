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

    fun rootfsDir(context: Context): File = File(context.filesDir, ROOTFS_DIR)

    fun state(context: Context): ContainerState {
        val rootfs = rootfsDir(context)
        val hasShell = File(rootfs, "bin/sh").exists()
        return if (rootfs.isDirectory && hasShell) ContainerState.READY else ContainerState.NOT_INSTALLED
    }
}
