package com.example.kbuilder.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.core.ContainerManager
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.DeviceSnapshot
import com.example.kbuilder.core.Distros
import com.example.kbuilder.core.ShizukuStatus
import com.example.kbuilder.ui.HomeUiState

@Composable
fun DeviceCard(device: DeviceSnapshot?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.device), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            InfoRow(stringResource(R.string.model), device?.model ?: stringResource(R.string.reading))
            InfoRow(stringResource(R.string.vendor), device?.manufacturer ?: "—")
            InfoRow(stringResource(R.string.soc), device?.soc ?: "—")
            InfoRow(stringResource(R.string.abi), device?.abi ?: "—")
            InfoRow(
                stringResource(R.string.android_version),
                device?.let { "${it.androidRelease}（API ${it.sdkInt}）" } ?: "—",
            )
            InfoRow(
                stringResource(R.string.root),
                device?.rootMethod ?: stringResource(R.string.not_detected),
            )
        }
    }
}

@Composable
fun EnvironmentCard(
    needsNotification: Boolean,
    batteryIgnoring: Boolean,
    rootMethod: String?,
    shizukuStatus: ShizukuStatus,
    onGrantNotification: () -> Unit,
    onRequestBattery: () -> Unit,
    onAutoStart: () -> Unit,
    onGrantShizuku: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.environment), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            EnvRow(
                label = stringResource(R.string.notification_permission),
                status = if (needsNotification) {
                    stringResource(R.string.not_authorized)
                } else {
                    stringResource(R.string.authorized)
                },
                action = stringResource(R.string.grant),
                enabled = needsNotification,
                onClick = onGrantNotification,
            )
            EnvRow(
                label = stringResource(R.string.battery_optimization),
                status = if (batteryIgnoring) {
                    stringResource(R.string.exempted)
                } else {
                    stringResource(R.string.restricted)
                },
                action = stringResource(R.string.go_settings),
                enabled = !batteryIgnoring,
                onClick = onRequestBattery,
            )
            EnvRow(
                label = stringResource(R.string.auto_start),
                status = stringResource(R.string.managed_by_system),
                action = stringResource(R.string.go_settings),
                enabled = true,
                onClick = onAutoStart,
            )
            EnvRow(
                label = stringResource(R.string.root),
                status = rootMethod ?: stringResource(R.string.not_detected),
                action = "",
                enabled = false,
                onClick = {},
            )
            EnvRow(
                label = stringResource(R.string.shizuku),
                status = when (shizukuStatus) {
                    ShizukuStatus.NOT_RUNNING -> stringResource(R.string.shizuku_not_running)
                    ShizukuStatus.NOT_GRANTED -> stringResource(R.string.shizuku_not_granted)
                    ShizukuStatus.GRANTED -> stringResource(R.string.shizuku_granted)
                },
                action = when (shizukuStatus) {
                    ShizukuStatus.NOT_GRANTED -> stringResource(R.string.shizuku_grant)
                    ShizukuStatus.NOT_RUNNING -> stringResource(R.string.shizuku_check)
                    ShizukuStatus.GRANTED -> ""
                },
                enabled = shizukuStatus != ShizukuStatus.GRANTED,
                onClick = onGrantShizuku,
            )
        }
    }
}

@Composable
fun ContainerCard(
    state: HomeUiState,
    onSelectDistro: (String) -> Unit,
    onInstall: () -> Unit,
    onTest: () -> Unit,
    onCustom: () -> Unit,
) {
    val context = LocalContext.current
    val installed = state.containerState == ContainerState.READY
    val distros = ContainerManager.allDistros(context)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.container), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (installed) {
                    stringResource(R.string.installed_prefix) +
                        ContainerManager.findDistro(context, state.installedDistroId).displayName
                } else {
                    stringResource(R.string.container_hint)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))

            distros.forEach { distro ->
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
                            text = listOfNotNull(
                                "${distro.displayName} · ${distro.libc}",
                                distro.sizeMb.takeIf { it > 0 }?.let { "$it MB" },
                            ).joinToString(" · "),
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
                if (state.progressStyles["download_container"] == "bar") {
                    LinearProgressIndicator(
                        progress = { if (state.installing) state.progress else 1f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onCustom, enabled = !installed && !state.installing) {
                Text(stringResource(R.string.custom_image))
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onInstall,
                    enabled = !installed && !state.installing,
                ) {
                    Text(
                        if (state.installing) {
                            stringResource(R.string.installing)
                        } else {
                            stringResource(R.string.install_container)
                        },
                    )
                }
                if (installed) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = onTest, enabled = !state.installing) {
                        Text(stringResource(R.string.test_container))
                    }
                }
            }
        }
    }
}

@Composable
fun StepCard(
    title: String,
    status: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit = {},
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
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
            modifier = Modifier.width(110.dp),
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
