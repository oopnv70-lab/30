# 02 · GitHub Actions CI 调研（APK 构建 + arm64 内核交叉编译 + AnyKernel3 打包）

> 调研时间：2026-12-04。目标是把这个「手机端编译内核并出 AnyKernel3 刷机包」的项目整体搬到 GitHub Actions 上跑，避免本地构建失败。
>
> 说明：本机访问 `github.com` / `raw.githubusercontent.com` 被网络阻断，部分仓库页面（AnyKernel3 README、action-gh-release README、setup-gradle 文档、runner-images Readme）是通过搜索引擎索引到的原文片段读取的，URL 均为真实地址；`docs.github.com`、`docs.kernel.org`、`kernel.org`、`android.googlesource.com`、`kernelsu.org`、`source.android.com` 为直接抓取。所有「未实测/未核实」的点集中列在第 7 节。

---

## 0. 结论先行

| 环节 | 推荐做法 |
| --- | --- |
| APK 构建 | `ubuntu-24.04`（显式固定，别用 `ubuntu-latest`）+ JDK 17（Temurin）+ `gradle/actions/setup-gradle` + keystore 以 base64 存 Secrets、构建时还原成 `$RUNNER_TEMP` 下的临时文件 + `actions/upload-artifact@v4` + tag 触发 `softprops/action-gh-release@v2` |
| 内核编译 | `ubuntu-24.04`（公共仓库 4 vCPU / 16 GB / 14 GB SSD）+ kernel.org 的 slim LLVM（PGO 优化、单文件下载）+ `make O=out ARCH=arm64 LLVM=1 LLVM_IAS=1` + `ccache`（`hendrikmuhs/ccache-action`）+ 浅克隆内核仓库 |
| 打包 | `osm0sis/AnyKernel3` 浅克隆 → 把 `Image*` 拷到模板根目录 → 改 `anykernel.sh` → 在模板根目录 `zip -r`（zip 内第一层必须直接是 `anykernel.sh`） |
| 关键风险 | 14 GB 磁盘很紧（内核 + 工具链 + out 容易吃满）；单个 job 上限 6 小时；私有仓库 runner 只有 2 vCPU / 8 GB |

---

## 1. 底座：runner 规格、费用与硬限制

### 1.1 runner 规格（官方）

`docs.github.com` 的 GitHub-hosted runners reference 给出的标准 Linux runner：

| 标签 | 仓库可见性 | vCPU | 内存 | SSD | 架构 |
| --- | --- | --- | --- | --- | --- |
| `ubuntu-slim` | 均可 | 1 | 5 GB | 14 GB | x64 |
| `ubuntu-latest` / `ubuntu-24.04` / `ubuntu-22.04` / `ubuntu-26.04` | **公开仓库** | 4 | 16 GB | 14 GB | x64 |
| 同上 | **私有仓库** | 2 | 8 GB | 14 GB | x64 |
| `ubuntu-24.04-arm` / `ubuntu-22.04-arm` / `ubuntu-26.04-arm` | 公开 | 4 | 16 GB | 14 GB | arm64 |
| 同上 | 私有 | 2 | 8 GB | 14 GB | arm64 |

要点：

- **同一个标签，公开仓库的机器是私有仓库的两倍**（4C/16G vs 2C/8G）。如果 workflow 在开源仓库调通、搬到私有仓库后 OOM，原因就在这里。
- 磁盘对所有标准 runner 都是 **14 GB SSD**，不随仓库可见性变化。
- `ubuntu-latest` 当前对应哪个版本：文档表格把 `ubuntu-latest` 与 `ubuntu-24.04` / `ubuntu-26.04` 放在同一档，而 runner-images 的 Ubuntu 24.04 Readme 顶部公告写着「**ubuntu-latest label will use Ubuntu 26.04 in November 2026**」。按调研时点（2026-12）推断 `ubuntu-latest` 已指向 **Ubuntu 26.04**。为了可复现，workflow 里**显式写 `ubuntu-24.04` 或 `ubuntu-26.04`**，不要依赖 `-latest`。
- runner 镜像预装 Android SDK：Ubuntu 24.04 镜像的 Readme 列出 Android Command Line Tools 12.0、Build-tools 35.0.1 / 36.0.0 / 36.1.0、Platforms 到 android-36 / android-37、NDK 27（默认）。所以 `compileSdk 35/36` 一般开箱即用；用到更新的 platform 再 `sdkmanager` 补。
- 镜像预装 JDK：toolset-2404.json 里 `java.default = 17`，可用版本 8 / 11 / 17 / 21 / 25；预装 clang 16.0.6 / 17.0.6 / 18.1.3（系统 apt 版，**不是** Android 内核要用的 AOSP clang）。

来源：
- https://docs.github.com/en/actions/reference/runners/github-hosted-runners
- https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md
- https://github.com/actions/runner-images/blob/main/images/ubuntu/toolsets/toolset-2404.json

### 1.2 费用与额度（2026 年的计费口径已改，别再按「2000 分钟」记）

官方 billing 文档现在把免费额度表述为**金额**（included compute usage），按每分钟费率扣减，而不是固定分钟数：

| 计划 | 包含的计算额度/月 | 产物存储 | 缓存存储（每仓库） |
| --- | --- | --- | --- |
| GitHub Free（个人） | $12 | 500 MB | 10 GB |
| GitHub Pro | $18 | 1 GB | 10 GB |
| Free for organizations | $12 | 500 MB | 10 GB |
| Team | $18 | 2 GB | 10 GB |
| Enterprise Cloud | $300 | 50 GB | 10 GB |

- Linux 2-core x64 费率 **$0.006/分钟**；Linux 2-core arm64 **$0.005/分钟**；`ubuntu-slim` **$0.002/分钟**。官方举例：$300 约等于 50,000 分钟 Linux 标准 runner。换算下来，Free 的 $12 ≈ 2,000 分钟 Linux、Pro/Team 的 $18 ≈ 3,000 分钟（官方只给了 $300 ↔ 50,000 分钟这一组换算，其余是按费率折算）。
- **公开仓库上的标准 runner 完全免费且不限量**；self-hosted runner 也免费。私有仓库才消耗上面的额度。
- 超出额度：没有有效支付方式会直接**阻断**；有支付方式则按费率计费。
- 存储另算：产物存储 $0.25/GB/月，缓存 $0.07/GB/月；产物与 Packages 共用额度，缓存是独立的 10 GB/仓库。

对本项目的含义：**把 CI 放在公开仓库最省事**——既免费，又拿到 4C/16G 的机器；私有仓库要按 6 小时/次 × 多次调试估算额度消耗。

