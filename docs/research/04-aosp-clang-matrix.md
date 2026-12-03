# AOSP Clang 版本 ↔ Android 版本 ↔ 内核代 匹配矩阵

> 2026-12-04 调研。范围：`prebuilts/clang/host/linux-x86` 的 linux-x86 宿主预编译包（CI 上交叉编译 arm64 内核），不含手机端工具链。本机直连 android.googlesource.com 超时，以下 Gitiles 内容取自 websearch 的页面原文索引片段；tarball 未实际下载。

## 0. 三条版本线

1. **平台默认 clang**：prebuilts README 的 “clang-rXXXX for Android X release”。
2. **GKI/ACK 内核 clang**：`kernel/common` 各分支 `build.config.constants` 的 `CLANG_VERSION`。
3. **厂商内核自带 clang**：`build.config`、`build-kernels-clang.sh` 或 README 指定，常比同代 AOSP 更老。

选型优先级：**内核树写死的版本 > 同代 GKI 分支 > Android release 平台默认 > 按内核版本号猜**。三者常不一致，例如 Android 16 平台默认 `clang-r547379`，android16-6.12 内核却固定 `clang-r536225`。

## 1. Android 版本 ↔ 平台 clang 目录

对应关系来自 prebuilts 根目录 `README.md` 的 “Android Platform” 段（已核实，索引片段：<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/main/README.md>）。

| Android 版本 | 发布/平台目录 | 上游 clang | 目录存在性核验 |
|---|---|---|---|
| 10 Q | `clang-r353983c`；Q-QPR2 `clang-r353983c1` | 9.0.3 | android10-release 树列出 r353983c（已核实，索引片段） |
| 11 R | `clang-r383902b`；R-QPR2 `clang-r383902b1` | 11.0.x | tag android-11.0.0_r5 树列出 r383902b（已核实，索引片段） |
| 12 S | `clang-r416183b1`（发布）；默认 `clang-r416183b` | 12.0.5 | android12-release 树列出两者（已核实，索引片段） |
| 13 T | `clang-r450784d`（发布）；默认/内核 `clang-r450784e` | 14.0.7（r450784e 实测） | android13-release 树列出 r450784d；r450784e 在 main 树存在（已核实） |
| 14 U | `clang-r487747c` | 17.0.2 | tag android-14.0.0_r44 树列出（已核实，索引片段） |
| 15 V | `clang-r522817` | 18.0.1 | android15-release 树列出（已核实，索引片段） |
| 16 | `clang-r547379` | 20.0.0 | main 树列出，README 明写 “Android 16 release”（已核实） |
| mainline（2026-12） | `clang-r614150` | 23.0.1 | main-kernel 树列出，README 写明 Mainline 当前版本（已核实） |

补充：Android 9 及更早不是 clang-r 命名。P release 用 `clang-4691093`（README，已核实）；Oreo 用 `clang-4053586`（社区资料，未核实）。老 4.4/4.9 厂商树可能仍在用。

目录核验 URL（均为 prebuilts 仓库）：Q `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/android10-release>`；R `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/tags/android-11.0.0_r5>`；S `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/android12-release>`；T `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/android13-release>`；U `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/tags/android-14.0.0_r44>`；V `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/android15-release>`；16/mainline `<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/main>`、`<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/main-kernel>`。

**关键陷阱（已核实）**：Android 16 平台 clang 是 r547379，但 android16-6.12 内核的 `CLANG_VERSION = r536225`（clang 19.0.1）。索引片段：<https://android.googlesource.com/kernel/common/+/refs/heads/android16-6.12/build.config.constants>。

## 2. 内核代 ↔ 常用 clang

