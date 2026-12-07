# 内核工坊（KBuilder）

一个安卓 APP：在手机本地用容器（有 root 走 chroot，无 root 走 PRoot）编译 AOSP GKI 内核（5.4 / 5.10 / 5.15 / 6.1 / 6.6 / 6.12 / 6.18 分支），按标准 GKI 配置产出 `Image`，并打包成 AnyKernel3 刷机包。APK 由 GitHub Actions 构建，内核编译全部在手机本地完成，不需要电脑。

## 状态

M1–M5 已实现，APK 由 CI 稳定构建；真机上的完整编译仍在验证中。

- **容器**：设置页安装 Alpine / Ubuntu Base / Debian 容器；有 root 用 chroot + bind，无 root 用 PRoot。
- **工具链**：按内核分支安装；6.12+ 需要的 pahole 1.27 有源码编译兜底。
- **源码**：AOSP 预置分支、自定义 git 仓库、直链压缩包；下载只保留压缩包，编译时解压到临时 `work` 目录，结束即清理。
- **编译**：默认 `gki_defconfig`，带标准 GKI 参数（`KCFLAGS=-D__ANDROID_COMMON_KERNEL__`、AFDO profile、KMI 裁剪）；LTO 默认沿用 defconfig，不主动改写。
- **打包**：AnyKernel3 刷机包（模板自带的 32 位工具替换为内置 arm64 版本），也可只输出普通 zip。
- **页面**：首页 / 下载 / 编译 / 导入 / 设置 / 任务 / 终端。

尚未完成或有限制：

- 真机完整编译与刷入验证仍在进行；
- 前台服务与通知、任务历史尚待完善；
- 纯 make 环境无法复现 Kleaf 的 ABI/STG 校验与 hermetic 工具链，产物与官方 GKI 仍会有字节差异；
- 不提供刷入能力，见「安全约定」。

- 包名：`com.example.kbuilder`（临时，发版前需迁移）
- 应用名：内核工坊（占位）
- minSdk 26 / targetSdk 37 / compileSdk 37
- Jetpack Compose + Material 3（BOM 2026.11.01）

## 目录

```
app/                       Android 应用模块
  src/main/kotlin/...       Kotlin 源码（容器、下载、编译、打包、界面）
  src/main/assets/ak3-arm64  AnyKernel3 用的 arm64 工具（busybox / magiskboot / magiskpolicy）
  src/main/res/             资源与自适应图标
gradle/libs.versions.toml   依赖版本目录（AGP / Kotlin / Compose 都在这）
.github/workflows/
  android-apk.yml           APK 构建、签名、上传、按 tag 发 Release
  proot.yml                 构建 PRoot 二进制
docs/
  research/01-android-app.md                应用侧选型与风险
  research/02-github-actions-ci.md          CI 流水线与 AK3 细节
  research/03-distro-and-kernel-sources.md  发行版、源码与路径约束
  research/04-aosp-clang-matrix.md          各分支 AOSP clang 对照
  00-decisions.md                           已拍板决策与硬约束
```

## 构建

- 手动触发：Actions 页面 Run workflow，或 `workflow_dispatch` API；
- 打 `v*` 标签时自动构建并发 Release；
- 日常提交不会自动构建。

本地构建：仓库暂未提交 `gradle-wrapper.jar`，需要本机有 Gradle 9.9.3：

```bash
gradle wrapper --gradle-version 9.9.3
./gradlew assembleDebug
```

签名：CI 默认每次随机生成 keystore（RSA 2048、随机密码），也可用 `KEYSTORE_BASE64` 等 secrets 固定签名。使用随机签名时覆盖安装会被系统拒绝，本项目假定用户用 LSPosed 类模块绕过签名校验。

## 安全约定

- `GitHub令牌` 只以文件形式被命令替换读取，不打印、不写入任何产物；已在 `.gitignore` 排除。
- keystore 不入库，只放 GitHub Secrets；CI 里解码到 `$RUNNER_TEMP` 并在结束时删除。
- **不提供刷入能力**：APP 只产出并校验 AnyKernel3 zip，绝不调用 `dd` / `flash` / `remount rw`。

## 在手机上编译内核

1. 设置页安装容器（Alpine / Ubuntu Base / Debian）并为目标分支安装编译工具；
2. 下载页获取源码：AOSP 预置分支，或自定义 git 仓库 / 直链压缩包；
3. 编译页选择源码目标，扫描 defconfig（GKI 分支默认 `gki_defconfig`）；
4. 可选：集成 SukiSU、导入外置构建脚本（root 管理器 / SUSFS / KPM 等）；
5. 编译完成后打包 AnyKernel3，产物在 `Android/data/com.example.kbuilder/files/outputs/`。

说明：编译在设备本地进行，耗时取决于机型与配置。默认按标准 GKI 配置编译；内存不足时可在编译页开启「禁用 LTO」，让 5.x 的 Full LTO 编译能完成，但产物会偏离官方 GKI 配置。

## 许可

本项目以 **GPL-3.0-only** 发布，全文见 [LICENSE](LICENSE)。

随 APK、AnyKernel3 zip 一起分发的第三方组件（proot、busybox、AK3 模板与内置工具等）的许可证、分发形式与合规措施，以及对 Operit 实现思路的设计参考声明，见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

内核源码的获取源（Android 官方、清华 TUNA、GitHub aosp-mirror）及其许可证与镜像站使用约束，见该文件第 4.1 节。

## 里程碑

- M0 调研与选型（完成）
- M1 工程骨架（完成：CI 可构建签名 APK）
- M2 容器跑通（完成：chroot / PRoot 安装与启动）
- M3 工具链就绪（完成：按分支安装 + pahole 兜底）
- M4 源码与 defconfig 自动匹配（完成）
- M5 编译产出 + AnyKernel3 打包（完成，真机长编译验证中）
- M6 CI 完整流水线（部分：APK 构建稳定，内核编译仍在真机验证）
