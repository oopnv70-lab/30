# 技术选型决策（DRAFT）

> 2026-12-04。依据 `docs/research/01`、`03`，CI 部分等 `02` 回填。
> 本文只记「已经拍板」与「必须遵守」的结论；证据与来源见各调研文档。

## 1. 平台基线

| 项 | 值 | 说明 |
|---|---|---|
| 最新 Android | 17 / API 37 | 2026-06-16 发布，已核实 |
| Play target 要求 | ≥36 | 2026-08-31 起；强制 37 的日期未公布 |
| compileSdk | 37.1 | 主要是 Compose 新版的要求 |
| targetSdk | 37 | 跟随最新行为变更 |
| minSdk | 26 | PRoot 在 24 即可跑，26 省掉旧兼容分支 |

## 2. 决策一：编译在 CI 跑，手机端只做打包与刷入

**这是本项目最关键的架构决策，它来自一条硬约束：**

AOSP 预编译 clang 只有 `linux-x86` / `darwin-x86` / `windows-x86` 三种宿主产物，不存在 aarch64 宿主版。PRoot 只做路径重定向、不做指令翻译，因此在 arm64 手机上执行它必然 `Exec format error`；`gcompat` 也不解决问题（不含头文件，官方明确不能用于需要 glibc 的构建）。

由此推出：

- **CI（x86_64）负责**：拉源码、选 defconfig、交叉编译、产出 `Image` / `Image.gz-dtb` / `dtbo.img` / `*.ko`。可以选用与厂商一致的 AOSP clang。
- **手机端负责**：接收产物 → 组装 AnyKernel3 → 校验 → 交由 Magisk/KernelSU 或 recovery 刷入。
- **手机端不承诺**全量编译。若要支持增量重编（改几个文件、调 config），必须是「先用 CI 产出完整 `out/`」的续编，且容器换 Debian slim。

## 3. 决策二：容器选型

### 运行模式（已定：root 优先，PRoot 回退）

依据项目记忆 `root_first_chroot_not_proot`：有 root 用 `chroot` + `mount --bind`，无 root 降级 PRoot。

| 模式 | 前提 | 取舍 |
|---|---|---|
| chroot + bind | 有 root | 无 ptrace 开销、文件系统语义与宿主一致；但受众窄、Play 上架受限 |
| PRoot | 无 root | 普通用户可用；但 syscall 慢约 64 倍、symlink 易断、需 `nativeLibraryDir` 绕 W^X |

产品定位：root 用户是主要目标，但无 root 用户仍能装、能打包（走 PRoot 回退）——既拿到性能，又不至于只有 root 设备可用。

### 发行版

| 用途 | 发行版 | 体积 |
|---|---|---|
| 打包层（默认） | Alpine minirootfs | 压缩约 4 MB |
| 需要 glibc / 厂商脚本 / 增量重编 | Debian slim | 压缩 28 MB，解压约 78 MB |

- **运行模式（待用户拍板）**：子代理按「root 优先」改写为双轨——有 root 时 `chroot` + `mount --bind`（无 ptrace 开销、文件系统语义与宿主一致），无 root 时回退 PRoot（syscall 慢约 64 倍，且 symlink 易断）。这推翻了原「无 root PRoot 为主线」的假设。
- **源码树必须落真实 ext4 目录再 bind 进容器**（`/data/local/tmp/kbuild/<device>/` 或 `/data/data/<pkg>/files/kernel/<device>/`）：不能放 `/sdcard`（FUSE：无执行位、不支持硬链接、symlink 受限，`git clone` 直接失败），也不能放 PRoot 映射出的 `/root`、`/home`（内核树会生成大量 symlink，PRoot 改写链接目标后断链）。
- **下载**：容器内 `aria2c -x16 -s16 -k1M -c` 分片并发 + 断点续传，服务端不支持 Range 时回退单流；git 用 `--depth=1`；下载后校验 sha256。
- rootfs 首次启动下载，校验 `.sha256`，不塞进 APK。
- proot 自行编译，宿主二进制以 `lib*.so` 放 `jniLibs` → `nativeLibraryDir`，满足 target ≥29 的 W^X 限制。
- 手机端增量重编可直接用 kernel.org 的 aarch64 LLVM（PGO 优化，比发行版 clang 快），前提是 Debian/Ubuntu 的 glibc 环境；Alpine 只能用自带 clang。
- 不要装 `gcompat`「以防万一」：它改变动态链接行为，会让原生工具出奇怪的符号问题。

## 4. 决策三：应用栈

| 项 | 值 |
|---|---|
| UI | Jetpack Compose + Material 3 Expressive（BOM 2026.11.01 / material3 1.5.0）|
| 构建 | AGP 9.4.1、Gradle 9.9.3、Kotlin 2.4.21、JDK 17 |
| 终端 | MVP 用 WebView + xterm.js；开源前提下可直接 fork Termux `terminal-view` 换原生渲染 |
| 网络 | OkHttp（Range 续传 + SHA-256 校验）|
| 任务 | 前台服务 + partial wakelock；WorkManager 只用于可中断短任务 |

模块：`:app` / `:container` / `:terminal` / `:task` / `:net`。

## 5. 决策四：许可证 GPL-3.0-only