来源：https://docs.github.com/en/billing/managing-billing-for-your-products/managing-billing-for-github-actions/about-billing-for-github-actions

### 1.3 硬限制（官方）

| 限制 | 阈值 | 说明 |
| --- | --- | --- |
| 单个 job 执行时长 | **6 小时**（GitHub-hosted） | 超时 job 被终止并判失败；self-hosted 是 5 天。**内核开 LTO 的完整构建有可能逼近这条线** |
| 整个 workflow run | 35 天 | 含等待与审批时间 |
| 重跑次数 | 50 次 | 含整条重跑与部分重跑 |
| 并发 job（Free） | 20 | Pro 40 / Team 60 / Enterprise 500 |
| 缓存上传/下载/删除速率 | 200 / 1500 / 400 次每分钟每仓库 | 大量矩阵任务时可能撞到 |
| workflow 文件大小 | 500 KB/文件 | 超了不触发运行 |
| 产物保留 | 默认 **90 天** | 仓库/组织可调；`upload-artifact` 的 `retention-days` 取值 1–90，且不能超过仓库设置的上限 |

来源：https://docs.github.com/en/actions/reference/limits

---

## 2. 流水线 A：GitHub Actions 构建 Android APK

### 2.1 JDK 版本：AGP 8.x 要 JDK 17

- Android 官方文档明确：**AGP 8.x 需要 JDK 17**；用 JDK 11 会报 `Android Gradle plugin requires Java 17 to run`。
- AGP 8.0 / 8.9 / 8.10 / 8.11 / 8.12 / 8.13 的兼容表里 JDK 最低与默认都是 17；Gradle 最低版本随 AGP 上升（8.12/8.13 要 Gradle 8.13）。
- 所以 CI 里固定 `java-version: '17'` 最稳；除非项目已升到要求 21 的 AGP 大版本，才改 21（runner 上 8/11/17/21/25 都有）。
- `actions/setup-java` 的 `cache: 'gradle'` 只缓存依赖（`~/.gradle/caches`）；更完整的构建缓存/配置缓存交给 `gradle/actions/setup-gradle`。

来源：
- https://developer.android.com/build/jdks
- https://developer.android.com/build/releases/agp-8-0-0-release-notes
- https://github.com/actions/setup-java

### 2.2 Gradle 缓存

- `gradle/actions/setup-gradle` **默认开启缓存**：会把 Gradle user home 里重要的部分（依赖、wrapper、构建/配置缓存）在 job 之间复用，「build scripts 不用重编译、依赖不用重新下载」。
- 它会自动做 Gradle wrapper 校验（checksum），不必再单独加 `wrapper-validation`。
- 空仓库第一次跑一定 cache miss；缓存 key 随构建脚本变化，属正常现象。
- 缓存上限是**每仓库 10 GB**；Gradle 缓存通常几百 MB 到 1 GB，不会顶格。

来源：
- https://docs.github.com/en/actions/automating-builds-and-tests/building-and-testing-java-with-gradle
- https://docs.gradle.org/current/userguide/github-actions.html

> 版本说明：2026 年底的 Gradle 官方文档示例用 `gradle/actions/setup-gradle@v6`，并称「新项目应用 v6」；`v4` 仍是长期存在的大版本。下面 YAML 用 `@v4`（输入参数与文档一致、被大量项目使用），升级时把版本号换掉即可，接口差异很小。

### 2.3 Release 签名：keystore 以 base64 进 Secrets，构建时还原成文件

标准做法（官方 + 社区一致）：

1. 本地生成 keystore（不要提交进仓库，加进 `.gitignore`）：
   ```bash
   keytool -genkeypair -v -keystore release.jks -alias release \
     -keyalg RSA -keysize 4096 -validity 10000
   ```
2. base64 成单行（GitHub Secrets 不能存二进制）：
   ```bash
   base64 -w 0 release.jks > release.jks.b64    # Linux
   # macOS: base64 -i release.jks | pbcopy
   ```
3. 在仓库 Settings → Secrets and variables → Actions 建 4 个 secret：
   - `KEYSTORE_BASE64`（整个 base64 文本）
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
4. workflow 里解码到 `$RUNNER_TEMP`（**不要写进工作区**，避免被打进 artifact 或被缓存），并在 job 结束 `if: always()` 删掉。
5. Gradle 侧从环境变量读，**本地没有这些变量时不要配置 signingConfig**，否则本地 debug 构建会被拖挂。

Kotlin DSL（`app/build.gradle.kts`）写法：

```kotlin
val releaseStorePath = System.getenv("RELEASE_KEYSTORE")

android {
    signingConfigs {
        if (releaseStorePath != null) {
            create("release") {
                storeFile = file(releaseStorePath)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            if (releaseStorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
        }
    }
}
```

备选方案（不改 Gradle 文件）：AGP 支持命令行注入签名参数，直接传给 `assembleRelease`：

```bash
./gradlew assembleRelease \
  -Pandroid.injected.signing.store.file="$RUNNER_TEMP/release.jks" \
  -Pandroid.injected.signing.store.password="$KEYSTORE_PASSWORD" \
  -Pandroid.injected.signing.key.alias="$KEY_ALIAS" \
  -Pandroid.injected.signing.key.password="$KEY_PASSWORD"
```

> 注意：`--no-daemon` 在 CI 里不是必须的；setup-gradle 会管理 daemon 生命周期。`./gradlew` 需要可执行位，checkout 一般会保留，必要时加一步 `chmod +x gradlew`。

### 2.4 产物与 Release

- 产物上传用 `actions/upload-artifact@v4`：
  - v4 的产物是**不可变**的，同名重复上传会失败，需要 `overwrite: true`；
  - 默认**排除隐藏文件**（v4.4+，`include-hidden-files: true` 才带上）；
  - 默认压缩级别 6（等同 gzip），大二进制可设 `compression-level: 0` 提速；
  - `retention-days` 1–90，默认 90；
  - `if-no-files-found` 可选 `warn`（默认）/ `error` / `ignore`。
- tag 触发发布用 `softprops/action-gh-release@v2`：
  - job/workflow 需要 `permissions: contents: write`，否则报 `Resource not accessible by integration`；
  - `files` 支持 glob；
  - `tag_name` 缺省取触发 ref（`github.ref_name`，`refs/tags/v1` 会被归一成 `v1`）；
  - `generate_release_notes: true` 由 GitHub 服务端按 PR/提交生成说明，`previous_tag` 可指定比较基准；
  - `draft` / `prerelease` / `append_body` / `make_latest` 均可用。

来源：
- https://github.com/actions/upload-artifact/blob/v4/README.md
- https://docs.github.com/en/actions/tutorials/store-and-share-data
- https://github.com/softprops/action-gh-release/blob/v2/README.md

