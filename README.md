# 内核工坊（暂定名）

一个安卓 APP：内置 Linux 容器（有 root 走 chroot + bind，无 root 走 PRoot），拉取手机厂商公开的 Linux 内核源码，交叉编译出 `Image` / `Image.gz-dtb`，并打包成 AnyKernel3 刷机包。APK 与内核编译都走 GitHub Actions。

## 状态

M1 骨架就绪：可构建的 Android 工程 + Compose 首页 + 两条 workflow 模板。容器与编译链路尚未接入。

- 包名：`com.example.kbuilder`（临时，发版前需迁移）
- 应用名：内核工坊（占位）
- minSdk 26 / targetSdk 37 / compileSdk 37
- Jetpack Compose + Material 3（BOM 2026.11.01）

## 目录

```
app/                       Android 应用模块
  src/main/kotlin/...       Kotlin 源码（MainActivity、ui/HomeScreen、ui/theme）
  src/main/res/             资源与自适应图标
gradle/libs.versions.toml   依赖版本目录（AGP / Kotlin / Compose 都在这）
.github/workflows/
  android-apk.yml           APK 构建、签名、上传、发 Release
  kernel.yml                内核交叉编译 + AnyKernel3 打包（参数待填）
docs/
  research/01-android-app.md            应用侧选型与风险
  research/02-github-actions-ci.md      CI 流水线与 AK3 细节
  research/03-distro-and-kernel-sources.md  发行版、厂商源码、路径约束
  00-decisions.md                       已拍板决策与硬约束
```

## 构建

CI 上：推送即构建。`main` 分支产出 debug APK，打 `v*` 标签时用 Secrets 里的 keystore 签 release 并自动发 Release。

本地构建：仓库暂未提交 `gradle-wrapper.jar`，需要本机有 Gradle 9.9.3，或在容器里执行一次：

```bash
gradle wrapper --gradle-version 9.9.3
./gradlew assembleDebug
```

签名：CI 上**每次构建随机生成**一个 keystore（RSA 2048、随机密码），不需要你提供任何 secrets。代价是每次签名不同，覆盖安装会被系统拒绝——本项目假定用户用 LSPosed 类模块绕过签名校验。若以后想要固定签名，把 `KEYSTORE_BASE64` 等 secrets 加上即可，workflow 会优先用它们。

## 安全约定

- `GitHub令牌` 只以文件形式被命令替换读取，不打印、不写入任何产物；已在 `.gitignore` 排除。
- keystore 不入库，只放 GitHub Secrets；CI 里解码到 `$RUNNER_TEMP` 并在结束时删除。
- **不提供刷入能力**：APP 只产出并校验 AnyKernel3 zip，绝不调用 `dd` / `flash` / `remount rw`。

## 在手机上编译内核

本工具在手机本地（容器内）直接编译 arm64 内核，不需要电脑，也不需要交叉工具链。

1. 设置页安装容器（推荐 Ubuntu / Debian）并安装对应内核分支的编译工具；
2. 下载页获取源码：AOSP 预置分支，或自定义 git 仓库 / 直链压缩包（支持动态重定向链接、zip 与两层压缩）；
3. 编译页选择要编译的源码目标（自动列出已下载的），扫描 defconfig（GKI 分支用 `gki_defconfig`）；
4. 可选：开启「集成 SukiSU」或导入符合规范的外置构建脚本（root 管理器 / SUSFS / KPM 等）；
5. 编译完成后在编译页「打包 AnyKernel3」，产物在 `Android/data/com.example.kbuilder/files/outputs/`。

说明：编译在设备本地进行，耗时取决于机型与配置；GKI 默认 Full LTO 在手机上容易内存不足，可在编译页开启「禁用 LTO」。

## 许可

本项目以 **GPL-3.0-only** 发布，全文见 [LICENSE](LICENSE)。

随 APK、AnyKernel3 zip 一起分发的第三方组件（proot、busybox、AK3 模板与内置工具等）的许可证、分发形式与合规措施，以及对 Operit 实现思路的设计参考声明，见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 里程碑

- M0 调研与选型（完成）
- M1 工程骨架（进行中：构建文件与界面已就绪，待首次 CI 验证）
- M2 容器跑通：APP 内起容器、装好基础包
- M3 工具链就绪：能编出最小内核
- M4 源码与 defconfig 自动匹配
- M5 编译产出 + AnyKernel3 打包
- M6 CI 完整流水线
