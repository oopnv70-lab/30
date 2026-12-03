package com.example.kbuilder.core

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    NOT_GRANTED,
    GRANTED,
}

/**
 * Shizuku 提供 adb shell 级别的权限：能读写 /data/local/tmp、执行 shell 命令，
 * 但拿不到 chroot 需要的 root。所以它适合作为「无 root 时的特权通道」。
 */
object ShizukuManager {

    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
    }.isSuccess

    fun status(context: Context): ShizukuStatus {
        if (!isInstalled(context)) return ShizukuStatus.NOT_INSTALLED

        // binder 未就绪时调用 Shizuku 方法会抛 IllegalStateException
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) return ShizukuStatus.NOT_RUNNING

        val tooOld = runCatching { Shizuku.isPreV11() }.getOrDefault(true)
        if (tooOld) return ShizukuStatus.NOT_RUNNING

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        return if (granted) ShizukuStatus.GRANTED else ShizukuStatus.NOT_GRANTED
    }

    fun requestPermission(requestCode: Int) {
        runCatching { Shizuku.requestPermission(requestCode) }
    }

    fun addPermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        runCatching { Shizuku.addRequestPermissionResultListener(listener) }
    }

    fun removePermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
    }
}
