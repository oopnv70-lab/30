package com.example.kbuilder.core

/**
 * OnePlusOSS 官方开源内核（GitHub）。许可证 GPL-2.0 WITH Linux-syscall-note，
 * 版权归 OnePlus 与 Linux 内核贡献者。仓库与分支 2026-12 核对。
 *
 * vendorRepo 是配套的 modules_and_devicetree 仓库：一加内核树里的 kernel/oplus_* 等是
 * 指向 vendor/oplus/... 的符号链接，压缩包不含 vendor 内容，必须另下这个仓库补齐。
 *
 * manifestBranch / manifestFile 来自 OnePlusOSS/kernel_manifest：有值时可用官方完整构建
 * （repo init -b <manifestBranch> -m <manifestFile>，再走 oplus_build_kernel.sh 或 Bazel），
 * 产物保证模块/符号关系正确；没有 manifest 的机型（联发科等）只能走兼容 make 路径。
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
    val manifestBranch: String? = null,
    val manifestFile: String? = null,
) {
    val url: String get() = "https://github.com/OnePlusOSS/$repo"
    val archiveUrl: String get() = "https://github.com/OnePlusOSS/$repo/archive/refs/heads/$branch.tar.gz"

    val vendorArchiveUrl: String?
        get() {
            val repo = vendorRepo ?: return null
            val branch = vendorBranch ?: return null
            return "https://github.com/OnePlusOSS/$repo/archive/refs/heads/$branch.tar.gz"
        }

    /** 有 manifest 的机型可走官方完整构建，否则走兼容 make。 */
    val supportsFullBuild: Boolean
        get() = manifestBranch != null && manifestFile != null

    val label: String get() = "$model（$android）"
}

object OnePlusKernels {

