package com.example.kbuilder.core

/**
 * OnePlusOSS 官方开源内核（GitHub）。许可证 GPL-2.0 WITH Linux-syscall-note，
 * 版权归 OnePlus 与 Linux 内核贡献者。仓库与默认分支 2026-12 核对。
 *
 * vendorRepo 是配套的 modules_and_devicetree 仓库：一加内核树里的 kernel/oplus_* 等是
 * 指向 vendor/oplus/... 的符号链接，压缩包不含 vendor 内容，必须另下这个仓库补齐。
 */
data class OnePlusKernel(
    val id: String,
    val model: String,
    val android: String,
    val soc: String,
    val repo: String,
    val branch: String,
    val vendorRepo: String? = null,
    val vendorBranch: String? = null,
) {
    val url: String get() = "https://github.com/OnePlusOSS/$repo"
    val archiveUrl: String get() = "https://github.com/OnePlusOSS/$repo/archive/refs/heads/$branch.tar.gz"

    val vendorArchiveUrl: String?
        get() {
            val repo = vendorRepo ?: return null
            val branch = vendorBranch ?: return null
            return "https://github.com/OnePlusOSS/$repo/archive/refs/heads/$branch.tar.gz"
        }

    val label: String get() = "$model（$android）"
}

object OnePlusKernels {

