package com.example.kbuilder.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kbuilder.core.ContainerInstaller
import com.example.kbuilder.core.ContainerManager
import com.example.kbuilder.core.ContainerState
import com.example.kbuilder.core.DeviceProbe
import com.example.kbuilder.core.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val device: DeviceSnapshot? = null,
    val containerState: ContainerState = ContainerState.NOT_INSTALLED,
    val loading: Boolean = true,
    val installing: Boolean = false,
    val progress: Float = 0f,
    val message: String = "",
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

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
            _state.update {
                it.copy(device = device, containerState = containerState, loading = false)
            }
        }
    }

    fun installContainer() {
        if (_state.value.installing) return
        viewModelScope.launch {
            _state.update { it.copy(installing = true, progress = 0f, message = "准备中") }
            val result = ContainerInstaller(getApplication()).install { fraction, text ->
                _state.update { it.copy(progress = fraction, message = text) }
            }
            result.fold(
                onSuccess = {
                    _state.update { it.copy(message = "容器已就绪") }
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