### 2.5 可直接套用的 APK workflow

放到 `.github/workflows/android-apk.yml`。注释里标了「按项目替换」的地方只有路径和 secret 名。

```yaml
name: android-apk

on:
  push:
    branches: [main]
    tags: ['v*']
  pull_request:
  workflow_dispatch:

# 打 tag 时要创建 Release，必须有写权限
permissions:
  contents: write

concurrency:
  group: apk-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build:
    # 显式固定发行版：ubuntu-latest 在 2026-11 起切到 26.04
    runs-on: ubuntu-24.04
    timeout-minutes: 60

    steps:
      - name: Checkout
        uses: actions/checkout@v4
        with:
          fetch-depth: 1

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Gradle (含依赖与构建缓存，默认开启)
        uses: gradle/actions/setup-gradle@v4

      # 仅在 tag 构建时还原签名密钥
      - name: Restore keystore
        if: startsWith(github.ref, 'refs/tags/')
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
        run: |
          echo "$KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/release.jks"
          chmod 600 "$RUNNER_TEMP/release.jks"

      - name: Build release APK (signed)
        if: startsWith(github.ref, 'refs/tags/')
        env:
          RELEASE_KEYSTORE: ${{ runner.temp }}/release.jks
          RELEASE_STORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          RELEASE_KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          RELEASE_KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
        run: ./gradlew assembleRelease --stacktrace

      - name: Build debug APK
        if: ${{ ! startsWith(github.ref, 'refs/tags/') }}
        run: ./gradlew assembleDebug --stacktrace

      - name: Upload APK
        uses: actions/upload-artifact@v4
        with:
          name: apk-${{ github.sha }}
          path: |
            app/build/outputs/apk/release/*.apk
            app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
          retention-days: 14

      - name: Create GitHub Release
        if: startsWith(github.ref, 'refs/tags/')
        uses: softprops/action-gh-release@v2
        with:
          files: app/build/outputs/apk/release/*.apk
          generate_release_notes: true

      - name: Remove keystore
        if: always()
        run: rm -f "$RUNNER_TEMP/release.jks"
```

可选项（按需加，不要默认塞进去）：

```yaml
      # 若 compileSdk 超出镜像预装范围，先装 SDK 组件
      - name: Install SDK components
        run: |
          yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
            "platforms;android-36" "build-tools;36.0.0" > /dev/null
```

### 2.6 APK 侧常见坑

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `Android Gradle plugin requires Java 17` | runner 上默认 JDK 不是 17 或 setup-java 写错 | 固定 `java-version: '17'` |
| `Keystore was tampered with, or password was incorrect` | base64 文本被换行/被编辑器截断 | `base64 -w 0` 生成单行；secret 粘贴完整 |
| 本地 build 突然要求签名文件 | signingConfig 无条件启用 | 用 `System.getenv` 判空，如 2.3 的写法 |
| Release job 403 | 缺 `contents: write` | 在 workflow 或 job 上加 permissions |
| 产物里混进 keystore | 把密钥解码进了工作区 | 只写 `$RUNNER_TEMP`，并 `if: always()` 删除 |
| `ubuntu-latest` 升级导致构建行为变化 | 标签随镜像滚动 | 固定 `ubuntu-24.04` |

---

## 3. 流水线 B：在 Ubuntu runner 上交叉编译 arm64 内核

### 3.1 机器与磁盘现实

- 公开仓库 runner：4 vCPU / 16 GB / **14 GB SSD**；私有仓库：2 vCPU / 8 GB / 14 GB。
- 内核构建空间需求（官方）：标准构建（带调试符号）**至少 12 GB**，关掉调试符号约 **4 GB**（`docs.kernel.org` 的 verify-bugs-and-bisect 页面原文：15 GB home 通常够用，注意调试符号后可压到约 4 GB）。
- 实际拼起来：浅克隆内核源码约 1.5–3 GB + `out/` 2–8 GB + LLVM 解压约 0.5–1.5 GB + ccache（建议限 2 GB）+ 系统本身 ≈ **14 GB 很容易顶满**。
- 结论：内核 job 里**必须关调试符号**，并考虑清理镜像里用不到的大件（社区常用：删 `/usr/share/dotnet`、`/opt/ghc`、镜像自带的 Android NDK）。这一步未在本项目实测。

### 3.2 工具链三条路线

| 路线 | 做法 | 优点 | 缺点 |
| --- | --- | --- | --- |
| **kernel.org slim LLVM（推荐）** | 下载 `https://www.kernel.org/pub/tools/llvm/files/llvm-<ver>-x86_64.tar.xz`，解压后 PATH 加 `bin` | 官方提供、PGO 优化过（比发行版 clang 快）、单文件、无 git 历史、体积可控；支持 11.1.0–23.1.7 | 版本要按内核挑；解压后仍占空间 |
| AOSP prebuilt clang | 从 `android.googlesource.com/platform/prebuilts/clang/host/linux-x86` 取 `clang-rXXXXXX` | 与 Android 厂商内核的官方工具链一致（如 `clang-r487747c` 是 Android U 的内核 clang） | 仓库极大，必须 sparse/浅克隆或 `+archive` 单目录下载；老内核配新 clang 容易炸 |
| 发行版 apt llvm | `apt.llvm.org/llvm.sh` 或 `apt install clang-<n> lld-<n>` | 简单 | 非 PGO，构建更慢；版本受发行版限制 |

关于「ClangBuiltLinux 的 setup-action」：查证下来，ClangBuiltLinux 组织**并没有发布一个名为 setup-action 的市场 Action**。它维护的是 `ClangBuiltLinux/actions-workflows`（供自家仓库复用的一组 composite actions / workflows）、`ClangBuiltLinux/tc-build`（从源码构建 LLVM/binutils 的脚本）和 `continuous-integration2`（其 CI 本体）。社区里的内核构建 workflow 普遍是「下载预编译 LLVM（kernel.org slim 或 AOSP prebuilt）+ ccache-action」，而不是调用某个 setup action。因此本文的 YAML 走下载 + `actions/cache` 路线，不依赖不存在的 Action。

另外，Ubuntu runner 镜像自带 clang 16.0.6 / 17.0.6 / 18.1.3（发行版版本，非 AOSP），可以作为临时兜底，但不建议用于老厂商内核——发行版 clang 与内核版本、厂商 patch 的匹配度没有保证。

选版原则（社区经验，非官方保证）：**内核越老，clang 越要保守**。4.19/5.4 时代的厂商内核通常配 clang 12–14（例如 `clang-r450784d`）；5.10+ 可用 15–18；6.x 可用更新的版本。具体以厂商内核源码里的 `CLANG_VERSION` / 构建脚本为准。

