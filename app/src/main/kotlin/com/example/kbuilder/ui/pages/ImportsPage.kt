package com.example.kbuilder.ui.pages

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.kbuilder.R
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
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (dragging) 1f else 0f)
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
                                text = stringResource(R.string.step_fixed),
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
                            if (step.removable) {
                                TextButton(onClick = { onRemoveStep(step.id) }) {
                                    Text(stringResource(R.string.step_remove))
                                }
                            }
                        }
                    }
                    val info = when {
                        step.isCompile -> stringResource(R.string.step_compile_hint)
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

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onAddStep("susfs") }) {
                Text(stringResource(R.string.step_add_susfs))
            }
            Button(onClick = { onAddStep("kpm") }) {
                Text(stringResource(R.string.step_add_kpm))
            }
            Button(onClick = { onAddStep("custom") }) {
                Text(stringResource(R.string.step_add_custom))
            }
        }
    }
}