    val all: List<OnePlusKernel> = listOf(
        OnePlusKernel("sm8850_oneplus_15", "一加 15", "Android 16", "SM8850", "android_kernel_oneplus_sm8850", "oneplus/sm8850_b_16.0.0_oneplus_15", "android_kernel_modules_and_devicetree_oneplus_sm8850", "oneplus/sm8850_b_16.0.0_oneplus_15"),
        OnePlusKernel("sm8750_oneplus_13", "一加 13", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13"),
        OnePlusKernel("sm8845_ace_6t", "一加 Ace 6T", "Android 16", "SM8845", "android_kernel_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_ace_6t", "android_kernel_modules_and_devicetree_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_ace_6t"),
        OnePlusKernel("sm8735_turbo_6", "一加 Turbo 6", "Android 16", "SM8735", "android_kernel_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_turbo_6", "android_kernel_modules_and_devicetree_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_turbo_6"),
        OnePlusKernel("sm8635_nord_5", "一加 Nord 5", "Android 16", "SM8635", "android_kernel_oneplus_sm8635", "oneplus/sm8635_b_16.0.0_nord_5", "android_kernel_modules_and_devicetree_oneplus_sm8635", "oneplus/sm8635_b_16.0.0_nord_5"),
        OnePlusKernel("sm7635_turbo_6v", "一加 Turbo 6V", "Android 16", "SM7635", "android_kernel_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_turbo_6v", "android_kernel_modules_and_devicetree_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_turbo_6v"),
        OnePlusKernel("mt6993_ace_6_ultra", "一加 Ace 6 Ultra", "Android 16", "MT6993", "android_kernel_oneplus_mt6993", "oneplus/mt6993_b_16.0_ace_6_ultra", "android_kernel_modules_and_devicetree_oneplus_mt6993", "oneplus/mt6993_b_16.0_ace_6_ultra"),
        OnePlusKernel("mt6878_pad_go_2", "一加 Pad Go 2", "Android 16", "MT6878", "android_kernel_oneplus_mt6878", "oneplus/mt6878_b_16.0.0_pad_go_2", "android_kernel_modules_and_devicetree_oneplus_mt6878", "oneplus/mt6878_b_16.0.0_pad_go_2"),
        OnePlusKernel("mt6835_n6", "一加 N6", "Android 16", "MT6835", "android_kernel_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6", "android_kernel_modules_and_devicetree_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6"),
        OnePlusKernel("sm8650_oneplus_12", "一加 12", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus12", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus12"),
        OnePlusKernel("sm8550_oneplus_11", "一加 11", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus11"),
        OnePlusKernel("sm8450_oneplus_10_pro", "一加 10 Pro", "Android 15", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_v_15.0.0_oneplus_10_pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_v_15.0.0_oneplus_10_pro"),
        OnePlusKernel("mt6991_ace5_ultra", "一加 Ace 5 Ultra", "Android 15", "MT6991", "android_kernel_oneplus_mt6991", "oneplus/mt6991_v_15.0.2_ace5_ultra", "android_kernel_modules_and_devicetree_oneplus_mt6991", "oneplus/mt6991_v_15.0.2_ace5_ultra"),
        OnePlusKernel("mt6989_ace5_race", "一加 Ace 5 Race", "Android 15", "MT6989", "android_kernel_oneplus_mt6989", "oneplus/mt6989_v_15.0.2_ace5_race", "android_kernel_modules_and_devicetree_oneplus_mt6989", "oneplus/mt6989_v_15.0.2_ace5_race"),
        OnePlusKernel("mt6897_nord_ce5", "一加 Nord CE5", "Android 15", "MT6897", "android_kernel_oneplus_mt6897", "oneplus/mt6897_v_15.0.2_nord_ce5", "android_kernel_modules_and_devicetree_oneplus_mt6897", "oneplus/mt6897_v_15.0.2_nord_ce5"),
        OnePlusKernel("sm7550_nord_ce4", "一加 Nord CE4", "Android 14", "SM7550", "android_kernel_oneplus_sm7550", "oneplus/sm7550_u_14.0.1_oneplus_nord_ce4", "android_kernel_modules_and_devicetree_oneplus_sm7550", "oneplus/sm7550_u_14.0.1_oneplus_nord_ce4"),
        OnePlusKernel("sm6375_nord_ce4_lite", "一加 Nord CE4 Lite", "Android 14", "SM6375", "android_kernel_oneplus_sm6375", "oneplus/sm6375_u_14.0.1_nord_ce4_lite_5g", "android_kernel_modules_and_devicetree_oneplus_sm6375", "oneplus/sm6375_r_12.0.1_oneplus_nord_n20_5g"),
        OnePlusKernel("sm7675_ace3v", "一加 Ace 3V", "Android 14", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_u_14.0.1_oneplus_ace3v", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_u_14.0.1_oneplus_ace3v"),
        OnePlusKernel("sm7325_nord_ce3", "一加 Nord CE3", "Android 13.1", "SM7325", "android_kernel_oneplus_sm7325", "oneplus/sm7325_t_13.1.1_nordce3", "android_kernel_modules_and_devicetree_oneplus_sm7325", "oneplus/sm7325_t_13.1.1_nordce3"),
        OnePlusKernel("mt6789_pad_go", "一加 Pad Go", "Android 13.2", "MT6789", "android_kernel_oneplus_mt6789", "oneplus/mt6789_t_13.2.0_onepluspad_go", null, null),
        OnePlusKernel("sm8475_oneplus_10t", "一加 10T", "Android 12.1", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_s_12.1_oneplus_10t_5g", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_s_12.1_oneplus_10t_5g"),
        OnePlusKernel("mt6833_nord_n300", "一加 Nord N300", "Android 12.1", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_s_12.1_oneplus_n300", null, null),
        OnePlusKernel("sm8350_9_series", "一加 9 / 9 Pro", "Android 11", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/SM8350_R_11.0", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_s_12.1_op9"),
        OnePlusKernel("sm4350_nord_n200", "一加 Nord N200", "Android 11", "SM4350", "android_kernel_oneplus_sm4350", "oneplus/SM4350_R_11.0", "android_kernel_modules_and_devicetree_oneplus_sm4350", "oneplus/sm4350_s_12.1_n200"),
        OnePlusKernel("sm7225_nord_n200_5g", "一加 Nord N200 5G", "Android 11", "SM7225", "android_kernel_oneplus_sm7225", "oneplus/SM7225_R_11.0", "android_kernel_modules_and_devicetree_oneplus_sm7225", "oneplus/sm7225_s_12.1_ebba"),
        OnePlusKernel("mt6877_nord_2", "一加 Nord 2", "Android 11", "MT6877", "android_kernel_oneplus_mt6877", "oneplus/mt6877_r_11.0", null, null),
        OnePlusKernel("mt6893_nord_2", "一加 Nord 2（MT6893）", "Android 11", "MT6893", "android_kernel_oneplus_mt6893", "oneplus/MT6893_R_11.0", null, null),
        OnePlusKernel("sm8250_8_series", "一加 8 / 8 Pro", "Android 10", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/SM8250_Q_10.0", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op9r"),
        OnePlusKernel("sm7250_nord", "一加 Nord", "Android 10", "SM7250", "android_kernel_oneplus_sm7250", "oneplus/SM7250_Q_10.0", "android_kernel_modules_and_devicetree_oneplus_sm7250", "oneplus/sm7250_s_12.1_oneplus_nord"),
        OnePlusKernel("sm6350_nord_n10", "一加 Nord N10 5G", "Android 10", "SM6350", "android_kernel_oneplus_sm6350", "oneplus/SM6350_Q_10.0", null, null),
        OnePlusKernel("sm4250_nord_n100", "一加 Nord N100", "Android 10", "SM4250", "android_kernel_oneplus_sm4250", "oneplus/SM4250_Q_10.0", null, null),
        OnePlusKernel("sm8150_7_series", "一加 7 / 7 Pro", "Android 9", "SM8150", "android_kernel_oneplus_sm8150", "oneplus/SM8150_P_9.0", "android_kernel_modules_and_devicetree_oneplus_sm8150", "oneplus/sm8150_s_12.1_op7pro"),
    )

    fun find(id: String?): OnePlusKernel? = all.firstOrNull { it.id == id }

    fun search(query: String): List<OnePlusKernel> {
        val q = query.trim()
        if (q.isEmpty()) return all
        return all.filter {
            it.model.contains(q, ignoreCase = true) ||
                it.soc.contains(q, ignoreCase = true) ||
                it.android.contains(q, ignoreCase = true) ||
                it.repo.contains(q, ignoreCase = true)
        }
    }
}
