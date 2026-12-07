package com.example.kbuilder.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kbuilder.R
import com.example.kbuilder.core.PermissionsHelper
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.ShizukuManager
import com.example.kbuilder.core.ShizukuStatus
import com.example.kbuilder.ui.pages.CompilePage
import com.example.kbuilder.ui.pages.DownloadPage
import com.example.kbuilder.ui.pages.HomePage
import com.example.kbuilder.ui.pages.ImportsPage
import com.example.kbuilder.ui.pages.SettingsPage
import com.example.kbuilder.ui.pages.SetupPage
import com.example.kbuilder.ui.pages.TerminalPage
import com.example.kbuilder.ui.pages.TasksPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.util.Locale

private enum class AppTab { HOME, DOWNLOAD, COMPILE, TASKS }

private const val SHIZUKU_REQUEST_CODE = 1001

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val needsNotification = PermissionsHelper.needsNotificationPermission(context)

    var tab by remember { mutableStateOf(AppTab.HOME) }
    var showTerminal by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var languageSwitching by remember { mutableStateOf(false) }

    val shizukuPermissionListener = remember {
        Shizuku.OnRequestPermissionResultListener { _, _ -> viewModel.refresh() }
    }
    DisposableEffect(Unit) {
        ShizukuManager.addPermissionListener(shizukuPermissionListener)
        onDispose { ShizukuManager.removePermissionListener(shizukuPermissionListener) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val grantNotification: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val requestBattery: () -> Unit = {
        if (!viewModel.requestBatteryOptimization()) {
            Toast.makeText(context, R.string.toast_battery_failed, Toast.LENGTH_SHORT).show()
        }
    }

    val grantShizuku: () -> Unit = {
        when (ShizukuManager.status()) {
            ShizukuStatus.GRANTED -> Unit
            ShizukuStatus.NOT_GRANTED -> {
                if (!ShizukuManager.requestPermission(SHIZUKU_REQUEST_CODE)) {
                    Toast.makeText(context, R.string.toast_shizuku_failed, Toast.LENGTH_SHORT).show()
                }
            }
            ShizukuStatus.NOT_RUNNING -> {
                Toast.makeText(context, R.string.toast_shizuku_not_running, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val openAutoStart: () -> Unit = {
        if (!viewModel.openAutoStartSettings()) {
            Toast.makeText(context, R.string.toast_autostart_failed, Toast.LENGTH_SHORT).show()
        }
    }

    // 从系统设置返回后刷新权限与存储状态，否则界面会一直显示旧值
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 系统返回键：在设置页时退回主界面，而不是直接退出应用
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = showTerminal) { showTerminal = false }

    LaunchedEffect(Unit) { viewModel.refresh() }

    // 强制引导：未装容器或没有任何工具链时占满界面，不进入主界面
    val setupRequired = state.containerState != ContainerState.READY ||
        state.installedBranches.isEmpty()
    if (setupRequired) {
        SetupPage(
            state = state,
            onSelectDistro = viewModel::selectDistro,
            onInstallContainer = viewModel::installContainer,
            onInstallToolchain = viewModel::installToolchain,
            onCancelToolchain = viewModel::cancelToolchainInstall,
        )
        return
    }

    if (showTerminal) {
        TerminalPage(
            state = state,
            onRun = viewModel::runTerminalCommand,
            onBack = { showTerminal = false },
        )
        return
    }

    if (state.showGuide) {
        GuideDialog(
            rootMethod = state.device?.rootMethod,
            onDismiss = viewModel::dismissGuide,
            onGrant = {
                grantNotification()
                viewModel.dismissGuide()
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (showSettings) {
                            stringResource(R.string.settings)
                        } else {
                            stringResource(R.string.app_name)
                        },
                    )
                },
                navigationIcon = {
                    if (showSettings) {
                        IconButton(onClick = { showSettings = false }) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    }
                },
                actions = {
                    if (!showSettings) {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.settings),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!showSettings && (state.loading || state.storageEnough)) {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == AppTab.HOME,
                        onClick = { tab = AppTab.HOME },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_home), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.DOWNLOAD,
                        onClick = { tab = AppTab.DOWNLOAD },
                        icon = { Icon(Icons.Filled.Download, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_download), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.COMPILE,
                        onClick = { tab = AppTab.COMPILE },
                        icon = { Icon(Icons.Filled.Build, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_compile), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.TASKS,
                        onClick = { tab = AppTab.TASKS },
                        icon = { Icon(Icons.Filled.List, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_tasks), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when {
                !state.loading && !state.memoryEnough -> MemoryBlockedContent(
                    totalRamBytes = state.totalRamBytes,
                    onRecheck = viewModel::refresh,
                )

                !state.loading && !state.storageEnough -> StorageBlockedContent(
                    availableBytes = state.availableStorageBytes,
                    onRecheck = viewModel::refresh,
                )

                showSettings -> SettingsPage(
                    state = state,
                    onSelectLanguage = { tag ->
                        languageSwitching = true
                        scope.launch {
                            delay(250)
                            viewModel.setLanguage(tag)
                        }
                    },
                    onSelectDistro = viewModel::selectDistro,
                    onInstallContainer = viewModel::installContainer,
                    onTestContainer = viewModel::testContainer,
                    onSaveCustom = viewModel::saveCustomDistro,
                    onInstallToolchain = viewModel::installToolchain,
                    onCancelToolchain = viewModel::cancelToolchainInstall,
                    onUninstallToolchain = viewModel::uninstallToolchain,
                    onAddSourceGroup = viewModel::addSourceGroup,
                    onSetProgressStyle = viewModel::setProgressStyle,
                    onToggleStripTestTaskUx = viewModel::toggleStripTestTaskUx,
                )

                tab == AppTab.HOME -> HomePage(
                    state = state,
                    needsNotification = needsNotification,
                    onGrantNotification = grantNotification,
                    onRequestBattery = requestBattery,
                    onAutoStart = openAutoStart,
                    onGrantShizuku = grantShizuku,
                    onOpenTerminal = { showTerminal = true },
                )

                tab == AppTab.DOWNLOAD -> DownloadPage(
                    state = state,
                    onSelectMirror = viewModel::selectMirror,
                    onSelectBranch = viewModel::selectToolchainBranch,
                    onSelectFamily = viewModel::selectFamily,
                    onSelectMode = viewModel::selectDownloadMode,
                    onDownload = viewModel::startDownload,
                    onTestMirrors = viewModel::testMirrors,
                    onCancelDownload = viewModel::cancelDownload,
                    onSaveCustomMirror = viewModel::saveCustomMirror,
                    onScanTags = viewModel::scanTags,
                    onSelectTag = viewModel::selectTag,
                    onSelectSourceProvider = viewModel::selectSourceProvider,
                    onSelectOnePlusKernel = viewModel::selectOnePlusKernel,
                )

                tab == AppTab.COMPILE -> CompilePage(
                    state = state,
                    onSelectBuildTarget = viewModel::selectBuildTarget,
                    onSelectJobs = viewModel::setBuildJobs,
                    onToggleLto = viewModel::setDisableLto,
                    onToggleSkipAk3 = viewModel::setSkipAk3,
                    onSelectPreset = viewModel::selectBuildPreset,
                    onDeleteSource = viewModel::deleteSource,
                    onSelectToolchain = viewModel::setToolchainMode,
                    onStartBuild = viewModel::startBuild,
                    onCancelBuild = viewModel::cancelBuild,
                )

                else -> ImportsPage(
                    state = state,
                    onAddStep = viewModel::addBuildStep,
                    onImportStep = viewModel::importBuildStepScript,
                    onMoveStep = viewModel::moveBuildStep,
                    onRemoveStep = viewModel::removeBuildStep,
                    onRenameStep = viewModel::renameBuildStep,
                    onSavePreset = viewModel::saveBuildPreset,
                    onApplyPreset = viewModel::applyBuildPreset,
                    onDeletePreset = viewModel::deleteBuildPreset,
                )
            }

            if (languageSwitching) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.language_switching),
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageBlockedContent(availableBytes: Long, onRecheck: () -> Unit) {
    val availableGb = String.format(Locale.US, "%.1f GB", availableBytes / (1024.0 * 1024.0 * 1024.0))
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.storage_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.storage_message, availableGb),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRecheck) { Text(stringResource(R.string.storage_recheck)) }
    }
}

@Composable
private fun MemoryBlockedContent(totalRamBytes: Long, onRecheck: () -> Unit) {
    val gb = String.format(Locale.US, "%.1f GB", totalRamBytes / (1024.0 * 1024.0 * 1024.0))
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.memory_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.memory_message, gb),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRecheck) { Text(stringResource(R.string.memory_recheck)) }
    }
}

@Composable
private fun GuideDialog(
    rootMethod: String?,
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.guide_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.guide_intro))
                Text(stringResource(R.string.guide_notification))
                Text(stringResource(R.string.guide_battery))
                Text(stringResource(R.string.guide_autostart))
                Text(
                    text = if (rootMethod != null) {
                        stringResource(R.string.guide_root_found, rootMethod)
                    } else {
                        stringResource(R.string.guide_root_missing)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onGrant) { Text(stringResource(R.string.guide_grant)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.skip)) }
        },
    )
}
