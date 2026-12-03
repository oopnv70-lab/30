# 03 · 容器系统选择与内核源码获取渠道

调研对象：安卓 App 内置 PRoot Linux 容器，在手机端（aarch64）编译厂商公开的 arm64 内核并打包 AnyKernel3。
本轮只做调研，所有结论按「已核实（附 URL）」与「未核实」分开标注。

---

## 0. 结论速览

| 问题 | 结论 |
|---|---|
| PRoot 里最省体积的发行版 | Alpine minirootfs，压缩包 4 MB 量级（aarch64，官方站点实测目录大小） |
| 想开箱跑 AOSP 预编译 clang | **做不到**，原因不在 libc 而在 CPU 架构：AOSP 只发布 linux-x86 / darwin-x86 / windows-x86 三种 host 构建，没有任何 aarch64 宿主版本；PRoot 不做指令翻译，无法执行 x86_64 ELF |
| Alpine(musl) 能不能跑 glibc 的 clang | 只在「假设拿到 aarch64 版 glibc clang」时才谈得上：不能直接跑，gcompat 只是 LD_PRELOAD 垫片，官方明确说不能用于「需要 glibc 头文件来编译」的场景 |
| 那手机端怎么编内核 | 用**发行版自带的 aarch64 clang**（Alpine 的 `clang` 或 Debian/Ubuntu 的 `clang`），配 `LLVM=1`；主线内核对 arm64 + LLVM 是 officially supported |
| 推荐路线 | **CI（x86_64）全量编译 + 手机端只做打包/校验/刷入**；只有在做增量重编时才在手机上跑 |
| 厂商源码形态 | 小米/一加/realme/摩托罗拉 = GitHub 整树；vivo/三星/荣耀 = 官网按型号下 zip；Google Pixel = googlesource repo + Bazel/Kleaf；魅族只有老机型仍在 `meizuosc` |

---

## 1. PRoot 环境下的轻量发行版对比

### 1.1 前提：PRoot 的能力边界（会影响选型）

- PRoot 是**纯用户态 ptrace 路径重定向**，不做指令集翻译，也没有 namespace/挂载能力。
- 因此：`chroot`、`mount`、`mknod`、loop 设备、`/proc/sys` 写入一律不可用；跨架构二进制（x86_64）无法执行。
- 代价：`open+close` 这类高频系统调用在 PRoot 下比原生慢一个数量级（Pixel 7 实测 open+close 1.6 µs → 105 µs，约 64 倍；UDP 收发 14 倍）——来源见 §4。
- 内核构建是「海量 fork/exec + 海量小文件读写」的负载，正好命中 PRoot 最慢的路径，这是选型时必须先接受的现实。

### 1.2 五个候选对比

| 发行版 | 官方 rootfs 形态 | 压缩包体积（aarch64） | 解压后体积 | 包管理器 | 官方镜像地址 |
|---|---|---|---|---|---|
| **Alpine** | `alpine-minirootfs-3.24.x-aarch64.tar.gz` | **约 4 MB**（官方目录标 4M；阿里云镜像标 3.9 MB） | 约 8–12 MB（**估算，未实测**） | `apk`（Alpine Package Keeper） | https://dl-cdn.alpinelinux.org/alpine/v3.24/releases/aarch64/ |
| **Debian minimal** | `debian:bookworm-slim` 的 `rootfs.tar.xz`（debuerreotype 产出） | **arm64 28.1 MB**（docker-library repo-info 实测） | **78 MB**（DockerState 对 amd64 实测，arm64 同量级） | `apt`/`dpkg` | 直接产出：https://github.com/debuerreotype/docker-debian-artifacts（`dist-arm64v8` 分支）；校验页 https://docker.debian.net/ |
| **Ubuntu base** | `ubuntu-base-24.04.5-base-arm64.tar.gz` | **29 MB**（cdimage 目录实测） | 约 90–110 MB（**估算，未实测**） | `apt`/`dpkg` | https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ |
| **Arch Linux ARM** | `ArchLinuxARM-aarch64-latest.tar.gz`（通用 AArch64） | **790.9 MiB ≈ 829 MB**（镜像站 2026-08-05 实测） | 约 2 GB 以上（**估算，未实测**） | `pacman` | https://os.archlinuxarm.org/os/ArchLinuxARM-aarch64-latest.tar.gz ；说明页 https://archlinuxarm.org/platforms/armv8/generic |
| **Fedora** | `fedora:latest` 容器基础镜像（rootfs tar） | **arm64 65.18 MB**（Docker Hub 标签页实测） | 约 190–220 MB（**估算，未实测**） | `dnf`/`rpm` | https://hub.docker.com/_/fedora （rootfs 由 Koji `Fedora-Container-Base` 产出） |

补充说明（都是核实过的细节，容易踩）：

- Alpine 目录里同时有 `.asc` / `.sha256` / `.sha512`，官方签名校验成本很低，建议保留。
- Arch 的 `os.archlinuxarm.org/os/` 索引页看起来还停在 2023 年（543 MB），但各镜像站与 `de3.mirror.archlinuxarm.org` 已经是 2026-08 的 790.9 MiB / 829 MB。**以镜像站的实际字节数为准**，索引页可能滞后。
- Debian 的「官方 rootfs」不是 cdimage 上的 tar，而是 debuerreotype 的可复现 tarball；`docker pull debian:bookworm-slim` 之后 `docker export` 也能拿到等价 rootfs，但那样会丢掉 debuerreotype 的校验链路。
- 体积对手机端的意义：Alpine 4 MB 与 Arch 830 MB 差两个数量级。App 内置容器若要把 rootfs 打进 APK 或首次启动即下载，Alpine 是唯一「无痛」档位；Debian/Ubuntu slim 属于「几十 MB、可接受」；Arch/Fedora 必须按需下载并提示用户。

