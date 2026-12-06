package com.lockly.app.monitoring

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MonitorStartError {
    START_DENIED,
    UNKNOWN,
}

/**
 * Observable state of the protection service for the UI. In-process only; if the process dies,
 * the dashboard restarts the service from the foreground.
 */
object MonitorRuntime {
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _lastStartError = MutableStateFlow<MonitorStartError?>(null)
    val lastStartError: StateFlow<MonitorStartError?> = _lastStartError.asStateFlow()

    fun onServiceStarted() {
        _running.value = true
        _lastStartError.value = null
    }

    fun onServiceStopped() {
        _running.value = false
    }

    fun onStartFailed(error: MonitorStartError) {
        _running.value = false
        _lastStartError.value = error
    }

    fun clearStartError() {
        _lastStartError.value = null
    }
}

/** Set by LockActivity while it is visible so the service doesn't re-launch it in a loop. */
object LockScreenState {
    @Volatile
    var visiblePackage: String? = null
        private set

    fun onShown(packageName: String) {
        visiblePackage = packageName
    }

    fun onHidden() {
        visiblePackage = null
    }
}
