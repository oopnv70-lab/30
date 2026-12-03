package com.example.kbuilder.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.ui.HomeUiState
import com.example.kbuilder.ui.components.StepCard

@Composable
fun CompilePage(
    state: HomeUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.build_pack),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${stringResource(R.string.container)}: " + when (state.containerState) {
                        ContainerState.READY -> stringResource(R.string.ready)
                        ContainerState.RUNNING -> stringResource(R.string.running)
                        ContainerState.NOT_INSTALLED -> stringResource(R.string.not_deployed)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${stringResource(R.string.toolchain_title)}: " +
                        if (state.installedBranches.isEmpty()) {
                            stringResource(R.string.toolchain_not_installed)
                        } else {
                            state.installedBranches.joinToString(", ")
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${stringResource(R.string.source)}: " +
                        if (state.kernelDownloaded) {
                            stringResource(R.string.kernel_ready)
                        } else {
                            stringResource(R.string.not_selected)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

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
