package com.example.kbuilder.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.DeviceSnapshot
import com.example.kbuilder.core.Distros
import com.example.kbuilder.core.PermissionsHelper
import com.example.kbuilder.ui.theme.KbuilderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val needsNotification = PermissionsHelper.needsNotificationPermission(context)

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) { viewModel.refresh() }

    if (state.showGuide) {
        GuideDialog(
            rootMethod = state.device?.rootMethod,
            onDismiss = { viewModel.dismissGuide() },
            onGrantNotification = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("内核工坊") }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            DeviceCard(state.device)
            EnvironmentCard(
                needsNotification = needsNotification,
                batteryIgnoring = state.batteryIgnoring,
                rootMethod = state.device?.rootMethod,
                onGrantNotification = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onRequestBattery = viewModel::requestBatteryOptimization,
                onAutoStart = viewModel::openAutoStartSettings,
            )
            ContainerCard(
                state = state,
                onSelectDistro = viewModel::selectDistro,
                onInstall = viewModel::installContainer,
            )
            StepCard(index = 3, title = "内核源码", status = "未选择", action = "导入源码", enabled = false)
            StepCard(index = 4, title = "编译与打包", status = "空闲", action = "开始构建", enabled = false)

            Spacer(Modifier.height(12.dp))
            Text(
                text = "本应用只产出并校验刷机包，不会写入任何分区。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun GuideDialog(
    rootMethod: String?,
    onDismiss: () -> Unit,
    onGrantNotification: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("使用前准备") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("长时间编译需要系统配合，建议先处理这几项：")
                Text("• 通知权限：构建进度与结果通过通知展示")
                Text("• 电池优化豁免：避免编译中被系统冻结")
                Text("• 自启动 / 后台运行：部分国产 ROM 需手动允许")
                Text(
                    text = if (rootMethod != null) {
                        "• Root：已检测到 $rootMethod"
                    } else {
                        "• Root：未检测到，将使用 PRoot 模式，性能较低"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGrantNotification()
                    onDismiss()
                },
            ) { Text("赋予通知权限") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("跳过") }
        },
    )
}

@Composable
private fun DeviceCard(device: DeviceSnapshot?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("设备", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            InfoRow("机型", device?.model ?: "读取中…")
            InfoRow("厂商", device?.manufacturer ?: "—")
            InfoRow("SoC", device?.soc ?: "—")
            InfoRow("ABI", device?.abi ?: "—")
            InfoRow("Android", device?.let { "${it.androidRelease}（API ${it.sdkInt}）" } ?: "—")
            InfoRow("Root", device?.rootMethod ?: "未检测到")
        }
    }
}

@Composable
private fun EnvironmentCard(
    needsNotification: Boolean,
    batteryIgnoring: Boolean,
    rootMethod: String?,
    onGrantNotification: () -> Unit,
    onRequestBattery: () -> Unit,
    onAutoStart: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("运行环境", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            EnvRow(
                label = "通知权限",
                status = if (needsNotification) "未授权" else "已授权",
                action = "授权",
                enabled = needsNotification,
                onClick = onGrantNotification,
            )
            EnvRow(
                label = "电池优化",
                status = if (batteryIgnoring) "已豁免" else "受限制",
                action = "去设置",
                enabled = !batteryIgnoring,
                onClick = onRequestBattery,
            )
            EnvRow(
                label = "自启动 / 后台",
                status = "由系统管理",
                action = "去设置",
                enabled = true,
                onClick = onAutoStart,
            )
            EnvRow(
                label = "Root",
                status = rootMethod ?: "未检测到",
                action = "",
                enabled = false,
                onClick = {},
            )
        }
    }
}

@Composable
private fun EnvRow(
    label: String,
    status: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (action.isNotEmpty()) {
            TextButton(onClick = onClick, enabled = enabled) { Text(action) }
        }
    }
}

@Composable
private fun ContainerCard(
    state: HomeUiState,
    onSelectDistro: (String) -> Unit,
    onInstall: () -> Unit,
) {
    val installed = state.containerState == ContainerState.READY
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("容器", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (installed) {
                    "已安装：${Distros.find(state.installedDistroId).displayName}"
                } else {
                    "选择发行版，首次安装需下载并解压"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            Distros.all.forEach { distro ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !installed && !state.installing) {
                            onSelectDistro(distro.id)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = state.selectedDistro.id == distro.id,
                        onClick = { onSelectDistro(distro.id) },
                        enabled = !installed && !state.installing,
                    )
                    Column {
                        Text(
                            text = "${distro.displayName} · ${distro.libc} · ${distro.sizeMb} MB",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = distro.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.installing || state.message.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (state.installing) state.progress else 1f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onInstall,
                enabled = !installed && !state.installing,
            ) {
                Text(if (state.installing) "部署中…" else "安装容器")
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StepCard(
    index: Int,
    title: String,
    status: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit = {},
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("$index. $title", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick, enabled = enabled) { Text(action) }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DeviceCardPreview() {
    KbuilderTheme {
        DeviceCard(
            DeviceSnapshot(
                model = "Pixel 9",
                manufacturer = "Google",
                soc = "Tensor G4",
                abi = "arm64-v8a",
                androidRelease = "17",
                sdkInt = 37,
                hasRoot = true,
                rootMethod = "/data/adb/ksu/bin/ksu",
            ),
        )
    }
}
