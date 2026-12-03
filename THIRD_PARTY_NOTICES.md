# 第三方组件与许可声明

本文件记录本仓库（内核工坊 / KBuilder）分发物中使用的第三方组件、各自的许可证、分发形式与合规措施，以及对他人实现方案的参考声明。

它不是法律意见。涉及正式商用或法律审查时，请咨询专业人士。

## 1. 本仓库自身的许可

本仓库源码以 **GPL-3.0-only** 发布，全文见 [LICENSE](LICENSE)。

分发 APK、AnyKernel3 zip 等二进制产物时，对应源码即本仓库：

- 仓库地址：https://github.com/oopnv70-lab/30
- 随 Release 发布的二进制，其对应源码为发布该版本时的 `main` 分支提交；如需精确复现，见本文件第 5 节的构建说明。

整体选择 GPL-3.0 的原因与代价见 [docs/00-decisions.md](docs/00-decisions.md) 第 5 节。

## 2. 随 APK 或运行时分发的组件

| 组件 | 来源 | 许可证 | 分发形式 | 合规措施 |
|---|---|---|---|---|
| proot | [termux/proot](https://github.com/termux/proot) | GPL-2.0-or-later | 以 `lib*.so` 命名放入 `jniLibs`，运行时从 `nativeLibraryDir` 执行 | 自行用 NDK 编译；源码与构建脚本见本仓库；许可证全文随附 |
| busybox | [busybox.net](https://busybox.net/) / Termux 预编译包 | GPL-2.0-only | 独立的静态可执行程序，由 App 以子进程方式调用 | 作为独立程序聚合分发，不链接进本程序；随附许可证全文与源码地址 |
| proot-distro 的 rootfs 目录约定与初始化脚本 | [termux/proot-distro](https://github.com/termux/proot-distro) | GPL-3.0-only | 若采用其脚本或目录布局，随 App 或下载包分发 | 保留版权声明；修改处标注；源码地址随附 |
| Ubuntu rootfs | Ubuntu 官方镜像 | 各组件各自的许可证（GPL-2.0 / GPL-3.0 / LGPL / BSD / Apache-2.0 等） | 首次启动时下载，不内置进 APK | rootfs 内 `/usr/share/doc/*/copyright` 原样保留，未做删改 |
| xterm.js（若采用 WebView 终端方案） | [xtermjs/xterm.js](https://github.com/xtermjs/xterm.js) | MIT | 以静态资源打包进 APK `assets` | 保留版权与许可声明 |
| Termux terminal-emulator / terminal-view（若改用原生终端控件） | [termux/termux-app](https://github.com/termux/termux-app) | GPL-3.0 | 作为 Gradle 模块编译进 APK | 保留版权声明；修改处标注；整体 GPL-3.0 与本仓库一致 |
| AndroidX / Jetpack Compose / Kotlin 标准库等 Maven 依赖 | Google / JetBrains | Apache-2.0 等 | 编译进 APK | 完整依赖清单见 `gradle/libs.versions.toml`；保留各自 NOTICE |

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

以上组件的完整许可文本随 AK3 模板的 `LICENSE` 文件一并分发。注意：本 App 只负责把内核产物打进 AK3 zip，**不提供刷入能力**，也不修改这些组件的许可声明。

## 4. 仅在构建链中使用、不随 APK 分发的组件

| 组件 | 许可证 | 使用方式 |
|---|---|---|
| AOSP 预编译 clang / LLVM | Apache-2.0 WITH LLVM-exception | 仅在 GitHub Actions（x86_64）中使用，产物不含工具链 |
| GNU make、binutils、ccache | GPL-3.0 / GPL-2.0 等 | 仅在 CI 或设备侧容器中使用 |
| Linux 内核源码 | GPL-2.0 | 仅下载到用户设备用于编译，本仓库不重新分发内核源码 |
| GitHub Actions 官方 action | MIT / 各自许可 | 仅 CI 使用 |

## 5. 构建与源码获取

- `proot` 由本仓库用 Android NDK 自行编译，未使用 Termux 按 `com.termux` 包名硬编码的二进制。构建脚本与所用上游提交记录在仓库内；若对其打补丁，补丁与修改说明一并提交，并在 Release 说明中列出。
- 任何随二进制分发的 GPL 组件，其对应源码均可在本仓库或其上游地址获取。若上游地址失效，可通过仓库 Issue 索取。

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
