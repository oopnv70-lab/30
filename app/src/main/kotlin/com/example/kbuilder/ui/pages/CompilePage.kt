package com.example.kbuilder.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.ui.HomeUiState
import com.example.kbuilder.ui.components.ContainerCard
import com.example.kbuilder.ui.components.StepCard

@Composable
fun CompilePage(
    state: HomeUiState,
    onSelectDistro: (String) -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ContainerCard(
            state = state,
            onSelectDistro = onSelectDistro,
            onInstall = onInstall,
        )
        StepCard(
            title = stringResource(R.string.source),
            status = stringResource(R.string.source_official_android),
            action = stringResource(R.string.import_source),
            enabled = false,
        )
        StepCard(
            title = stringResource(R.string.build_pack),
            status = stringResource(R.string.idle),
            action = stringResource(R.string.start_build),
            enabled = false,
        )
        Text(
            text = stringResource(R.string.safety_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }
}