AOSP 目录里的对应关系（官方 prebuilts README）：
- Android U（14）内核：`clang-r487747c`
- Android V（15）：`clang-r522817`
- Android 16：`clang-r547379`
- Android Mainline（当前）：`clang-r614150`

`+archive` 形式的单目录下载 URL（gitiles 语法，未实测）：`https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/+archive/refs/heads/main-kernel/clang-r547379.tar.gz`

### 3.3 `LLVM=1` 到底是什么意思（官方定义）

`docs.kernel.org/kbuild/llvm.html` 明确：

- `LLVM=1` 展开为整套 LLVM 工具：
  ```
  CC=clang LD=ld.lld AR=llvm-ar NM=llvm-nm STRIP=llvm-strip \
  OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump READELF=llvm-readelf \
  HOSTCC=clang HOSTCXX=clang++ HOSTAR=llvm-ar HOSTLD=ld.lld
  ```
- 交叉编译时**不需要 `CROSS_COMPILE`**（clang 单二进制多后端）：
  ```
  make LLVM=1 ARCH=arm64
  ```
- 工具不在 PATH 时：`make LLVM=/path/to/llvm/`（**5.18+ 内核支持**；更老的内核要用 `PATH=/path/to/llvm/bin:$PATH make LLVM=1`）。
- `LLVM_IAS=1` 表示使用 clang 的**集成汇编器**；`LLVM_IAS=0` 才退回外部汇编器并需要 `CROSS_COMPILE` 前缀。arm64 官方支持级别是 Supported（`LLVM=1`），现代内核默认就是 `LLVM_IAS=1`，写出来只是显式化。
- ccache 官方写法：
  ```
  KBUILD_BUILD_TIMESTAMP='' make LLVM=1 CC="ccache clang"
  ```
  并提醒 `KBUILD_BUILD_TIMESTAMP` 要设成**确定性值**，否则每次都是 100% cache miss。

来源：https://docs.kernel.org/kbuild/llvm.html

> 兼容性补充：`LLVM=<path>` 这种写法只对包含提交 `e9c281928c24`（约 5.18+）的内核有效；老内核统一用「PATH + `LLVM=1`」最稳，下面的 YAML 就是这么写的。

### 3.4 apt 依赖清单

官方「最小需求」页面（`process/changes.html`）列的核心工具：bash 4.2、bc 1.06.95、binutils 2.30、bison 2.0、flex 2.5.35、openssl（4.3+ 需开发包）、perl 5、python3；`CONFIG_DEBUG_INFO_BTF` 还要 pahole（dwarves）≥ 1.22；模块签名/证书要 `libssl-dev`。

再叠加少数厂商内核的额外需求，CI 里一份稳妥的清单：

```bash
sudo apt-get update
sudo apt-get install -y --no-install-recommends \
  build-essential bc bison flex libssl-dev libelf-dev \
  python3 perl rsync zip unzip cpio ccache \
  device-tree-compiler
```

说明：
- `libelf-dev` 给 objtool/`scripts` 用；缺了会报 `elf.h` 相关或 objtool 构建失败。
- `device-tree-compiler` 提供 `dtc`。主流内核 `make dtbs` 用自带的 `scripts/dtc`，但部分厂商树/外部脚本会直接调系统 `dtc`，装上更保险。
- `dwarves`（pahole）只在开 `CONFIG_DEBUG_INFO_BTF` 时需要；内核 job 通常关 BTF 省时间，所以没放默认清单。
- `zip` 用来打 AnyKernel3 包；`ccache` 即使有 ccache-action 也建议装（action 也会自己装）。

来源：
- https://www.kernel.org/doc/html/latest/process/changes.html
- https://docs.kernel.org/admin-guide/verify-bugs-and-bisect-regressions.html

### 3.5 编译命令序列

以厂商树、`arch/arm64/configs/vendor/xxx_defconfig` 为例：

```bash
# 1) 配置（defconfig 名不带路径前缀也行，make 会在 arch/arm64/configs 下找）
make O=out ARCH=arm64 LLVM=1 vendor/xxx_defconfig

# 2) 可选：确认/关闭调试符号等
#    scripts/config --file out/.config -d DEBUG_INFO -d DEBUG_INFO_DWARF5 -e DEBUG_INFO_NONE

# 3) 编译内核镜像 + dtb
make O=out ARCH=arm64 LLVM=1 LLVM_IAS=1 \
     CC="ccache clang" \
     KBUILD_BUILD_USER=ci KBUILD_BUILD_HOST=github-actions \
     KBUILD_BUILD_TIMESTAMP='2020-01-01' \
     -j"$(nproc)" Image.gz dtbs
```

产物位置：`out/arch/arm64/boot/` 下，按设备/内核不同可能是 `Image`、`Image.gz`、`Image.gz-dtb`、`Image.lz4-dtb` 之一；dtb 在 `out/arch/arm64/boot/dts/<厂商>/`。

要点：
- **`Image.gz-dtb` 不是所有内核都有这个目标**。它是高通系厂商树常见的组合目标（内核 + 追加 dtb），mainline 只有 `Image` / `Image.gz`。刷机包里到底放哪个，取决于设备 boot 分区与 bootloader 期望，必须按机型确认（见第 7 节）。
- `dtbs` 目标在部分树上会构建全部 dts，耗时明显；只要单机型可以只 build 对应 dtb 目标（Makefile 里通常有 `dtbs/<vendor>/<board>.dtb` 形式，需按具体树确认）。
- 只出刷机包时不必 `modules`；但若 `do.modules=1`，需要 `make ... modules` 并把 `.ko` 拷进 AK3 的 `modules/`。
- `LOCALVERSION` 会影响 `uname -r`，要和 ROM 的模块路径匹配时需谨慎设置。

### 3.6 缓存：ccache + actions/cache

- `hendrikmuhs/ccache-action@v1.2`：把 ccache 目录持久化到 Actions cache；可设 `max-size`（如 `2G`）、`key`（按内核分支/defconfig区分）、`create-symlink`、`verbose`。必须放在 checkout **之后**。
- 或直接 `actions/cache@v4` 缓存 `~/.ccache`，key 用 `${{ hashFiles('**/Makefile') }}` 之类。
- 内核侧必须配 `CC="ccache clang"`（或 `export PATH=/usr/lib/ccache:$PATH`），光装 action 不会自动生效。
- 缓存上限仍是每仓库 10 GB；`max-size` 设 2–4 G 比较合理。
- 工具链也可以缓存：`actions/cache` 缓存解压好的 `llvm/` 目录，key 带版本号，省掉每次下载。