### 1.3 选型建议

| 场景 | 推荐 |
|---|---|
| APK 内置、体积敏感、只需构建工具 | Alpine（musl 原生工具链，包最少、下载最快） |
| 需要跑厂商给的 x86 脚本、或任何「只在 glibc 上验证过」的二进制 | Debian slim（glibc，兼容性最好，78 MB） |
| 需要贴近 AOSP/LineageOS 官方构建环境（Ubuntu 22.04/24.04） | Ubuntu base 或直接 `proot-distro install ubuntu:24.04` |
| 需要 pacman 生态 / 最新 clang | Arch Linux ARM（但 830 MB 起，手机端不划算） |
| 需要 dnf/rpm 生态 | Fedora（65 MB 起，内核编译依赖齐全，但包里没优势） |

Alpine 的实际短板不是内核编译（见 §1.4），而是：
1. 任何预编译的第三方二进制（厂商打包的 `mkbootimg`、某些签名工具、Android 平台工具 jar 之外的 native 工具）基本都要自己重新编；
2. `bash` 不是默认 shell，内核脚本与多数构建脚本假设 bash 存在，需要 `apk add bash`；
3. 没有 `locales`、`glibc` 相关的调试工具链，排障时容易卡在「找不到符号」。

---

## 1.4 关键问题：AOSP 预编译 clang 在 Alpine(musl) 下能不能直接跑

**结论：不能。而且这个问题在手机上有两层，第一层比 libc 更致命。**

### 第一层（决定性）：架构不匹配

AOSP 的预编译工具链在 `platform/prebuilts/clang/host/linux-x86`——目录名本身就写明了是 **linux-x86（x86_64）宿主机**产物。AOSP 自己的工具链构建文档里，上传目标只有三种 host：

> "upload clang prebuilts in `prebuilts/clang/host/linux-x86`, `prebuilts/clang/host/darwin-x86`, and `prebuilts/clang/host/windows-x86`"
> —— https://android.googlesource.com/toolchain/llvm_android/+/main/BUILD.md

也就是说，**不存在官方的 aarch64 Linux 宿主版 clang**。手机是 aarch64，PRoot 只做路径重定向、不做指令翻译，所以 x86_64 的 `clang` 二进制在 PRoot 里根本不会被执行——报错通常是 `Exec format error`（而不是 libc 相关的报错）。想跑只能叠 qemu-user + binfmt_misc（Android 上通常要 root 且内核支持 binfmt，PRoot 本身不提供）或 box64 之类翻译层。clang 是计算密集型程序，翻译层下的编译速度不可接受（此点为推断，未实测）。

**所以「在手机上用 AOSP 官方 clang 编内核」这条路，本质上是架构问题，与 glibc/musl 无关。** 这也直接解释了为什么 Android 内核官方构建永远在 x86_64 服务器上跑。

### 第二层（若换成 aarch64 的 glibc clang，比如 Termux NDK 那套）：musl 不兼容

- musl 与 glibc **不是二进制兼容**：glibc 二进制依赖 `/lib64/ld-linux-*.so.2` 解释器与 `libc.so.6`，Alpine 上没有；症状是极具误导性的 `cannot execute: required file not found`（其实是 ELF interpreter 缺失）。
  参考：https://stackoverflow.com/questions/66963068/docker-alpine-executable-binary-not-found-even-if-in-path
- 真实案例（aarch64 环境、clang 本体）：`lzhiyong/termux-ndk` issue #175，`clang-18: cannot execute: required file not found`，`ldd` 报 `error while loading shared libraries: /usr/lib/libc.so: invalid ELF header`——因为 musl 侧 `/usr/lib/libc.so` 是链接脚本不是共享库。作者最终用 `patchelf --replace-needed libc.so /usr/lib/libc.so.6` 打补丁才跑起来。
  https://github.com/Lzhiyong/termux-ndk/issues/175
- `gcompat` 的真实定位：它提供 `libgcompat.so`（本质是 LD_PRELOAD 垫片）+ 一个同名的 glibc 动态链接器 stub，**不含任何头文件，官方明确说不能用于「需要 glibc 才能编译」的软件**。
  https://github.com/Stantheman/gcompat （README 原文：does not contain any headers, and cannot be used to build software that requires glibc）
- gcompat 的覆盖面也不足以支撑 clang：Kotlin/Native 在 Alpine 上加载自带的 `libclang.so` 时，即使把 `libtinfo` 等依赖补齐，仍缺 `mallinfo` / `backtrace` / `backtrace_symbols_fd` 三个 glibc 符号；JetBrains 的结论是「改用发行版自带的 musl 版 clang」。
  https://github.com/JetBrains/kotlin-native/issues/3771
- Alpine wiki 的口径也是「gcompat 适用于**更简单的**二进制」，并列出更重的方案（装完整 glibc、Flatpak/AppImage、容器）。
  https://wiki.alpinelinux.org/wiki/Software_management

实测代价提示：clang 不是一个孤立的可执行文件，内核构建会连带调用 `ld.lld`、`llvm-ar`、`llvm-nm`、`llvm-objcopy`、`llvm-objdump`、`llvm-strip`、`llvm-readelf`，还可能调 `llvm-size`、`llvm-cxxfilt`。用 patchelf + gcompat 逐个补齐这条路，成本远高于直接换发行版，**不建议**。

### 第三层：那到底该怎么办（三条可行路线）

