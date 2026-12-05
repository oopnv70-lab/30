package com.example.kbuilder.ui.pages

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.kbuilder.R
import com.example.kbuilder.core.BuildStep
import com.example.kbuilder.ui.HomeUiState
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ImportsPage(
    state: HomeUiState,
    onAddStep: (String) -> Unit,
    onImportStep: (String, Uri) -> Unit,
    onMoveStep: (Int, Int) -> Unit,
    onRemoveStep: (String) -> Unit,
    onRenameStep: (String, String) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingStepId by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = pendingStepId
        if (uri != null && id != null) onImportStep(id, uri)
        pendingStepId = null
    }
    var dragId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val itemHeightPx = with(LocalDensity.current) { 96.dp.toPx() }
    var addDialog by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var renameStep by remember { mutableStateOf<BuildStep?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.imports_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.imports_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.stepMessage?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        state.buildSteps.forEachIndexed { index, step ->
            val dragging = dragId == step.id
            val scale by animateFloatAsState(
                targetValue = if (dragging) 1.03f else 1f,
                label = "cardScale",
            )
            Card(
                elevation = CardDefaults.cardElevation(
                    defaultElevation = if (dragging) 8.dp else 1.dp,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .offset { IntOffset(0, if (dragging) dragOffset.roundToInt() else 0) }
                    .pointerInput(step.id, state.buildSteps) {
                        if (!step.movable) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragId = step.id
                                dragOffset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.y
                            },
                            onDragEnd = {
                                val shift = (dragOffset / itemHeightPx).roundToInt()
                                if (shift != 0) {
                                    onMoveStep(
                                        index,
                                        (index + shift).coerceIn(0, state.buildSteps.lastIndex),
                                    )
                                }
                                dragId = null
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                dragId = null
                                dragOffset = 0f
                            },
                        )
                    },
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = step.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (step.isCompile) {
                            Text(
                                text = stringResource(R.string.step_compile_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else if (step.isAk3) {
                            Text(
                                text = stringResource(R.string.step_fixed),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            if (step.kind == "sukisu") {
                                Text(
                                    text = stringResource(R.string.step_builtin),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        pendingStepId = step.id
                                        picker.launch(arrayOf("*/*"))
                                    },
                                ) {
                                    Text(stringResource(R.string.step_import))
                                }
                            }
                            if (step.renamable) {
                                TextButton(
                                    onClick = {
                                        renameText = step.label
                                        renameStep = step
                                    },
                                ) {
                                    Text(stringResource(R.string.step_rename))
                                }
                            }
                        }
                        if (step.removable) {
                            TextButton(onClick = { onRemoveStep(step.id) }) {
                                Text(stringResource(R.string.step_remove))
                            }
                        }
                    }
                    val info = when {
                        step.isCompile -> stringResource(R.string.step_compile_hint)
                        step.isAk3 -> if (state.skipAk3) {
                            stringResource(R.string.step_ak3_plain_hint)
                        } else {
                            stringResource(R.string.step_ak3_hint)
                        }
                        step.kind == "sukisu" -> stringResource(R.string.step_sukisu_builtin_hint)
                        step.scriptPath != null -> File(step.scriptPath).name
                        else -> stringResource(R.string.step_not_imported)
                    }
                    Text(
                        text = info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { addDialog = true }) {
                Text(stringResource(R.string.step_add_card))
            }
            TextButton(onClick = { onAddStep("susfs") }) {
                Text(stringResource(R.string.step_add_susfs))
            }
            TextButton(onClick = { saveDialog = true }) {
                Text(stringResource(R.string.preset_save))
            }
        }

        if (state.buildPresets.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.preset_list_title),
                style = MaterialTheme.typography.titleSmall,
            )
            state.buildPresets.forEach { preset ->
                val inUse = preset.id == state.selectedPresetId
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(preset.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = stringResource(R.string.preset_card_count, preset.steps.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (inUse) {
                            Text(
                                text = stringResource(R.string.preset_in_use),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(onClick = { onApplyPreset(preset.id) }) {
                            Text(stringResource(R.string.preset_apply))
                        }
                        TextButton(onClick = { onDeletePreset(preset.id) }) {
                            Text(stringResource(R.string.preset_delete))
                        }
                    }
                }
            }
        }
    }

    if (addDialog) {
        AlertDialog(
            onDismissRequest = { addDialog = false },
            title = { Text(stringResource(R.string.step_add_card_title)) },
            text = {
                Column {
                    listOf(
                        "sukisu" to R.string.step_kind_sukisu,
                        "susfs" to R.string.step_kind_susfs,
                        "kpm" to R.string.step_kind_kpm,
                        "custom" to R.string.step_kind_custom,
                        "ak3" to R.string.step_ak3_label,
                    ).forEach { (kind, labelRes) ->
                        TextButton(
                            onClick = {
                                onAddStep(kind)
                                addDialog = false
                            },
                        ) {
                            Text(stringResource(labelRes))
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }

    val renameTarget = renameStep
    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameStep = null },
            title = { Text(stringResource(R.string.step_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameStep(renameTarget.id, renameText)
                        renameStep = null
                    },
                    enabled = renameText.isNotBlank(),
                ) {
                    Text(stringResource(R.string.step_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameStep = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (saveDialog) {
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text(stringResource(R.string.preset_save_title)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.preset_name)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePreset(presetName)
                        presetName = ""
                        saveDialog = false
                    },
                    enabled = presetName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.preset_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
