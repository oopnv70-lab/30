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
import com.example.kbuilder.core.OnePlusKernels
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
    onSelectSourceProvider: (String) -> Unit,
    onSelectOnePlusKernel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showCustomMirrorDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showAospDialog by remember { mutableStateOf(false) }
    var showOnePlusDialog by remember { mutableStateOf(false) }
    var aospQuery by remember { mutableStateOf("") }
    var aospSelected by remember { mutableStateOf(state.toolchainBranch) }
    var opQuery by remember { mutableStateOf("") }
    var opSelected by remember { mutableStateOf<String?>(state.onePlusKernelId) }
    var opStep by remember { mutableStateOf(1) }
    var opModel by remember { mutableStateOf<String?>(null) }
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
                    text = stringResource(R.string.source_provider),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { showAospDialog = true },
                    enabled = !state.downloading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("${stringResource(R.string.source_aosp)} · ${state.toolchainBranch.label}")
                }
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { showOnePlusDialog = true },
                    enabled = !state.downloading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val picked = OnePlusKernels.find(state.onePlusKernelId)?.model
                    Text(
                        "${stringResource(R.string.source_oneplus)} · " +
                            (picked ?: stringResource(R.string.not_selected)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            Toast.makeText(context, R.string.not_supported_yet, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.source_xiaomi))
                    }
                    TextButton(
                        onClick = {
                            Toast.makeText(context, R.string.not_supported_yet, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.source_redmi))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.sourceProvider == "oneplus") {
                        stringResource(R.string.oneplus_source_note)
                    } else {
                        stringResource(R.string.aosp_source_note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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

    if (showAospDialog) {
        val branches = KernelBranch.entries.filter {
            aospQuery.isBlank() || it.label.contains(aospQuery.trim(), ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { showAospDialog = false },
            title = { Text(stringResource(R.string.aosp_branch_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = aospQuery,
                        onValueChange = { aospQuery = it },
                        label = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        branches.forEach { branch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { aospSelected = branch }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = aospSelected == branch,
                                    onClick = { aospSelected = branch },
                                )
                                Text(branch.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSelectBranch(aospSelected)
                        onSelectSourceProvider("aosp")
                        showAospDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAospDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showOnePlusDialog) {
        val groups = OnePlusKernels.grouped()
        val filtered = groups.filter { (model, versions) ->
            opQuery.isBlank() ||
                model.contains(opQuery.trim(), ignoreCase = true) ||
                versions.any {
                    it.soc.contains(opQuery.trim(), ignoreCase = true) ||
                        it.android.contains(opQuery.trim(), ignoreCase = true) ||
                        it.branch.contains(opQuery.trim(), ignoreCase = true)
                }
        }
        val selectedVersions = groups.firstOrNull { it.first == opModel }?.second ?: emptyList()
        fun closeOnePlusDialog() {
            showOnePlusDialog = false
            opStep = 1
        }
        AlertDialog(
            onDismissRequest = { closeOnePlusDialog() },
            title = {
                Text(
                    if (opStep == 1) stringResource(R.string.oneplus_source_title)
                    else (opModel ?: stringResource(R.string.oneplus_source_title)),
                )
            },
            text = {
                Column {
                    if (opStep == 1) {
                        OutlinedTextField(
                            value = opQuery,
                            onValueChange = { opQuery = it },
                            label = { Text(stringResource(R.string.search_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            filtered.forEach { (model, versions) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            opModel = model
                                            opSelected = versions.firstOrNull()?.id
                                            opStep = 2
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = opModel == model,
                                        onClick = {
                                            opModel = model
                                            opSelected = versions.firstOrNull()?.id
                                            opStep = 2
                                        },
                                    )
                                    Column {
                                        Text(model, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = versions.joinToString(" / ") { it.android } +
                                                " · " + versions.first().soc,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            selectedVersions.forEach { kernel ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { opSelected = kernel.id }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = opSelected == kernel.id,
                                        onClick = { opSelected = kernel.id },
                                    )
                                    Column {
                                        Text(kernel.android, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "${kernel.soc} · ${kernel.branch}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.oneplus_license_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (opStep == 1) {
                            if (opModel != null) opStep = 2
                        } else {
                            opSelected?.let {
                                onSelectOnePlusKernel(it)
                                onSelectSourceProvider("oneplus")
                            }
                            closeOnePlusDialog()
                        }
                    },
                    enabled = if (opStep == 1) opModel != null else opSelected != null,
                ) {
                    Text(
                        if (opStep == 1) stringResource(R.string.next_step)
                        else stringResource(R.string.save),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (opStep == 2) opStep = 1 else closeOnePlusDialog()
                }) {
                    Text(
                        if (opStep == 2) stringResource(R.string.previous_step)
                        else stringResource(R.string.cancel),
                    )
                }
            },
        )
    }

}
