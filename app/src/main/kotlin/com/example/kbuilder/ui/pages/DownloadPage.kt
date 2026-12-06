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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.example.kbuilder.core.DownloadMode
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.core.KernelFamily
import com.example.kbuilder.core.KernelSources
import com.example.kbuilder.core.Toolchains
import com.example.kbuilder.ui.HomeUiState

@Composable
private fun familyLabel(family: KernelFamily): String = stringResource(
    when (family) {
        KernelFamily.FAMILY_5 -> R.string.family_5x
        KernelFamily.FAMILY_6 -> R.string.family_6x
    },
)

@Composable
fun DownloadPage(
    state: HomeUiState,
    onSelectMirror: (String) -> Unit,
    onSelectBranch: (KernelBranch) -> Unit,
    onSelectFamily: (KernelFamily) -> Unit,
    onSelectMode: (DownloadMode) -> Unit,
    onDownload: () -> Unit,
    onTestMirrors: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveCustomMirror: (String, String, String, String) -> Unit,
    onScanTags: () -> Unit,
    onSelectTag: (String?) -> Unit,
    onDeleteBranch: (KernelBranch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showCustomMirrorDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var pendingDeleteBranch by remember { mutableStateOf<KernelBranch?>(null) }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customBranch by remember { mutableStateOf("") }
    var customType by remember { mutableStateOf("git") }
    var customGroup by remember { mutableStateOf("custom") }

    LaunchedEffect(showCustomMirrorDialog) {
        if (showCustomMirrorDialog) {
            customName = state.customMirrorName.orEmpty()
            customUrl = state.customMirrorUrl.orEmpty()
            customBranch = state.customMirrorBranch.orEmpty()
            customType = state.customMirrorType
        }
    }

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
                    text = stringResource(R.string.source),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.source_mirror)} · ${state.toolchainBranch.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                KernelFamily.entries.forEach { family ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.downloading) { onSelectFamily(family) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.downloadFamily == family,
                            onClick = { onSelectFamily(family) },
                            enabled = !state.downloading,
                        )
                        Text(
                            text = familyLabel(family),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Toolchains.branchesOf(state.downloadFamily).forEach { branch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.downloading) { onSelectBranch(branch) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.toolchainBranch == branch,
                            onClick = { onSelectBranch(branch) },
                            enabled = !state.downloading,
                        )
                        Text(
                            text = branch.label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.readyTargets.contains("aosp:${branch.id}")) {
                            TextButton(
                                onClick = { pendingDeleteBranch = branch },
                                enabled = !state.downloading && !state.building,
                            ) {
                                Text(stringResource(R.string.delete_source))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.source_mirror),
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(4.dp))

                KernelSources.mirrors.forEach { mirror ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.downloading) { onSelectMirror(mirror.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.mirrorId == mirror.id,
                            onClick = { onSelectMirror(mirror.id) },
                            enabled = !state.downloading,
                        )
                        Column {
                            Text(mirror.name, style = MaterialTheme.typography.bodyMedium)
                            val speed = state.mirrorLatency[mirror.id]?.let { "$it ms" }
                                ?: state.mirrorFailures[mirror.id]?.let { "不可用" }
                            Text(
                                text = listOfNotNull(mirror.note, speed).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !state.downloading) { onSelectMirror("custom") }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = state.mirrorId == "custom",
                        onClick = { onSelectMirror("custom") },
                        enabled = !state.downloading,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mirror_custom),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = state.customMirrorUrl ?: stringResource(R.string.custom_source_not_set),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = { showCustomMirrorDialog = true },
                        enabled = !state.downloading,
                    ) {
                        Text(stringResource(R.string.custom_mirror_edit))
                    }
                }

                TextButton(
                    onClick = onTestMirrors,
                    enabled = !state.testingMirrors && !state.downloading,
                ) {
                    Text(
                        stringResource(
                            if (state.testingMirrors) R.string.speed_testing else R.string.speed_test,
                        ),
                    )
                }

                Spacer(Modifier.height(8.dp))
                DownloadMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !state.downloading) { onSelectMode(mode) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.downloadMode == mode,
                            onClick = { onSelectMode(mode) },
                            enabled = !state.downloading,
                        )
                        Text(
                            text = stringResource(
                                if (mode == DownloadMode.FAST) R.string.mode_fast else R.string.mode_standard,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.mode_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            showTagDialog = true
                            if (state.availableTags.isEmpty()) onScanTags()
                        },
                        enabled = state.mirrorId == "official" && !state.scanningTags && !state.downloading,
                    ) {
                        Text(
                            if (state.scanningTags) {
                                stringResource(R.string.tags_scanning)
                            } else {
                                stringResource(R.string.scan_tags)
                            },
                        )
                    }
                    state.selectedTag?.let { tag ->
                        Text(
                            text = "${stringResource(R.string.tag_selected)}: $tag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Text(
                    text = stringResource(
                        if (state.kernelDownloaded) R.string.kernel_ready else R.string.not_selected,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onDownload, enabled = !state.downloading) {
                        Text(
                            stringResource(
                                if (state.downloading) R.string.downloading else R.string.download_kernel,
                            ),
                        )
                    }
                    if (state.downloading) {
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onCancelDownload) {
                            Text(stringResource(R.string.stop_download))
                        }
                    }
                }

                if (state.downloading) {
                    Spacer(Modifier.height(6.dp))
                    val useBar = state.progressStyles["download_source"] == "bar" ||
                        state.progressStyles["download_linux"] == "bar"
                    if (useBar) {
                        // 从下载日志里取最后一个百分比（aria2/curl 输出），没有则从 0 开始
                        val pct = Regex("""(\d+)%""").findAll(state.downloadLog)
                            .lastOrNull()?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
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
                }


                if (state.downloadLog.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(state.downloadLog))
                                Toast.makeText(context, R.string.toast_copied, Toast.LENGTH_SHORT).show()
                            },
                        ) {
                            Text(stringResource(R.string.copy_log))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                text = state.downloadLog,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.verticalScroll(rememberScrollState()),
                            )
                        }
                    }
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

    if (showCustomMirrorDialog) {
        AlertDialog(
            onDismissRequest = { showCustomMirrorDialog = false },
            title = { Text(stringResource(R.string.mirror_custom)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.custom_source_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(stringResource(R.string.custom_source_name)) },
                        singleLine = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = customType == "git",
                            onClick = { customType = "git" },
                        )
                        Text(
                            text = stringResource(R.string.source_type_git),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.width(12.dp))
                        RadioButton(
                            selected = customType == "archive",
                            onClick = { customType = "archive" },
                        )
                        Text(
                            text = stringResource(R.string.source_type_archive),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text(stringResource(R.string.custom_source_url)) },
                        singleLine = true,
                    )
                    if (customType == "git") {
                        OutlinedTextField(
                            value = customBranch,
                            onValueChange = { customBranch = it },
                            label = { Text(stringResource(R.string.custom_source_branch)) },
                            singleLine = true,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = customUrl.startsWith("http"),
                    onClick = {
                        onSaveCustomMirror(customUrl, customBranch, customType, customName)
                        showCustomMirrorDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomMirrorDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showTagDialog) {
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(stringResource(R.string.tags_title)) },
            text = {
                Column {
                    if (state.scanningTags) {
                        Text(stringResource(R.string.tags_scanning))
                    } else if (state.availableTags.isEmpty()) {
                        Text(stringResource(R.string.tags_empty))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = state.selectedTag == null,
                            onClick = { onSelectTag(null) },
                        )
                        Text(stringResource(R.string.tag_none))
                    }
                    state.availableTags.forEach { tag ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = state.selectedTag == tag,
                                onClick = { onSelectTag(tag) },
                            )
                            Text(tag, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }

    val deleteTarget = pendingDeleteBranch
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteBranch = null },
            title = { Text(stringResource(R.string.delete_source_title)) },
            text = { Text(stringResource(R.string.delete_source_message, deleteTarget.label)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBranch(deleteTarget)
                        pendingDeleteBranch = null
                    },
                ) {
                    Text(stringResource(R.string.delete_source))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBranch = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

}