| 路线 | 做法 | 适用性 |
|---|---|---|
| **A（推荐）用发行版原生 aarch64 clang** | Alpine：`apk add clang lld llvm`；Debian/Ubuntu：`apt install clang lld llvm`。内核主线对 arm64 + LLVM 是官方支持项（`make LLVM=1 ARCH=arm64`） | **手机端唯一现实路线**。Alpine 上有社区实测用 `LLVM=1` 在本机编译内核（含 musl 环境） |
| B（不推荐）gcompat + patchelf | `apk add gcompat` 后逐个 `patchelf --replace-needed` | 只适合单个小工具应急；对 clang 全家桶不可行 |
| C（x86_64 侧）用 AOSP clang | CI/PC 上 `PATH=prebuilts/clang/host/linux-x86/<clang-rXXXX>/bin:$PATH` | 想「和厂商/官方构建一致」就必须走这条，但只能放在 CI |

关于「llvm-musl 自建 clang」：理论上可行（Alpine 自己的 `clang` 包就是这么产出的，源码构建走 LLVM 官方支持的 musl 配置），但**自建 LLVM 在手机上要数小时到十几小时、峰值内存数 GB**，没有意义——直接用 `apk add clang` 拿到的就是 musl 原生构建。

**更正（2026-12-04 实测目录）**：`https://www.kernel.org/pub/tools/llvm/files/` 里**确实同时提供 aarch64 构建**——从 `llvm-11.1.0-aarch64.tar.xz` 到 `llvm-19.1.2-aarch64.tar.xz`，目录中还能看到 `llvm-23.1.0-rc3-aarch64`（2026-08），与 x86_64 版并存，同为 PGO 优化。所以手机端（Debian/Ubuntu 的 arm64 容器）可以直接用 kernel.org 的 aarch64 LLVM，不必依赖发行版 clang；但它是 glibc 构建（要求 glibc ≥2.28），在 Alpine(musl) 上不能直接跑。版本与内核代的匹配仍需按内核版本挑。

---

## 2. 编译 arm64 内核的完整依赖清单

### 2.1 必需项（两套发行版的包名对照）

| 用途 | Debian/Ubuntu 包名 | Alpine 包名 |
|---|---|---|
| 编译器 / 链接器 / 二进制工具 | `clang` `lld` `llvm` | `clang` `lld` `llvm` |
| 构建系统 | `make`（`build-essential` 含 gcc/make/libc 头） | `build-base`（含 gcc/make/musl-dev） |
| 配置系统 | `bc` `bison` `flex` | `bc` `bison` `flex` |
| 加密头文件（`sign-file`/模块签名） | `libssl-dev` | `openssl-dev` |
| libelf（`tools/objtool`、`resolve_btfids`） | `libelf-dev` | `elfutils-dev` |
| Python（Kconfig/脚本） | `python3` | `python3` |
| Perl（部分脚本/`scripts/` 工具） | `perl` | `perl` |
| rsync（`headers_install`） | `rsync` | `rsync` |
| 压缩/解压 | `zip` `unzip` `xz-utils` `lz4` `zstd` | `zip` `unzip` `xz` `lz4` `zstd` |
| 打包 initramfs | `cpio` | `cpio` |
| 设备树编译器 | `device-tree-compiler` | `dtc` |
| Git / GPG | `git` `gnupg` | `git` `gnupg` |
| `menuconfig` 的 ncurses | `libncurses-dev` | `ncurses-dev` |
| 模块安装/依赖 | `kmod` | `kmod` |
| BTF 生成（若开 `CONFIG_DEBUG_INFO_BTF`） | `dwarves`（提供 `pahole`） | `dwarves` |
| 加速 | `ccache` | `ccache` |
| shell 与基础工具（Alpine 必补） | 已有 | `bash` `coreutils` `findutils` `grep` `sed` `gawk` `tar` `linux-headers` |

### 2.2 Debian / Ubuntu 一条命令

```bash
apt-get update && apt-get install -y --no-install-recommends \
  build-essential make bc bison flex \
  libssl-dev libelf-dev libncurses-dev \
  python3 perl rsync git gnupg \
  zip unzip xz-utils lz4 zstd cpio \
  device-tree-compiler kmod dwarves ccache \
  clang lld llvm
```

### 2.3 Alpine 一条命令

```bash
apk add --no-cache \
  build-base make bc bison flex \
  openssl-dev elfutils-dev ncurses-dev linux-headers \
  python3 perl rsync git gnupg \
  zip unzip xz lz4 zstd cpio \
  dtc kmod dwarves ccache \
  clang lld llvm \
  bash coreutils findutils grep sed gawk tar
```

### 2.4 几点补充（都是容易返工的地方）

- **`LLVM=1` 需要 `lld`**：只装 `clang` 不装 `lld` 会在链接阶段才失败，报 `ld.lld: not found`。Alpine 的 `lld` 是独立包。
- **`objtool` 依赖 libelf**：Alpine 上包名叫 `elfutils-dev`（提供 `libelf.h`），不是 `libelf-dev`（那个包不存在，容易装错到 `libelf` 静态库）。
- **老内核（4.14/4.19/4.9）** 可能不支持 `LLVM=1` 聚合变量，需要逐项传 `CC/LD/AR/NM/STRIP/OBJCOPY/OBJDUMP/READELF/HOSTCC/HOSTCXX/HOSTAR/HOSTLD`，写法见 §5.2。
- **Alpine 上没有 `/usr/bin/env bash` 的隐式保证**，且部分内核脚本用 `#!/bin/bash`，不装 `bash` 会静默走错分支。
- **不要在 Alpine 里装 `gcompat` 来"以防万一"**：它会改变动态链接行为，反而让原生工具出现奇怪的符号解析问题。

---

## 3. 手机厂商开源内核源码获取渠道表

> 说明：下表的 URL 均为本轮实际检索到的页面；「形态」写的是**发布方式**，「defconfig」写的是**包内是否随附**（厂商整树一般都有，分仓库发布的要拼装）。

