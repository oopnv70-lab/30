package com.example.kbuilder.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.ui.HomeUiState
import com.example.kbuilder.ui.components.DeviceCard
import com.example.kbuilder.ui.components.EnvironmentCard

@Composable
fun HomePage(
    state: HomeUiState,
    needsNotification: Boolean,
    onGrantNotification: () -> Unit,
    onRequestBattery: () -> Unit,
    onAutoStart: () -> Unit,
    onGrantShizuku: () -> Unit,
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DeviceCard(state.device)
        EnvironmentCard(
            needsNotification = needsNotification,
            batteryIgnoring = state.batteryIgnoring,
            rootMethod = state.device?.rootMethod,
            shizukuStatus = state.shizukuStatus,
            onGrantNotification = onGrantNotification,
            onRequestBattery = onRequestBattery,
            onAutoStart = onAutoStart,
            onGrantShizuku = onGrantShizuku,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.terminal_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.terminal_hint_short),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onOpenTerminal) {
                    Text(stringResource(R.string.terminal_open))
                }
            }
        }
    }
}