| 内核代 | 推荐/通行 clang | 依据与可信度 |
|---|---|---|
| 4.9 | **`clang-r353983c`**（9.0.3）；备选 `clang-r365631c`（9.0.8） | AOSP `android-4.9` 的 cuttlefish 配置写 r353983c（社区镜像，高）；华为 Kirin 970 4.9 README 同（厂商文档，高）；LineageOS amlogic 4.9 用 r365631c（中） |
| 4.14 | **`clang-r353983c`** | realme 4.14 厂商内核 `BRANCH=android-4.14`、clang-r353983c（厂商源码，中高） |
| 4.19 | Q 代 `clang-r365631c`；稳定/Android 12 代 `clang-r416183b` | Google `android-4.19-q` 写 r365631c；`android-4.19-stable` 与 Pixel 4.19 写 r416183b（Google 原页，高）。稳定树优先 r416183b |
| 5.4 | **`clang-r416183b`**（12.0.5）；Android 11 初版可 `clang-r383902b` | `android12-5.4` 配置写 r416183b（Google 原页，高）；Lineage 11/12-5.4 也钉它（中高）；XDA 的 Android 11-5.4 用 r383902b（中） |
| 5.10 | Android 12 基底 **r416183b**；Android 13 基底 **r450784e** | `android12-5.10` 配置写 r416183b；`android13-5.10` constants 写 r450784e（均 Google 原页，高） |
| 5.15 | Android 13 基底约 r450784e；Android 14 基底约 r487747c | Android 14 README 指向 android14-5.15 且当时内核 r487747（索引片段，中高）；13-5.15 未逐行读 constants，按同代推断（未核实） |
| 6.1 | Android 14 基底 **r487747c**；Android 15 基底 **r522817** | `android14-6.1` constants 写 r487747c（Google 原页，高）；Android 15 README 写内核当前 r522817 并指向 15-6.1 configs（中高，未逐行读 constants） |
| 6.6 | **`clang-r510928`** | `android15-6.6` constants 写 r510928（Google 原页，高） |
| 6.12 | **`clang-r536225`**（19.0.1） | `android16-6.12` constants 写 r536225（Google 原页，高） |
| android-mainline | **`clang-r614150`**（2026-12 快照） | `android-mainline/bazel/constants.scl` 写 r614150（Google 原页，高） |

补充：Android 13-5.10 用 r450784e，Android 14-6.1 用 r487747c。**Android 基底比内核版本号更能决定 clang**。

## 3. 版本选择原则与失败形态

### 3.1 为什么内核越老、clang 越保守

- 老树没为新诊断做过修复：缺函数原型、隐式声明、整数/指针混用普遍存在，新 clang 把这些警告升级为错误。
- 内核普遍带 `-Werror`，GKI 常开 `CONFIG_WERROR=y`。新警告会直接中断编译；社区在 5.4 上换新 clang 的实测是 “hundreds of spurious errors”（<https://github.com/thw01f/nethunter-spacewar-kernel/blob/main/docs/BUILD.md>，中）。
- 旧 clang 与旧树一起被验证过。Droidian 在旧三星设备内核上实测：r450784d 能编过但卡开机 logo，换回 r349610/r353983c 才能启动（<https://docs.droidian.org/porting-guide/kernel-compilation>，中）。

### 3.2 新 clang 编老内核的典型失败

1. **Clang 15 起 `-Wint-conversion` 默认变错误**：整数隐式转指针/指针转整数报 `incompatible integer to pointer conversion`（Red Hat，已核实，索引片段：<https://www.redhat.com/en/blog/new-warnings-and-errors-clang-15>）。
2. **Clang 16 起 `-Wimplicit-function-declaration`、`-Wimplicit-int` 默认变错误**：漏 include/原型报 `call to undeclared function ... ISO C99 ...`（Red Hat，已核实：<https://www.redhat.com/en/blog/new-warnings-and-errors-clang-16>）。
3. **Android 14 的 r487747c 已带上述严格行为**：NDK r26 changelog 明确写它把 `-Wimplicit-function-declaration` 在 C11+ 当错误。用 Android 14/15 clang 编 4.9/4.14 命中概率很高（已核实：<https://github.com/android/ndk/wiki/Changelog-r26>）。
4. **asm goto / 内建汇编**：Clang 9.0.0 才支持 asm goto，Linux 文档最低要求 11.0.0；带输出 asm goto 的 tied-output 缺陷到 clang 14 才修复（社区注释，未逐条核实）。老内核的 `asm_volatile_goto` 分支没在新 clang 上测过，曾有 clang 9 编 4.19 报 `implicit declaration of function 'asm_volatile_goto'` 的案例（中：<https://github.com/fishinabarrel/linux-kernel-module-rust/issues/123>）。9/11 门槛已核实（LWN：<https://lwn.net/Articles/905367/>）。
5. **内建汇编器更严格**：新 integrated assembler 对旧语法、寄存器约束、`.arch` 更挑剔，旧 `.S` 可能需补丁（社区经验，未逐条核实）。
6. **编译成功 ≠ 能开机**：代码生成、CFI、KMI/ABI 都可能变。GKI 下编译器不匹配可能直接 CFI failure；社区文档要求 6.12 模块与 r536225 完全一致（中：<https://github.com/Poplar477a/op15-droidspaces-lkm>）。