| 厂商 | 入口 | 发布形态 | 是否随包给 defconfig | 常见内核版本区间 | 核实状态 |
|---|---|---|---|---|---|
| **小米 / Redmi / POCO** | https://github.com/MiCode/Xiaomi_Kernel_OpenSource | **单仓多分支 git 树**，分支名形如 `<codename>-<Android 代号>-oss`（如 `shennong-u-oss`、`bsp-vermeer-t-oss`、`uke-v-oss`、`zephyr-w-oss`）；另配 `MiCode/kernel_build`、`MiCode/kernel_devicetree` | 是（`arch/arm64/configs/` 下，具体命名随分支不同） | 3.4（`cancro-kk-oss`）→ 4.4/4.9/4.14/4.19/5.4/5.10/5.15/6.1/6.6/6.12（如 `uke-v-oss` 树内含 `rust/`、`BUILD.bazel`） | **已核实**：仓库页、README 分支表、分支列表（最新分支更新到 2026-10/12） |
| **一加 / OPPO（欧加）** | https://github.com/OnePlusOSS （164 个仓库） | **按 SoC 分仓的 git 树**：`android_kernel_oneplus_<soc>` + 配套 `android_kernel_common_oneplus_<soc>`、`android_kernel_modules_and_devicetree_oneplus_<soc>`；分支名形如 `oneplus/sm8650_u_14.0.0_...`、`oneplus/mt6991_v_15.0.2_ace5_ultra` | 部分：单 kernel 仓可能不含 dtb/模块，需要拼 modules+devicetree 仓 | 3.x（`android_kernel_oneplus_one`）→ 4.14/5.4/5.10/5.15/6.1/6.6 | **已核实**（组织页与多个仓库页）；OPPO 自有品牌开源站本轮**未核实** |
| **realme** | https://github.com/realme-kernel-opensource | **按机型分仓**，命名形如 `realme_11pro_5g_...-AndroidU-kernel-source`、`realme_12-AndroidV-kernel-source`、`realme_neo7_turbo-AndroidV-kernel-source`，多为 `master` 单分支整树 | 是（整树，含 `arch/arm64/configs`） | 3.10/3.18/4.4/4.9/4.14/4.19/5.4/5.10/5.15/6.1（按 Android 版本递增） | **已核实** |
| **vivo / iQOO** | https://opensource.vivo.com/Project （项目列表页） | **官网按型号下 zip/tar**，条目命名如 `android_16.0_kernel_SM7550`、`android_15.0_kernel_UMS9230`、`android_16.0_kernel_MT6991T`；页面显示共 125 个项目 | 是（整包为完整 kernel 树） | 主流 5.10 / 5.15 / 6.1 / 6.6（按平台与 Android 版本） | **已核实**（列表页可读）；具体机型对应关系需按页面筛选 |
| **摩托罗拉** | https://github.com/MotorolaMobilityLLC （另有入口页 https://motorolamobilityllc.github.io/ ） | **GitHub 按平台分仓**：`kernel-mtk`、`kernel-sprd`、`kernel-kernel_device_modules-6.6`；平板走 `MotoTablets` 的 **GitHub Releases** 下 zip；更老机型仍在 SourceForge | 是（整树） | 4.4/4.9/4.14/4.19/5.4/5.10/5.15/6.1/6.6 | **已核实**（仓库页 + 官方入口页文字） |
| **三星** | https://opensource.samsung.com/ （Release Center 按型号检索） | **官网按型号下压缩包**：`SM-<型号>_<版本>_Opensource.zip`，其中可能含独立 `..._Kernel.zip` | 是（包里为完整 kernel 源码 + 构建说明） | 3.10 → 4.4/4.9/4.14/4.19/5.4/5.10/5.15/6.1（Exynos 与高通两线） | **已核实**：检索页示例 `SM-F946B`（Android 15）、`SM-N981N`（Android 13）；另有 `Samsung-OSS-Kernels` 组织放少量旧机型 |
| **Google Pixel / GKI** | https://android.googlesource.com/kernel/common ；清单 https://android.googlesource.com/kernel/manifest | **git + repo/Gerrit**：`repo init -u https://android.googlesource.com/kernel/manifest -b common-androidXX-<ver>`；构建用 Bazel(Kleaf) 或 `build/build.sh` | 是（`build.config.*` + `arch/arm64/configs/*_defconfig`） | 4.4/4.9/4.14/4.19/5.4/5.10/5.15/6.1/6.6/6.12/6.18 | **已核实**：分支页（`android12-5.10` 仍在更新，最新提交 2026-11）、构建文档 https://source.android.com/docs/setup/build/building-kernels 、分支/构建系统对照表 https://source.android.com/docs/setup/reference/bazel-support |
| **荣耀（HONOR）** | https://www.honor.com/global/opensource/ （Open Source Release Center） | **官网按产品类别检索下载**；页面声明「找不到对应代码可发邮件索取」，邮箱 `support@hihonor.com`，邮件主题用 `Open Source Codes Issue` | 通常随包（未逐个核实） | 与机型绑定，近年多为 5.10 / 5.15 / 6.1 | **入口已核实**（官方页面原文）；具体机型的下载包**未核实**（社区记录显示部分机型长期拿不到） |
| **中兴 / 努比亚（nubia）** | https://github.com/ztemt （`nubia_public`，如 `NX729J`、`NX659J_Q_kernel`、`NX563J_N_kernel`） | **GitHub 按机型分仓**，命名即型号 | 是（整树） | 3.4 / 3.10 / 3.18 / 4.4 / 5.10 等，随年代 | **GitHub 侧已核实**；中兴官方开源门户（`opensource.zte.com.cn` 一类地址）本轮**未核实**，不要凭猜测写进代码 |
| **魅族（Meizu）** | https://github.com/meizuosc | **GitHub 按机型分仓**（`m9`/`m03x`/`m463`/`m571`/`m685`/`m576` 等），README 直接给了 `make xxx_defconfig` 命令 | 是 | 2.6/3.x/3.10/3.18/4.4（老机型为主） | **已核实（仅老机型）**；`meizuosc.github.io` 的 issue 列表显示近年机型（魅族 20/21、M381Q、mBlu 21）仍在被反复索要源码，说明**未发布** |