来源：https://github.com/hendrikmuhs/ccache-action

### 3.7 大概耗时与磁盘（估算，未实测）

| 场景 | 4 vCPU/16 GB（公开仓库） | 2 vCPU/8 GB（私有仓库） |
| --- | --- | --- |
| arm64 厂商 defconfig、关 DEBUG_INFO、无 LTO、ccache 冷启动 | 约 25–60 分钟 | 约 50–120 分钟 |
| 同上但 ccache 命中 | 约 8–25 分钟 | 约 15–50 分钟 |
| GKI / 开 LTO / 模块多 | 1.5–6 小时，可能撞 6 小时上限 | 更容易超时 |

磁盘：源码 1.5–3 GB、`out/` 2–8 GB（开 DEBUG_INFO 可到 8 GB+）、LLVM 0.5–1.5 GB、ccache ≤2 GB。**必须给 `out` 留出 8 GB 以上余量**，否则会出现 `No space left on device`。

（以上为量级估算，不是实测数据，见第 7 节。）

### 3.8 常见失败原因

| 报错/现象 | 根因 | 处理 |
| --- | --- | --- |
| `make: *** No rule to make target 'xxx_defconfig'. Stop.` | defconfig 名或路径错；厂商树放在 `arch/arm64/configs/vendor/` 下 | `find arch/arm64/configs -name '*defconfig'` 确认；用 `vendor/xxx_defconfig` 形式 |
| `Killed` / `signal 9` / `internal compiler error: Killed` | 并行度过高导致 OOM（2C/8G 私有仓库常见） | `-j$(nproc)` 降到 `-j2`；或按内存算 `-j$(($(nproc)*2))`；关 LTO |
| `No space left on device` | 14 GB 被 out + 工具链吃满 | 关 DEBUG_INFO、清理镜像大件、`make clean`、限 ccache 大小 |
| `scripts/dtc/dtc: not found` / `flex: not found` / `bc: not found` | apt 依赖缺 | 按 3.4 清单装 |
| `openssl/... .h: No such file` | 缺 `libssl-dev` | 同上 |
| `elf.h: No such file` | 缺 `libelf-dev`（或 objtool 构建环境缺 libc 头） | 装 `libelf-dev` |
| `clang: error: unknown argument` / 大量 `-Werror` 失败 | clang 版本与内核不匹配（太新或太老） | 换与厂商内核匹配的 clang（见 3.2），或临时 `KCFLAGS=-Wno-error`（仅调试） |
| `LLVM=.../bin/` 不生效（老内核） | 5.18 以前不支持 `LLVM=<path>` | 改 `PATH=$PWD/llvm/bin:$PATH make LLVM=1` |
| `ld.lld: error: unknown argument '-m'` 之类 | 混用了 GNU `ld`/`gcc` 与 LLVM 工具 | 用 `LLVM=1` 统一，别只设 `CC=clang` |
| ccache 命中率 0 | `KBUILD_BUILD_TIMESTAMP` 每次都变 | 设固定值；key 稳定 |
| 构建到一半 6 小时被杀 | 单 job 上限 | 拆成「编译」和「打包」两个 job（用 artifact 传 Image），但注意 artifact 传输本身也耗时 |

---

## 4. AnyKernel3 打包

### 4.1 仓库结构（官方 README）

`osm0sis/AnyKernel3` 顶层：

```
META-INF/com/google/android/   # update-binary + updater-script（recovery 入口）
anykernel.sh                   # 唯一需要改的脚本
patch/                         # 可选的额外 shell patch
modules/system/lib/modules/    # do.modules=1 时要推送的 .ko
ramdisk/                       # 要注入 ramdisk 的文件
tools/                         # ak3-core.sh + magiskboot 等
LICENSE
README.md
```

机制：AK3 是「update.zip 模板」，用 magiskboot 解包 boot 镜像、替换内核、按需改 ramdisk/cmdline、再打包写回，所以**不挑 ROM、不碰 ramdisk 结构**。README 原文：AnyKernel3 用 topjohnwu 的 magiskboot 提供更广的格式支持，并「自动检测并保留 Magisk root（像 Magisk 那样 patch 新的 `Image.*-dtb`）」。

来源：https://github.com/osm0sis/AnyKernel3

### 4.2 `anykernel.sh` 关键字段

| 字段 | 作用 | 取值建议 |
| --- | --- | --- |
| `kernel.string=` | 刷机时显示的标题 | 内核名 + 作者/设备 |
| `do.devicecheck=` | 是否校验机型 | `1` 开；需至少一个 `device.name#` |
| `device.name1..5` | 与 `ro.product.device` / `ro.build.product` / `ro.product.vendor.device` / `ro.vendor.product.device` 匹配 | 填设备 codename，如 `davinci`；多余的空着即可 |
| `supported.versions=` | 匹配 `ro.build.version.release` | 可写单值、列表或区间（`9 - 10`） |
| `supported.patchlevels=` | 匹配 `ro.build.version.security_patch` | `YYYY-MM` 区间，可开口（`2019-04 -`） |
| `supported.vendorpatchlevels=` | 匹配 `ro.vendor.build.security_patch` | 同上 |
| `do.modules=` | 是否把 `modules/` 下 `.ko` 推到系统对应路径并设权限 | 内核模块 inline 进 Image 时设 `0`；出独立模块时设 `1` |
| `do.systemless=` | 配合 `do.modules=1`，改为生成 `ak3-helper` Magisk/KernelSU 模块，不动系统分区 | 现代设备建议 `1`（避免改 /system 触发校验） |
| `do.cleanup=` / `do.cleanuponabort=` | 是否清理 `/tmp/anykernel` 工作目录 | 调试时设 `0` |
| `block=`（新版模板写作 `BLOCK=`） | boot 分区路径，或 `auto` 自动探测，也接受 `boot` / `recovery` | 高通常见 `/dev/block/bootdevice/by-name/boot`；不确定用 `auto` |
| `is_slot_device=`（`IS_SLOT_DEVICE=`） | 是否 A/B | `auto` 自动判断 |
| `ramdisk_compression=` | ramdisk 压缩格式 | `auto` |
| `patch_vbmeta_flag=` | 是否顺带 patch vbmeta 关 AVB | `auto`（按设备） |

**命名大小写要注意**：当前 master 的 `anykernel.sh` 与 README 用的是大写（`BLOCK=`、`IS_SLOT_DEVICE=`、`RAMDISK_COMPRESSION=`、`PATCH_VBMETA_FLAG=`），而大量旧教程/分叉仓库仍用小写（`block=`、`is_slot_device=`）。变量名必须和该模板的 `tools/ak3-core.sh` 一致，**混用会导致值读不到**。改之前先打开模板自带的 `anykernel.sh` 看清当前写法。

