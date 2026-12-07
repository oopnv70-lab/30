package com.example.kbuilder.ui.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.Distros
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.ui.HomeUiState

/**
 * 首次启动强制引导：未装容器、未装任何工具链时占用整个界面，不显示底部导航。
 * 完成条件与 MainScreen 的 setupRequired 一致：容器 READY 且至少一个分支已装。
 */
@Composable
fun SetupPage(
    state: HomeUiState,
    onSelectDistro: (String) -> Unit,
    onInstallContainer: () -> Unit,
    onInstallToolchain: (List<KernelBranch>) -> Unit,
    onCancelToolchain: () -> Unit,
) {
    val containerReady = state.containerState == ContainerState.READY
    var selectedBranches by remember { mutableStateOf<Set<KernelBranch>>(emptySet()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(R.string.setup_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "1. " + stringResource(R.string.setup_container_step),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (!containerReady) {
                    Distros.all.forEach { distro ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !state.installing) { onSelectDistro(distro.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = state.selectedDistro.id == distro.id,
                                onClick = { onSelectDistro(distro.id) },
                                enabled = !state.installing,
                            )
                            Column {
                                Text(distro.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = listOfNotNull(
                                        "${distro.sizeMb} MB",
                                        distro.libc.ifBlank { null },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (state.installing) {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(state.message, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Button(onClick = onInstallContainer) {
                            Text(stringResource(R.string.setup_install_container))
                        }
                        state.message.takeIf { it.isNotBlank() }?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "✓ " + stringResource(R.string.setup_container_ready),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "2. " + stringResource(R.string.setup_toolchain_step),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.setup_toolchain_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                when {
                    !containerReady -> Text(
                        text = stringResource(R.string.setup_container_required),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.installedBranches.isEmpty() -> {
                        KernelBranch.entries.forEach { branch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !state.toolchainInstalling) {
                                        selectedBranches = if (branch in selectedBranches) {
                                            selectedBranches - branch
                                        } else {
                                            selectedBranches + branch
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = branch in selectedBranches,
                                    onCheckedChange = {
                                        selectedBranches = if (branch in selectedBranches) {
                                            selectedBranches - branch
                                        } else {
                                            selectedBranches + branch
                                        }
                                    },
                                    enabled = !state.toolchainInstalling,
                                )
                                Text(branch.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (state.toolchainInstalling) {
                            LinearProgressIndicator(
                                progress = {
                                    if (state.toolchainTotal > 0) {
                                        state.toolchainDone.toFloat() / state.toolchainTotal
                                    } else {
                                        0f
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${state.toolchainDone}/${state.toolchainTotal} · ${state.toolchainEtaSeconds}s",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = onCancelToolchain) {
                                Text(stringResource(R.string.cancel))
                            }
                        } else {
                            Button(
                                onClick = { onInstallToolchain(selectedBranches.toList()) },
                                enabled = selectedBranches.isNotEmpty(),
                            ) {
                                Text(stringResource(R.string.setup_install_toolchain))
                            }
                        }
                    }
                    else -> Text(
                        text = stringResource(
                            R.string.setup_toolchain_ready,
                            state.installedBranches.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (state.toolchainLog.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.toolchainLog,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}