补充判断（选择机型时要看的三件事）：

1. **整树 vs 分仓**：小米/realme/摩托罗拉/ztemt 是「一个分支一棵完整树」，直接 `git clone -b <branch>` 就能编；一加/OPPO 与部分新平台是「kernel + common + modules_and_devicetree」拆仓，必须按 `kernel_manifest` 或 build.config 拼装，漏一个仓就会出现 `Image` 能出、但设备起不来的情况。
2. **defconfig 命名不统一**：老树在 `arch/arm64/configs/<codename>_defconfig`；新树（GKI/Kleaf 体系）常见 `arch/arm64/configs/vendor/<...>_defconfig` 或 `*_gki_defconfig`。**先 `ls arch/arm64/configs/` 再决定命令**，不要照抄别人博客。
3. **只有 kernel 没有 dtb**：高通/MTK 平台 boot 需要 `Image.gz-dtb` 或独立 `dtbo.img`，dtb 不在 kernel 仓时，必须从 `kernel_devicetree` / `modules_and_devicetree` 仓拿，否则打出来的包刷进去就是「黑屏 + 不进系统」。

---

## 4. 现实可行性评估：手机端编译 vs CI 编译

### 4.1 已核实的客观数据

| 数据点 | 数值 | 来源 |
|---|---|---|
| PRoot 系统调用开销 | open+close 1.6 µs → 105 µs（≈64×）；clock_gettime ≈5×；UDP 收发 ≈14× | Pixel 7 实测，https://makerspet.com/blog/oomwoo-smartphone-ros2-termux/ |
| 持续满载会降频 | ripgrep 编译消耗 2 分 50 秒 CPU 时间，在能维持 10 核满频的机器上墙钟 30 秒；手机 90 秒后开始降频，墙钟远超线性预期 | https://cosyra.com/guides/rust-on-termux.html |
| 小内存设备 OOM | Termux 中即便系统仍显示约 5 GB 空闲，链接阶段（rustc + ld 峰值可 >5 GB）仍被内核杀掉，需要加 swap 或 `-j1` | https://github.com/termux/termux-app/issues/4716 |
| 6 GB 手机的实测建议 | 「不要在 6 GB 手机上跑完整构建」，OOM 时建议关应用、加 swap 或改到 proot/host | https://github.com/soulexit/panvk-exynos9611-kbase-termux/blob/main/docs/BUILD.md |
| Android 后台限制 | 构建脚本需 `termux-wake-lock`、保持屏幕/充电，否则系统会暂停进程 | 同上 + 多篇实测 |

### 4.2 内核编译本身的资源画像（经验值，**未实测**）

| 项 | 量级 | 备注 |
|---|---|---|
| 源码树磁盘 | 2–6 GB（含 `.git` 与 `out/`） | 完整 git 历史树更大；`--depth=1` 可压到 ~1 GB |
| 全量编译墙钟（aarch64 手机，4–8 核） | **数小时**（低端 6–10 h，旗舰 2–4 h） | 随 SoC/散热差异极大；PRoot 开销与降频叠加 |
| 峰值内存 | 2–8 GB | `ld.lld` 链接 `vmlinux`（尤其开 LTO/CFI）时最高；`-j` 值直接决定峰值 |
| 热 | 持续 80–90°C 级，电池同时被充放 | 建议摘壳、风扇、限 `-j` |

> 结论：**手机端全量首次编译是"能跑完但不推荐"**。要跑就必须：`-j4~6`、开 zram/swap、`termux-wake-lock`、插电、关 LTO/CFI（省内存但产物与原厂不同）。

### 4.3 两条路线对比

| 维度 | 手机端本地编译（PRoot + 发行版 clang） | CI（x86_64）编译 + 手机端只打包 |
|---|---|---|
| 工具链一致性 | 只能用发行版 clang，版本与厂商/AOSP 可能不一致 | 可用 AOSP 官方 `prebuilts/clang/host/linux-x86/<clang-rXXXX>`，与厂商构建一致 |
| 速度 | 数小时，且受降频/PRoot 影响 | 4 vCPU/16 GB 的标准 runner，全量约 20–40 分钟（**经验值，未实测**） |
| 内存 | 2–8 GB 峰值，OOM 风险高 | 16 GB，基本不会 OOM |
| 热/续航 | 明显发热、耗电，长期伤电池 | 无 |
| 离线能力 | 强（源码与工具都在本地） | 弱（需推送/拉取，私有源码要凭据） |
| 源码保密 | 不出本机 | 需上传到第三方 CI（私有仓可用 self-hosted runner 规避） |
| 迭代调试 | 增量编译快（改一文件几十秒~几分钟） | 每次都要跑流水线，反馈慢 |
| 成本 | 0 | public repo 免费；private repo 有免费额度上限，超出计费 |
| 失败模式 | 热降频、OOM、后台被杀、glibc/musl 混用 | 网络、凭据、runner 配额、缓存失效 |

### 4.4 推荐路线（明确取舍）

1. **主路线：CI 全量编译 + 手机端只做打包与刷入。**
   - CI 产出 `Image` / `Image.gz` / `Image.gz-dtb` / `dtbo.img` / `*.ko`；
   - 手机端容器只装 `zip unzip cpio` 与 `AnyKernel3`，把产物塞进去、改 `anykernel.sh`、`zip -r9`、交给 Magisk/KernelSU 的刷写器或 recovery。
   - 手机端容器这时对发行版几乎没有要求——**Alpine 最合适**（4 MB、`zip`/`cpio` 齐全）。
