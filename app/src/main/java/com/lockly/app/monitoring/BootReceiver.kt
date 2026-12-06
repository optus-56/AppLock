package com.lockly.app.monitoring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.lockly.app.LocklyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores protection after a reboot or app update. BOOT_COMPLETED is delivered after the user
 * unlocks a device with file-based encryption, so DataStore is readable.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val application = context.applicationContext as? LocklyApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = application.container.lockRepository.currentSettings()
                if (settings.protectionEnabled && settings.lockedPackages.isNotEmpty()) {
                    AppMonitorService.start(context.applicationContext)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Could not restore protection after boot")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "LocklyBoot"
    }
}
