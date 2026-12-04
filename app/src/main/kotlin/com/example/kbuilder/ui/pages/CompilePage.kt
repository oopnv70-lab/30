package com.example.kbuilder.ui.pages

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import com.example.kbuilder.core.BuildTarget
import com.example.kbuilder.core.CompileTarget
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.ui.HomeUiState
import kotlinx.coroutines.delay

@Composable
fun CompilePage(
    state: HomeUiState,
    onSelectBuildTarget: (CompileTarget) -> Unit,
    onScanDefconfigs: () -> Unit,
    onSelectDefconfig: (String) -> Unit,
    onSelectTarget: (BuildTarget) -> Unit,
    onSelectJobs: (Int) -> Unit,
    onToggleLto: (Boolean) -> Unit,
    onToggleSukisu: (Boolean) -> Unit,
    onPickHook: () -> Unit,
    onClearHook: () -> Unit,
    onStartBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    onPackAnyKernel3: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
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
                            Text(target.label, style = MaterialTheme.typography.bodyMedium)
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
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "defconfig: ${state.defconfig}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onScanDefconfigs, enabled = !state.building) {
                        Text(stringResource(R.string.scan_defconfig))
                    }
                }

                state.defconfigs.forEach { name ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.building) { onSelectDefconfig(name) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.defconfig == name,
                            onClick = { onSelectDefconfig(name) },
                            enabled = !state.building,
                        )
                        Text(name, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.build_target), style = MaterialTheme.typography.titleSmall)
                BuildTarget.entries.forEach { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.building) { onSelectTarget(target) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.buildTarget == target,
                            onClick = { onSelectTarget(target) },
                            enabled = !state.building,
                        )
                        Text(target.fileName, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.build_jobs), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    listOf(1, 2, 4, 8).forEach { jobs ->
                        Row(
                            modifier = Modifier
                                .clickable(enabled = !state.building) { onSelectJobs(jobs) }
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = state.buildJobs == jobs,
                                onClick = { onSelectJobs(jobs) },
                                enabled = !state.building,
                            )
                            Text("$jobs", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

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

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = state.integrateSukisu,
                        onCheckedChange = onToggleSukisu,
                        enabled = !state.building,
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.integrate_sukisu),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.integrate_sukisu_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.build_hook), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = state.hookScriptPath
                        ?.let { state.hookScriptName ?: it.substringAfterLast('/') }
                        ?: stringResource(R.string.build_hook_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onPickHook, enabled = !state.building) {
                        Text(stringResource(R.string.build_hook_pick))
                    }
                    if (state.hookScriptPath != null) {
                        TextButton(onClick = onClearHook, enabled = !state.building) {
                            Text(stringResource(R.string.build_hook_clear))
                        }
                    }
                }
            }
        }

        val usingBuiltin = state.integrateSukisu
        val usingExternal = state.hookScriptPath != null
        if (usingBuiltin || usingExternal) {
            Text(
                text = stringResource(R.string.build_mode) + ": " + listOfNotNull(
                    if (usingBuiltin) stringResource(R.string.build_mode_builtin) else null,
                    if (usingExternal) stringResource(R.string.build_mode_external) else null,
                ).joinToString(" + "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onStartBuild, enabled = !state.building) {
                Text(
                    stringResource(
                        if (state.building) R.string.building else R.string.start_build,
                    ),
                )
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
                // 不定进度：圆角柱状条 + 流动动画（阶段内无可靠百分比）
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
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

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onPackAnyKernel3,
                enabled = state.buildArtifact != null && !state.packing && !state.building,
            ) {
                Text(stringResource(if (state.packing) R.string.packing else R.string.pack_anykernel))
            }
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

        Text(
            text = stringResource(R.string.safety_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp),
        )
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