2. **辅路线：手机端只做增量重编（改一两个文件/调 config）。**
   - 这种情况下必须本地有完整编译环境，选 **Debian slim**（glibc，兼容性最好、厂商脚本不容易翻车）或 **Alpine**（最小，但需接受部分脚本要改 `bash` 路径）。
   - 首次 `make` 产物（`out/`）从 CI 拿回来，避免手机端跑第一次全量。
3. **不建议**：在手机上用 gcompat 拼 AOSP clang，或在 PRoot 里叠 qemu 跑 x86_64 clang。

---

## 5. 标准命令序列示例（标注易错点）

### 5.1 拉源码

```bash
# A. 厂商整树（小米/realme/一加单仓）
git clone --depth=1 -b <branch> <repo-url> kernel
# 例：git clone --depth=1 -b shennong-u-oss \
#      https://github.com/MiCode/Xiaomi_Kernel_OpenSource.git kernel

# B. 分仓（一加/OPPO 新平台）：按 kernel_manifest 或 build.config 决定要哪几个仓
#    至少：kernel + common + modules_and_devicetree，分支必须完全对应

# C. Google GKI / Pixel
repo init -u https://android.googlesource.com/kernel/manifest -b common-android13-5.10
repo sync -c -j4
```
易错点：`--depth=1` 之后无法切 tag/分支对比，需要复现厂商构建时别用；分仓方案里**三个仓的分支名必须一致**，混用会出现大量未定义符号。

### 5.2 选 defconfig

```bash
cd kernel
ls arch/arm64/configs/            # 先看真实文件名！新树可能在 vendor/ 子目录
make ARCH=arm64 O=out <codename>_defconfig
# 新树常见形式：
# make ARCH=arm64 O=out vendor/<codename>_defconfig
# GKI 系：
# make ARCH=arm64 O=out gki_defconfig   (再 merge vendor 片段)
```
易错点：
- `O=out` 一旦用了，**后续每条 make 都必须带同一个 `O=out`**，否则配置写不回、或触发 `run 'make mrproper'`。
- 有的厂商 defconfig 依赖 `scripts/kconfig/merge_config.sh` 叠加片段（`vendor/xxx.config`），单跑 defconfig 会缺驱动。

### 5.3 编译（推荐写法：新树 / 支持 LLVM=1）

```bash
export ARCH=arm64
export SUBARCH=arm64
export PATH=/path/to/clang/bin:$PATH      # Alpine: /usr/bin；AOSP: clang-rXXXX/bin

make -j6 O=out ARCH=arm64 \
  LLVM=1 \
  CC=clang LD=ld.lld AR=llvm-ar NM=llvm-nm STRIP=llvm-strip \
  OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump READELF=llvm-readelf \
  HOSTCC=clang HOSTCXX=clang++ HOSTAR=llvm-ar HOSTLD=ld.lld \
  CLANG_TRIPLE=aarch64-linux-gnu- \
  CROSS_COMPILE=aarch64-linux-gnu-
```
> `LLVM=1` 本身就会展开成上面那一串；这里同时写出来是为了在老树上可以直接抄。主线文档口径：`make LLVM=1 ARCH=arm64`（https://docs.kernel.org/kbuild/llvm.html）。

### 5.4 编译（老树 / 只认逐项变量，如 4.14、4.19、部分 MTK 树）

```bash
make -j6 O=out ARCH=arm64 \
  CC=clang \
  CLANG_TRIPLE=aarch64-linux-gnu- \
  CROSS_COMPILE=aarch64-linux-gnu- \
  CROSS_COMPILE_ARM32=arm-linux-gnueabi-
```
（MTK 官方 `build-howto.txt` 的写法是 `CROSS_COMPILE=aarch64-linux-androidkernel-` + `CLANG_TRIPLE=aarch64-linux-gnu-`，见 https://github.com/MediaTek-Labs/common-kernel-4.19/blob/master/build-howto.txt ）

易错点：
- 老树经常**不支持 `LLVM=1`**，链接阶段才报错；
- `CROSS_COMPILE` 只影响 binutils 前缀，不影响 clang 本体，别指望它换编译器；
- 4.x 树对 clang 版本敏感，太新的 clang 会因 `-Werror`/内建汇编差异失败，需要 `KCFLAGS="-Wno-..."` 或按厂商 README 指定版本。

### 5.5 取产物

```bash
ls -l out/arch/arm64/boot/
# Image          未压缩内核
# Image.gz       gzip 内核
# Image.gz-dtb   内核 + 追加 dtb（需 CONFIG_BUILD_ARM64_APPENDED_DTB_IMAGE=y）
# dtbo.img       若树内编 dtbo
```
- 是否产出 `-dtb` 版本由 `CONFIG_BUILD_ARM64_APPENDED_DTB_IMAGE` 决定（`arch/arm64/Makefile` 里 `KBUILD_IMAGE := Image.$(suffix_y)-dtb`）。
  参考：https://android.googlesource.com/kernel/msm/+/refs/heads/android-msm-coral-4.14-android13/arch/arm64/Makefile
- 模块：`out/**/*.ko`，`INSTALL_MOD_PATH` 用于安装；A/B + GKI 设备还要区分 `vendor_dlkm` / `system_dlkm`。

### 5.6 AnyKernel3 打包