### 4.3 把内核放进模板并打成 zip

最小流程（CI 里就是这几条）：

```bash
# 1) 拷内核镜像到 AK3 根目录（注意不是子目录）
cp out/arch/arm64/boot/Image.gz-dtb AnyKernel3/

# 2) 需要单独 dtb 的机型（部分高通/联发科设备）
# mkdir -p AnyKernel3/dtb && cp out/arch/arm64/boot/dts/vendor/*.dtb AnyKernel3/dtb/

# 3) 改 anykernel.sh 的 kernel.string / BLOCK / device.name1
sed -i 's#^kernel.string=.*#kernel.string=MyKernel for davinci#' AnyKernel3/anykernel.sh
sed -i 's#^BLOCK=.*#BLOCK=boot;#' AnyKernel3/anykernel.sh

# 4) 在模板根目录打包：zip 内第一层必须直接是 anykernel.sh
cd AnyKernel3
zip -r9 "../MyKernel-davinci-$(date -u +%Y%m%d).zip" . -x '.git/*' -x '.github/*'
```

关键约束：**zip 打开后根目录要能直接看到 `anykernel.sh` 和 `META-INF/`**。如果多包了一层文件夹，recovery 会找不到脚本（社区文档明确提到这一点）。

### 4.4 zip 要不要签名？

分两种情况：

- **AOSP 原生 recovery**：会校验整包签名，且只信任 recovery 分区 `/res/keys` 里的公钥（OTA 同款机制）。官方文档写得很清楚：sideload 不会绕过 recovery 的签名校验。所以**未签名 / 用自己密钥签的 AK3 包，在原生 recovery 上刷不进去**（典型报错 `E: No signature` / `failed to verify whole-file signature`）。
- **TWRP / OrangeFox 等第三方 recovery**：签名校验是**可选开关**（`tw_signed_zip_verify`），默认关闭；默认情况下未签名的 AK3 包可以直接刷。历史上有 TWRP 3.x「关了开关仍校验」的 bug，2021 年在 3.5 系列修复。

实践结论：自编译 AK3 包**不需要签名**，目标用户是已解锁 + 第三方 recovery（或 Kernel Flasher 这类 root 下直接写 boot 的 App）。如果确实要给原生 recovery 用，得用厂商/自建 key 走 `signapk` 一类流程，且 recovery 的 `/res/keys` 必须含对应公钥——这条路径不适合分发给普通用户。

来源：
- https://source.android.com/docs/core/ota/sign_builds
- https://android.stackexchange.com/questions/83992/zip-file-signature-verification （社区）
- https://github.com/TeamWin/Team-Win-Recovery-Project/issues/1532 （社区）

### 4.5 与 Magisk / KernelSU 的关系

- **Magisk**：AK3 只替换/重打包 boot，用 magiskboot 干活；刷入时会检测并**保留已有 Magisk root**（README 原文）。`do.systemless=1` 会把模块做成一个 `ak3-helper` Magisk 模块，避免直接改 `/system`。
- **KernelSU**：KSU 是**内核侧**的 root 方案，需要在编译前把 KSU 合进内核源码（`curl ... kernel/setup.sh | bash -s <ref>`，并确保 `CONFIG_KPROBES` / `CONFIG_KSU` 等），产物仍是「一个内核」，用 AK3 刷进去即可。二者不冲突：AK3 是刷写器，KSU 是内核补丁。
- **非 GKI 限制**：KernelSU 官方文档标注 non-GKI 集成文档已归档，**自 v1.0 起不再官方支持 non-GKI**，最后支持版本是 **v0.9.5**；`setup.sh` 传不存在的 ref 会静默留在默认分支（不会报错），这点在社区 Action（如 `xiaoleGun/KernelSU_Action`）里专门做了校验。
- 旧内核（<5.9）想用「卸载模块挂载」还要回移 `path_umount` 到 `fs/namespace.c`。

来源：
- https://github.com/osm0sis/AnyKernel3
- https://kernelsu.org/guide/how-to-integrate-for-non-gki
- https://github.com/xiaoleGun/KernelSU_Action （社区实践）

### 4.6 CI 里的打包脚本片段

```yaml
      - name: Checkout AnyKernel3
        uses: actions/checkout@v4
        with:
          repository: osm0sis/AnyKernel3
          ref: master
          path: ak3
          fetch-depth: 1

      - name: Package AnyKernel3 zip
        working-directory: ak3
        run: |
          cp "$GITHUB_WORKSPACE/kernel/out/arch/arm64/boot/${IMAGE_NAME}" .
          sed -i "s#^kernel.string=.*#kernel.string=${KERNEL_NAME} for ${DEVICE}#" anykernel.sh
          sed -i "s#^BLOCK=.*#BLOCK=boot;#" anykernel.sh
          sed -i "s#^device.name1=.*#device.name1=${DEVICE}#" anykernel.sh
          zip -r9 "../AnyKernel3-${DEVICE}-${GITHUB_RUN_NUMBER}.zip" . -x '.git/*' -x '.github/*'
```

> `sed` 找不到匹配不会报错（例如模板用的是小写 `block=`），所以打包前最好 `grep -n 'BLOCK\|block=' anykernel.sh` 确认一次，失败时尽早暴露。

---

## 5. 内核 workflow 骨架（标注替换点）

放到 `.github/workflows/kernel.yml`。所有 `# ← 替换` 的行按设备和仓库改；其余可原样用。

