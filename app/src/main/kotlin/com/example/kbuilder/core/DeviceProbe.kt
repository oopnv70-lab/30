package com.example.kbuilder.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File
import java.util.concurrent.TimeUnit

data class DeviceSnapshot(
    val model: String,
    val manufacturer: String,
    val soc: String,
    val abi: String,
    val androidRelease: String,
    val sdkInt: Int,
    val hasRoot: Boolean = false,
    val rootMethod: String? = null,
)

object DeviceProbe {

    /** 设备总内存（字节）；取不到时返回 0。 */
    fun totalRamBytes(context: Context): Long {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return 0L
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return info.totalMem
    }

    fun snapshot(): DeviceSnapshot = DeviceSnapshot(
        model = Build.MODEL ?: "unknown",
        manufacturer = Build.MANUFACTURER ?: "unknown",
        soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        },
        abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
        androidRelease = Build.VERSION.RELEASE ?: "unknown",
        sdkInt = Build.VERSION.SDK_INT,
    )

    /** 返回检测到的 root 实现路径，没有可用 root 时返回 null。 */
    fun detectRoot(): String? {
        val known = listOf(
            "/data/adb/ksu/bin/ksu",
            "/data/adb/magisk/magisk",
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
        ).firstOrNull { File(it).exists() }

        return if (canUseSu()) known ?: "su" else null
    }

    private fun canUseSu(): Boolean = try {
        val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
        // 首次调用会触发 Magisk/KernelSU 的授权弹窗，3 秒不够用户点完，误判成无 root
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            false
        } else {
            val output = process.inputStream.bufferedReader().readText()
            process.exitValue() == 0 && output.contains("uid=0")
        }
    } catch (e: Exception) {
        false
    }
}
