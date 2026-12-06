package com.lockly.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lockly.app.LocklyApplication
import com.lockly.app.domain.model.LockSettings
import com.lockly.app.monitoring.MonitorRuntime
import com.lockly.app.monitoring.MonitorStartError
import com.lockly.app.security.EnableProtectionResult
import com.lockly.app.system.AccessSnapshot
import com.lockly.app.ui.locklyViewModelFactory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: LockSettings = LockSettings.Default,
    val access: AccessSnapshot = AccessSnapshot(),
    val serviceRunning: Boolean = false,
    val startError: MonitorStartError? = null,
) {
    val switchEnabled: Boolean get() = settings.protectionEnabled || access.canActivate
}

sealed interface SettingsEvent {
    data object MissingRequiredAccess : SettingsEvent
    data object ProtectionStarted : SettingsEvent
    data object ProtectionStopped : SettingsEvent
}

class SettingsViewModel(
    application: LocklyApplication,
) : ViewModel() {
    private val container = application.container

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        container.lockRepository.settings,
        container.accessRepository.access,
        MonitorRuntime.running,
        MonitorRuntime.lastStartError,
    ) { settings, access, running, error ->
        SettingsUiState(settings, access, running, error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun refresh() {
        container.accessRepository.refresh()
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                when (container.protectionController.enableProtection()) {
                    EnableProtectionResult.ENABLED -> _events.emit(SettingsEvent.ProtectionStarted)
                    EnableProtectionResult.MISSING_ACCESS -> {
                        container.accessRepository.refresh()
                        _events.emit(SettingsEvent.MissingRequiredAccess)
                    }
                }
            } else {
                container.protectionController.disableProtection()
                _events.emit(SettingsEvent.ProtectionStopped)
            }
        }
    }

    fun setRelockTimeout(seconds: Long) {
        viewModelScope.launch {
            container.lockRepository.setRelockTimeout(seconds)
        }
    }

    companion object {
        val Factory = locklyViewModelFactory { SettingsViewModel(it) }
    }
}
