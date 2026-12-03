package com.example.kbuilder.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
            onGrantNotification = onGrantNotification,
            onRequestBattery = onRequestBattery,
            onAutoStart = onAutoStart,
        )
    }
}
