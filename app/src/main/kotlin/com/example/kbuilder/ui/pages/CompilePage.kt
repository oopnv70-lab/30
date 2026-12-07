package com.example.kbuilder.ui.pages

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.core.CompileTarget
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.core.OnePlusKernels
import com.example.kbuilder.core.VendorBuildPlanner
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.ui.HomeUiState
import kotlinx.coroutines.delay

@Composable
fun CompilePage(
    state: HomeUiState,
    onSelectBuildTarget: (CompileTarget) -> Unit,
    onSelectJobs: (Int) -> Unit,
    onToggleLto: (Boolean) -> Unit,
    onToggleSkipAk3: (Boolean) -> Unit,
    onSelectPreset: (String?) -> Unit,
    onDeleteSource: (CompileTarget) -> Unit,
    onSelectToolchain: (String, String?) -> Unit,
    onStartBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var presetDialog by remember { mutableStateOf(false) }
    var jobsWarning by remember { mutableStateOf<Int?>(null) }
    var pendingDeleteTarget by remember { mutableStateOf<CompileTarget?>(null) }
    var toolchainDialog by remember { mutableStateOf(false) }
    var fullBuildScript by remember { mutableStateOf<String?>(null) }
    var fullBuildCheck by remember { mutableStateOf<VendorBuildPlanner.Check?>(null) }
    var fullBuildTitle by remember { mutableStateOf("") }
    LaunchedEffect(state.building) {
        while (state.building) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val available = state.targets.filter { it.id in state.readyTargets }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.memoryWarning) {
            Text(
                text = stringResource(R.string.memory_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { toolchainDialog = true },
                        enabled = !state.building,
                    ) {
                        Text(stringResource(R.string.toolchain_pick))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${stringResource(R.string.source)}: " +
                            if (state.compileTarget.id in state.readyTargets) {
                                stringResource(R.string.kernel_ready)
                            } else {
                                stringResource(R.string.not_selected)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.build_branch),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                if (available.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_ready_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    available.forEach { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !state.building) { onSelectBuildTarget(target) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = state.compileTarget == target,
                                onClick = { onSelectBuildTarget(target) },
                                enabled = !state.building,
                            )
                            Text(
                                text = target.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (target.id in state.readyTargets) {
                                TextButton(
                                    onClick = { pendingDeleteTarget = target },
                                    enabled = !state.building && !state.downloading,
                                ) {
                                    Text(stringResource(R.string.delete_source))
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.build_options),
                    style = MaterialTheme.typography.titleMedium,
                )

                // 并行任务
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.build_jobs), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    listOf(1, 2, 4, 8, 16).forEach { jobs ->
                        Row(
                            modifier = Modifier
                                .clickable(enabled = !state.building) {
                                    if (jobs > recommendedJobs(state.totalRamBytes)) {
                                        jobsWarning = jobs
                                    } else {
                                        onSelectJobs(jobs)
                                    }
                                }
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = state.buildJobs == jobs,
                                onClick = {
                                    if (jobs > recommendedJobs(state.totalRamBytes)) {
                                        jobsWarning = jobs
                                    } else {
                                        onSelectJobs(jobs)
                                    }
                                },
                                enabled = !state.building,
                            )
                            Text("$jobs", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                // 禁用 LTO
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = state.disableLto,
                        onCheckedChange = onToggleLto,
                        enabled = !state.building,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.disable_lto),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.disable_lto_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 不打包 AnyKernel3
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = state.skipAk3,
                        onCheckedChange = onToggleSkipAk3,
                        enabled = !state.building,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.skip_ak3),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.skip_ak3_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            val selectedPreset = state.buildPresets.firstOrNull { it.id == state.selectedPresetId }
            Text(
                text = stringResource(R.string.preset_current) + ": " +
                    (selectedPreset?.name ?: stringResource(R.string.preset_none)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { presetDialog = true }, enabled = !state.building) {
                Text(stringResource(R.string.preset_choose))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onStartBuild, enabled = !state.building) {
                Text(
                    stringResource(
                        if (state.building) R.string.building else R.string.start_build,
                    ),
                )
            }
            val onePlus = OnePlusKernels.find(state.compileTarget.dir)
            if (onePlus?.supportsFullBuild == true) {
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        fullBuildCheck = VendorBuildPlanner.checkResources(context)
                        fullBuildScript = VendorBuildPlanner.script(onePlus, state.buildJobs)
                        fullBuildTitle = onePlus.model
                    },
                    enabled = !state.building,
                ) {
                    Text(stringResource(R.string.oneplus_full_build))
                }
            }
            if (state.building) {
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onCancelBuild) {
                    Text(stringResource(R.string.stop_build))
                }
            }
        }

        if (state.building || state.buildElapsedMs > 0) {
            val elapsed = if (state.building && state.buildStartedAt > 0) {
                now - state.buildStartedAt
            } else {
                state.buildElapsedMs
            }
            Text(
                text = stringResource(R.string.build_stage) + ": " + state.buildStage +
                    " (${state.buildStageIndex}/${state.buildStageTotal}) · " +
                    stringResource(R.string.build_elapsed) + ": " + formatElapsed(elapsed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            if (state.building) {
                if (state.progressStyles["compile"] == "bar") {
                    LinearProgressIndicator(
                        progress = {
                            if (state.buildStageTotal > 0) {
                                state.buildStageIndex.toFloat() / state.buildStageTotal
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }
            } else {
                LinearProgressIndicator(
                    progress = { 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
        }

        state.buildArtifact?.let { path ->
            Text(
                text = "${stringResource(R.string.build_artifact)}: $path",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.packagePath?.let { path ->
            Text(
                text = "${stringResource(R.string.package_path)}: $path",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.buildLog.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(state.buildLog))
                        Toast.makeText(context, R.string.toast_copied, Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text(stringResource(R.string.copy_log))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
            ) {
                SelectionContainer {
                    Text(
                        text = state.buildLog,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            }
        }

        if (toolchainDialog) {
            AlertDialog(
                onDismissRequest = { toolchainDialog = false },
                title = { Text(stringResource(R.string.toolchain_pick)) },
                text = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = state.toolchainMode == "auto",
                                onClick = {
                                    onSelectToolchain("auto", null)
                                    toolchainDialog = false
                                },
                            )
                            Text(stringResource(R.string.toolchain_auto))
                        }
                        Text(
                            text = stringResource(R.string.toolchain_manual_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        KernelBranch.entries.forEach { branch ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = state.toolchainMode == "manual" &&
                                        state.manualToolchainId == branch.id,
                                    onClick = {
                                        onSelectToolchain("manual", branch.id)
                                        toolchainDialog = false
                                    },
                                )
                                Text(branch.label)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = state.toolchainMode == "manual" &&
                                    state.manualToolchainId == null,
                                onClick = {
                                    onSelectToolchain("manual", null)
                                    toolchainDialog = false
                                },
                            )
                            Text(stringResource(R.string.toolchain_system))
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { toolchainDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        val deleteTarget = pendingDeleteTarget
        if (deleteTarget != null) {
            AlertDialog(
                onDismissRequest = { pendingDeleteTarget = null },
                title = { Text(stringResource(R.string.delete_source_title)) },
                text = { Text(stringResource(R.string.delete_source_message, deleteTarget.label)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteSource(deleteTarget)
                            pendingDeleteTarget = null
                        },
                    ) {
                        Text(stringResource(R.string.delete_source))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteTarget = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        val warningJobs = jobsWarning
        if (warningJobs != null) {
            AlertDialog(
                onDismissRequest = { jobsWarning = null },
                title = { Text(stringResource(R.string.jobs_warning_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.jobs_warning_message,
                            (state.totalRamBytes / (1024.0 * 1024.0 * 1024.0)).toInt(),
                            recommendedJobs(state.totalRamBytes),
                            warningJobs,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onSelectJobs(warningJobs)
                            jobsWarning = null
                        },
                    ) {
                        Text(stringResource(R.string.jobs_warning_continue))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { jobsWarning = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }

        Text(
            text = stringResource(R.string.safety_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp),
        )

        if (presetDialog) {
            AlertDialog(
                onDismissRequest = { presetDialog = false },
                title = { Text(stringResource(R.string.preset_choose)) },
                text = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = state.selectedPresetId == null,
                                onClick = {
                                    onSelectPreset(null)
                                    presetDialog = false
                                },
                            )
                            Text(stringResource(R.string.preset_none))
                        }
                        state.buildPresets.forEach { preset ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = state.selectedPresetId == preset.id,
                                    onClick = {
                                        onSelectPreset(preset.id)
                                        presetDialog = false
                                    },
                                )
                                Text(preset.name)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { presetDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
    }

    if (fullBuildScript != null) {
        AlertDialog(
            onDismissRequest = { fullBuildScript = null },
            title = { Text(stringResource(R.string.oneplus_full_build_title, fullBuildTitle)) },
            text = {
                Column {
                    fullBuildCheck?.let {
                        Text(
                            text = it.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (it.ok) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.oneplus_full_build_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(
                            text = fullBuildScript.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(fullBuildScript.orEmpty()))
                        Toast.makeText(context, R.string.toast_copied, Toast.LENGTH_SHORT).show()
                        fullBuildScript = null
                    },
                ) {
                    Text(stringResource(R.string.copy_log))
                }
            },
            dismissButton = {
                TextButton(onClick = { fullBuildScript = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private fun recommendedJobs(totalRamBytes: Long): Int {
    val gb = totalRamBytes / (1024L * 1024L * 1024L)
    return when {
        gb >= 16 -> 8
        gb >= 12 -> 4
        else -> 2
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
