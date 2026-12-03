package com.example.kbuilder.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kbuilder.R
import com.example.kbuilder.core.PermissionsHelper
import com.example.kbuilder.ui.pages.CompilePage
import com.example.kbuilder.ui.pages.HomePage
import com.example.kbuilder.ui.pages.SettingsPage
import com.example.kbuilder.ui.pages.TasksPage

private enum class AppTab { HOME, COMPILE, TASKS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val needsNotification = PermissionsHelper.needsNotificationPermission(
        androidx.compose.ui.platform.LocalContext.current,
    )

    var tab by remember { mutableStateOf(AppTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    val grantNotification: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) { viewModel.refresh() }

    if (state.showGuide) {
        GuideDialog(
            rootMethod = state.device?.rootMethod,
            onDismiss = viewModel::dismissGuide,
            onGrant = {
                grantNotification()
                viewModel.dismissGuide()
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (showSettings) {
                            stringResource(R.string.settings)
                        } else {
                            stringResource(R.string.app_name)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { showSettings = !showSettings },
                    ) {
                        Icon(
                            imageVector = if (showSettings) {
                                Icons.Filled.ArrowBack
                            } else {
                                Icons.Filled.Settings
                            },
                            contentDescription = stringResource(R.string.settings),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (!showSettings) {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == AppTab.HOME,
                        onClick = { tab = AppTab.HOME },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_home)) },
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.COMPILE,
                        onClick = { tab = AppTab.COMPILE },
                        icon = { Icon(Icons.Filled.Build, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_compile)) },
                    )
                    NavigationBarItem(
                        selected = tab == AppTab.TASKS,
                        onClick = { tab = AppTab.TASKS },
                        icon = { Icon(Icons.Filled.List, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_tasks)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) {
            when {
                showSettings -> SettingsPage(
                    currentLanguage = state.language,
                    onSelectLanguage = viewModel::setLanguage,
                )

                tab == AppTab.HOME -> HomePage(
                    state = state,
                    needsNotification = needsNotification,
                    onGrantNotification = grantNotification,
                    onRequestBattery = viewModel::requestBatteryOptimization,
                    onAutoStart = viewModel::openAutoStartSettings,
                )

                tab == AppTab.COMPILE -> CompilePage(
                    state = state,
                    onSelectDistro = viewModel::selectDistro,
                    onInstall = viewModel::installContainer,
                )

                else -> TasksPage()
            }
        }
    }
}

@Composable
private fun GuideDialog(
    rootMethod: String?,
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.guide_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.guide_intro))
                Text(stringResource(R.string.guide_notification))
                Text(stringResource(R.string.guide_battery))
                Text(stringResource(R.string.guide_autostart))
                Text(
                    text = if (rootMethod != null) {
                        stringResource(R.string.guide_root_found, rootMethod)
                    } else {
                        stringResource(R.string.guide_root_missing)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onGrant) { Text(stringResource(R.string.guide_grant)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.skip)) }
        },
    )
}
