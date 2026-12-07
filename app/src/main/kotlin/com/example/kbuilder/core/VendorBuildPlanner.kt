package com.example.kbuilder.core

import android.content.Context
import android.os.StatFs

/**
 * 一加官方完整构建（kernel_manifest + repo sync + oplus_build_kernel.sh）的规划与资源预检。
 *
 * 该流程在手机容器内需要约 20GB 磁盘与 8GB 内存，远超常见机型；
 * 这里只生成可执行命令与检查结果，由用户决定是否在终端执行，不自动跑。
 */
object VendorBuildPlanner {

    data class Check(val ok: Boolean, val message: String)

    /** 完整构建前的资源检查：磁盘 ≥25GB、内存 ≥8GB。 */
    fun checkResources(context: Context): Check {
        val stat = StatFs(context.filesDir.absolutePath)
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val ramGb = DeviceProbe.totalRamBytes(context) / (1024.0 * 1024.0 * 1024.0)
        if (freeGb < 25.0) {
            return Check(false, "磁盘可用 %.1f GB，完整构建至少需要 25 GB".format(freeGb))
        }
        if (ramGb in 1.0..7.9) {
            return Check(false, "内存 %.1f GB，完整构建建议 8 GB 以上".format(ramGb))
        }
        return Check(true, "磁盘 %.1f GB / 内存 %.1f GB，满足完整构建要求".format(freeGb, ramGb))
    }

    /** 生成容器内执行的完整构建命令；无 manifest 的机型返回 null（只能走兼容 make）。 */
    fun script(kernel: OnePlusKernel, jobs: Int): String? {
        val branch = kernel.manifestBranch ?: return null
        val file = kernel.manifestFile ?: return null
        val soc = kernel.soc.lowercase()
        return listOf(
            "mkdir -p /root/op-kernel && cd /root/op-kernel",
            "curl -fsSL https://storage.googleapis.com/git-repo-downloads/repo > repo",
            "chmod +x repo",
            "./repo init -u https://github.com/OnePlusOSS/kernel_manifest -b $branch -m $file --depth=1",
            "./repo sync -c -j$jobs --no-tags --force-sync",
            "cd kernel_platform",
            "./oplus/build/oplus_build_kernel.sh $soc perf",
        ).joinToString("\n")
    }
}