反向也成立：老 clang 编新内核会因缺 asm goto、新内建函数、新汇编语法失败；Linux 文档最低 clang 11.0.0，现代内核常要 14+。

## 4. 只下载单个 clang 目录

Gitiles `+archive` 支持仓库任意子目录的服务端打包。官方 API 文档写明：`+archive/refs/heads/master.tar.gz`、子目录 `+/refs/heads/master/java/com/google/gitiles/dev.tar.gz`，支持 `.tar.gz`/`.zip`，修订可用 `refs/heads/<branch>`、tag 或 commit SHA（已核实，索引片段：<https://gerrit.googlesource.com/gitiles/+/master/Documentation/api-reference.md>）。

```bash
BASE=https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86
curl -fL -o clang-r522817.tar.gz \
  "$BASE/+archive/refs/heads/main/clang-r522817.tar.gz"
mkdir -p clang-r522817
tar -xzf clang-r522817.tar.gz -C clang-r522817
./clang-r522817/bin/clang --version
```

可复现写法用 tag 或 SHA：

```bash
curl -fL -o clang-r487747c.tar.gz \
  "$BASE/+archive/refs/tags/android-14.0.0_r44/clang-r487747c.tar.gz"
curl -fL -o clang-r487747c.tar.gz \
  "$BASE/+archive/<commit-sha>/clang-r487747c.tar.gz"
```

Yocto meta-arm 配方用 `${ANDROID_CLANG_HASH}` SHA 加 `;subdir=${ANDROID_CLANG_VERSION}`，即 SHA 锁定、解到同名目录（已核实：<https://patchwork.yoctoproject.org/project/arm/patch/20220117150002.16976-1-anders.dellien@arm.com/>）。

**解压结构**：`+archive` 打包的是子目录内容本身，不会多一层 `clang-rXXXX/`；归档根下直接是 `bin/`、`lib/`、`lib64/`（旧版）、`libexec/`、`runtimes_ndk_cxx/`、`share/`、`AndroidVersion.txt`、`manifest_*.xml`。所以必须自己 mkdir 同名目录再解压。侧证：kclinx 把 `+archive/android-10.0.0_r3/clang-r353983c.tar.gz` 解包后镜像成 GitHub 仓库，顶层就是 `bin/ include/ lib64/ ...`（已核实，索引片段：<https://github.com/kclinx/android_prebuilts_clang_host_linux-x86_clang-r353983c>）。

**校验与注意**：解压后看 `AndroidVersion.txt`（如 `12.0.5 / based on r416183b`）并跑 `bin/clang --version`。tarball 动态生成，sha256 每次下载都可能变（Yocto 配方明确写 “checksum ... dynamically generated ... new checksum every time”），不要按 tarball 哈希做缓存键；按 commit SHA + 目录名锁定。官方文档只列 `.tar.gz`/`.zip`；`.tgz` 属实现兼容，未核实。大目录打包慢，CI 里加 `curl --retry`。

## 5. 默认策略

**现代（5.10+ / 6.x）**：先读内核树的 `build.config.constants` 或 `bazel/constants.scl` 的 `CLANG_VERSION`，有就直接用。没有时按 Android 基底回退：5.10 → r416183b（A12）/ r450784e（A13）；5.15 → r450784e（A13）/ r487747c（A14）；6.1 → r487747c（A14）/ r522817（A15）；6.6 → r510928；6.12 → r536225；android-mainline → r614150（2026-12）。GKI 模块/KMI 场景必须与内核树完全一致，否则可能 CFI failure 而非普通编译错误。

