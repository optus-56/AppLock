package com.lockly.app.system

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory snapshot of special-access state. Refreshed when Lockly resumes, after the user
 * returns from a system settings screen, and periodically by the monitoring service.
 */
class AccessRepository(
    private val context: Context,
) {
    private val _access = MutableStateFlow(ProtectionAccess.snapshot(context))
    val access: StateFlow<AccessSnapshot> = _access.asStateFlow()

    fun refresh(): AccessSnapshot {
        val fresh = ProtectionAccess.snapshot(context)
        _access.value = fresh
        return fresh
    }
}
