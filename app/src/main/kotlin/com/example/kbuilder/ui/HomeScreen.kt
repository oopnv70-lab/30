package com.example.kbuilder.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.DeviceSnapshot
import com.example.kbuilder.ui.theme.KbuilderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }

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

            StepCard(
                index = 1,
                title = "容器与工具链",
                status = when (state.containerState) {
                    ContainerState.NOT_INSTALLED -> "未部署"
                    ContainerState.READY -> "已就绪"
                    ContainerState.RUNNING -> "运行中"
                },
                action = if (state.installing) "部署中…" else "初始化容器",
                enabled = !state.installing && state.containerState == ContainerState.NOT_INSTALLED,
                onClick = viewModel::installContainer,
            )

            if (state.installing || state.message.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { if (state.installing) state.progress else 1f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            StepCard(index = 2, title = "内核源码", status = "未选择", action = "导入源码", enabled = false)
            StepCard(index = 3, title = "编译与打包", status = "空闲", action = "开始构建", enabled = false)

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
