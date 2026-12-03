package com.example.kbuilder.ui

import android.app.Application
import android.content.Context
import android.os.StatFs
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kbuilder.KbuilderApplication.Companion.KEY_LANGUAGE
import com.example.kbuilder.KbuilderApplication.Companion.PREFS
import com.example.kbuilder.core.ContainerInstaller
import com.example.kbuilder.core.ContainerManager
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.DeviceProbe
import com.example.kbuilder.core.DeviceSnapshot
import com.example.kbuilder.core.Distro
import com.example.kbuilder.core.Distros
import com.example.kbuilder.core.PermissionsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val device: DeviceSnapshot? = null,
    val containerState: ContainerState = ContainerState.NOT_INSTALLED,
    val installedDistroId: String? = null,
    val selectedDistro: Distro = Distros.default,
    val installing: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
    val batteryIgnoring: Boolean = false,
    val showGuide: Boolean = false,
    val language: String = "zh",
    val availableStorageBytes: Long = 0,
    val storageEnough: Boolean = true,
    val loading: Boolean = true,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val REQUIRED_STORAGE_BYTES = 20L * 1024L * 1024L * 1024L
    }

    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            val rootMethod = DeviceProbe.detectRoot()
            val device = DeviceProbe.snapshot().copy(
                hasRoot = rootMethod != null,
                rootMethod = rootMethod,
            )
            val containerState = ContainerManager.state(getApplication())
            val installedId = ContainerManager.installedDistroId(getApplication())
            val availableStorage = StatFs(getApplication<Application>().filesDir.absolutePath).availableBytes
            val storageEnough = availableStorage >= REQUIRED_STORAGE_BYTES

            _state.update {
                it.copy(
                    device = device,
                    containerState = containerState,
                    installedDistroId = installedId,
                    selectedDistro = installedId?.let(Distros::find) ?: it.selectedDistro,
                    batteryIgnoring = PermissionsHelper.isIgnoringBatteryOptimizations(getApplication()),
                    showGuide = !prefs.getBoolean("guide_dismissed", false),
                    language = prefs.getString(KEY_LANGUAGE, "zh") ?: "zh",
                    availableStorageBytes = availableStorage,
                    storageEnough = storageEnough,
                    loading = false,
                )
            }
        }
    }

    fun selectDistro(id: String) {
        _state.update { it.copy(selectedDistro = Distros.find(id)) }
    }

    fun dismissGuide() {
        prefs.edit().putBoolean("guide_dismissed", true).apply()
        _state.update { it.copy(showGuide = false) }
    }

    fun setLanguage(tag: String) {
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        _state.update { it.copy(language = tag) }
    }

    fun requestBatteryOptimization(): Boolean =
        PermissionsHelper.requestIgnoreBatteryOptimizations(getApplication())

    fun openAutoStartSettings(): Boolean =
        PermissionsHelper.openAutoStartSettings(getApplication())

    fun installContainer() {
        if (_state.value.installing) return
        val distro = _state.value.selectedDistro
        viewModelScope.launch {
            _state.update { it.copy(installing = true, progress = 0f, message = "准备中") }
            val result = ContainerInstaller(getApplication()).install(distro) { fraction, text ->
                _state.update { it.copy(progress = fraction, message = text) }
            }
            result.fold(
                onSuccess = {
                    _state.update { it.copy(message = "${distro.displayName} 已就绪") }
                    refresh()
                },
                onFailure = { error ->
                    _state.update { it.copy(message = "失败：${error.message}") }
                },
            )
            _state.update { it.copy(installing = false, progress = 0f) }
        }
    }
}
