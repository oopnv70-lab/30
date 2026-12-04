package com.example.kbuilder.core

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_RUNNING,
    NOT_GRANTED,
    GRANTED,
}

/**
 * Shizuku 提供 adb shell 级别的权限：能读写 /data/local/tmp、执行 shell 命令，
 * 但拿不到 chroot 需要的 root。所以它适合作为「无 root 时的特权通道」。
 *
 * 状态检测不依赖 Shizuku 的包名：binder 通了就说明某个兼容实现（官方或任意第三方分支版）
 * 正在运行。写死包名会让换壳版本全部被误判为「未安装」。
 */
object ShizukuManager {

    fun status(): ShizukuStatus {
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

    /** 返回是否成功把授权请求交给 Shizuku；binder 不通或异常时返回 false。 */
    fun requestPermission(requestCode: Int): Boolean = runCatching {
        if (!Shizuku.pingBinder()) return false
        Shizuku.requestPermission(requestCode)
        true
    }.getOrDefault(false)

    fun addPermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        runCatching { Shizuku.addRequestPermissionResultListener(listener) }
    }

    fun removePermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
    }
}
