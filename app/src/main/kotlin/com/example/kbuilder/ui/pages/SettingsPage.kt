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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.kbuilder.R
import com.example.kbuilder.core.KernelBranch
import com.example.kbuilder.ui.HomeUiState
import com.example.kbuilder.ui.components.ContainerCard

private data class LanguageOption(val tag: String, val labelRes: Int)

private val languageOptions = listOf(
    LanguageOption("zh", R.string.language_zh),
    LanguageOption("en", R.string.language_en),
    LanguageOption("fr", R.string.language_fr),
)

@Composable
fun SettingsPage(
    state: HomeUiState,
    onSelectLanguage: (String) -> Unit,
    onSelectDistro: (String) -> Unit,
    onInstallContainer: () -> Unit,
    onTestContainer: () -> Unit,
    onSaveCustom: (String, String, String) -> Unit,
    onInstallToolchain: (List<KernelBranch>) -> Unit,
    onCancelToolchain: () -> Unit,
    onUninstallToolchain: (KernelBranch) -> Unit,
    onAddSourceGroup: (String) -> Unit,
    onSetProgressStyle: (String, String) -> Unit,
    onToggleStripTestTaskUx: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showInstallDialog by remember { mutableStateOf(false) }
    var selectedBranches by remember { mutableStateOf<Set<KernelBranch>>(emptySet()) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }
    var customSha by remember { mutableStateOf("") }
    var showGroupDialog by remember { mutableStateOf(false) }
    var showProgressDialog by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = { showProgressDialog = true }) {
            Text(stringResource(R.string.progress_style))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.language),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                languageOptions.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectLanguage(option.tag) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = state.language == option.tag,
                            onClick = { onSelectLanguage(option.tag) },
                        )
                        Text(
                            text = stringResource(option.labelRes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        ContainerCard(
            state = state,
            onSelectDistro = onSelectDistro,
            onInstall = onInstallContainer,
            onTest = onTestContainer,
            onCustom = { showCustomDialog = true },
        )

        ToolchainCard(
            state = state,
            onOpenDialog = {
                // 允许重选已安装分支：新版本的包清单可能新增依赖，重装用于补装
                selectedBranches = KernelBranch.entries.toSet()
                showInstallDialog = true
            },
            onCancel = onCancelToolchain,
            onUninstall = onUninstallToolchain,
        )

        TextButton(onClick = { showGroupDialog = true }) {
            Text(stringResource(R.string.add_source_group))
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.repo_home) + "\nhttps://github.com/oopnv70-lab/30",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable {
                uriHandler.openUri("https://github.com/oopnv70-lab/30")
            },
        )
    }

    if (showProgressDialog) {
        AlertDialog(
            onDismissRequest = { showProgressDialog = false },
            title = { Text(stringResource(R.string.progress_style)) },
            text = {
                Column {
                    listOf(
                        "download_source" to R.string.progress_download_source,
                        "install_deps" to R.string.progress_install_deps,
                        "compile" to R.string.progress_compile,
                        "download_linux" to R.string.progress_download_linux,
                        "download_container" to R.string.progress_download_container,
                    ).forEach { (key, labelRes) ->
                        val current = state.progressStyles[key] ?: "anim"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onSetProgressStyle(key, "anim") }) {
                                Text(
                                    text = stringResource(R.string.progress_anim),
                                    color = if (current == "anim") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            TextButton(onClick = { onSetProgressStyle(key, "bar") }) {
                                Text(
                                    text = stringResource(R.string.progress_bar),
                                    color = if (current == "bar") {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProgressDialog = false }) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(stringResource(R.string.custom_image)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.custom_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(stringResource(R.string.custom_name)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = { customUrl = it },
                        label = { Text(stringResource(R.string.custom_url)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = customSha,
                        onValueChange = { customSha = it },
                        label = { Text(stringResource(R.string.custom_sha)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = customUrl.startsWith("http") &&
                        (customSha.length == 64 || customSha.length == 128),
                    onClick = {
                        onSaveCustom(customName, customUrl.trim(), customSha.trim())
                        showCustomDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showGroupDialog) {
        AlertDialog(
            onDismissRequest = { showGroupDialog = false },
            title = { Text(stringResource(R.string.add_source_group)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.source_group_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text(stringResource(R.string.source_group_name)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = groupName.isNotBlank(),
                    onClick = {
                        onAddSourceGroup(groupName)
                        groupName = ""
                        showGroupDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGroupDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showInstallDialog) {
        InstallToolchainDialog(
            installed = state.installedBranches,
            selected = selectedBranches,
            onToggle = { branch ->
                selectedBranches = if (branch in selectedBranches) {
                    selectedBranches - branch
                } else {
                    selectedBranches + branch
                }
            },
            onSelectAll = { selectedBranches = KernelBranch.entries.toSet() },
            onClear = { selectedBranches = emptySet() },
            onConfirm = {
                onInstallToolchain(selectedBranches.toList())
                showInstallDialog = false
            },
            onDismiss = { showInstallDialog = false },
        )
    }
}

private fun formatDuration(seconds: Int): String = when {
    seconds <= 0 -> "—"
    seconds < 60 -> "${seconds}s"
    else -> "${seconds / 60}m ${seconds % 60}s"
}

@Composable
private fun ToolchainCard(
    state: HomeUiState,
    onOpenDialog: () -> Unit,
    onCancel: () -> Unit,
    onUninstall: (KernelBranch) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.toolchain_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.toolchain_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (state.installedBranches.isEmpty()) {
                Text(
                    text = stringResource(R.string.toolchain_not_installed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.installedBranches.sorted().forEach { id ->
                    val branch = KernelBranch.entries.firstOrNull { it.id == id }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = branch?.label ?: id,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { branch?.let(onUninstall) },
                            enabled = !state.toolchainInstalling && branch != null,
                        ) {
                            Text(stringResource(R.string.toolchain_uninstall))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (state.toolchainInstalling) {
                if (state.progressStyles["install_deps"] == "bar") {
                    LinearProgressIndicator(
                        progress = {
                            if (state.toolchainTotal > 0) {
                                state.toolchainDone.toFloat() / state.toolchainTotal
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.progress_done,
                        state.toolchainDone,
                        state.toolchainTotal,
                    ) + " · " + stringResource(
                        R.string.eta_remaining,
                        formatDuration(state.toolchainEtaSeconds),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onCancel) {
                    Text(stringResource(R.string.cancel_install))
                }
            } else {
                Button(onClick = onOpenDialog) {
                    Text(stringResource(R.string.toolchain_install))
                }
            }

            if (state.toolchainLog.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(state.toolchainLog))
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
                            text = state.toolchainLog,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.compat_options),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.strip_test_task_ux),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(R.string.strip_test_task_ux_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.stripTestTaskUxExport,
                            onCheckedChange = onToggleStripTestTaskUx,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstallToolchainDialog(
    installed: Set<String>,
    selected: Set<KernelBranch>,
    onToggle: (KernelBranch) -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.install_tools_dialog_title)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onSelectAll) { Text(stringResource(R.string.select_all)) }
                    TextButton(onClick = onClear) { Text(stringResource(R.string.clear_selection)) }
                }
                Column(
                    modifier = Modifier
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    KernelBranch.entries.forEach { branch ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(branch) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = branch in selected,
                                onCheckedChange = { onToggle(branch) },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = branch.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (branch.usesLlvm) {
                                        if (branch.needsPahole) "LLVM · BTF" else "LLVM"
                                    } else {
                                        "GCC"
                                    } + if (branch.id in installed) {
                                        " · " + stringResource(R.string.toolchain_installed)
                                    } else {
                                        ""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.space_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = selected.isNotEmpty(),
            ) {
                Text(stringResource(R.string.install_selected))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