```yaml
name: kernel-arm64

on:
  workflow_dispatch:
    inputs:
      defconfig:
        description: 'defconfig 名（相对 arch/arm64/configs，可带 vendor/ 前缀）'
        required: true
        default: 'vendor/xxx_defconfig'
  push:
    tags: ['k*']

permissions:
  contents: write

concurrency:
  group: kernel-${{ github.ref }}
  cancel-in-progress: true

env:
  ARCH: arm64
  KERNEL_REPO: https://github.com/your-org/your-kernel.git   # ← 替换
  KERNEL_REF: your-branch                                     # ← 替换
  DEFCONFIG: ${{ github.event.inputs.defconfig || 'vendor/xxx_defconfig' }}  # ← 替换默认
  IMAGE_NAME: Image.gz-dtb                                    # ← 替换：Image / Image.gz / Image.gz-dtb
  DEVICE: your_codename                                       # ← 替换
  KERNEL_NAME: MyKernel                                       # ← 替换
  LLVM_VERSION: 18.1.8                                        # ← 按内核版本选择（见 3.2）
  LLVM_URL: https://www.kernel.org/pub/tools/llvm/files/llvm-18.1.8-x86_64.tar.xz  # ← 与 LLVM_VERSION 同步

jobs:
  build:
    runs-on: ubuntu-24.04
    timeout-minutes: 360          # 上限就是 6 小时，不能更大

    steps:
      - name: Free disk space (可选)
        run: |
          sudo rm -rf /usr/share/dotnet /opt/ghc /usr/local/lib/android/sdk/ndk
          df -h

      - name: Checkout kernel (shallow)
        run: |
          git clone --depth=1 --single-branch --branch "$KERNEL_REF" \
            "$KERNEL_REPO" kernel

      - name: Install build dependencies
        run: |
          sudo apt-get update
          sudo apt-get install -y --no-install-recommends \
            build-essential bc bison flex libssl-dev libelf-dev \
            python3 perl rsync zip unzip cpio ccache device-tree-compiler

      - name: Cache LLVM toolchain
        id: llvm-cache
        uses: actions/cache@v4
        with:
          path: llvm
          key: llvm-${{ env.LLVM_VERSION }}-x86_64-v1

      - name: Download LLVM toolchain
        if: steps.llvm-cache.outputs.cache-hit != 'true'
        run: |
          mkdir -p llvm
          curl -fL --retry 3 -o /tmp/llvm.tar.xz "$LLVM_URL"
          tar -xf /tmp/llvm.tar.xz -C llvm --strip-components=1
          rm -f /tmp/llvm.tar.xz
          "$PWD/llvm/bin/clang" --version

      - name: Add LLVM to PATH
        run: echo "$GITHUB_WORKSPACE/llvm/bin" >> "$GITHUB_PATH"

      - name: Setup ccache
        uses: hendrikmuhs/ccache-action@v1.2
        with:
          key: kernel-${{ env.DEVICE }}-${{ env.DEFCONFIG }}
          max-size: 2G

      - name: Configure
        working-directory: kernel
        run: |
          make O=out ARCH=$ARCH LLVM=1 "$DEFCONFIG"
          # 关调试符号，控制 out 体积与构建时间
          scripts/config --file out/.config \
            -d DEBUG_INFO -d DEBUG_INFO_DWARF5 -e DEBUG_INFO_NONE

      - name: Build
        working-directory: kernel
        run: |
          make O=out ARCH=$ARCH LLVM=1 LLVM_IAS=1 \
               CC="ccache clang" \
               KBUILD_BUILD_USER=ci \
               KBUILD_BUILD_HOST=github-actions \
               KBUILD_BUILD_TIMESTAMP='2020-01-01' \
               -j"$(nproc)" "$IMAGE_NAME" dtbs
          ls -lh out/arch/arm64/boot/

      - name: Checkout AnyKernel3
        uses: actions/checkout@v4
        with:
          repository: osm0sis/AnyKernel3
          ref: master
          path: ak3
          fetch-depth: 1

      - name: Package AnyKernel3
        working-directory: ak3
        run: |
          cp "$GITHUB_WORKSPACE/kernel/out/arch/arm64/boot/${IMAGE_NAME}" .
          # 需要单独 dtb 的机型：取消注释并改路径
          # mkdir -p dtb && cp "$GITHUB_WORKSPACE"/kernel/out/arch/arm64/boot/dts/*/*.dtb dtb/
          grep -n 'kernel.string\|BLOCK\|block=\|device.name1' anykernel.sh || true
          sed -i "s#^kernel.string=.*#kernel.string=${KERNEL_NAME} for ${DEVICE}#" anykernel.sh
          sed -i "s#^BLOCK=.*#BLOCK=boot;#" anykernel.sh
          sed -i "s#^device.name1=.*#device.name1=${DEVICE}#" anykernel.sh
          zip -r9 "../AnyKernel3-${DEVICE}-${GITHUB_RUN_NUMBER}.zip" . -x '.git/*' -x '.github/*'

      - name: Upload AnyKernel3 artifact
        uses: actions/upload-artifact@v4
        with:
          name: anykernel3-${{ env.DEVICE }}-${{ github.sha }}
          path: AnyKernel3-*.zip
          if-no-files-found: error
          retention-days: 30

      - name: Create GitHub Release
        if: startsWith(github.ref, 'refs/tags/')
        uses: softprops/action-gh-release@v2
        with:
          files: AnyKernel3-*.zip
          generate_release_notes: true
```

需要你替换/确认的字段：

| 字段 | 为什么必须替换 |
| --- | --- |
| `KERNEL_REPO` / `KERNEL_REF` | 内核源码仓库与分支因设备而异 |
| `DEFCONFIG` | 厂商 defconfig 名字与其所在子目录（`arch/arm64/configs` 或 `.../configs/vendor`） |
| `IMAGE_NAME` | `Image` / `Image.gz` / `Image.gz-dtb` 取决于机型和 bootloader；用错会刷入后不开机 |
| `DEVICE` | 要匹配 `ro.product.device`，否则 `do.devicecheck=1` 会拒绝刷入 |
| `LLVM_VERSION` / `LLVM_URL` | 老内核要用更保守的 clang；两个变量必须同步 |
| `dtbs` 与 dtb 拷贝 | 有的机型内核镜像里已含 dtb（`Image.gz-dtb`），有的要单独放 `dtb/` |
| `BLOCK=boot` | 有的设备要 `/dev/block/bootdevice/by-name/boot`，或不支持 `auto` |
| `timeout-minutes: 360` | 不能再大；超了只能拆 job |

---

## 6. 限制与额度速查（给产品/运营看的版本）

- **公开仓库**：标准 runner 免费、不限量；私有仓库才消耗额度。CI 放公开仓库是最优解。
- **私有仓库 Free**：$12/月计算额度 ≈ 2,000 分钟 Linux 2-core；一次 40 分钟的内核构建约 $0.24，一个月约 50 次就会用完。Pro/Team $18 ≈ 3,000 分钟。
- **单 job 6 小时**：内核开 LTO 的构建有真实超时风险，建议默认关 LTO 或拆 job。
- **产物保留 90 天**（可调低）；存储额度 Free 只有 500 MB，别把 `out/` 整个传上去。
- **缓存 10 GB/仓库**：ccache 与 LLVM 工具链缓存加起来别超；超了会被驱逐（最久未访问的先走）。
- **浅克隆**：`actions/checkout` 的 `fetch-depth` **默认就是 1**（只取触发的那一个提交），加 `fetch-depth: 1` 等于没加；需要 tag 时用 `fetch-tags: true`，需要完整历史才 `fetch-depth: 0`；巨大仓库可再叠 `filter: blob:none`（无 blob 部分克隆，读文件时才下载内容）。内核源码建议直接用 `git clone --depth=1 --single-branch --branch <ref>`，比 checkout 更可控。