**老内核（4.x）**：4.9/4.14 默认 `clang-r353983c`（9.0.3）；树是 Android 10/11 后期且已回填 asm goto 修复时可试 `clang-r365631c`。4.19 默认 r365631c（Q）或 r416183b（稳定/A12），优先跟树里的 build config，不要跨到 r450784 以上。默认不要用 r450784d/e 或更新 clang 编 4.x；4.9 + r450784d 的个案（Mi8/sdm845 博客）加了补丁，不是可复制策略。4.4 及更老很多树只有 GCC patchset，优先 GCC 4.9。老内核若仍需 GCC binutils，保留 `CROSS_COMPILE=aarch64-linux-android-4.9`；5.10+ 再切 `LLVM=1 LLVM_IAS=1`。

**边界**：内核版本号不等于代码年龄（厂商会 backport），必须看 build.config 或实际编译；编译通过不等于能开机，老设备上 clang 差异可能导致 bootloop，建议保留“同代 + 上一代”两套并真机验开机；AOSP mainline clang 不适合厂商树；缺 build config 时按 r353983c → r365631c → r416183b 试，不要一上来用 Android 14/15 clang。

## 6. 来源

1. prebuilts README 与各 release 树：<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/heads/main/README.md>
2. Android 14 tag 树：<https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+/refs/tags/android-14.0.0_r44>
3. android12-5.10 配置：<https://android.googlesource.com/kernel/common/+/refs/heads/android12-5.10/build.config.common>
4. android13-5.10 constants：<https://android.googlesource.com/kernel/common/+/refs/heads/android13-5.10/build.config.constants>
5. android14-6.1 constants：<https://android.googlesource.com/kernel/common/+/refs/heads/android14-6.1/build.config.constants>
6. android15-6.6 constants：<https://android.googlesource.com/kernel/common/+/refs/heads/android15-6.6/build.config.constants>
7. android16-6.12 constants：<https://android.googlesource.com/kernel/common/+/refs/heads/android16-6.12/build.config.constants>
8. android-mainline constants：<https://android.googlesource.com/kernel/common/+/refs/heads/android-mainline/bazel/constants.scl>
9. 4.19 Q/stable 配置：<https://android.googlesource.com/kernel/common/+/refs/heads/android-4.19-q/build.config.common>、<https://android.googlesource.com/kernel/common/+/refs/heads/android-4.19-stable/build.config.common>
10. Gitiles API：<https://gerrit.googlesource.com/gitiles/+/master/Documentation/api-reference.md>
11. Yocto r416183b 配方：<https://patchwork.yoctoproject.org/project/arm/patch/20220117150002.16976-1-anders.dellien@arm.com/>
12. Clang 15/16 新错误：<https://www.redhat.com/en/blog/new-warnings-and-errors-clang-15>、<https://www.redhat.com/en/blog/new-warnings-and-errors-clang-16>
13. asm goto 门槛：<https://lwn.net/Articles/905367/>
14. NDK r26 changelog：<https://github.com/android/ndk/wiki/Changelog-r26>
15. android12-5.4 配置：<https://android.googlesource.com/kernel/common/+/42241f05298121eef30f8e70000d1285ef945496/build.config.common>
16. 4.9 镜像与华为文档：<https://github.com/angeelgar/kernel_common_mt8163/blob/android-4.9/build.config.cuttlefish.aarch64>、<https://raw.githubusercontent.com/Huawei-Dev/android_kernel_huawei_kirin970/main/README_Kernel.txt>
17. realme 4.14 配置：<https://github.com/realme-kernel-opensource/realmeC3-narzo10A-narzo10-6i-kernel-source/blob/master/build.config.cuttlefish.x86_64>
18. Pixel 4.19 配置：<https://android.googlesource.com/kernel/msm.git/+/8bf06b3da3d8ceabecba3078dbb823c211702486/build.config.common>

## 7. 未核实

- Android 15-6.1 的 constants 未逐行读到，仅由 README “15-6.1 configs + 当前内核 r522817”推断。
- android14-5.15 的 `CLANG_VERSION` 未逐行读到，仅 README 指向 r487747。
- Android 16 release 分支树未直接打开；r547379 由 main 树与 README 交叉确认，不是 release tag 树。
- 4.9 的 Google 原始 build config 未直接打开，用社区镜像与华为文档；4.14 只有 realme 厂商源码证据。
- `+archive` 无外层目录由 GitHub 镜像与 Yocto subdir 侧证，本次未实际下载 tarball。
- 新 clang 的 integrated assembler 对旧 `.S` 的具体失败案例未逐条核实。
- Android 12L、Android 17（android17-6.18）未纳入矩阵。