```bash
git clone --depth=1 https://github.com/osm0sis/AnyKernel3.git
cp out/arch/arm64/boot/Image.gz-dtb AnyKernel3/
cd AnyKernel3
# 编辑 anykernel.sh 的四处关键项：
#   kernel.string=           展示名
#   do.devicecheck=1         开启机型校验
#   device.name1=            必须是 ro.product.device / ro.build.product 的值
#   BLOCK=/dev/block/bootdevice/by-name/boot;   （多数机型可留 auto 探测，但要确认）
#   IS_SLOT_DEVICE=1         A/B 设备必须为 1（或 auto）
zip -r9 kernel-$(date +%Y%m%d).zip * -x .git README.md '*placeholder'
```
易错点（按踩坑概率排序）：
1. **zip 的根目录必须是 `anykernel.sh`**，多套一层文件夹 recovery 直接不认；
2. **`device.name1` 写错** → 报「设备不匹配」拒绝刷入；写得太松 → 刷到别的机型上；
3. **A/B 设备漏 `IS_SLOT_DEVICE=1`** → 刷到非当前槽，重启后看不到效果；
4. **`Image` / `Image.gz` / `Image.gz-dtb` 选错** → bootloader 解不出内核；
5. **`do.modules=1` 但没把 `.ko` 放进 `modules/` 下按真实路径** → 起来后驱动缺失、WiFi/触摸失效；
6. **没备份原厂 `boot.img`（以及 `vendor_boot.img` / `dtbo.img`）** → 一旦不进系统只能靠 fastboot/9008 救；
7. **LICENSE 被 `-x` 排除** → 分发时违反 AK3 许可要求（README 明确要求保留）。

---

## 6. 未核实项清单

以下内容本轮**没有拿到可引用的一手证据**，实现前必须自行验证，不要直接写进代码或文档正文：

1. **Alpine / Ubuntu / Arch / Fedora 的「解压后体积」**：只有 Debian（78 MB）有第三方实测；其余为估算，量级可信但数字不要当结论。
2. **AOSP/内核社区上传的 aarch64 宿主 clang**：确认「AOSP 官方只有 x86 宿主」；是否存在社区维护的 aarch64-glibc clang 预编译包（可跑在 Debian/Ubuntu 的 arm64 容器里），本轮未查到可信来源。
3. ~~`kernel.org` slim LLVM 是否提供 aarch64 宿主构建~~ —— **已核实：提供**，`files/` 目录下存在 `llvm-*-aarch64.tar.xz`（从 11.1.0 起与 x86_64 版并列）。未核实的只是具体版本与内核代的匹配关系。
4. **qemu-user/binfmt 在 Android + PRoot 下跑 clang 的可行性**：未实测；按原理推断性能不可接受。
5. **手机端全量编译的实际墙钟与峰值内存**：只有零散的「数小时」「>5 GB 峰值」旁证，没有针对 arm64 内核的同条件实测。
6. **GitHub Actions `ubuntu-latest` runner 的当前规格（4 vCPU / 16 GB / 14 GB SSD）**：属于长期稳定的官方口径，但本轮未逐条比对最新文档。
7. **荣耀各机型是否真的有对应源码包**：只核实了官方入口页与「可邮件索取」的声明；社区记录显示部分机型长期缺包。
8. **OPPO 自有品牌（非一加）的官方开源站地址**：未核实；本表只给出已确认的 `OnePlusOSS`。
9. **中兴官方开源门户**（ZTE 非 nubia 品牌）：未核实；本表只给出已确认的 `github.com/ztemt`。
10. **各厂商「常见内核版本区间」**：由仓库分支名/Android 版本推断（如 `-u-oss` → 6.1/6.6，`-v-oss` → 6.12），未逐个机型核对 `Makefile` 的 `VERSION/PATCHLEVEL`。
11. **defconfig 的具体路径与文件名**：只给了「`arch/arm64/configs/` 下」这一级结论，新平台的 `vendor/` 子目录命名未逐个核实，实现时请用 `ls` 而不是硬编码路径。
12. **CFI/LTO 在发行版 clang 下与厂商构建产物的一致性**：未核实；关闭 LTO/CFI 能降内存，但产物与原厂不同，可能影响部分安全特性或模块签名校验。

---

## 7. 用户约束的落地（2026-12-04 追加）

以下四条是用户当场定的方向，与前文「无 root PRoot 为主线」的默认假设冲突时，**以本节为准**。

### 7.1 优先 root，而不是「无 root 只能 PRoot」

有 root 之后可选形态从一种变成三种，取舍完全不同：

| 形态 | 需要 root | 文件系统语义 | 系统调用开销 | 适用 |
|---|---|---|---|---|
| PRoot（路径重定向） | 否 | 被改写，符号链接/硬链接不可靠 | 高（open+close ≈64×） | 无 root 时的回退 |
| **chroot + bind mount** | **是** | **与宿主一致（真实 ext4 语义）** | **几乎为零** | **root 方案的主选** |
| 直接跑在宿主 | 是 | 完全一致 | 零 | 不需要隔离时 |

结论：App 拿到 root 就应当走 `chroot` + `mount --bind`，PRoot 降级为「没 root 时的可选模式」。这同时把 §4 里 PRoot 的系统调用开销与降频叠加问题一并去掉。

### 7.2 内核源码不能放在「被模拟出来的用户空间」

这是本轮最实质的一条修正。原因：

- PRoot 会把 guest 里的绝对路径改写，**符号链接目标会被重写**，且有跳数上限（约 40 层）；内核树在 `git checkout` 与编译过程中会生成/使用大量符号链接（`include/generated`、`arch/arm64/include/generated`、`tools/` 下的链接等），放在模拟空间里就是断链、`Too many levels of symbolic links`、构建脚本找不到头文件。
- 所以源码树必须落在**真实 ext4 目录**，再 bind 进容器：

```text
真实目录：/data/local/tmp/kbuild/<device>/   或   /data/data/<pkg>/files/kernel/<device>/
容器内：  bind mount 到 /build/kernel
```

- **不能放 `/sdcard`（/data/media/0）**：那是 FUSE 挂载，没有可执行位、不支持硬链接、符号链接创建受限，`git` 与 `make` 都会当场失败。`/sdcard` 只适合放**下载缓存**（tar.gz / zip 这类不需要权限位的整块文件）。
- 即使用 PRoot，也必须让源码树位于真实目录并 bind 进去，绝不在映射出的 `/root`、`/home` 里做 checkout 与编译。