项目开源后 GPL 从负担变成选择：整体 GPL-3.0 兼容即可合法复用 `proot`（GPL-2.0-or-later，已核实源码头为 "either version 2 or later"）、`proot-distro`（GPL-3.0-only）、Termux 终端控件（GPL-3.0）。代价是所有分发物（含 Release 里的 APK）附源码与许可证文本。若将来要闭源，只能把 proot 当独立进程聚合，且不能链 GPL-3.0 组件。

第三方组件的逐项声明、分发形式与对 Operit 设计思路的参考声明，统一记在 [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md)。

## 6. 必须守住的约束（违反会直接失败）

1. **W^X**：target ≥29 不得 exec 数据目录；proot/loader 只能走 `nativeLibraryDir`。
2. **16 KB 页**：原生库用 NDK r28+ 或显式 `-Wl,-z,max-page-size=16384`；代码不硬编码 4096。2027-02-01 起强制。
3. **前台服务 6 小时上限**：`dataSync`/`mediaProcessing` 超时必停；长任务用 `specialUse` 或要求保持前台。
4. **Android 17 内存 cgroup**：PRoot 子进程与应用同 UID，`make -j` 必须可调（默认 2–4），UI 暴露低内存模式。
5. **分仓源码拼装**：一加/OPPO 需 kernel + common + modules_and_devicetree 三仓，分支名必须完全一致；缺 dtb 会「编出 Image 但黑屏」。
6. **defconfig 不硬编码**：先 `ls arch/arm64/configs/`，新树可能在 `vendor/` 子目录，老树在根目录。
7. **不提供刷入能力**：App 只产出并校验 AnyKernel3 zip，绝不调用 `dd` / `flash` / `remount rw`。本机 root 是内核漏洞临时提权，写分区一个字节即变砖（全局记忆 `never_write_partitions_temp_root`）。

## 7. CI 流水线（已定，细节见 `docs/research/02`）

### 7.1 Runner

- **CI 放公开仓库**：标准 runner 免费且不限量，且是 4 vCPU / 16 GB / 14 GB SSD；私有仓库只有 2 vCPU / 8 GB，还会消耗额度。
- workflow 里**显式写 `ubuntu-24.04`**，不用 `ubuntu-latest`（2026-11 起 latest 已切 Ubuntu 26.04，行为会漂）。
- 单 job 上限 **6 小时**；14 GB 磁盘是真实瓶颈，内核 job 必须关调试符号并清理镜像大件。

### 7.2 APK 流水线

- JDK 17（Temurin）+ `gradle/actions/setup-gradle`（缓存默认开启）+ `actions/upload-artifact@v4`。
- 签名：keystore 以 base64 存 Secrets，构建时解码到 `$RUNNER_TEMP`（**不进工作区**），`if: always()` 删除；Gradle 侧用 `System.getenv` 判空，本地没变量时不配 signingConfig。
- tag 触发 `softprops/action-gh-release@v2`，workflow 需 `permissions: contents: write`。

### 7.3 内核流水线

- CI 用 **kernel.org slim LLVM 的 x86_64 版**（PGO 优化、单文件下载）。手机端若做增量重编，用同站的 **aarch64 版**（Debian/Ubuntu arm64，需 glibc ≥2.28）；Alpine 的 musl 跑不了它，只能用 `apk add clang lld llvm`。
- 命令基线：`make O=out ARCH=arm64 LLVM=1 LLVM_IAS=1 CC="ccache clang" -j$(nproc) Image.gz dtbs`。
- 配置阶段执行 `scripts/config -d DEBUG_INFO -d DEBUG_INFO_DWARF5 -e DEBUG_INFO_NONE`，否则 `out/` 会撑爆 14 GB。
- `KBUILD_BUILD_TIMESTAMP` 必须设固定值，否则 ccache 命中率 0。
- 老内核（<5.18）不支持 `LLVM=<path>`，统一用 `PATH=<llvm>/bin:$PATH make LLVM=1`。
- 源码用 `git clone --depth=1 --single-branch --branch <ref>`，比 checkout 更可控。

### 7.4 AnyKernel3 打包

- zip 内根目录必须直接是 `anykernel.sh` + `META-INF/`，多套一层目录 recovery 不认。
- 变量大小写必须与所用模板一致（当前 master 是大写 `BLOCK=` / `IS_SLOT_DEVICE=`，旧教程是小写）；`sed` 匹配不到不会报错，打包前先 `grep -n` 确认。
- `device.name1` 必须等于设备的 `ro.product.device`，否则开了 `do.devicecheck=1` 会拒绝刷入。
- **不签名**：原生 recovery 会校验整包签名且只信自家 `/res/keys`，自编译包刷不进去；目标用户是 TWRP / KernelFlasher / root 用户。

### 7.5 仍未核实（落地前必须实测）

- 目标机型该用 `Image` 还是 `Image.gz-dtb`（取决于内核树是否提供该目标与 bootloader 期望）。
- AnyKernel3 当前模板 `ak3-core.sh` 实际读取的变量大小写（未克隆逐行核对）。
- 4C/16G runner 上真实内核的构建耗时与峰值磁盘（文中为估算）。
- `ubuntu-latest` 的实际映射（因此才固定 `ubuntu-24.04` 规避）。