来源：
- https://docs.github.com/en/actions/reference/limits
- https://github.com/actions/checkout
- https://git-scm.com/docs/git-clone

---

## 7. 「未核实 / 未实测」清单

以下是本轮**没有拿到一手验证**的点，落地前需实测或查证：

1. **`ubuntu-latest` 在 2026-12 的实际指向**。runner-images 公告称 2026-11 起切到 Ubuntu 26.04，但文档页只把标签并列展示，未给出「当前映射」的明确声明；未在真实 workflow 里跑 `lsb_release -a` 验证。
2. **内核构建耗时与磁盘占用**。第 3.7 节是量级估算（结合 4C/16G、14 GB SSD 与官方「12 GB / 4 GB」空间说明推算），**没有在本项目真实内核上跑过**；不同厂商树差异很大。
3. ~~AOSP prebuilt clang 的 `+archive` 下载 URL~~ —— **语法已核实**：Gitiles API Reference 明确支持 `+/<ref>/<path>.tar.gz`（下载单个目录）与 `+archive/<ref>.tar.gz`（下载整仓），android.googlesource.com 上也有实际用例。**仍未核实**的是 `main-kernel` 分支下具体 `clang-rXXXXXXX` 目录是否存在、包体多大（直连超时，未能验证）。
4. ~~AnyKernel3 模板的变量大小写~~ —— **已核实**：官方 master 的 `anykernel.sh` 与 README 均为**大写**（`BLOCK=`、`IS_SLOT_DEVICE=`、`RAMDISK_COMPRESSION=`、`PATCH_VBMETA_FLAG=`，`properties()` 里则是小写的 `do.*` / `device.name#` / `supported.*`）；小写来自旧版与分叉仓库。仍未核实的只是 `tools/ak3-core.sh` 是否同时兼容小写输入。
5. **原生 recovery 是否真的拒绝未签名 AK3**：结论来自 AOSP 签名文档与社区讨论的机制推导，**未在真机 stock recovery 上验证**；不同厂商 recovery 行为可能有差异。
6. **具体机型该用 `Image` 还是 `Image.gz-dtb`**：取决于内核 Makefile 是否提供该目标、bootloader 期望的格式，需要按设备和内核源码确认。
7. **`actions/setup-java` / `actions/checkout` / `gradle/actions/setup-gradle` 的最新大版本**：本轮读到 setup-java README 已标注 v1–v4 弃用、推荐 v6；checkout 文档示例出现 v7；gradle 文档推荐 v6。YAML 里保留 `@v4`（长期稳定、被广泛使用），**未实跑验证新版与旧版输入参数是否完全一致**。
8. **`gradle/actions/setup-gradle` 的 `cache-read-only` 等细粒度输入**：只确认了「缓存默认开启」这一条，未逐项核对 v4/v6 的输入名。
9. **GKI / LTO 构建是否一定超过 6 小时**：只有量级判断，无实测。
10. **私有仓库额度换算成分钟数**：官方给的是金额与每分钟费率，$12/Pro $18 折算成分钟是本文按 $0.006 反推的近似值，实际以账单为准。
11. **KernelSU non-GKI 的最后可用版本**：官方文档写 v0.9.5，属于官方声明；但各分叉（KernelSU-Next / SukiSU 等）支持范围不同，未逐个验证。

---

## 8. 参考资料

官方文档：

- GitHub-hosted runners 规格 — https://docs.github.com/en/actions/reference/runners/github-hosted-runners
- GitHub Actions 限制 — https://docs.github.com/en/actions/reference/limits
- GitHub Actions 计费 — https://docs.github.com/en/billing/managing-billing-for-your-products/managing-billing-for-github-actions/about-billing-for-github-actions
- 产物删除与保留期 — https://docs.github.com/en/actions/how-tos/manage-workflow-runs/remove-workflow-artifacts
- 产物上传教程 — https://docs.github.com/en/actions/tutorials/store-and-share-data
- 用 Gradle 构建 Java 项目 — https://docs.github.com/en/actions/automating-builds-and-tests/building-and-testing-java-with-gradle
- Android 构建中的 Java 版本 — https://developer.android.com/build/jdks
- AGP 8.0 发布说明（JDK 17） — https://developer.android.com/build/releases/agp-8-0-0-release-notes
- 用 Clang/LLVM 构建内核 — https://docs.kernel.org/kbuild/llvm.html
- 编译内核的最小依赖 — https://www.kernel.org/doc/html/latest/process/changes.html
- 内核构建所需空间（12 GB / 4 GB） — https://docs.kernel.org/admin-guide/verify-bugs-and-bisect-regressions.html
- kernel.org 精简 LLVM 工具链 — https://www.kernel.org/pub/tools/llvm/
- AOSP prebuilt clang 目录与版本对应 — https://android.googlesource.com/platform/prebuilts/clang/host/linux-x86/
- AOSP 构建签名与 sideload 校验 — https://source.android.com/docs/core/ota/sign_builds
- KernelSU 非 GKI 集成（已归档） — https://kernelsu.org/guide/how-to-integrate-for-non-gki

仓库与社区实践：

- AnyKernel3（osm0sis） — https://github.com/osm0sis/AnyKernel3
- gradle/actions（setup-gradle） — https://github.com/gradle/actions
- Gradle 官方 GitHub Actions 指南 — https://docs.gradle.org/current/userguide/github-actions.html
- actions/upload-artifact v4 — https://github.com/actions/upload-artifact/blob/v4/README.md
- actions/checkout — https://github.com/actions/checkout
- actions/setup-java — https://github.com/actions/setup-java
- softprops/action-gh-release v2 — https://github.com/softprops/action-gh-release/blob/v2/README.md
- hendrikmuhs/ccache-action — https://github.com/hendrikmuhs/ccache-action
- ClangBuiltLinux 的 Actions / workflows 仓库 — https://github.com/ClangBuiltLinux/actions-workflows
- ClangBuiltLinux tc-build（自行编译 LLVM） — https://github.com/ClangBuiltLinux/tc-build
- runner-images Ubuntu 24.04 Readme — https://github.com/actions/runner-images/blob/main/images/ubuntu/Ubuntu2404-Readme.md
- KernelSU_Action（社区内核 CI 参考） — https://github.com/xiaoleGun/KernelSU_Action
- 内核刷写与 AK3 实践（中文社区） — https://blog.xzr.moe/archives/393
- TWRP zip 签名校验讨论 — https://android.stackexchange.com/questions/83992/zip-file-signature-verification