这条属于「位置普通但会当场炸」的问题：改一个挂载点即可，不需要改架构。

### 7.3 大文件与源码包走多线程下载

- 容器内装 `aria2`，`aria2c -x16 -s16 -k1M -c <url>`——分片并发 + 断点续传，比单流 `curl` 快得多，尤其对 vivo/三星这类单线程限速的官网直链。
- 分段下载依赖服务端支持 `Range`。GitHub `codeload` 动态打包的 tar.gz、部分厂商 CDN 是否支持**需实测**；不支持时自动回退单流，不要因为分片失败就判定「下载坏了」。
- git 拉取用 `--depth=1`（只有需要历史对比时才 `--filter=blob:none` 再按需补），内核整树 2–6 GB，浅克隆能砍掉大头。
- 下载完必须校验：官方 `.sha256`/`.sha512`（Alpine 有）、厂商包内 checksum、或至少记录大小与来源 URL。

### 7.4 先做最小闭环，别贪多

第一阶段只做这一条链路，其余全部后置：

```
单机型 → 单源码仓 → 单 defconfig → 编译出 Image/Image.gz-dtb → AnyKernel3 打包 → 产物校验
```

明确**不做**（后续版本再说）：多机型源码库与自动识别、增量构建缓存管理、内置刷入、OTA 跟踪、厂商源码自动发现。

### 7.5 与红线的一处冲突提醒

「给 App 授予 root」很容易滑向「顺手把 zip 直接刷进 boot」。**本机 root 是内核漏洞临时提权，写任何分区一个字节即变砖**（见全局记忆 `never_write_partitions_temp_root`）。因此：

- App 只**产出** AnyKernel3 zip 并做校验，**不提供**任何 `dd`/`flash`/`remount rw` 能力；
- 刷入交给第三方 recovery、KernelSU/Magisk 的刷写器或用户自己的电脑；
- root 能力只用于：`mount --bind`、chroot、读写 `/data/local/tmp`、保活。

---

## 参考资料

- Alpine minirootfs aarch64 目录：https://dl-cdn.alpinelinux.org/alpine/v3.24/releases/aarch64 （2026-12 检索，`alpine-minirootfs-3.24.0-aarch64.tar.gz` 标 4M；阿里云镜像标 3.9 MB）
- Alpine 软件管理 / glibc 程序：https://wiki.alpinelinux.org/wiki/Software_management
- gcompat 说明（不含头文件、不可用于构建）：https://github.com/Stantheman/gcompat
- Alpine 上「binary not found」实为动态链接失败：https://stackoverflow.com/questions/66963068/docker-alpine-executable-binary-not-found-even-if-in-path
- aarch64 环境下 clang 在 musl 上失败与 patchelf 修法：https://github.com/Lzhiyong/termux-ndk/issues/175
- musl 下 libclang 缺 glibc 符号：https://github.com/JetBrains/kotlin-native/issues/3771
- Debian bookworm-slim 体积（28.1 MB arm64 / 78 MB 解压）：https://github.com/docker-library/repo-info/blob/master/repos/debian/remote/bookworm-slim.md ；https://dockerstate.com/images/debian/bookworm-slim
- Debian 可复现 rootfs 产物：https://github.com/debuerreotype/docker-debian-artifacts
- Ubuntu Base 24.04 下载页（arm64 29 MB）：https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/
- Arch Linux ARM 通用 AArch64 说明：https://archlinuxarm.org/platforms/armv8/generic ；镜像站 790.9 MiB（2026-08-05）：https://mirrors.dotsrc.org/archlinuxarm/os
- Fedora 容器镜像 arm64 65.18 MB：https://hub.docker.com/_/fedora/tags
- AOSP 预编译 clang（host/linux-x86，仅 x86 宿主上传）：https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/ ；https://android.googlesource.com/toolchain/llvm_android/+/main/BUILD.md
- 内核 LLVM 构建官方文档：https://docs.kernel.org/kbuild/llvm.html
- kernel.org slim LLVM toolchains：https://www.kernel.org/pub/tools/llvm
- Alpine 上 LLVM=1 编内核的社区实测（含 musl 环境）：https://12101111.github.io/llvm-compile-kernel-initramfs
- Android 内核构建文档：https://source.android.com/docs/setup/build/building-kernels
- Android 分支与构建系统对照：https://source.android.com/docs/setup/reference/bazel-support
- android common kernel 分支/生命周期：https://source.android.com/docs/core/architecture/kernel/android-common
- 小米内核仓库：https://github.com/MiCode/Xiaomi_Kernel_OpenSource
- 一加开源组织：https://github.com/OnePlusOSS
- realme 内核仓库：https://github.com/realme-kernel-opensource
- vivo 开源项目列表：https://opensource.vivo.com/Project
- 摩托罗拉开源入口：https://motorolamobilityllc.github.io/ ；https://github.com/MotorolaMobilityLLC/kernel-mtk
- 三星开源发布中心：https://opensource.samsung.com/
- 荣耀开源发布中心：https://www.honor.com/global/opensource/
- nubia 公开仓库：https://github.com/ztemt
- 魅族开源仓库：https://github.com/meizuosc
- AnyKernel3（osm0sis）：https://github.com/osm0sis/AnyKernel3
- AnyKernel3 打包实践：https://blog.shettydev.com/2024/06/01/android-kernel-building-guide ；https://github.com/tiann/KernelSU/discussions/952
- PRoot 系统调用开销实测：https://makerspet.com/blog/oomwoo-smartphone-ros2-termux/
- 手机持续编译的热/降频实测：https://cosyra.com/guides/rust-on-termux.html
- Termux 大内存构建 OOM：https://github.com/termux/termux-app/issues/4716
- 6 GB 手机上的构建建议：https://github.com/soulexit/panvk-exynos9611-kbase-termux/blob/main/docs/BUILD.md
