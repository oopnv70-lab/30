# 第三方组件与许可声明

本文件记录本仓库（内核工坊 / KBuilder）分发物中使用的第三方组件、各自的许可证、分发形式与合规措施，以及对他人实现方案的参考声明。

它不是法律意见。涉及正式商用或法律审查时，请咨询专业人士。

## 1. 本仓库自身的许可

本仓库源码以 **GPL-3.0-only** 发布，全文见 [LICENSE](LICENSE)。

分发 APK、AnyKernel3 zip 等二进制产物时，对应源码即本仓库：

- 仓库地址：https://github.com/oopnv70-lab/30
- 随 Release 发布的二进制，其对应源码为发布该版本时的 `main` 分支提交；如需精确复现，见本文件第 5 节。

整体选择 GPL-3.0 的原因与代价见 [docs/00-decisions.md](docs/00-decisions.md) 第 5 节。

## 2. 随 APK 或运行时分发的组件

| 组件 | 来源 | 许可证 | 分发形式 | 合规措施 |
|---|---|---|---|---|
| proot | [termux/proot](https://github.com/termux/proot) | GPL-2.0-or-later | 以 `lib*.so` 命名放入 `jniLibs`，从 `nativeLibraryDir` 执行 | 自行用 NDK 编译；源码与构建脚本见本仓库；许可证全文随附 |
| busybox | [busybox.net](https://busybox.net/) / Termux 预编译包 | GPL-2.0-only | 独立静态可执行程序，以子进程调用 | 作为独立程序聚合分发，不链接进本程序；随附许可证与源码地址 |
| proot-distro 的 rootfs 目录约定与初始化脚本 | [termux/proot-distro](https://github.com/termux/proot-distro) | GPL-3.0-only | 若采用其脚本或目录布局，随 App 或下载包分发 | 保留版权声明；修改处标注；源码地址随附 |
| Ubuntu / Debian / Alpine rootfs | 各自官方镜像 | 各组件各自许可证（GPL-2.0 / GPL-3.0 / LGPL / BSD / Apache-2.0 等） | 首次启动时下载，不内置进 APK | rootfs 内 `/usr/share/doc/*/copyright` 原样保留，未删改 |
| AndroidX（core-ktx、lifecycle、activity-compose） | Google | Apache-2.0 | 编译进 APK | 完整依赖清单见 `gradle/libs.versions.toml`；保留各自 NOTICE |
| Jetpack Compose（UI、Material3、material-icons-extended） | Google | Apache-2.0 | 编译进 APK | 同上 |
| Kotlin 标准库、kotlinx.coroutines | JetBrains | Apache-2.0 | 编译进 APK | 同上 |
| Apache Commons Compress | Apache Software Foundation | Apache-2.0 | 编译进 APK（rootfs 解压） | 保留 NOTICE |
| XZ for Java（`org.tukaani:xz`） | Tukaani | 0BSD | 编译进 APK（`.tar.xz` 解压） | 0BSD 无需署名保留，仍在本文档声明 |
| zstd-jni（`com.github.luben:zstd-jni`） | luben | BSD-2-Clause | 编译进 APK（`.tar.zst` 解压） | 保留版权与许可声明 |
| Shizuku API（`dev.rikka.shizuku:api`） | RikkaApps | MIT | 编译进 APK（权限通道状态检测） | 保留版权与许可声明 |

## 3. 随 AnyKernel3 zip 分发的组件

AnyKernel3 模板及其内含工具由 App 组装进最终刷机包，压缩包内保留其原始版权与许可文件。

| 组件 | 许可证 | 说明 |
|---|---|---|
| AnyKernel3 脚本（anykernel.sh、ak3-core.sh、META-INF 等） | BSD-3-Clause（版权归 Chris Renshaw / osm0sis 及贡献者） | 保留版权声明、条件与免责声明；不以其名义背书 |
| magiskboot、magiskpolicy | GPL-3.0-or-later | 来自 Magisk 官方编译产物 |
| busybox（AK3 内置） | GPL-2.0-only | 与第 2 节同一组件 |
| lptools_static、fec、snapshotupdater_static | Apache-2.0 | 各自版权归原作者 |
| httools_static | MIT | 版权归 capntrips |
| futility、unpackelf、elftool | BSD-3-Clause | 来自 Chromium OS / Sony mkelf.py 衍生 |
| rkcrc | BSD-2-Clause | 版权归 Fukaumi Naoki、Ivo van Poorten |
| mtd-utils（flash_erase、nanddump、nandwrite） | GPL-2.0 | 自编译产物 |
| U-Boot 工具（dumpimage、mkimage） | GPL-2.0-or-later | 自编译产物 |
| mkbootfs、mkbootimg、mkmtkhdr | Apache-2.0 | 可选工具，按需打包 |

以上组件的完整许可文本随 AK3 模板的 `LICENSE` 文件一并分发。本 App 只负责把内核产物打进 AK3 zip，**不提供刷入能力**，也不修改这些组件的许可声明。

## 4. 构建时下载或集成、不随本仓库源码分发的组件

| 组件 | 许可证 | 使用方式 |
|---|---|---|
| Linux 内核源码（AOSP common kernel / 用户自定义仓库） | GPL-2.0 | 仅在用户设备上下载并编译；本仓库不重新分发内核源码 |
| SukiSU-Nova | GPL-3.0-or-later | 编译时可选集成（开关或外置脚本）：由用户设备从 GitHub 拉取到内核源码树，产物内核包含其代码；源码始终由上游提供，本仓库不重新分发 |
| AOSP 预编译 clang / LLVM | Apache-2.0 WITH LLVM-exception | 仅在 GitHub Actions 或用户设备容器中使用，产物不含工具链 |
| GNU make、binutils、ccache 等 | GPL-3.0 / GPL-2.0 等 | 仅在 CI 或设备侧容器中使用 |
| GitHub Actions 官方 action | MIT / 各自许可 | 仅 CI 使用 |

### 4.1 内核源码获取源与镜像

App 只向用户设备提供公开源码的下载地址，**不重新分发内核源码**。可选源如下，均在下载界面明示：

| 源 | 地址 | 用途 | 许可与约束 |
|---|---|---|---|
| Android 官方（Google Git） | https://android.googlesource.com/kernel/common | AOSP Common Kernel，分支 5.4–6.18 | 源码许可 GPL-2.0（含 Linux syscall note）；遵守 Google 服务条款 |
| 清华 TUNA 镜像 | https://mirrors.tuna.tsinghua.edu.cn/git/AOSP/kernel/common | 国内加速，git clone | 遵守 TUNA 公布的使用条款：仅用于获取公开源码，不滥用带宽、不批量抓取；镜像可用性不作保证 |
| GitHub 镜像（aosp-mirror） | https://github.com/aosp-mirror/kernel_common | 海外加速，tarball 直下 | 源码许可 GPL-2.0；遵守 GitHub 服务条款 |
| 一加内核源码（OnePlusOSS） | https://github.com/OnePlusOSS | 机型内核仓库，按默认分支拉取 tarball | 源码许可 GPL-2.0 WITH Linux-syscall-note；遵守 GitHub 服务条款；App 内一加列表明示来源与许可 |

说明：

- 内核源码版权归 Linux 内核贡献者与各厂商，App 不修改、不重新发布源码，也不对镜像内容背书；
- 用户在本机编译产生的目标文件与镜像，其许可随源码（GPL-2.0）；
- 镜像站仅提供加速，内容应与上游一致；若镜像不可用，App 会提示切换其他源。

## 5. 构建与源码获取

- `proot` 由本仓库用 Android NDK 自行编译，未使用 Termux 按 `com.termux` 包名硬编码的二进制。构建脚本与上游提交记录在仓库内；若对其打补丁，补丁与说明一并提交，并在 Release 说明中列出。
- 任何随二进制分发的 GPL 组件，其对应源码均可在本仓库或其上游地址获取。若上游地址失效，可通过仓库 Issue 索取。
- 通过外置构建脚本集成的第三方组件（SUSFS、KPM、其他 root 管理器等）由用户自行提供，其许可与合规责任由脚本来源承担；App 不内置这些组件。

## 6. 参考他人实现方案的声明

本项目在实现「无 root 进容器」时，**参考了** [Operit](https://github.com/AAswordman/Operit)（LGPL-3.0）及其终端子模块 [OperitTerminalCore](https://github.com/AAswordman/OperitTerminalCore)（LGPL-3.0）的公开实现思路。参考点为：

- 把 proot / loader / busybox 以 `lib*.so` 命名放入 `jniLibs`，并开启 `useLegacyPackaging`，使二进制解压到 `nativeLibraryDir`；
- 运行时用符号链接把 `nativeLibraryDir` 中的二进制暴露到 App 私有 `bin/` 目录，并在执行前置上可执行位；
- 启动前对 `--link2symlink` 与各 bind 挂载源逐项探测、失败降级；
- 对 Android 上不可读的 `/proc` 条目用预生成文件加 `-b` 覆盖。

**本项目未复制其代码**：上述均为设计思路层面的参考，具体实现由本项目独立编写。若后续确有代码片段来自该项目，将在此处逐条列出文件与来源，并按 LGPL-3.0 的要求保留声明与许可。

## 7. 变更记录

| 日期 | 变更 |
|---|---|
| 2026-12-04 | 建立本文件；补入 GPL-3.0 全文 `LICENSE`；记录 Operit 设计参考声明 |
| 2026-12-07 | 新增 4.1 节：声明内核源码获取源（Android 官方、清华 TUNA 镜像、GitHub aosp-mirror 镜像）及其许可证与镜像站使用约束；补入一加内核源码（OnePlusOSS） |
