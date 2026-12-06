package com.lockly.app.security

import android.content.Context
import com.lockly.app.data.preferences.LockRepository
import com.lockly.app.monitoring.AppMonitorService
import com.lockly.app.monitoring.MonitorRuntime
import com.lockly.app.system.AccessRepository

enum class EnableProtectionResult {
    ENABLED,
    MISSING_ACCESS,
}

/**
 * Coordinates the persisted switch, the process-wide authorization gate, and the foreground
 * service. Kept out of the ViewModels so dashboard and settings share exactly one policy.
 */
class ProtectionController(
    private val context: Context,
    private val lockRepository: LockRepository,
    private val accessRepository: AccessRepository,
    private val appLockManager: AppLockManager,
) {
    suspend fun enableProtection(): EnableProtectionResult {
        val access = accessRepository.refresh()
        if (!access.canActivate) return EnableProtectionResult.MISSING_ACCESS

        lockRepository.setProtectionEnabled(true)
        MonitorRuntime.clearStartError()
        AppMonitorService.start(context)
        return EnableProtectionResult.ENABLED
    }

    suspend fun disableProtection() {
        lockRepository.setProtectionEnabled(false)
        appLockManager.revokeAll()
        MonitorRuntime.clearStartError()
        AppMonitorService.stop(context)
    }

    /**
     * Called when Lockly comes to the foreground. Restarts a service killed by the OS and stops
     * one that should no longer be running. Safe to call repeatedly.
     */
    suspend fun ensureState() {
        val settings = lockRepository.currentSettings()
        if (settings.protectionEnabled) {
            if (!MonitorRuntime.running.value) {
                AppMonitorService.start(context)
            }
        } else if (MonitorRuntime.running.value) {
            AppMonitorService.stop(context)
        }
    }
}
