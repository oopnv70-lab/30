# Android 应用侧技术选型与可行性调研

> 调研时间：2026-12-04。目标：手机内装 Linux 工具链、拉取厂商公开内核源码、编译内核、打包 AnyKernel3。
> 本文只讨论「应用壳 + 容器」这一层，交叉编译与打包细节属于后续文档。
> 标注说明：「官方」= Google/AOSP/Termux 官方文档所述；「社区」= 第三方实测或项目实践，未经 Google 背书。

## 1. 平台版本与分发要求（2026-12）

- **最新正式版是 Android 17，API level 37**，2026-06-16 发布并同步开源到 AOSP（[官方博客](https://developer.android.com/blog/posts/android-17-is-here)、[AOSP 构建号表](https://source.android.com/docs/setup/reference/build-numbers)）。Android 17 的季度更新 QPR2 把 API 提到 37.1 / 37.2（26Q4），但系统版本号仍是 17，**不存在 Android 18**。
- Android 16 = API 36，Android 15 = API 35，Android 14 = API 34（同上构建号表）。
- **Google Play 当前要求**：自 2026-08-31 起，新应用与应用更新必须 target **API 36（Android 16）或更高**；已上架应用需 target ≥35 才能对新设备用户可见（[官方页](https://developer.android.com/google/play/requirements/target-sdk)）。原定 2026-11-01 的延期窗口已过。**尚未公布强制 API 37 的日期**——按「一年内跟进最新大版本」的政策口径，2027 年下半年才会轮到 37，这属于推断。
- 设备侧安装门槛与 Play 无关：Android 17 仍允许安装 target ≥24 的 APK（[Bayton 汇总](https://bayton.org/android/android-minimum-targetsdk-matrix)）；但侧载安装时 Play Protect 会对「比设备 API 低 2 级以上」的包弹警告（[Play Protect 说明](https://developers.google.com/android/play-protect/warning-dev-guidance)），所以 target 不宜长期停在 36。

## 2. 推荐构建栈

| 项 | 推荐值 | 依据 |
|---|---|---|
| AGP | 9.4.1（或 9.5.3） | 官方兼容表：API 37.2 最低 AGP 9.4.0；9.5 的兼容表写「最大 API 37」 |
| Gradle | 9.9.3 | [gradle.org/releases](https://gradle.org/releases/) 当前稳定版；AGP 9.4/9.5 最低要求 9.6.0 |
| Kotlin | 2.4.21 | [官方发布页](https://kotlinlang.org/releases.html) 标注的最新稳定版；2.5.0 已于 12-02 在 GitHub 打 tag，文档尚未同步 |
| JDK | 17 | AGP 9.5 要求 JDK 17 |
| compileSdk | 37.1 | Compose 1.13 / BOM 2026.11.01 要求 compileSdk 37.1 |
| targetSdk | 37 | 满足 Play ≥36，且与最新平台行为对齐 |
| minSdk | 26 | PRoot 在 Android 7（API 24）即可运行（Termux 口径），26 可省掉一批旧版兼容分支；26 以下无收益 |

版本依据：[AGP 发布说明](https://developer.android.com/build/releases/gradle-plugin)、[AGP 兼容表](https://developer.android.com/build/releases/about-agp)、[Compose 11 月版说明](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)。

UI 依赖：Compose BOM **2026.11.01**（映射 Compose 1.13.1、**material3 1.5.0**），后者是 **Material 3 Expressive 转正的第一个稳定版**（2026-11-18，[Material 官方博客](https://m3.material.io/blog/compose-material-3-is-stable)）。

## 3. UI 方案：Compose + M3 对比 Web 栈

| 场景 | Compose + M3 Expressive | Tauri v2 / Capacitor |
|---|---|---|
| 终端实时输出 | 需自绘终端视图或嵌 WebView；原生层可直连 PTY，零序列化 | xterm.js 成熟、ANSI 覆盖好；但要经 WebView 桥接进程 I/O，额外一层内存与延迟 |
| 文件选择 | 原生 SAF 一行 `rememberLauncherForActivityResult` | 需插件；插件质量参差 |
| 长任务进度 | 前台服务 + StateFlow 直推 UI | 同样要写原生前台服务，桥接更绕 |
| 深色模式 | `isSystemInDarkTheme` + 动态取色，跟随系统 | CSS 媒体查询可用，但系统动态取色需插件 |
| 包体 / 启动 | 纯 Kotlin，无 WebView 运行时 | Tauri 走系统 WebView（体积小）；Capacitor 需打包前端资源 |

Tauri 2 移动端自 2024-10 稳定（[官方](https://v2.tauri.app/)，Android 最低 API 24），但内核是 Rust，本项目容器/任务编排要大量调 `ProcessBuilder`、`Runtime.exec`、前台服务、SAF，这些在 Kotlin 侧现成，在 Rust 侧要自己写 JNI/插件。Capacitor 的 Android 插件生态更全（[文档](https://capacitorjs.com/docs/android)，API 24+），但同样把「进程管理」推给插件层。

**推荐：Jetpack Compose + Material 3 Expressive 做外壳**，终端渲染先用 **WebView + xterm.js（MIT）** 做 MVP（省掉自绘 ANSI 解析器），后续若性能不够再换原生自绘 `TerminalView`。不建议整包 Web 栈：本应用 80% 的复杂度在原生进程/权限/服务，UI 不是瓶颈。

## 4. APK 内嵌 Linux 容器：四种方案

| 方案 | 权限前提 | 关键限制 | 体积量级 | 需 root |
|---|---|---|---|---|
| A. Termux `proot` + `proot-distro` | 无 | `proot` 本体 **GPL-2.0**（[COPYING](https://github.com/termux/proot/blob/master/COPYING)、[打包配方](https://github.com/termux/termux-packages/blob/master/packages/proot/build.sh)），`proot-distro` **GPL-3.0-only**（[仓库](https://github.com/termux/proot-distro)）；Termux 二进制按 `com.termux` 前缀编译，换包名必须自行编译；Termux 靠 `targetSdk=28` 规避 W^X，**Play 不允许**，必须改走 nativeLibraryDir + loader | proot 数百 KB + rootfs | 否 |
| B. AVF / pKVM Linux Terminal | 需设备支持 AVF + `MANAGE_VIRTUAL_MACHINE` | 该权限是 `@SystemApi`，**官方明示第三方应用不可用**；Android 15 起仅预装应用可用，开发期可 `adb shell pm grant`（[AOSP 说明](https://android.googlesource.com/platform/packages/modules/Virtualization/+/HEAD/libs/framework-virtualization)）。社区项目 pocketvm 证明普通 APK 可行，但需 KernelSU 模块补 SELinux 规则（[仓库](https://github.com/okhsunrog/pocketvm)）；设备覆盖窄（Pixel 等，三星缺 AVF） | 镜像 500 MB+ | 否（但通常要 root 补策略） |
| C. 自打包 proot + rootfs（本项目方向） | 无 | 自己编译 proot，把 `libproot.so`/loader 放 `jniLibs` 走 `nativeLibraryDir`（只读、可 exec），由 proot 拦截 guest 的 `execve`；rootfs 首次启动下载 | 壳 + rootfs | 否 |
| D. root + chroot | Magisk/KernelSU | 无 ptrace 开销，可 bind mount；但受众窄、依赖用户自行 root，SELinux 策略与 mount 命名空间要自己处理 | 同 C | 是 |

**许可证要点（A 方案，开源前提）**：本项目开源、会上 GitHub，GPL 的义务就从「合规负担」变成「许可证选择」。`proot` 是 GPL-2.0、`proot-distro` 是 GPL-3.0-only，只要整个应用以 **GPL-3.0 兼容许可**发布（建议直接 **GPL-3.0-only**），复用二者都合法，Termux 的 `terminal-emulator`/`terminal-view`（GPL-3.0 Java）也可以直接用，省掉自写终端。代价是所有分发（含 GitHub Release 的 APK）都要附对应源码、保留版权与许可证文本；GPL 不禁止上架 Google Play。若偏要 MIT/Apache-2.0：MIT 可与 GPL 代码合并但整体仍须按 GPL-3.0 发布，Apache-2.0 与 GPL-3.0 兼容、与 GPL-2.0 不兼容——那就只能把 proot 当**独立进程**聚合分发，不能链 GPL-3.0 组件。研发阶段先把 `LICENSE` 定为 GPL-3.0-only 最省返工。

## 5. 关键技术风险

1. **W^X（Android 10+）**：target ≥29 的应用不能 `execve()` 自己数据目录里的文件，`app_data_file` 被 SELinux 禁 exec（[官方行为变更](https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission)、[Termux 说明](https://github.com/termux/termux-packages/wiki/Termux-execution-environment)）。可行路径：宿主二进制以 `lib*.so` 放 `nativeLibraryDir`（安装时解压、只读、可执行），PRoot 把 guest 的 exec 变成「启动 loader + mmap 映射」，内核从未 exec 数据目录文件。`dlopen` 数据目录目前仍允许（社区实测），但策略文本与实测有出入，属**未定论**。
2. **Android 17 的 Safer DCL 扩展到 native 库**（target 37）：`System.load()` 加载的原生文件必须只读，否则 `UnsatisfiedLinkError`（[官方博客](https://developer.android.com/blog/posts/android-17-is-here)）。`nativeLibraryDir` 只读，符合；但**不要**从数据目录 `System.load` 自编译的 `.so`。
3. **16 KB 页对齐**：target ≥35 且含原生库的应用，2027-02-01 起不兼容 16 KB 页就无法发版（[官方](https://developer.android.com/guide/practices/page-sizes)）。proot 与 loader 必须用 **NDK r28+**（默认 16 KB 对齐）或加 `-Wl,-z,max-page-size=16384` 重编；代码里不能硬编码 4096。
4. **PRoot 性能**：每次被拦截的系统调用都要过 seccomp+ptrace。社区实测（骁龙 8 Elite Gen 5 / Android 16）`stat` 41.7 µs（直连 0.8 µs）、`open+close` 40.4 µs（1.7 µs）（[DroidDeck](https://github.com/Droid-Deck/DroidDeck/blob/main/docs/development/proot-performance.md)），UNIXbench 比 chroot 低约 44%（[Termux 讨论](https://github.com/termux/termux-packages/discussions/29944)）。**内核编译是 syscall 密集型**，会明显慢于原生；Doze（熄屏）下再慢约 7 倍，且有三星 OneUI 8 后台不给大核的报告——需保持应用可见。
5. **后台长任务被杀**：Android 15+ 对 `dataSync`/`mediaProcessing` 前台服务限 **6 小时/24 小时**，超时回调 `onTimeout` 后必须 `stopSelf()`，否则抛 `RemoteServiceException`（[官方](https://developer.android.com/develop/background-work/services/fgs/timeout)）。编译可能超过 6 小时：用 `specialUse` 类型（需 Play 声明）或提示用户保持前台/亮屏，配合 partial wakelock；WorkManager 只适合可中断的短任务，不能承载编译。
6. **Android 17 内存限制**：系统按设备总 RAM 对应用进程做 cgroup v2 限制，超限直接杀（退出原因描述含 `MemoryLimiter:AnonSwap`，[官方](https://developer.android.com/about/versions/17/behavior-changes-all)）。PRoot 子进程属于同一应用 UID，**编译/链接峰值内存是真实风险**：需把 `make -j` 压到 2–4，并在 UI 里暴露「低内存模式」。
7. **存储访问**：源码与 rootfs 全放应用私有目录，零权限；导出 AnyKernel3 zip 用 SAF（`ACTION_CREATE_DOCUMENT`）。**不要声明 `MANAGE_EXTERNAL_STORAGE`**：Play 只给文件管理/备份/杀毒/文档管理类应用，本应用不符合，会被下架（[官方政策](https://support.google.com/googleplay/android-developer/answer/10467955)）。
8. **Android 17 本地网络权限**（target 37）：访问局域网设备需 `ACCESS_LOCAL_NETWORK` 运行时权限（[官方](https://developer.android.com/privacy-and-security/local-network-permission)）。拉取 GitHub 源码走公网不受影响；若将来加「局域网传包到电脑」才需要。

## 6. 推荐架构与 MVP

**模块划分**

- `:app` — Compose + M3 Expressive 外壳、导航、设置、权限引导。
- `:container` — rootfs 生命周期（解包/校验/升级）、proot 启动参数、PTY 读写、进程树清理；可参考 `proot-distro` 的发行版清单与安装逻辑，但它是需要宿主 Python 3.9+ 的 CLI，直接嵌入成本不低。
- `:terminal` — MVP 用 WebView + xterm.js；接口抽象成 `TerminalRenderer` 便于后续换原生。
- `:task` — 任务编排（下载 → 解压 → 配置 → 编译 → 打包）、日志流、取消、续跑、前台服务与 wakelock。
- `:net` — OkHttp 下载（Range 续传 + SHA-256 校验）。

**关键第三方库**：Compose BOM 2026.11.01 / material3 1.5.0、activity-compose、lifecycle-viewmodel-compose、kotlinx-coroutines、OkHttp、DataStore（任务状态）、xterm.js（assets 内，MIT）、（可选）libsu 仅用于「root 模式」实验分支。

**MVP 范围**

1. 首启下载并解包 Alpine rootfs（约 3–5 MB 压缩量级，估算），proot 引导进入 shell，终端可交互。
2. 用户粘贴厂商内核源码地址或选本地 tar.gz，下载/解压到私有目录。
3. 提供「配置 + 编译」模板脚本（`make ARCH=arm64 CROSS_COMPILE=... O=out`，用容器内 clang），实时日志、可取消。
4. 编译产物按 AnyKernel3 目录结构打 zip，SAF 导出。
5. 明确不做：多发行版管理、QEMU 跨架构、图形桌面、root/chroot 模式、自动刷机。

## 7. 未核实清单

- AGP 9.5 对 compileSdk **37.1** 的明确支持（兼容表只写「最大 API 37」，37.1/37.2 建议按 9.4+ 走）。
- `compileSdk = 37.1` 的 DSL 具体写法（minor SDK 的 Gradle 属性名未核实）。
- Play 强制 targetSdk 37 的具体日期（官方未公布）。
- PRoot 在 Android 17 Memory Limiter 下的实际表现（未在 Android 17 真机实测）。
- `dlopen` 应用数据目录是否在所有厂商/版本上仍被允许（策略文本与社区实测不一致）。
- 各方案包体积的具体数字（本文为量级估算，未打包实测）。
- AVF 在国产 ROM / 非 Pixel 设备上的可用性与 `pm grant` 可行性。
- Termux proot 二进制在非 `com.termux` 包名下的直接可用性（预期需自行编译）。
- 在 APK 内直接跑 `proot-distro`（需宿主 Python 3.9+）的嵌入方案与体积代价。
- Kotlin 2.5.0 与 AGP 9.5 / Compose 编译器的兼容性（发布仅两天）。
- Play「base module 500 MB」上限（来自二手来源，未在官方页核对）。

## 8. 主要来源

- Android 17 发布：https://developer.android.com/blog/posts/android-17-is-here
- 版本/API 对照：https://source.android.com/docs/setup/reference/build-numbers
- Play target API 要求：https://developer.android.com/google/play/requirements/target-sdk
- AGP 兼容性：https://developer.android.com/build/releases/about-agp
- Gradle 版本：https://gradle.org/releases/
- Kotlin 版本：https://kotlinlang.org/releases.html
- Compose BOM / Material3 1.5.0：https://developer.android.com/develop/ui/compose/bom、https://m3.material.io/blog/compose-material-3-is-stable
- W^X：https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission
- Termux 执行环境：https://github.com/termux/termux-packages/wiki/Termux-execution-environment
- 16 KB 页：https://developer.android.com/guide/practices/page-sizes
- 前台服务超时：https://developer.android.com/develop/background-work/services/fgs/timeout
- Android 17 行为变更：https://developer.android.com/about/versions/17/behavior-changes-all
- AVF API 限制：https://android.googlesource.com/platform/packages/modules/Virtualization/+/HEAD/libs/framework-virtualization
- PRoot 性能实测：https://github.com/Droid-Deck/DroidDeck/blob/main/docs/development/proot-performance.md
- MANAGE_EXTERNAL_STORAGE 政策：https://support.google.com/googleplay/android-developer/answer/10467955
