package com.lockly.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lockly.app.LocklyApplication
import com.lockly.app.data.model.InstalledApp
import com.lockly.app.domain.model.LockSettings
import com.lockly.app.monitoring.MonitorRuntime
import com.lockly.app.monitoring.MonitorStartError
import com.lockly.app.security.EnableProtectionResult
import com.lockly.app.system.AccessSnapshot
import com.lockly.app.ui.locklyViewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProtectionStatus {
    ACTIVE,
    SETUP_REQUIRED,
    OFF,
    DEGRADED,
    STARTING,
    SERVICE_ERROR,
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val settings: LockSettings = LockSettings.Default,
    val access: AccessSnapshot = AccessSnapshot(),
    val serviceRunning: Boolean = false,
    val startError: MonitorStartError? = null,
    val installedApps: List<InstalledApp> = emptyList(),
    val protectedApps: List<InstalledApp> = emptyList(),
) {
    val protectedCount: Int get() = protectedApps.size

    val status: ProtectionStatus
        get() = when {
            startError != null && settings.protectionEnabled -> ProtectionStatus.SERVICE_ERROR
            !settings.protectionEnabled && !access.canActivate -> ProtectionStatus.SETUP_REQUIRED
            !settings.protectionEnabled -> ProtectionStatus.OFF
            !access.canActivate -> ProtectionStatus.DEGRADED
            !serviceRunning -> ProtectionStatus.STARTING
            else -> ProtectionStatus.ACTIVE
        }

    val isActive: Boolean get() = status == ProtectionStatus.ACTIVE
}

sealed interface DashboardEvent {
    data object MissingRequiredAccess : DashboardEvent
    data object ProtectionStarted : DashboardEvent
}

class DashboardViewModel(
    application: LocklyApplication,
) : ViewModel() {
    private val container = application.container

    private val installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val appsLoading = MutableStateFlow(true)
    private var appsJob: Job? = null

    private val _events = MutableSharedFlow<DashboardEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<DashboardEvent> = _events.asSharedFlow()

    private data class CoreState(
        val settings: LockSettings,
        val access: AccessSnapshot,
        val running: Boolean,
        val error: MonitorStartError?,
    )

    private val coreState = combine(
        container.lockRepository.settings,
        container.accessRepository.access,
        MonitorRuntime.running,
        MonitorRuntime.lastStartError,
    ) { settings, access, running, error ->
        CoreState(settings, access, running, error)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        coreState,
        installedApps,
        appsLoading,
    ) { core, apps, loading ->
        val protected = apps.filter { it.packageName in core.settings.lockedPackages }
        DashboardUiState(
            isLoading = loading && apps.isEmpty(),
            settings = core.settings,
            access = core.access,
            serviceRunning = core.running,
            startError = core.error,
            installedApps = apps,
            protectedApps = protected,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    init {
        refreshApps(force = false)
    }

    fun refresh() {
        container.accessRepository.refresh()
        refreshApps(force = false)
    }

    fun refreshApps(force: Boolean) {
        if (appsJob?.isActive == true) return
        appsJob = viewModelScope.launch {
            appsLoading.value = true
            val apps = runCatching {
                container.installedAppsRepository.loadApps(force = force)
            }.getOrElse { emptyList() }
            installedApps.value = apps
            appsLoading.value = false
        }
    }

    fun activateProtection() {
        viewModelScope.launch {
            when (container.protectionController.enableProtection()) {
                EnableProtectionResult.ENABLED -> {
                    container.accessRepository.refresh()
                    _events.emit(DashboardEvent.ProtectionStarted)
                }

                EnableProtectionResult.MISSING_ACCESS -> {
                    container.accessRepository.refresh()
                    _events.emit(DashboardEvent.MissingRequiredAccess)
                }
            }
        }
    }

    companion object {
        val Factory = locklyViewModelFactory { DashboardViewModel(it) }
    }
}