    val all: List<OnePlusKernel> = listOf(
        OnePlusKernel("sm8450_oneplus_10_pro_16_0", "一加 10 Pro", "Android 16", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_b_16.0_oneplus_10_pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_b_16.0_oneplus_10_pro", "oneplus/sm8450", "oneplus_10_pro_b.xml"),
        OnePlusKernel("sm8550_oneplus_11_16_0_0", "一加 11", "Android 16", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_11", "oneplus/sm8550", "oneplus_11_b.xml"),
        OnePlusKernel("sm8475_oneplus_11r_16_0_0", "一加 11R", "Android 16", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_b_16.0.0_oneplus_11r", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_b_16.0.0_oneplus_11r", "oneplus/sm8475", "oneplus_11r_b.xml"),
        OnePlusKernel("sm8650_oneplus12_16_0_0", "一加 12", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_oneplus12", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_oneplus12", "oneplus/sm8650", "oneplus_12_b.xml"),
        OnePlusKernel("sm8550_oneplus_12r_16_0_0", "一加 12R", "Android 16", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_12r", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_12r", "oneplus/sm8550", "oneplus_12r_b.xml"),
        OnePlusKernel("sm8750_oneplus_13_16_0_0", "一加 13", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13", "oneplus/sm8750", "oneplus_13_b.xml"),
        OnePlusKernel("sm8650_oneplus_13r_16_0_0", "一加 13R", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_oneplus_13r", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_oneplus_13r", "oneplus/sm8650", "oneplus_13r_b.xml"),
        OnePlusKernel("sm8750_oneplus_13s_16_0_0", "一加 13S", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13s", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13s", "oneplus/sm8750", "oneplus_13s_b.xml"),
        OnePlusKernel("sm8750_oneplus_13t_16_0_0", "一加 13T", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13t", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_13t", "oneplus/sm8750", "oneplus_13t_b.xml"),
        OnePlusKernel("sm8850_oneplus_15_16_0_0", "一加 15", "Android 16", "SM8850", "android_kernel_oneplus_sm8850", "oneplus/sm8850_b_16.0.0_oneplus_15", "android_kernel_modules_and_devicetree_oneplus_sm8850", "oneplus/sm8850_b_16.0.0_oneplus_15", "oneplus/sm8850", "oneplus_15.xml"),
        OnePlusKernel("sm8845_oneplus_15r_16_0_0", "一加 15R", "Android 16", "SM8845", "android_kernel_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_oneplus_15r", "android_kernel_modules_and_devicetree_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_oneplus_15r", "oneplus/sm8845", "oneplus_15r.xml"),
        OnePlusKernel("sm8850_oneplus_15t_16_0", "一加 15T", "Android 16", "SM8850", "android_kernel_oneplus_sm8850", "oneplus/sm8850_b_16.0_oneplus_15t", "android_kernel_modules_and_devicetree_oneplus_sm8850", "oneplus/sm8850_b_16.0_oneplus_15t", "oneplus/sm8850", "oneplus_15t.xml"),
        OnePlusKernel("sm8475_ace_2_16_0_0", "一加 Ace 2", "Android 16", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_b_16.0.0_ace_2", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_b_16.0.0_ace_2", "oneplus/sm8475", "oneplus_ace2_b.xml"),
        OnePlusKernel("sm8550_ace_2_pro_16_0_0", "一加 Ace 2 Pro", "Android 16", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_ace_2_pro", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_ace_2_pro", "oneplus/sm8550", "oneplus_ace2_pro_b.xml"),
        OnePlusKernel("sm8550_ace_3_16_0_0", "一加 Ace 3", "Android 16", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_ace_3", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_ace_3", "oneplus/sm8550", "oneplus_ace3_b.xml"),
        OnePlusKernel("sm8650_ace_3_pro_16_0_0", "一加 Ace 3 Pro", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_ace_3_pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_ace_3_pro", "oneplus/sm8650", "oneplus_ace3_pro_b.xml"),
        OnePlusKernel("sm7675_ace_3v_16_0_0", "一加 Ace 3V", "Android 16", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_b_16.0.0_ace_3v", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_b_16.0.0_ace_3v", "oneplus/sm7675", "oneplus_ace_3v_b.xml"),
        OnePlusKernel("sm8650_ace_5_16_0_0", "一加 Ace 5", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_ace_5", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_ace_5", "oneplus/sm8650", "oneplus_ace5_b.xml"),
        OnePlusKernel("sm8750_oneplus_ace5_pro_16_0_0", "一加 Ace 5 Pro", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_ace5_pro", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_oneplus_ace5_pro", "oneplus/sm8750", "oneplus_ace5_pro_b.xml"),
        OnePlusKernel("mt6989_ace5_race_16_0_0", "一加 Ace 5 Race", "Android 16", "MT6989", "android_kernel_oneplus_mt6989", "oneplus/mt6989_b_16.0.0_ace5_race", "android_kernel_modules_and_devicetree_oneplus_mt6989", "oneplus/mt6989_b_16.0.0_ace5_race", null, null),
        OnePlusKernel("mt6991_oneplus_ace5_ultra_16_0_0", "一加 Ace 5 Ultra", "Android 16", "MT6991", "android_kernel_oneplus_mt6991", "oneplus/mt6991_b_16.0.0_oneplus_ace5_ultra", "android_kernel_modules_and_devicetree_oneplus_mt6991", "oneplus/mt6991_b_16.0.0_oneplus_ace5_ultra", null, null),
        OnePlusKernel("sm8750_ace_6_16_0_0", "一加 Ace 6", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_ace_6", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_ace_6", "oneplus/sm8750", "oneplus_ace_6.xml"),
        OnePlusKernel("mt6993_ace_6_ultra_16_0", "一加 Ace 6 Ultra", "Android 16", "MT6993", "android_kernel_oneplus_mt6993", "oneplus/mt6993_b_16.0_ace_6_ultra", "android_kernel_modules_and_devicetree_oneplus_mt6993", "oneplus/mt6993_b_16.0_ace_6_ultra", null, null),
        OnePlusKernel("sm8845_ace_6t_16_0_0", "一加 Ace 6T", "Android 16", "SM8845", "android_kernel_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_ace_6t", "android_kernel_modules_and_devicetree_oneplus_sm8845", "oneplus/sm8845_b_16.0.0_ace_6t", "oneplus/sm8845", "oneplus_ace_6t.xml"),
        OnePlusKernel("mt6835_n6_16_0", "一加 N6", "Android 16", "MT6835", "android_kernel_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6", "android_kernel_modules_and_devicetree_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6", null, null),
        OnePlusKernel("mt6835_n6x_16_0", "一加 N6X", "Android 16", "MT6835", "android_kernel_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6x", "android_kernel_modules_and_devicetree_oneplus_mt6835", "oneplus/mt6835_b_16.0_n6x", null, null),
        OnePlusKernel("sm7675_nord_4_16_0_0", "一加 Nord 4", "Android 16", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_b_16.0.0_nord_4", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_b_16.0.0_nord_4", "oneplus/sm7675", "oneplus_nord_4_b.xml"),
        OnePlusKernel("sm8635_nord_5_16_0_0", "一加 Nord 5", "Android 16", "SM8635", "android_kernel_oneplus_sm8635", "oneplus/sm8635_b_16.0.0_nord_5", "android_kernel_modules_and_devicetree_oneplus_sm8635", "oneplus/sm8635_b_16.0.0_nord_5", "oneplus/sm8635", "oneplus_nord_5_b.xml"),
        OnePlusKernel("sm8735_nord_6_16_0_0", "一加 Nord 6", "Android 16", "SM8735", "android_kernel_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_nord_6", "android_kernel_modules_and_devicetree_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_nord_6", "oneplus/sm8735", "oneplus_nord_6.xml"),
        OnePlusKernel("sm7550_nord_ce4_16_0_0", "一加 Nord CE4", "Android 16", "SM7550", "android_kernel_oneplus_sm7550", "oneplus/sm7550_b_16.0.0_nord_ce4", "android_kernel_modules_and_devicetree_oneplus_sm7550", "oneplus/sm7550_b_16.0.0_nord_ce4", "oneplus/sm7550", "oneplus_nord_ce4_b.xml"),
        OnePlusKernel("sm6375_nord_ce4_lite_5g_16_0_0", "一加 Nord CE4 Lite", "Android 16", "SM6375", "android_kernel_oneplus_sm6375", "oneplus/sm6375_b_16.0.0_nord_ce4_lite_5g", "android_kernel_modules_and_devicetree_oneplus_sm6375", "oneplus/sm6375_b_16.0.0_nord_ce4_lite_5g", "oneplus/sm6375", "oneplus_nord_ce4_lite_5g_b.xml"),
        OnePlusKernel("mt6897_nord_ce5_16_0_0", "一加 Nord CE5", "Android 16", "MT6897", "android_kernel_oneplus_mt6897", "oneplus/mt6897_b_16.0.0_nord_ce5", "android_kernel_modules_and_devicetree_oneplus_mt6897", "oneplus/mt6897_b_16.0.0_nord_ce5", null, null),
        OnePlusKernel("sm7635_nord_ce6_16_0_0", "一加 Nord CE6", "Android 16", "SM7635", "android_kernel_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_nord_ce6", "android_kernel_modules_and_devicetree_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_nord_ce6", "oneplus/sm7635", "oneplus_nord_ce6.xml"),
        OnePlusKernel("mt6878_nord_ce6_lite_16_0", "一加 Nord CE6 Lite", "Android 16", "MT6878", "android_kernel_oneplus_mt6878", "oneplus/mt6878_b_16.0_nord_ce6_lite", "android_kernel_modules_and_devicetree_oneplus_mt6878", "oneplus/mt6878_b_16.0_nord_ce6_lite", null, null),
        OnePlusKernel("sm8550_oneplus_open_16_0_0", "一加 Open", "Android 16", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_open", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_b_16.0.0_oneplus_open", "oneplus/sm8550", "oneplus_open_b.xml"),
        OnePlusKernel("mt6897_oneplus_pad_16_0_0", "一加 Pad", "Android 16", "MT6897", "android_kernel_oneplus_mt6897", "oneplus/mt6897_b_16.0.0_oneplus_pad", "android_kernel_modules_and_devicetree_oneplus_mt6897", "oneplus/mt6897_b_16.0.0_oneplus_pad", null, null),
        OnePlusKernel("sm8650_pad2_16_0_0", "一加 Pad 2", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_pad2", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_pad2", "oneplus/sm8650", "oneplus_pad2_b.xml"),
        OnePlusKernel("mt6991_pad_2_16_0_0", "一加 Pad 2", "Android 16", "MT6991", "android_kernel_oneplus_mt6991", "oneplus/mt6991_b_16.0.0_pad_2", "android_kernel_modules_and_devicetree_oneplus_mt6991", "oneplus/mt6991_b_16.0.0_pad_2", null, null),
        OnePlusKernel("sm8750_pad_2_pro_16_0_0", "一加 Pad 2 Pro", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_pad_2_pro", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_pad_2_pro", "oneplus/sm8750", "oneplus_pad_2_pro_b.xml"),
        OnePlusKernel("sm8750_pad_3_16_0_0", "一加 Pad 3", "Android 16", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_pad_3", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_b_16.0.0_pad_3", "oneplus/sm8750", "oneplus_pad_3_b.xml"),
        OnePlusKernel("sm8850_pad_3_pro_16_0", "一加 Pad 3 Pro", "Android 16", "SM8850", "android_kernel_oneplus_sm8850", "oneplus/sm8850_b_16.0_pad_3_pro", "android_kernel_modules_and_devicetree_oneplus_sm8850", "oneplus/sm8850_b_16.0_pad_3_pro", "oneplus/sm8850", "oneplus_pad_3_pro.xml"),
        OnePlusKernel("sm8850_pad_4_16_0", "一加 Pad 4", "Android 16", "SM8850", "android_kernel_oneplus_sm8850", "oneplus/sm8850_b_16.0_pad_4", "android_kernel_modules_and_devicetree_oneplus_sm8850", "oneplus/sm8850_b_16.0_pad_4", "oneplus/sm8850", "oneplus_pad_4.xml"),
        OnePlusKernel("mt6878_pad_go_2_16_0_0", "一加 Pad Go 2", "Android 16", "MT6878", "android_kernel_oneplus_mt6878", "oneplus/mt6878_b_16.0.0_pad_go_2", "android_kernel_modules_and_devicetree_oneplus_mt6878", "oneplus/mt6878_b_16.0.0_pad_go_2", null, null),
        OnePlusKernel("mt6789_pad_lite_16_0", "一加 Pad Lite", "Android 16", "MT6789", "android_kernel_oneplus_mt6789", "oneplus/mt6789_b_16.0_pad_lite", null, null, null, null),
        OnePlusKernel("sm8650_pad_pro_16_0_0", "一加 Pad Pro", "Android 16", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_pad_pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_b_16.0.0_pad_pro", "oneplus/sm8650", "oneplus_pad_pro_b.xml"),
        OnePlusKernel("sm8735_turbo_6_16_0_0", "一加 Turbo 6", "Android 16", "SM8735", "android_kernel_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_turbo_6", "android_kernel_modules_and_devicetree_oneplus_sm8735", "oneplus/sm8735_b_16.0.0_turbo_6", "oneplus/sm8735", "oneplus_turbo_6.xml"),
        OnePlusKernel("sm7635_turbo_6v_16_0_0", "一加 Turbo 6V", "Android 16", "SM7635", "android_kernel_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_turbo_6v", "android_kernel_modules_and_devicetree_oneplus_sm7635", "oneplus/sm7635_b_16.0.0_turbo_6v", "oneplus/sm7635", "oneplus_turbo_6v.xml"),
        OnePlusKernel("mt6878_turbo_6x_16_0", "一加 Turbo 6X", "Android 16", "MT6878", "android_kernel_oneplus_mt6878", "oneplus/mt6878_b_16.0_turbo_6x", "android_kernel_modules_and_devicetree_oneplus_mt6878", "oneplus/mt6878_b_16.0_turbo_6x", null, null),
        OnePlusKernel("sm8450_oneplus_10_pro_15_0_0", "一加 10 Pro", "Android 15", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_v_15.0.0_oneplus_10_pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_v_15.0.0_oneplus_10_pro", "oneplus/sm8450", "oneplus_10_pro_v.xml"),
        OnePlusKernel("sm8475_oneplus_10t_15_0_0", "一加 10T", "Android 15", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_10t", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_10t", "oneplus/sm8475", "oneplus_10t_v.xml"),
        OnePlusKernel("sm8550_oneplus11_15_0_0", "一加 11", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus11", "oneplus/sm8550", "oneplus_11_v.xml"),
        OnePlusKernel("sm8475_oneplus_11r_15_0_0", "一加 11R", "Android 15", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_11r", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_11r", "oneplus/sm8475", "oneplus_11r_v.xml"),
        OnePlusKernel("sm8650_oneplus12_15_0_0", "一加 12", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus12", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus12", "oneplus/sm8650", "oneplus_12_v.xml"),
        OnePlusKernel("sm8550_oneplus_12r_15_0_0", "一加 12R", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus_12r", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus_12r", "oneplus/sm8550", "oneplus_12r_v.xml"),
        OnePlusKernel("sm8750_oneplus_13_15_0_0", "一加 13", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_13", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_13", "oneplus/sm8750", "oneplus_13.xml"),
        OnePlusKernel("sm8650_oneplus_13r_15_0_0", "一加 13R", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus_13r", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus_13r", "oneplus/sm8650", "oneplus_13r.xml"),
        OnePlusKernel("sm8750_oneplus_13s_15_0_2", "一加 13S", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.2_oneplus_13s", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.2_oneplus_13s", "oneplus/sm8750", "oneplus_13s.xml"),
        OnePlusKernel("sm8750_oneplus_13t_15_0_2", "一加 13T", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.2_oneplus_13t", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.2_oneplus_13t", "oneplus/sm8750", "oneplus_13t.xml"),
        OnePlusKernel("sm8750_oneplus_13_global_15_0_0", "一加 13（国际版）", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_13_global", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_13_global", "oneplus/sm8750", "oneplus_13_global.xml"),
        OnePlusKernel("sm8475_ace_2_15_0_0", "一加 Ace 2", "Android 15", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_ace_2", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_ace_2", "oneplus/sm8475", "oneplus_ace2_v.xml"),
        OnePlusKernel("sm8550_ace_2_pro_15_0_0", "一加 Ace 2 Pro", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_ace_2_pro", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_ace_2_pro", "oneplus/sm8550", "oneplus_ace2_pro_v.xml"),
        OnePlusKernel("sm8550_ace_3_15_0_0", "一加 Ace 3", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_ace_3", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_ace_3", "oneplus/sm8550", "oneplus_ace3_v.xml"),
        OnePlusKernel("sm8650_ace_3_pro_15_0_0", "一加 Ace 3 Pro", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_ace_3_pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_ace_3_pro", "oneplus/sm8650", "oneplus_ace3_pro_v.xml"),
        OnePlusKernel("sm7675_ace_3v_15_0_0", "一加 Ace 3V", "Android 15", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_v_15.0.0_ace_3v", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_v_15.0.0_ace_3v", "oneplus/sm7675", "oneplus_ace_3v_v.xml"),
        OnePlusKernel("sm8650_oneplus_ace5_15_0_0", "一加 Ace 5", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus_ace5", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_oneplus_ace5", "oneplus/sm8650", "oneplus_ace5.xml"),
        OnePlusKernel("sm8750_oneplus_ace5_pro_15_0_0", "一加 Ace 5 Pro", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_ace5_pro", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.0_oneplus_ace5_pro", "oneplus/sm8750", "oneplus_ace5_pro.xml"),
        OnePlusKernel("mt6989_ace5_race_15_0_2", "一加 Ace 5 Race", "Android 15", "MT6989", "android_kernel_oneplus_mt6989", "oneplus/mt6989_v_15.0.2_ace5_race", "android_kernel_modules_and_devicetree_oneplus_mt6989", "oneplus/mt6989_v_15.0.2_ace5_race", null, null),
        OnePlusKernel("mt6991_ace5_ultra_15_0_2", "一加 Ace 5 Ultra", "Android 15", "MT6991", "android_kernel_oneplus_mt6991", "oneplus/mt6991_v_15.0.2_ace5_ultra", "android_kernel_modules_and_devicetree_oneplus_mt6991", "oneplus/mt6991_v_15.0.2_ace5_ultra", null, null),
        OnePlusKernel("sm8475_ace_pro_15_0_0", "一加 Ace Pro", "Android 15", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_ace_pro", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_ace_pro", "oneplus/sm8475", "oneplus_ace_pro_v.xml"),
        OnePlusKernel("sm8475_oneplus_ace_pro_15_0_0", "一加 Ace Pro", "Android 15", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_ace_pro", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_v_15.0.0_oneplus_ace_pro", "oneplus/sm8475", "oneplus_ace_pro_v.xml"),
        OnePlusKernel("sm7675_nord_4_15_0_0", "一加 Nord 4", "Android 15", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_v_15.0.0_nord_4", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_v_15.0.0_nord_4", "oneplus/sm7675", "oneplus_nord_4_v.xml"),
        OnePlusKernel("sm8635_nord5_15_0_2", "一加 Nord 5", "Android 15", "SM8635", "android_kernel_oneplus_sm8635", "oneplus/sm8635_v_15.0.2_nord5", "android_kernel_modules_and_devicetree_oneplus_sm8635", "oneplus/sm8635_v_15.0.2_nord5", "oneplus/sm8635", "oneplus_nord_5.xml"),
        OnePlusKernel("sm7325_nord_ce3_15_0_0", "一加 Nord CE3", "Android 15", "SM7325", "android_kernel_oneplus_sm7325", "oneplus/sm7325_v_15.0.0_nord_ce3", "android_kernel_modules_and_devicetree_oneplus_sm7325", "oneplus/sm7325_v_15.0.0_nord_ce3", null, null),
        OnePlusKernel("sm6375_nord_ce3_lite_5g_15_0_0", "一加 Nord CE3 Lite", "Android 15", "SM6375", "android_kernel_oneplus_sm6375", "oneplus/sm6375_v_15.0.0_nord_ce3_lite_5g", "android_kernel_modules_and_devicetree_oneplus_sm6375", "oneplus/sm6375_v_15.0.0_nord_ce3_lite_5g", "oneplus/sm6375", null),
        OnePlusKernel("sm7550_nord_ce4_15_0_0", "一加 Nord CE4", "Android 15", "SM7550", "android_kernel_oneplus_sm7550", "oneplus/sm7550_v_15.0.0_nord_ce4", "android_kernel_modules_and_devicetree_oneplus_sm7550", "oneplus/sm7550_v_15.0.0_nord_ce4", "oneplus/sm7550", "oneplus_nord_ce4_v.xml"),
        OnePlusKernel("sm6375_nord_ce4_lite_5g_15_0_0", "一加 Nord CE4 Lite", "Android 15", "SM6375", "android_kernel_oneplus_sm6375", "oneplus/sm6375_v_15.0.0_nord_ce4_lite_5g", "android_kernel_modules_and_devicetree_oneplus_sm6375", "oneplus/sm6375_v_15.0.0_nord_ce4_lite_5g", "oneplus/sm6375", "oneplus_nord_ce4_lite_5g_v.xml"),
        OnePlusKernel("mt6897_nord_ce5_15_0_2", "一加 Nord CE5", "Android 15", "MT6897", "android_kernel_oneplus_mt6897", "oneplus/mt6897_v_15.0.2_nord_ce5", "android_kernel_modules_and_devicetree_oneplus_mt6897", "oneplus/mt6897_v_15.0.2_nord_ce5", null, null),
        OnePlusKernel("mt6833_nord_n30_se_5g_15_0_0", "一加 Nord N30 SE", "Android 15", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_v_15.0.0_nord_n30_se_5g", null, null, null, null),
        OnePlusKernel("sm8550_oneplus_open_15_0_0", "一加 Open", "Android 15", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus_open", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_v_15.0.0_oneplus_open", "oneplus/sm8550", "oneplus_open_v.xml"),
        OnePlusKernel("mt6897_oneplus_pad_15_0_0", "一加 Pad", "Android 15", "MT6897", "android_kernel_oneplus_mt6897", "oneplus/mt6897_v_15.0.0_oneplus_pad", "android_kernel_modules_and_devicetree_oneplus_mt6897", "oneplus/mt6897_v_15.0.0_oneplus_pad", null, null),
        OnePlusKernel("sm8650_pad2_15_0_0", "一加 Pad 2", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_pad2", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_pad2", "oneplus/sm8650", "oneplus_pad2_v.xml"),
        OnePlusKernel("sm8750_pad_2_pro_15_0_1", "一加 Pad 2 Pro", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.1_pad_2_pro", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.1_pad_2_pro", "oneplus/sm8750", "oneplus_pad_2_pro.xml"),
        OnePlusKernel("sm8750_pad_3_15_0_1", "一加 Pad 3", "Android 15", "SM8750", "android_kernel_oneplus_sm8750", "oneplus/sm8750_v_15.0.1_pad_3", "android_kernel_modules_and_devicetree_oneplus_sm8750", "oneplus/sm8750_v_15.0.1_pad_3", "oneplus/sm8750", "oneplus_pad_3.xml"),
        OnePlusKernel("mt6789_pad_lite_15_0_1", "一加 Pad Lite", "Android 15", "MT6789", "android_kernel_oneplus_mt6789", "oneplus/mt6789_v_15.0.1_pad_lite", null, null, null, null),
        OnePlusKernel("sm8650_pad_pro_15_0_0", "一加 Pad Pro", "Android 15", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_pad_pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_v_15.0.0_pad_pro", "oneplus/sm8650", "oneplus_pad_pro_v.xml"),
        OnePlusKernel("sm8650_oneplus_ace3pro_14_1_0", "一加 Ace 3 Pro", "Android 14", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_oneplus_ace3pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_oneplus_ace3pro", "oneplus/sm8650", "oneplus_ace3_pro.xml"),
        OnePlusKernel("sm7675_oneplus_nord4_14_1_0", "一加 Nord 4", "Android 14", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_u_14.1.0_oneplus_nord4", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_u_14.1.0_oneplus_nord4", "oneplus/sm7675", "oneplus_nord_4_b.xml"),
        OnePlusKernel("sm8650_onepluspad2_14_1_0", "一加 Pad 2", "Android 14", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_onepluspad2", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_onepluspad2", "oneplus/sm8650", "oneplus_pad2_b.xml"),
        OnePlusKernel("sm8650_onepluspad_pro_14_1_0", "一加 Pad Pro", "Android 14", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_onepluspad_pro", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_u_14.1.0_onepluspad_pro", "oneplus/sm8650", "oneplus_pad_pro.xml"),
        OnePlusKernel("sm8550_oneplus11_14_0_0", "一加 11", "Android 14", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus11", "oneplus/sm8550", "oneplus_11_u.xml"),
        OnePlusKernel("sm8475_oneplus_11r_5g_14_0_0", "一加 11R", "Android 14", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_11r_5g", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_11r_5g", "oneplus/sm8475", null),
        OnePlusKernel("sm8650_oneplus12_14_0_0", "一加 12", "Android 14", "SM8650", "android_kernel_oneplus_sm8650", "oneplus/sm8650_u_14.0.0_oneplus12", "android_kernel_modules_and_devicetree_oneplus_sm8650", "oneplus/sm8650_u_14.0.0_oneplus12", "oneplus/sm8650", "oneplus_12_u.xml"),
        OnePlusKernel("sm8550_oneplus_12r_14_0_0", "一加 12R", "Android 14", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus_12r", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus_12r", "oneplus/sm8550", "oneplus_12r_b.xml"),
        OnePlusKernel("sm8250_op8t_14_0_0", "一加 8T", "Android 14", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_u_14.0.0_op8t", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_u_14.0.0_op8t", null, null),
        OnePlusKernel("sm8350_oneplus9_14_0_0", "一加 9", "Android 14", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_u_14.0.0_oneplus9", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_u_14.0.0_oneplus9", null, null),
        OnePlusKernel("sm8250_op9r_14_0_0", "一加 9R", "Android 14", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_u_14.0.0_op9r", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_u_14.0.0_op9r", null, null),
        OnePlusKernel("sm8350_oneplus9rt_14_0_0", "一加 9RT", "Android 14", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_u_14.0.0_oneplus9rt", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_u_14.0.0_oneplus9rt", null, null),
        OnePlusKernel("sm8475_oneplus_ace_2_14_0_0", "一加 Ace 2", "Android 14", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_ace_2", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_ace_2", "oneplus/sm8475", "oneplus_ace2_b.xml"),
        OnePlusKernel("sm8550_oneplus_ace2pro_14_0_0", "一加 Ace 2 Pro", "Android 14", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus_ace2pro", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_oneplus_ace2pro", "oneplus/sm8550", "oneplus_ace2_pro_b.xml"),
        OnePlusKernel("sm8550_ace3_14_0_0", "一加 Ace 3", "Android 14", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_ace3", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_u_14.0.0_ace3", "oneplus/sm8550", "oneplus_ace3_b.xml"),
        OnePlusKernel("sm7675_oneplus_ace3v_14_0_1", "一加 Ace 3V", "Android 14", "SM7675", "android_kernel_oneplus_sm7675", "oneplus/sm7675_u_14.0.1_oneplus_ace3v", "android_kernel_modules_and_devicetree_oneplus_sm7675", "oneplus/sm7675_u_14.0.1_oneplus_ace3v", "oneplus/sm7675", "oneplus_ace_3v_b.xml"),
        OnePlusKernel("sm8475_oneplus_ace_pro_14_0_0", "一加 Ace Pro", "Android 14", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_ace_pro", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_u_14.0.0_oneplus_ace_pro", "oneplus/sm8475", "oneplus_ace_pro_v.xml"),
        OnePlusKernel("sm7325_nordce3_14_0_0", "一加 Nord CE3", "Android 14", "SM7325", "android_kernel_oneplus_sm7325", "oneplus/sm7325_u_14.0.0_nordce3", "android_kernel_modules_and_devicetree_oneplus_sm7325", "oneplus/sm7325_u_14.0.0_nordce3", null, null),
        OnePlusKernel("sm7550_oneplus_nord_ce4_14_0_1", "一加 Nord CE4", "Android 14", "SM7550", "android_kernel_oneplus_sm7550", "oneplus/sm7550_u_14.0.1_oneplus_nord_ce4", "android_kernel_modules_and_devicetree_oneplus_sm7550", "oneplus/sm7550_u_14.0.1_oneplus_nord_ce4", "oneplus/sm7550", "oneplus_nord_ce4_b.xml"),
        OnePlusKernel("sm6375_nord_ce4_lite_5g_14_0_1", "一加 Nord CE4 Lite", "Android 14", "SM6375", "android_kernel_oneplus_sm6375", "oneplus/sm6375_u_14.0.1_nord_ce4_lite_5g", "android_kernel_modules_and_devicetree_oneplus_sm6375", "oneplus/sm6375_u_14.0.1_nord_ce4_lite_5g", "oneplus/sm6375", "oneplus_nord_ce4_lite_5g_b.xml"),
        OnePlusKernel("mt6833_nord_n30_se_5g_14_0_0", "一加 Nord N30 SE", "Android 14", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_u_14.0.0_nord_n30_se_5g", null, null, null, null),
        OnePlusKernel("sm8450_oneplus_10pro_14_0_0", "一加 Oneplus 10pro", "Android 14", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_u_14.0.0_oneplus_10pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_u_14.0.0_oneplus_10pro", "oneplus/sm8450", "oneplus_10_pro_u.xml"),
        OnePlusKernel("sm8550_oneplus_open_14_0", "一加 Open", "Android 14", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_u_14.0_oneplus_open", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_u_14.0_oneplus_open", "oneplus/sm8550", "oneplus_open_b.xml"),
        OnePlusKernel("mt6789_onepluspad_go_14_0_0", "一加 Pad Go", "Android 14", "MT6789", "android_kernel_oneplus_mt6789", "oneplus/mt6789_u_14.0.0_onepluspad_go", null, null, null, null),
        OnePlusKernel("sm8550_open_13_2", "一加 Open", "Android 13.1", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_t_13.2_open", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_t_13.2_open", "oneplus/sm8550", "oneplus_open_b.xml"),
        OnePlusKernel("mt6789_onepluspad_go_13_2_0", "一加 Pad Go", "Android 13.1", "MT6789", "android_kernel_oneplus_mt6789", "oneplus/mt6789_t_13.2.0_onepluspad_go", null, null, null, null),
        OnePlusKernel("sm8450_10pro_13_1_0", "一加 10 Pro", "Android 13.1", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_t_13.1.0_10pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_t_13.1.0_10pro", "oneplus/sm8450", "oneplus_10_pro_b.xml"),
        OnePlusKernel("sm8550_oneplus11_13_1_0", "一加 11", "Android 13.1", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_t_13.1.0_oneplus11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_t_13.1.0_oneplus11", "oneplus/sm8550", "oneplus_11_t.xml"),
        OnePlusKernel("sm8475_11r_5g_13_1_0", "一加 11R", "Android 13.1", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_t_13.1.0_11r_5g", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_t_13.1.0_11r_5g", "oneplus/sm8475", null),
        OnePlusKernel("sm8250_op8_13_1", "一加 8", "Android 13.1", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_t_13.1_op8", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.1_op8", null, null),
        OnePlusKernel("sm8350_oneplus9_13_1_0", "一加 9", "Android 13.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_t_13.1.0_oneplus9", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_t_13.1.0_oneplus9", null, null),
        OnePlusKernel("sm8250_op9r_13_1", "一加 9R", "Android 13.1", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_t_13.1_op9r", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.1_op9r", null, null),
        OnePlusKernel("sm8350_oneplus9rt_13_1_0", "一加 9RT", "Android 13.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_t_13.1.0_oneplus9rt", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_t_13.1.0_oneplus9rt", null, null),
        OnePlusKernel("sm8550_ace2pro_13_1", "一加 Ace 2 Pro", "Android 13.1", "SM8550", "android_kernel_oneplus_sm8550", "oneplus/sm8550_t_13.1_ace2pro", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus/sm8550_t_13.1_ace2pro", "oneplus/sm8550", "oneplus_ace2_pro_b.xml"),
        OnePlusKernel("sm7325_nordce3_13_1_1", "一加 Nord CE3", "Android 13.1", "SM7325", "android_kernel_oneplus_sm7325", "oneplus/sm7325_t_13.1.1_nordce3", "android_kernel_modules_and_devicetree_oneplus_sm7325", "oneplus/sm7325_t_13.1.1_nordce3", null, null),
        OnePlusKernel("mt6833_nord_n30_se_5g_13_1_1", "一加 Nord N30 SE", "Android 13.1", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_t_13.1.1_nord_n30_se_5g", null, null, null, null),
        OnePlusKernel("sm8450_10pro_13_0", "一加 10 Pro", "Android 13.1", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_t_13.0_10pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_t_13.0_10pro", "oneplus/sm8450", "oneplus_10_pro_b.xml"),
        OnePlusKernel("sm8550_oneplus_11_13_0", "一加 11", "Android 13.1", "SM8550", "android_kernel_oneplus_sm8550", "oneplus_sm8550_t_13.0_oneplus_11", "android_kernel_modules_and_devicetree_oneplus_sm8550", "oneplus_sm8550_t_13.0_oneplus_11", "oneplus/sm8550", "oneplus_11_t.xml"),
        OnePlusKernel("sm8250_op8_13_0_0", "一加 8", "Android 13.1", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op8", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op8", null, null),
        OnePlusKernel("sm8350_op9_13_0_0", "一加 9", "Android 13.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_t_13.0.0_op9", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_t_13.0.0_op9", null, null),
        OnePlusKernel("sm8250_op9r_13_0_0", "一加 9R", "Android 13.1", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op9r", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op9r", null, null),
        OnePlusKernel("sm8350_op9rt_13_0_0", "一加 9RT", "Android 13.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_t_13.0.0_op9rt", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_t_13.0.0_op9rt", null, null),
        OnePlusKernel("sm8475_ace_pro_13_0_0", "一加 Ace Pro", "Android 13.1", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_t_13.0.0_ace_pro", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_t_13.0.0_ace_pro", "oneplus/sm8475", "oneplus_ace_pro_v.xml"),
        OnePlusKernel("sm7225_oneplus_nordce_5g_13_0", "一加 Nord CE 5G", "Android 13.1", "SM7225", "android_kernel_oneplus_sm7225", "oneplus/sm7225_t_13.0_oneplus_nordce_5g", "android_kernel_modules_and_devicetree_oneplus_sm7225", "oneplus/sm7225_t_13.0_oneplus_nordce_5g", null, null),
        OnePlusKernel("mt6877_nord_ce2_13_0_0", "一加 Nord CE2", "Android 13.1", "MT6877", "android_kernel_oneplus_mt6877", "oneplus/mt6877_t_13.0.0_nord_ce2", null, null, null, null),
        OnePlusKernel("mt6833_N300_13_0", "一加 Nord N300", "Android 13.1", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_t_13.0_N300", null, null, null, null),
        OnePlusKernel("sm8475_oneplus_11R_5G_13_0", "一加 Oneplus 11R 5G", "Android 13.1", "SM8475", "android_kernel_oneplus_sm8475", "oneplus_sm8475_t_13.0_oneplus_11R_5G", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus_sm8475_t_13.0_oneplus_11R_5G", "oneplus/sm8475", null),
        OnePlusKernel("sm8450_10_pro_12_1", "一加 10 Pro", "Android 12.1", "SM8450", "android_kernel_oneplus_sm8450", "oneplus/sm8450_s_12.1_10_pro", "android_kernel_modules_and_devicetree_oneplus_sm8450", "oneplus/sm8450_s_12.1_10_pro", "oneplus/sm8450", "oneplus_10_pro_s.xml"),
        OnePlusKernel("sm8475_oneplus_10t_5g_12_1", "一加 10T", "Android 12.1", "SM8475", "android_kernel_oneplus_sm8475", "oneplus/sm8475_s_12.1_oneplus_10t_5g", "android_kernel_modules_and_devicetree_oneplus_sm8475", "oneplus/sm8475_s_12.1_oneplus_10t_5g", "oneplus/sm8475", null),
        OnePlusKernel("sm8150_op7pro_12_1", "一加 7 Pro", "Android 12.1", "SM8150", "android_kernel_oneplus_sm8150", "oneplus/sm8150_s_12.1_op7pro", "android_kernel_modules_and_devicetree_oneplus_sm8150", "oneplus/sm8150_s_12.1_op7pro", null, null),
        OnePlusKernel("sm8350_op9_12_1", "一加 9", "Android 12.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_s_12.1_op9", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_s_12.1_op9", null, null),
        OnePlusKernel("sm7250_oneplus_nord_12_1", "一加 Nord", "Android 12.1", "SM7250", "android_kernel_oneplus_sm7250", "oneplus/sm7250_s_12.1_oneplus_nord", "android_kernel_modules_and_devicetree_oneplus_sm7250", "oneplus/sm7250_s_12.1_oneplus_nord", null, null),
        OnePlusKernel("mt6893_n2_12_1", "一加 Nord 2", "Android 12.1", "MT6893", "android_kernel_oneplus_mt6893", "oneplus/mt6893_s_12.1_n2", null, null, null, null),
        OnePlusKernel("mt6893_oneplus_nord2t_12_1", "一加 Nord 2T", "Android 12.1", "MT6893", "android_kernel_oneplus_mt6893", "oneplus/mt6893_s_12.1_oneplus_nord2t", null, null, null, null),
        OnePlusKernel("sm4350_n200_12_1", "一加 Nord N200", "Android 12.1", "SM4350", "android_kernel_oneplus_sm4350", "oneplus/sm4350_s_12.1_n200", "android_kernel_modules_and_devicetree_oneplus_sm4350", "oneplus/sm4350_s_12.1_n200", null, null),
        OnePlusKernel("mt6833_oneplus_n300_12_1", "一加 Nord N300", "Android 12.1", "MT6833", "android_kernel_oneplus_mt6833", "oneplus/mt6833_s_12.1_oneplus_n300", null, null, null, null),
        OnePlusKernel("sm8250_base_12_1", "一加 SM8250 系", "Android 12.1", "SM8250", "android_kernel_oneplus_sm8250", "oneplus/sm8250_s_12.1", "android_kernel_modules_and_devicetree_oneplus_sm8250", "oneplus/sm8250_t_13.0.0_op9r", null, null),
        OnePlusKernel("sm7225_ebba_12_1", "一加 ebba", "Android 12.1", "SM7225", "android_kernel_oneplus_sm7225", "oneplus/sm7225_s_12.1_ebba", "android_kernel_modules_and_devicetree_oneplus_sm7225", "oneplus/sm7225_s_12.1_ebba", null, null),
        OnePlusKernel("mt6877_ivan_12_1", "一加 ivan", "Android 12.1", "MT6877", "android_kernel_oneplus_mt6877", "oneplus/mt6877_s_12.1_ivan", null, null, null, null),
        OnePlusKernel("sm8350_martini_12_1", "一加 martini", "Android 12.1", "SM8350", "android_kernel_oneplus_sm8350", "oneplus/sm8350_s_12.1_martini", "android_kernel_modules_and_devicetree_oneplus_sm8350", "oneplus/sm8350_s_12.1_martini", null, null),
        OnePlusKernel("mt6877_base_11_0", "一加 MT6877 系", "Android 11", "MT6877", "android_kernel_oneplus_mt6877", "oneplus/mt6877_r_11.0", null, null, null, null),
    )

    fun find(id: String?): OnePlusKernel? = all.firstOrNull { it.id == id }

    /** 按机型分组（同一机型常有多个 Android 版本分支），组内按 Android 版本降序。 */
    fun grouped(): List<Pair<String, List<OnePlusKernel>>> =
        all.groupBy { it.model }
            .map { (model, list) -> model to list.sortedByDescending { it.android } }

    fun search(query: String): List<OnePlusKernel> {
        val q = query.trim()
        if (q.isEmpty()) return all
        return all.filter {
            it.model.contains(q, ignoreCase = true) ||
                it.soc.contains(q, ignoreCase = true) ||
                it.android.contains(q, ignoreCase = true) ||
                it.repo.contains(q, ignoreCase = true) ||
                it.branch.contains(q, ignoreCase = true)
        }
    }
}
