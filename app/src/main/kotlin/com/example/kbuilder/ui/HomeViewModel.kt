package com.example.kbuilder.ui

import android.app.Application
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import android.content.Context
import android.os.StatFs
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kbuilder.KbuilderApplication.Companion.KEY_LANGUAGE
import com.example.kbuilder.KbuilderApplication.Companion.PREFS
import com.example.kbuilder.core.AnyKernel3Packer
import com.example.kbuilder.core.BuildPreset
import com.example.kbuilder.core.BuildPresets
import com.example.kbuilder.core.BuildStep
import com.example.kbuilder.core.BuildSteps
import com.example.kbuilder.core.BuildTarget
import com.example.kbuilder.core.CompileTarget
import com.example.kbuilder.core.ContainerInstaller
import com.example.kbuilder.core.OnePlusKernel
import com.example.kbuilder.core.OnePlusKernels
import com.example.kbuilder.core.ContainerManager
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.CustomSource
import com.example.kbuilder.core.DeviceProbe
import com.example.kbuilder.core.DeviceSnapshot
import com.example.kbuilder.core.Distro
import com.example.kbuilder.core.Distros
import com.example.kbuilder.core.KernelPackagePacker
import com.example.kbuilder.core.LocalSourceScanner
import com.example.kbuilder.core.MirrorSpeedTester
import com.example.kbuilder.core.PermissionsHelper
import com.example.kbuilder.core.PRootLauncher
import com.example.kbuilder.core.SourceGroup
import com.example.kbuilder.core.SourceGroups
import com.example.kbuilder.core.ToolchainInstaller
import com.example.kbuilder.core.TerminalRunner
import com.example.kbuilder.core.DownloadMode
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.core.KernelFamily
import com.example.kbuilder.core.Toolchains
import com.example.kbuilder.core.KbuildPaths
import com.example.kbuilder.core.KernelBuilder
import com.example.kbuilder.core.KernelDownloader
import com.example.kbuilder.core.KernelSources
import com.example.kbuilder.core.ShizukuManager
import com.example.kbuilder.core.ShizukuStatus
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val device: DeviceSnapshot? = null,
    val containerState: ContainerState = ContainerState.NOT_INSTALLED,
    val installedDistroId: String? = null,
    val selectedDistro: Distro = Distros.default,
    val installing: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val batteryIgnoring: Boolean = false,
    val showGuide: Boolean = false,
    val language: String = "zh",
    val availableStorageBytes: Long = 0,
    val storageEnough: Boolean = true,
    val totalRamBytes: Long = 0,
    val memoryEnough: Boolean = true,
    val memoryWarning: Boolean = false,
    val toolchainBranch: KernelBranch = KernelBranch.K6_6,
    val downloadFamily: KernelFamily = KernelFamily.FAMILY_6,
    val toolchainInstalling: Boolean = false,
    val toolchainTotal: Int = 0,
    val toolchainDone: Int = 0,
    val toolchainEtaSeconds: Int = 0,
    val installingBranches: List<KernelBranch> = emptyList(),
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val installedBranches: Set<String> = emptySet(),
    val toolchainLog: String = "",
    val mirrorId: String = KernelSources.default.id,
    val downloadMode: DownloadMode = DownloadMode.STANDARD,
    val downloading: Boolean = false,
    val downloadLog: String = "",
    val kernelDownloaded: Boolean = false,
    val readyTargets: Set<String> = emptySet(),
    val targets: List<CompileTarget> = emptyList(),
    val customSources: List<CustomSource> = emptyList(),
    val sourceGroups: List<SourceGroup> = emptyList(),
    val testingMirrors: Boolean = false,
    val mirrorLatency: Map<String, Long> = emptyMap(),
    val mirrorFailures: Map<String, String> = emptyMap(),
    val defconfigs: List<String> = emptyList(),
    val compileTarget: CompileTarget =
        CompileTarget("aosp:6.6", "6.6", KbuildPaths.SOURCE_AOSP, "6_6", true, "6.6"),
    val defconfig: String = "defconfig",
    val buildTarget: BuildTarget = BuildTarget.IMAGE,
    val buildJobs: Int = 4,
    /** auto：按源码版本自动匹配；manual：用户手动指定（null=系统工具链）。 */
    val toolchainMode: String = "auto",
    val manualToolchainId: String? = null,
    /** 各流程进度样式：anim（不定动画）/ bar（确定进度）。 */
    val progressStyles: Map<String, String> = emptyMap(),
    /** 自定义下载源（镜像列表里的“自定义”项）。 */
    val customMirrorUrl: String? = null,
    val customMirrorBranch: String? = null,
    val customMirrorType: String = "git",
    val customMirrorName: String? = null,
    /** 官方源下选中的小版本 tag（null=分支最新）。 */
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val scanningTags: Boolean = false,
    val disableLto: Boolean = false,
    /** 下载源码来源：aosp（AOSP GKI 分支）或 oneplus（OnePlusOSS 官方内核）。 */
    val sourceProvider: String = "aosp",
    /** 选中的一加内核仓库 id（OnePlusKernels.id）。 */
    val onePlusKernelId: String? = null,
    val skipAk3: Boolean = false,
    /** 一加 COS/OOS16 补丁重复导出 test_task_ux，开启后编译前去重（默认关）。 */
    val stripTestTaskUxExport: Boolean = false,
    val terminalOutput: String = "",
    val terminalRunning: Boolean = false,
    val buildSteps: List<BuildStep> = emptyList(),
    val buildPresets: List<BuildPreset> = emptyList(),
    val selectedPresetId: String? = null,
    val stepMessage: String? = null,
    val hookScriptPath: String? = null,
    val hookScriptName: String? = null,
    val building: Boolean = false,
    val buildStage: String = "",
    val buildStageIndex: Int = 0,
    val buildStageTotal: Int = 3,
    val buildStartedAt: Long = 0L,
    val buildElapsedMs: Long = 0L,
    val buildLog: String = "",
    val buildArtifact: String? = null,
    val packing: Boolean = false,
    val packagePath: String? = null,
    val loading: Boolean = true,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private var toolchainInstaller: ToolchainInstaller? = null
    private var downloader: KernelDownloader? = null
    private var kernelBuilder: KernelBuilder? = null

    @Volatile
    private var downloadCancelled = false

    @Volatile
    private var customDownloadName: String? = null

    @Volatile
    private var customDownloadGroup: String? = null

    private fun targetsFor(customs: List<CustomSource>): List<CompileTarget> =
        KernelBranch.entries.map { branch ->
            CompileTarget(
                "aosp:${branch.id}",
                branch.label,
                KbuildPaths.SOURCE_AOSP,
                KbuildPaths.dirName(branch.id),
                branch.usesLlvm,
                branch.id,
            )
        } + customs.map { it.toTarget() }

    companion object {
        private const val KEY_TOOLCHAIN_MODE = "toolchain_mode"
        private const val KEY_JOBS = "build_jobs"
        private const val KEY_JOBS_MANUAL = "build_jobs_manual"
        private const val KEY_STRIP_UX = "strip_test_task_ux"
        val PROGRESS_KEYS = listOf("download_source", "install_deps", "compile", "download_linux", "download_container")
        private const val KEY_CUSTOM_URL = "custom_mirror_url"
        private const val KEY_CUSTOM_BRANCH = "custom_mirror_branch"
        private const val KEY_CUSTOM_TYPE = "custom_mirror_type"
        private const val KEY_CUSTOM_NAME = "custom_mirror_name"
        private const val KEY_MANUAL_TOOLCHAIN = "manual_toolchain"
        private const val REQUIRED_STORAGE_BYTES = 20L * 1024L * 1024L * 1024L
        private const val MIN_RAM_BYTES = 8L * 1024L * 1024L * 1024L
        private const val RECOMMENDED_RAM_BYTES = 12L * 1024L * 1024L * 1024L
    }

    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val rootMethod = DeviceProbe.detectRoot()
            val device = DeviceProbe.snapshot().copy(
                hasRoot = rootMethod != null,
                rootMethod = rootMethod,
            )
            val containerState = ContainerManager.state(getApplication())
            val installedId = ContainerManager.installedDistroId(getApplication())
            val availableStorage = StatFs(getApplication<Application>().filesDir.absolutePath).availableBytes
            val storageEnough = availableStorage >= REQUIRED_STORAGE_BYTES
            val totalRam = DeviceProbe.totalRamBytes(getApplication())
            // 总内存 ≤ 8 GB 直接阻止；低于 12 GB 照常但提示慢速模式
            val memoryEnough = totalRam == 0L || totalRam > MIN_RAM_BYTES
            val memoryWarning = totalRam in 1 until RECOMMENDED_RAM_BYTES
            // 用户没有手动选过并发时，默认按内存给推荐值，保证界面显示与实际执行一致
            val recommendedJobs = when {
                totalRam >= 16L * 1024L * 1024L * 1024L -> 8
                totalRam >= 12L * 1024L * 1024L * 1024L -> 4
                else -> 2
            }
            val branch = _state.value.toolchainBranch
            val rootfs = ContainerManager.rootfsDir(getApplication())
            val installer = ToolchainInstaller(getApplication())
            val installed = KernelBranch.entries
                .filter { installer.isInstalled(rootfs, it) }
                .map { it.id }
                .toSet()
            // 源码就绪以磁盘为准（App 重启/状态重置都不影响），无 root 时无法探测
            // 扫描 kbuild 下已存在但未登记的本地源码，纳入编译列表
            val locals = if (device.hasRoot) LocalSourceScanner.scan(rootfs) else emptyList()
            val steps = BuildSteps.load(getApplication())
            // 清理历史误登记：AOSP 分支由 KernelBranch 管理，不应作为自定义源存在
            CustomSource.load(getApplication())
                .filter { it.group == KbuildPaths.SOURCE_AOSP }
                .forEach { CustomSource.remove(getApplication(), it) }
            // 清理历史误登记：一加 vendor 包被当源码、work 解压树的子目录被扫成目标
            CustomSource.load(getApplication())
                .filter { it.name.endsWith("-vendor") || it.group == "work" }
                .forEach { CustomSource.remove(getApplication(), it) }
            val customs = CustomSource.load(getApplication())
                .filterNot { it.group == KbuildPaths.SOURCE_AOSP }
                .toMutableList()
            locals.forEach { (group, name) ->
                if (group == KbuildPaths.SOURCE_AOSP) return@forEach
                if (group == "work") return@forEach
                if (name.endsWith("-vendor")) return@forEach
                if (customs.none { it.group == group && it.name == name }) {
                    val src = CustomSource(name, "", "", "local", group)
                    val version = KernelBuilder(getApplication()).detectVersion(src.toTarget())
                    val withVersion = src.copy(version = version)
                    CustomSource.save(getApplication(), withVersion)
                    customs += withVersion
                }
            }
            val resolved = customs.map { source ->
                if (source.version == null) {
                    val detected = KernelBuilder(getApplication()).detectVersion(source.toTarget())
                    if (detected != null) {
                        CustomSource.save(getApplication(), source.copy(version = detected))
                        source.copy(version = detected)
                    } else {
                        source
                    }
                } else {
                    source
                }
            }
            val targets = targetsFor(resolved)
            val groups = SourceGroups.all(getApplication())
            val scanned = if (device.hasRoot) SourceGroups.scan(getApplication()) else emptyList()
            val allGroups = (groups + scanned.map { SourceGroup(it, it) }).distinctBy { it.id }
            val readySources = if (device.hasRoot) {
                KernelBuilder(getApplication()).readyTargets(
                    ContainerManager.rootfsDir(getApplication()),
                    targets,
                )
            } else {
                emptySet()
            }

            _state.update {
                it.copy(
                    device = device,
                    containerState = containerState,
                    installedDistroId = installedId,
                    selectedDistro = installedId?.let(Distros::find) ?: it.selectedDistro,
                    batteryIgnoring = PermissionsHelper.isIgnoringBatteryOptimizations(getApplication()),
                    shizukuStatus = ShizukuManager.status(),
                    showGuide = !prefs.getBoolean("guide_dismissed", false),
                    language = prefs.getString(KEY_LANGUAGE, "zh") ?: "zh",
                    availableStorageBytes = availableStorage,
                    storageEnough = storageEnough,
                    totalRamBytes = totalRam,
                    memoryEnough = memoryEnough,
                    memoryWarning = memoryWarning,
                    installedBranches = installed,
                    readyTargets = readySources,
                    targets = targets,
                    buildSteps = steps,
                    buildJobs = if (prefs.getBoolean(KEY_JOBS_MANUAL, false)) {
                        prefs.getInt(KEY_JOBS, recommendedJobs)
                    } else {
                        recommendedJobs
                    },
                    buildPresets = BuildPresets.load(getApplication()),
                    stripTestTaskUxExport = prefs.getBoolean(KEY_STRIP_UX, false),
                    toolchainMode = prefs.getString(KEY_TOOLCHAIN_MODE, "auto") ?: "auto",
                    manualToolchainId = prefs.getString(KEY_MANUAL_TOOLCHAIN, null),
                    progressStyles = PROGRESS_KEYS.associateWith {
                        prefs.getString("progress_$it", "anim") ?: "anim"
                    },
                    customMirrorUrl = prefs.getString(KEY_CUSTOM_URL, null),
                    customMirrorBranch = prefs.getString(KEY_CUSTOM_BRANCH, null),
                    customMirrorType = prefs.getString(KEY_CUSTOM_TYPE, "git") ?: "git",
                    customMirrorName = prefs.getString(KEY_CUSTOM_NAME, null),
                    customSources = resolved,
                    sourceGroups = allGroups,
                    kernelDownloaded = readySources.contains("aosp:${branch.id}"),
                    downloadFamily = it.toolchainBranch.family,
                    loading = false,
                )
            }
        }
    }

    fun selectDistro(id: String) {
        _state.update { it.copy(selectedDistro = Distros.find(id)) }
    }

    fun dismissGuide() {
        prefs.edit().putBoolean("guide_dismissed", true).apply()
        _state.update { it.copy(showGuide = false) }
    }

    fun setLanguage(tag: String) {
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        _state.update { it.copy(language = tag) }
    }

    fun selectToolchainBranch(branch: KernelBranch) {
        _state.update {
            it.copy(
                toolchainBranch = branch,
                selectedTag = null,
                availableTags = emptyList(),
                kernelDownloaded = it.readyTargets.contains("aosp:${branch.id}"),
            )
        }
    }

    fun selectFamily(family: KernelFamily) {
        val current = _state.value.toolchainBranch
        val branch = if (current.family == family) {
            current
        } else {
            Toolchains.branchesOf(family).first()
        }
        _state.update {
            it.copy(
                downloadFamily = family,
                toolchainBranch = branch,
                kernelDownloaded = it.readyTargets.contains("aosp:${branch.id}"),
            )
        }
    }

    fun installToolchain(branches: List<KernelBranch>) {
        val current = _state.value
        if (current.toolchainInstalling) return
        if (branches.isEmpty()) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(toolchainLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(toolchainLog = "需要 root 权限才能进入容器安装工具") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    toolchainInstalling = true,
                    toolchainLog = "",
                    toolchainTotal = branches.size,
                    toolchainDone = 0,
                    toolchainEtaSeconds = 0,
                    installingBranches = branches,
                )
            }
            val app = getApplication<Application>()
            val rootfs = ContainerManager.rootfsDir(app)
            val distroId = ContainerManager.installedDistroId(app) ?: "alpine"
            val installer = ToolchainInstaller(app)
            toolchainInstaller = installer
            val startedAt = System.currentTimeMillis()
            val result = installer.install(rootfs, distroId, branches) { line ->
                val match = Regex("PROGRESS (\\d+)/(\\d+)").find(line)
                if (match != null) {
                    val done = match.groupValues[1].toIntOrNull() ?: 0
                    val total = match.groupValues[2].toIntOrNull() ?: 0
                    val elapsed = (System.currentTimeMillis() - startedAt) / 1000
                    val eta = if (done > 0 && total > done) {
                        (elapsed / done) * (total - done)
                    } else {
                        0L
                    }
                    _state.update {
                        it.copy(
                            toolchainDone = done,
                            toolchainTotal = total,
                            toolchainEtaSeconds = eta.toInt(),
                        )
                    }
                }
                _state.update {
                    it.copy(toolchainLog = (it.toolchainLog + "\n" + line).takeLast(8000))
                }
            }
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            installedBranches = it.installedBranches + branches.map { b -> b.id },
                            toolchainLog = it.toolchainLog + "\n安装完成",
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(toolchainLog = it.toolchainLog + "\n失败：${error.message}")
                    }
                },
            )
            toolchainInstaller = null
            _state.update { it.copy(toolchainInstalling = false) }
        }
    }

    fun cancelToolchainInstall() {
        val installer = toolchainInstaller ?: return
        val app = getApplication<Application>()
        val rootfs = ContainerManager.rootfsDir(app)
        installer.cancel(rootfs, _state.value.installingBranches)
        toolchainInstaller = null
        _state.update {
            it.copy(
                toolchainInstalling = false,
                toolchainLog = it.toolchainLog + "\n已取消安装，并清理未完成的目录",
            )
        }
    }

    fun selectMirror(id: String) {
        _state.update {
            it.copy(
                mirrorId = id,
                selectedTag = if (id == "official") it.selectedTag else null,
            )
        }
    }

    fun selectDownloadMode(mode: DownloadMode) {
        _state.update { it.copy(downloadMode = mode) }
    }

    /** 保存自定义下载源配置（只保存，不下载）。 */
    fun saveCustomMirror(url: String, branch: String, type: String, name: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        prefs.edit()
            .putString(KEY_CUSTOM_URL, cleanUrl)
            .putString(KEY_CUSTOM_BRANCH, branch.trim())
            .putString(KEY_CUSTOM_TYPE, type)
            .putString(KEY_CUSTOM_NAME, name.trim())
            .apply()
        _state.update {
            it.copy(
                customMirrorUrl = cleanUrl,
                customMirrorBranch = branch.trim(),
                customMirrorType = type,
                customMirrorName = name.trim(),
                mirrorId = "custom",
                downloadLog = "自定义下载源已保存，点“下载”开始",
            )
        }
    }

    fun selectTag(tag: String?) {
        _state.update { it.copy(selectedTag = tag) }
    }

    /** 扫描官方源当前分支的可用小版本 tag（GitHub API）。 */
    fun scanTags() {
        val current = _state.value
        if (current.scanningTags || current.mirrorId != "official") return
        val ackBranch = Toolchains.ackBranch(current.toolchainBranch)
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(scanningTags = true, availableTags = emptyList()) }
            val tags = runCatching {
                val result = mutableListOf<String>()
                for (page in 1..3) {
                    val conn = (URL("https://api.github.com/repos/aosp-mirror/kernel_common/tags?per_page=100&page=$page")
                        .openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 20000
                        setRequestProperty("Accept", "application/vnd.github+json")
                        setRequestProperty("User-Agent", "KBuilder")
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val arr = JSONArray(body)
                    if (arr.length() == 0) break
                    for (i in 0 until arr.length()) {
                        val name = arr.optJSONObject(i)?.optString("name") ?: continue
                        if (name.startsWith("$ackBranch-")) result.add(name)
                    }
                    if (arr.length() < 100) break
                }
                result.distinct().take(80)
            }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    scanningTags = false,
                    availableTags = tags,
                    downloadLog = if (tags.isEmpty()) {
                        "没有找到可用小版本，将使用分支最新版本"
                    } else {
                        "找到 ${tags.size} 个小版本，可点“选择小版本”查看"
                    },
                )
            }
        }
    }

    /** 主下载按钮：自定义源走自定义下载，其余走官方分支（可带小版本 tag）。 */
    fun selectSourceProvider(provider: String) {
        _state.update { it.copy(sourceProvider = provider) }
    }

    fun selectOnePlusKernel(id: String) {
        _state.update { it.copy(onePlusKernelId = id, sourceProvider = "oneplus") }
    }

    /** 下载一加官方内核：主仓库 + 配套 vendor 仓库（后者用于补齐源码树里的符号链接）。 */
    private fun downloadOnePlusKernel(kernel: OnePlusKernel) {
        val current = _state.value
        if (current.downloading) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(downloadLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(downloadLog = "需要 root 权限才能进入容器拉取源码") }
            return
        }
        val source = CustomSource(kernel.id, kernel.url, kernel.branch, "archive", "oneplus")
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            CustomSource.save(app, source)
            _state.update { it.copy(downloading = true, downloadLog = "") }
            downloadCancelled = false
            customDownloadName = kernel.id
            customDownloadGroup = "oneplus"
            val instance = KernelDownloader(app)
            downloader = instance
            val result = instance.downloadOnePlus(ContainerManager.rootfsDir(app), kernel) { line ->
                _state.update {
                    it.copy(downloadLog = (it.downloadLog + "\n" + line).takeLast(8000))
                }
            }
            downloader = null
            customDownloadName = null
            result.fold(
                onSuccess = {
                    val customs = CustomSource.load(app)
                    val target = source.toTarget()
                    _state.update {
                        it.copy(
                            customSources = customs,
                            targets = targetsFor(customs),
                            readyTargets = it.readyTargets + target.id,
                            compileTarget = target,
                            downloadLog = it.downloadLog + "\n源码已就绪：${target.label}",
                        )
                    }
                },
                onFailure = { error ->
                    if (!downloadCancelled) {
                        _state.update {
                            it.copy(downloadLog = it.downloadLog + "\n失败：${error.message}")
                        }
                    }
                },
            )
            _state.update { it.copy(downloading = false) }
        }
    }

    fun startDownload() {
        val current = _state.value
        if (current.sourceProvider == "oneplus") {
            val kernel = OnePlusKernels.find(current.onePlusKernelId)
            if (kernel == null) {
                _state.update { it.copy(downloadLog = "请先选择一加内核源码") }
                return
            }
            // 一加只用 GitHub，归档包直链；主仓库外还要拉 vendor 仓库
            downloadOnePlusKernel(kernel)
            return
        }
        if (current.mirrorId == "custom") {
            val url = current.customMirrorUrl?.trim().orEmpty()
            if (url.isEmpty()) {
                _state.update { it.copy(downloadLog = "请先配置自定义下载源（点“编辑”填写地址）") }
                return
            }
            downloadCustomSource(
                current.customMirrorName.orEmpty(),
                url,
                current.customMirrorBranch.orEmpty(),
                current.customMirrorType,
                KbuildPaths.SOURCE_CUSTOM,
            )
        } else {
            downloadKernel(current.selectedTag)
        }
    }

    fun downloadKernel(tag: String? = null) {
        val current = _state.value
        if (current.downloading) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(downloadLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(downloadLog = "需要 root 权限才能进入容器拉取源码") }
            return
        }

        val mirror = KernelSources.find(current.mirrorId)
        val branch = current.toolchainBranch
        val mode = current.downloadMode
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(downloading = true, downloadLog = "") }
            downloadCancelled = false
            val app = getApplication<Application>()
            val rootfs = ContainerManager.rootfsDir(app)
            val instance = KernelDownloader(app)
            downloader = instance
            val result = instance.download(rootfs, mirror, branch, mode, tag = tag) { line ->
                _state.update {
                    it.copy(downloadLog = (it.downloadLog + "\n" + line).takeLast(8000))
                }
            }
            downloader = null
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            kernelDownloaded = true,
                            readyTargets = it.readyTargets + "aosp:${branch.id}",
                            downloadLog = it.downloadLog + "\n源码已就绪",
                        )
                    }
                },
                onFailure = { error ->
                    if (!downloadCancelled) {
                        _state.update {
                            it.copy(downloadLog = it.downloadLog + "\n失败：${error.message}")
                        }
                    }
                },
            )
            _state.update { it.copy(downloading = false) }
        }
    }

    fun testMirrors() {
        val current = _state.value
        if (current.testingMirrors || current.downloading) return

        viewModelScope.launch {
            _state.update {
                it.copy(testingMirrors = true, mirrorLatency = emptyMap(), mirrorFailures = emptyMap())
            }
            val results = MirrorSpeedTester().testAll(current.toolchainBranch)
            val fastest = results.firstOrNull { it.latencyMs != null }
            _state.update { state ->
                state.copy(
                    testingMirrors = false,
                    mirrorLatency = results.mapNotNull { r -> r.latencyMs?.let { r.mirrorId to it } }.toMap(),
                    mirrorFailures = results.mapNotNull { r -> r.error?.let { r.mirrorId to it } }.toMap(),
                    mirrorId = fastest?.mirrorId ?: state.mirrorId,
                )
            }
        }
    }

    fun cancelDownload() {
        if (!_state.value.downloading) return
        downloadCancelled = true
        val app = getApplication<Application>()
        val rootfs = ContainerManager.rootfsDir(app)
        val customName = customDownloadName
        val customGroup = customDownloadGroup ?: KbuildPaths.SOURCE_CUSTOM
        if (customName != null) {
            downloader?.cancelCustom(rootfs, customName, customGroup)
        } else {
            downloader?.cancel(rootfs, _state.value.toolchainBranch)
        }
        customDownloadName = null
        customDownloadGroup = null
        _state.update {
            it.copy(
                downloading = false,
                kernelDownloaded = false,
                readyTargets = if (customName != null) {
                    it.readyTargets
                } else {
                    it.readyTargets - "aosp:${it.toolchainBranch.id}"
                },
                downloadLog = it.downloadLog + "\n已停止下载，已删除下载内容",
            )
        }
    }

    fun addSourceGroup(label: String) {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return
        val id = trimmed.replace(Regex("[/\\\\:*?\"<>|]"), "_").trim()
        if (id.isEmpty() || id == "." || id == "..") return
        SourceGroups.save(getApplication(), SourceGroup(id, trimmed))
        _state.update {
            it.copy(
                sourceGroups = SourceGroups.all(getApplication()),
                downloadLog = it.downloadLog + "\n已新增源码分类：$trimmed",
            )
        }
    }

    fun downloadCustomSource(name: String, url: String, branch: String, type: String, group: String) {
        val current = _state.value
        if (current.downloading) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(downloadLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(downloadLog = "需要 root 权限才能进入容器拉取源码") }
            return
        }
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            _state.update { it.copy(downloadLog = "仓库地址必须以 http(s):// 开头") }
            return
        }
        // 目录名允许中文/英文；只拦路径分隔符与危险字符。
        // 从 URL 推断时只取路径段（去 query）；超长的（如 base64 动态链接）回退为时间戳名，避免 File name too long。
        val fromUrl = trimmedUrl.substringBefore('?').substringAfterLast('/').removeSuffix(".git")
        val inferredName = if (name.trim().isBlank() && fromUrl.length > 64) {
            ""
        } else {
            name.trim().ifBlank { fromUrl }
        }
        val safeName = inferredName
            .replace(Regex("[/\\\\:*?\"<>|%]"), "_")
            .trim()
            .take(64)
            .trim('_', '.')
            .ifBlank { "source-${System.currentTimeMillis()}" }
        if (safeName == "." || safeName == "..") {
            _state.update { it.copy(downloadLog = "目录名无效") }
            return
        }

        val source = CustomSource(
            safeName,
            trimmedUrl,
            branch.trim(),
            type,
            group.ifBlank { KbuildPaths.SOURCE_CUSTOM },
        )
        viewModelScope.launch(Dispatchers.IO) {
            CustomSource.save(getApplication(), source)
            _state.update { it.copy(downloading = true, downloadLog = "") }
            downloadCancelled = false
            customDownloadName = source.name
            customDownloadGroup = source.group
            val app = getApplication<Application>()
            val instance = KernelDownloader(app)
            downloader = instance
            val result = instance.downloadCustom(ContainerManager.rootfsDir(app), source) { line ->
                _state.update {
                    it.copy(downloadLog = (it.downloadLog + "\n" + line).takeLast(8000))
                }
            }
            downloader = null
            customDownloadName = null
            val target = source.toTarget()
            result.fold(
                onSuccess = {
                    // 源码以压缩包形式保存，版本在编译前解压时检测
                    val customs = CustomSource.load(app)
                    val finalTarget = source.toTarget()
                    _state.update {
                        it.copy(
                            customSources = customs,
                            targets = targetsFor(customs),
                            readyTargets = it.readyTargets + finalTarget.id,
                            compileTarget = finalTarget,
                            downloadLog = it.downloadLog + "\n源码已就绪：${finalTarget.label}",
                        )
                    }
                },
                onFailure = { error ->
                    if (!downloadCancelled) {
                        _state.update {
                            it.copy(downloadLog = it.downloadLog + "\n失败：${error.message}")
                        }
                    }
                },
            )
            _state.update { it.copy(downloading = false) }
        }
    }

    fun selectBuildTarget(target: CompileTarget) {
        _state.update {
            it.copy(
                compileTarget = target,
                // defconfig 是每个目标自己的，切换后必须重新扫描
                defconfigs = emptyList(),
                defconfig = "defconfig",
                buildLog = "已切换到 ${target.label}，请扫描 defconfig",
            )
        }
    }

    fun scanDefconfigs() {
        val current = _state.value
        if (current.building) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(buildLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(buildLog = "需要 root 权限才能进入容器编译") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val builder = KernelBuilder(app)
            when (builder.probeSource(ContainerManager.rootfsDir(app), current.compileTarget)) {
                KernelBuilder.SourceProbe.MISSING -> {
                    _state.update {
                        it.copy(buildLog = "未找到 ${current.compileTarget.label} 的源码，请先在下载页获取")
                    }
                    return@launch
                }
                KernelBuilder.SourceProbe.PROBE_FAILED -> {
                    _state.update {
                        it.copy(
                            buildLog = "源码状态探测失败：root 未授权或超时，请在 Magisk/KernelSU 里允许本应用后重试",
                        )
                    }
                    return@launch
                }
                KernelBuilder.SourceProbe.READY -> Unit
            }
            _state.update { it.copy(buildLog = "正在扫描 defconfig…") }
            val result = builder
                .scanDefconfigs(ContainerManager.rootfsDir(app), current.compileTarget)
            result.fold(
                onSuccess = { list ->
                    _state.update { state ->
                        val chosen = list.firstOrNull { it == "gki_defconfig" }
                            ?: list.firstOrNull()
                            ?: state.defconfig
                        state.copy(
                            defconfigs = list,
                            defconfig = chosen,
                            buildLog = if (list.isEmpty()) {
                                "未找到 defconfig"
                            } else {
                                "找到 ${list.size} 个配置，已选中 $chosen；GKI 分支请勿用上游 defconfig（极简，无法启动 Android）"
                            },
                        )
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(buildLog = "扫描失败：${error.message}") }
                },
            )
        }
    }

    fun selectDefconfig(name: String) {
        _state.update { it.copy(defconfig = name) }
    }

    fun selectBuildTarget(target: BuildTarget) {
        _state.update { it.copy(buildTarget = target) }
    }

    fun setBuildJobs(jobs: Int) {
        val clamped = jobs.coerceIn(1, 16)
        prefs.edit().putInt(KEY_JOBS, clamped).putBoolean(KEY_JOBS_MANUAL, true).apply()
        _state.update { it.copy(buildJobs = clamped) }
    }

    fun setProgressStyle(key: String, style: String) {
        if (key !in PROGRESS_KEYS) return
        prefs.edit().putString("progress_$key", style).apply()
        _state.update { it.copy(progressStyles = it.progressStyles + (key to style)) }
    }

    fun toggleStripTestTaskUx(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_STRIP_UX, enabled).apply()
        _state.update { it.copy(stripTestTaskUxExport = enabled) }
    }

    fun setToolchainMode(mode: String, manualId: String?) {
        prefs.edit()
            .putString(KEY_TOOLCHAIN_MODE, mode)
            .putString(KEY_MANUAL_TOOLCHAIN, manualId)
            .apply()
        _state.update { it.copy(toolchainMode = mode, manualToolchainId = manualId) }
    }

    fun setDisableLto(enabled: Boolean) {
        _state.update { it.copy(disableLto = enabled) }
    }

    fun setSkipAk3(enabled: Boolean) {
        _state.update { it.copy(skipAk3 = enabled) }
    }

    fun uninstallToolchain(branch: KernelBranch) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val rootfs = ContainerManager.rootfsDir(app)
            val installer = ToolchainInstaller(app)
            runCatching { installer.uninstall(rootfs, branch) }
            val installed = KernelBranch.entries
                .filter { installer.isInstalled(rootfs, it) }
                .map { it.id }
                .toSet()
            _state.update { it.copy(installedBranches = installed) }
        }
    }

    fun addBuildStep(kind: String) {
        val ctx = getApplication<Application>()
        val steps = _state.value.buildSteps.toMutableList()
        if (kind == "ak3" && steps.any { it.isAk3 }) {
            _state.update { it.copy(stepMessage = "已有 AnyKernel3 打包卡片") }
            return
        }
        val label = when (kind) {
            "susfs" -> "SUSFS 补丁"
            "kpm" -> "KPM"
            "sukisu" -> "SukiSU (root 管理器)"
            "ak3" -> "AnyKernel3 打包"
            else -> "自定义脚本"
        }
        val id = "step-${System.currentTimeMillis()}"
        val compileIndex = steps.indexOfFirst { it.isCompile }
        // 打包卡放在编译卡之后；其余新卡片默认放在编译前步骤区，可再手动拖动
        val insertAt = if (kind == "ak3") {
            if (compileIndex >= 0) compileIndex + 1 else steps.size
        } else {
            compileIndex.coerceAtLeast(0)
        }
        steps.add(
            insertAt.coerceAtMost(steps.size),
            BuildStep(id, label, kind, removable = kind != "ak3"),
        )
        BuildSteps.save(ctx, steps)
        _state.update { it.copy(buildSteps = steps) }
    }

    fun importBuildStepScript(stepId: String, uri: android.net.Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.filesDir, "step-scripts").apply { mkdirs() }
                val file = File(dir, "$stepId.sh")
                val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("无法读取所选文件")
                // 自动规范化：现成脚本往往没有规范标记，这里补上 shebang 与 KBUILD-HOOK
                val lines = raw.toString(Charsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace("\r", "\n")
                    .lines()
                    .toMutableList()
                if (lines.firstOrNull()?.startsWith("#!") != true) {
                    lines.add(0, "#!/bin/sh")
                }
                if (lines.none { it.contains("KBUILD-HOOK:") }) {
                    val insertAt = if (lines.first().startsWith("#!")) 1 else 0
                    lines.add(insertAt, "# KBUILD-HOOK: v1")
                }
                file.writeText(lines.joinToString("\n"))
                file
            }.fold(
                onSuccess = { file ->
                    val steps = _state.value.buildSteps.map {
                        if (it.id == stepId) it.copy(scriptPath = file.absolutePath) else it
                    }
                    BuildSteps.save(ctx, steps)
                    _state.update {
                        it.copy(buildSteps = steps, stepMessage = "已导入：${file.name}")
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(stepMessage = "导入失败：${error.message}") }
                },
            )
        }
    }

    fun moveBuildStep(from: Int, to: Int) {
        val ctx = getApplication<Application>()
        val steps = _state.value.buildSteps.toMutableList()
        if (from !in steps.indices || to !in steps.indices) return
        val item = steps.removeAt(from)
        steps.add(to, item)
        BuildSteps.save(ctx, steps)
        _state.update { it.copy(buildSteps = steps) }
    }

    fun removeBuildStep(id: String) {
        val current = _state.value.buildSteps
        val target = current.firstOrNull { it.id == id } ?: return
        if (!target.removable) {
            _state.update { it.copy(stepMessage = "${target.label} 为固定卡片，不可删除") }
            return
        }
        val ctx = getApplication<Application>()
        val steps = current.filter { it.id != id }
        BuildSteps.save(ctx, steps)
        runCatching { File(ctx.filesDir, "step-scripts/$id.sh").delete() }
        _state.update { it.copy(buildSteps = steps) }
    }

    /** 删除当前选中源码。 */
    fun deleteCurrentSource() {
        deleteSource(_state.value.compileTarget)
    }

    /** 删除指定源码；编译或下载中拒绝。删除后会验证结果，失败会明确提示。 */
    fun deleteSource(target: CompileTarget) {
        val current = _state.value
        if (current.building || current.downloading) {
            _state.update { it.copy(downloadLog = "编译或下载中，无法删除源码") }
            return
        }
        val app = getApplication<Application>()
        val rootfs = ContainerManager.rootfsDir(app)
        viewModelScope.launch(Dispatchers.IO) {
            val ok = KernelBuilder(app).deleteSource(rootfs, target)
            current.customSources
                .firstOrNull { it.group == target.source && it.name == target.dir }
                ?.let { CustomSource.remove(app, it) }
            refresh()
            _state.update {
                it.copy(
                    downloadLog = if (ok) {
                        "已删除源码：${target.label}"
                    } else {
                        "删除失败：${target.label} 仍有残留，请重试（确认 root 已授权）"
                    },
                )
            }
        }
    }

    /** 重命名卡片；编译卡与打包卡不可改名。 */
    fun renameBuildStep(id: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val ctx = getApplication<Application>()
        val steps = _state.value.buildSteps.map {
            if (it.id == id && it.renamable) it.copy(label = clean) else it
        }
        BuildSteps.save(ctx, steps)
        _state.update { it.copy(buildSteps = steps, stepMessage = "已重命名：$clean") }
    }

    /** 把当前卡片列表保存为命名配置；同名配置直接覆盖。 */
    fun saveBuildPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val ctx = getApplication<Application>()
        val presets = _state.value.buildPresets.toMutableList()
        val index = presets.indexOfFirst { it.name == clean }
        val preset = if (index >= 0) {
            presets[index].copy(steps = _state.value.buildSteps)
        } else {
            BuildPreset("preset-${System.currentTimeMillis()}", clean, _state.value.buildSteps)
        }
        if (index >= 0) presets[index] = preset else presets.add(preset)
        BuildPresets.save(ctx, presets)
        _state.update { it.copy(buildPresets = presets, stepMessage = "已保存配置：$clean") }
    }

    fun deleteBuildPreset(id: String) {
        val ctx = getApplication<Application>()
        val presets = _state.value.buildPresets.filterNot { it.id == id }
        BuildPresets.save(ctx, presets)
        _state.update {
            it.copy(
                buildPresets = presets,
                selectedPresetId = if (it.selectedPresetId == id) null else it.selectedPresetId,
            )
        }
    }

    /** 选择编译时使用的配置；null 表示使用当前编辑中的卡片列表。 */
    fun selectBuildPreset(id: String?) {
        _state.update { it.copy(selectedPresetId = id) }
    }

    /** 把配置里的卡片覆盖到当前编辑列表。 */
    fun applyBuildPreset(id: String) {
        val preset = _state.value.buildPresets.firstOrNull { it.id == id } ?: return
        val ctx = getApplication<Application>()
        // 固定卡唯一、不可删；旧预设缺卡或重复时统一纠正
        val steps = BuildSteps.normalize(preset.steps)
        BuildSteps.save(ctx, steps)
        _state.update {
            it.copy(
                buildSteps = steps,
                selectedPresetId = id,
                stepMessage = "已应用配置：${preset.name}",
            )
        }
    }

    /** 按目标内核版本推断 pahole 最低要求（1.27 → 127）：6.12 起 GKI 配置超过 4096 上限，1.27 才移除。 */
    private fun paholeMinimum(target: CompileTarget): Int {
        val match = Regex("(\\d+)\\.(\\d+)").find(target.label)
            ?: Regex("(\\d+)\\.(\\d+)").find(target.id)
            ?: return 125
        val major = match.groupValues[1].toIntOrNull() ?: return 125
        val minor = match.groupValues[2].toIntOrNull() ?: return 125
        return if (major > 6 || (major == 6 && minor >= 12)) 127 else 125
    }

    /** 并行度由用户自行选择，不再按内存强制压低；内存差距在 UI 侧弹免责声明提示。 */
    private fun effectiveJobs(state: HomeUiState): Int = state.buildJobs

    /** 编译前：清理第三方后台应用、提升本进程优先级、加入 Doze 白名单（均需 root）。 */
    private fun prepareForBuild(context: Context, onLine: (String) -> Unit) {
        val pid = android.os.Process.myPid()
        val pkg = context.packageName
        val cmd = buildString {
            append("am kill-all >/dev/null 2>&1; ")
            append("echo -900 > /proc/$pid/oom_score_adj 2>/dev/null; ")
            append("cmd deviceidle whitelist +$pkg >/dev/null 2>&1; ")
            append("true")
        }
        val ok = runCatching {
            val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            p.waitFor(15, TimeUnit.SECONDS)
        }.isSuccess
        onLine(if (ok) "已清理后台应用并提升本应用优先级" else "清理后台失败（不影响编译）")
    }

    private fun releaseBuildGuards() {
        val pid = android.os.Process.myPid()
        runCatching {
            ProcessBuilder("su", "-c", "echo 0 > /proc/$pid/oom_score_adj 2>/dev/null || true")
                .start()
                .waitFor(5, TimeUnit.SECONDS)
        }
    }

    fun runTerminalCommand(command: String) {
        if (command.isBlank() || _state.value.terminalRunning) return
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            _state.update {
                it.copy(
                    terminalRunning = true,
                    terminalOutput = (it.terminalOutput + "\n$ " + command + "\n").takeLast(200000),
                )
            }
            val result = TerminalRunner(app).run(ContainerManager.rootfsDir(app), command)
            result.fold(
                onSuccess = { output ->
                    _state.update {
                        it.copy(
                            terminalRunning = false,
                            terminalOutput = (it.terminalOutput + output + "\n").takeLast(200000),
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            terminalRunning = false,
                            terminalOutput = it.terminalOutput + "错误：${error.message}\n",
                        )
                    }
                },
            )
        }
    }

    fun setBuildHook(uri: android.net.Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = File(ctx.filesDir, "build-hooks/hook.sh")
                file.parentFile?.mkdirs()
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { input.copyTo(it) }
                } ?: error("无法读取所选文件")

                val text = file.readText()
                check(text.lineSequence().firstOrNull()?.startsWith("#!") == true) {
                    "脚本缺少 shebang（第一行应为 #!/bin/sh）"
                }
                check(text.contains("KBUILD-HOOK:")) {
                    "脚本缺少规范标记 # KBUILD-HOOK: v1"
                }
                check(file.length() < 1_000_000) { "脚本过大（超过 1 MB）" }
                val name = text.lineSequence()
                    .firstOrNull { it.startsWith("# KBUILD-NAME:") }
                    ?.substringAfter(':')?.trim()?.ifBlank { null }
                    ?: file.name
                file to name
            }.fold(
                onSuccess = { (file, name) ->
                    _state.update {
                        it.copy(
                            hookScriptPath = file.absolutePath,
                            hookScriptName = name,
                            buildLog = it.buildLog + "\n已导入构建脚本：$name（规范校验通过）",
                        )
                    }
                },
                onFailure = { error ->
                    runCatching { File(ctx.filesDir, "build-hooks/hook.sh").delete() }
                    _state.update {
                        it.copy(
                            hookScriptPath = null,
                            hookScriptName = null,
                            buildLog = it.buildLog +
                                "\n导入失败：${error.message}\n脚本规范：第一行 #!/bin/sh，并包含 # KBUILD-HOOK: v1 标记",
                        )
                    }
                },
            )
        }
    }

    fun clearBuildHook() {
        val path = _state.value.hookScriptPath ?: return
        runCatching { File(path).delete() }
        _state.update {
            it.copy(
                hookScriptPath = null,
                hookScriptName = null,
                buildLog = it.buildLog + "\n已清除构建脚本",
            )
        }
    }

    fun startBuild() {
        val current = _state.value
        if (current.building) return
        if (current.containerState != ContainerState.READY) {
            _state.update { it.copy(buildLog = "请先安装容器") }
            return
        }
        if (current.device?.hasRoot != true) {
            _state.update { it.copy(buildLog = "需要 root 权限才能进入容器编译") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val instance = KernelBuilder(app)
            prepareForBuild(app) { line ->
                _state.update { it.copy(buildLog = (it.buildLog + "\n" + line).takeLast(200000)) }
            }
            val buildRootfs = ContainerManager.rootfsDir(app)
            when (instance.probeSource(buildRootfs, current.compileTarget)) {
                KernelBuilder.SourceProbe.MISSING -> {
                    _state.update { state ->
                        state.copy(
                            kernelDownloaded = false,
                            readyTargets = state.readyTargets - current.compileTarget.id,
                            buildLog = "未找到 ${current.compileTarget.label} 的源码，请先在下载页获取",
                        )
                    }
                    return@launch
                }
                KernelBuilder.SourceProbe.PROBE_FAILED -> {
                    _state.update {
                        it.copy(
                            buildLog = "源码状态探测失败：root 未授权或超时，请在 Magisk/KernelSU 里允许本应用后重试",
                        )
                    }
                    return@launch
                }
                KernelBuilder.SourceProbe.READY -> Unit
            }
            _state.update {
                it.copy(
                    building = true,
                    buildLog = "",
                    buildArtifact = null,
                    buildStage = "配置 defconfig",
                    buildStageIndex = 1,
                    buildStageTotal = 3,
                    buildStartedAt = System.currentTimeMillis(),
                    buildElapsedMs = 0,
                )
            }
            kernelBuilder = instance
            // 每次编译前重建干净工作目录，避免二次编译残留（out/、补丁、旧配置）互相污染
            val prepared = instance.prepareSource(buildRootfs, current.compileTarget) { line ->
                _state.update { state ->
                    state.copy(buildLog = (state.buildLog + "\n" + line).takeLast(200000))
                }
            }
            if (prepared == KernelBuilder.PrepareResult.FAILED) {
                _state.update {
                    it.copy(
                        building = false,
                        buildLog = it.buildLog + "\n源码准备失败，已中止",
                    )
                }
                kernelBuilder = null
                return@launch
            }
            val buildSteps = current.buildPresets.firstOrNull { it.id == current.selectedPresetId }?.steps
                ?: current.buildSteps
            val result = instance.build(
                buildRootfs,
                current.compileTarget,
                KernelBuilder.Options(
                    // UI 不再暴露 defconfig 与编译目标：统一用 Image，
                    // 脚本内部会按源码树自动回退到 gki_defconfig / defconfig
                    defconfig = "gki_defconfig",
                    target = BuildTarget.IMAGE,
                    jobs = effectiveJobs(current),
                    disableLto = current.disableLto,
                    hookScript = current.hookScriptPath?.let { File(it) },
                    steps = buildSteps,
                    paholeMinimum = paholeMinimum(current.compileTarget),
                    toolchainMode = current.toolchainMode,
                    manualToolchainId = current.manualToolchainId,
                    stripTestTaskUxExport = current.stripTestTaskUxExport,
                ),
            ) { line ->
                _state.update { state ->
                    val stageName = when {
                        line.startsWith("==> 配置") -> "配置 defconfig"
                        line.startsWith("==> 集成 SukiSU") -> "集成 SukiSU"
                        line.startsWith("==> 编译") -> "编译内核"
                        line.startsWith("BUILD_OK") -> "编译完成"
                        else -> null
                    }
                    val stageNo = when (stageName) {
                        "配置 defconfig" -> 1
                        "集成 SukiSU" -> 2
                        "编译内核" -> 2
                        "编译完成" -> state.buildStageTotal
                        else -> null
                    }
                    state.copy(
                        buildLog = (state.buildLog + "\n" + line).takeLast(200000),
                        buildStage = stageName ?: state.buildStage,
                        buildStageIndex = stageNo ?: state.buildStageIndex,
                    )
                }
            }
            kernelBuilder = null
            var artifact: File? = null
            result.fold(
                onSuccess = { outcome ->
                    artifact = outcome.artifact
                    _state.update {
                        it.copy(
                            buildArtifact = outcome.artifact.absolutePath,
                            buildLog = it.buildLog + "\n产物：${outcome.artifact.absolutePath}",
                        )
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(buildLog = it.buildLog + "\n失败：${error.message}") }
                },
            )
            _state.update {
                it.copy(
                    building = false,
                    buildElapsedMs = System.currentTimeMillis() - it.buildStartedAt,
                )
            }
            releaseBuildGuards()

            // 编译成功后自动打包：默认 AnyKernel3，「不打包」开启时改打普通 zip
            val produced = artifact
            try {
                if (produced != null) {
                    _state.update { it.copy(packing = true, buildLog = it.buildLog + "\n开始自动打包…") }
                    val label = current.compileTarget.label
                    val packed = runCatching {
                        if (current.skipAk3) {
                            KernelPackagePacker.packPlain(getApplication(), produced, label)
                        } else {
                            AnyKernel3Packer(getApplication()).pack(produced, label) { line ->
                                _state.update { state ->
                                    state.copy(buildLog = (state.buildLog + "\n" + line).takeLast(200000))
                                }
                            }.getOrThrow().zip
                        }
                    }
                    packed.fold(
                        onSuccess = { zip ->
                            _state.update {
                                it.copy(
                                    packing = false,
                                    packagePath = zip.absolutePath,
                                    buildLog = it.buildLog + "\n刷机包：${zip.absolutePath}",
                                )
                            }
                        },
                        onFailure = { error ->
                            _state.update {
                                it.copy(packing = false, buildLog = it.buildLog + "\n自动打包失败：${error.message}")
                            }
                        },
                    )
                    // 打包卡之后的步骤：刷机包已生成，在清理工作目录前执行
                    if (packed.isSuccess) {
                        instance.runPostPackSteps(
                            buildRootfs,
                            current.compileTarget,
                            buildSteps,
                        ) { line ->
                            _state.update { state ->
                                state.copy(buildLog = (state.buildLog + "\n" + line).takeLast(200000))
                            }
                        }
                    }
                }
            } finally {
                // 无论成功失败都删除临时工作目录；私有目录里的源码包保留
                instance.cleanupSource(buildRootfs, current.compileTarget)
                _state.update {
                    it.copy(
                        buildArtifact = null,
                        buildLog = it.buildLog + "\n已清理临时工作目录（源码包保留，产物在刷机包内）",
                    )
                }
            }
        }
    }

    fun cancelBuild() {
        if (!_state.value.building) return
        val app = getApplication<Application>()
        kernelBuilder?.cancel(ContainerManager.rootfsDir(app))
        _state.update { it.copy(building = false, buildLog = it.buildLog + "\n已停止编译") }
    }

    fun packAnyKernel3() {
        val current = _state.value
        if (current.packing) return
        val artifact = current.buildArtifact
        if (artifact == null) {
            _state.update { it.copy(buildLog = it.buildLog + "\n请先完成编译再打包") }
            return
        }

        val label = "${current.compileTarget.label}-${current.defconfig}"
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(packing = true, packagePath = null) }
            val result = AnyKernel3Packer(getApplication()).pack(
                File(artifact),
                label,
            ) { line ->
                _state.update {
                    it.copy(buildLog = (it.buildLog + "\n" + line).takeLast(200000))
                }
            }
            result.fold(
                onSuccess = { packed ->
                    _state.update {
                        it.copy(
                            packing = false,
                            packagePath = packed.zip.absolutePath,
                            buildLog = it.buildLog + "\n刷机包：${packed.zip.absolutePath}",
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(packing = false, buildLog = it.buildLog + "\n打包失败：${error.message}")
                    }
                },
            )
        }
    }

    fun requestBatteryOptimization(): Boolean =
        PermissionsHelper.requestIgnoreBatteryOptimizations(getApplication())

    fun openAutoStartSettings(): Boolean =
        PermissionsHelper.openAutoStartSettings(getApplication())

    fun saveCustomDistro(displayName: String, url: String, sha: String) {
        val app = getApplication<Application>()
        val archiveName = url.substringAfterLast('/').substringBefore('?')
        val distro = Distro(
            id = "custom",
            displayName = displayName.ifBlank { "自定义镜像" },
            archiveName = archiveName,
            sizeMb = 0,
            libc = "自定义",
            archiveUrl = url,
            checksumSha = sha,
            note = "用户提供的镜像地址",
        )
        ContainerManager.saveCustomDistro(app, distro)
        _state.update { it.copy(selectedDistro = distro) }
    }

    fun testContainer() {
        val current = _state.value
        if (current.containerState != ContainerState.READY || current.installing) return

        viewModelScope.launch {
            _state.update { it.copy(installing = true, message = "正在启动 PRoot…") }
            val app = getApplication<Application>()
            val rootfs = ContainerManager.rootfsDir(app)
            val launcher = PRootLauncher(app)
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    check(launcher.isAvailable()) {
                        "APK 里没有 proot 二进制，需先由 CI 生成并打包"
                    }
                    launcher.run(rootfs, "uname -a; echo PRoot-OK")
                }
            }
            _state.update { state ->
                val text = result.fold(
                    onSuccess = { r ->
                        val tail = r.output.takeLast(400)
                        if (r.timedOut) "测试超时\n$tail" else "退出码 ${r.exitCode}\n$tail"
                    },
                    onFailure = { error -> "测试失败：${error.message}" },
                )
                state.copy(installing = false, message = text)
            }
        }
    }

    fun installContainer() {
        if (_state.value.installing) return
        val distro = _state.value.selectedDistro
        viewModelScope.launch {
            _state.update { it.copy(installing = true, progress = 0f, message = "准备中") }
            val result = ContainerInstaller(getApplication()).install(distro) { fraction, text ->
                _state.update { it.copy(progress = fraction, message = text) }
            }
            result.fold(
                onSuccess = {
                    _state.update { it.copy(message = "${distro.displayName} 已就绪") }
                    refresh()
                },
                onFailure = { error ->
                    _state.update { it.copy(message = "失败：${error.message}") }
                },
            )
            _state.update { it.copy(installing = false, progress = 0f) }
        }
    }
}
