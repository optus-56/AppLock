package com.lockly.app.system

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import com.lockly.app.monitoring.ProtectionNotification

data class AccessSnapshot(
    val usageAccess: Boolean = false,
    val overlayAccess: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val notificationChannelEnabled: Boolean = true,
    val deviceSecure: Boolean = false,
    val biometricEnrolled: Boolean = false,
    val batteryUnrestricted: Boolean = false,
) {
    /** The minimum access Lockly needs for real, reliable locking. */
    val canActivate: Boolean
        get() = usageAccess && overlayAccess && deviceSecure

    val hasEverything: Boolean
        get() = canActivate && notificationsEnabled && batteryUnrestricted

    /** Whether the ongoing protection notification can appear in the notification shade. */
    val protectionNotificationVisible: Boolean
        get() = notificationsEnabled && notificationChannelEnabled
}

/**
 * Reads the special-access permissions Lockly depends on. No permission is requested here;
 * the user is always taken to the relevant system screen after an explanation.
 */
object ProtectionAccess {
    fun snapshot(context: Context): AccessSnapshot = AccessSnapshot(
        usageAccess = hasUsageAccess(context),
        overlayAccess = Settings.canDrawOverlays(context),
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        notificationChannelEnabled = isNotificationChannelEnabled(context),
        deviceSecure = isDeviceSecure(context),
        biometricEnrolled = hasEnrolledBiometrics(context),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context),
    )

    /**
     * A channel can be turned off separately from the app-wide notification permission.
     * A missing channel means the service has not created it yet, which is not a hidden state.
     */
    fun isNotificationChannelEnabled(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return true
        val channel = try {
            manager.getNotificationChannel(ProtectionNotification.CHANNEL_ID)
        } catch (_: Exception) {
            null
        }
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }
        } catch (_: SecurityException) {
            AppOpsManager.MODE_ERRORED
        } catch (_: Exception) {
            AppOpsManager.MODE_ERRORED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isDeviceSecure(context: Context): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return false
        return keyguard.isDeviceSecure
    }

    fun hasEnrolledBiometrics(context: Context): Boolean {
        val result = BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /** BIOMETRIC_STRONG | DEVICE_CREDENTIAL is only a valid combination on API 30+. */
    fun allowedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK
        }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
        return try {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        launchOrFallback(
            context = context,
            intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri(),
        )
        launchOrFallback(
            context = context,
            intent = intent,
            fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        launchOrFallback(
            context = context,
            intent = intent,
            fallback = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri(),
            ),
        )
    }

    fun openSecuritySettings(context: Context) {
        launchOrFallback(
            context = context,
            intent = Intent(Settings.ACTION_SECURITY_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openBiometricEnrollment(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BIOMETRIC_STRONG,
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        launchOrFallback(
            context = context,
            intent = intent,
            fallback = Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
    }

    fun openAppDetails(context: Context) {
        launchOrFallback(
            context = context,
            intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri(),
            ),
            fallback = Intent(Settings.ACTION_SETTINGS),
        )
    }

    /**
     * Asks Android for an exemption instead of silently opening a generic list. Samsung's
     * "Unrestricted" battery mode is reached through this dialog.
     */
    fun requestBatteryExemption(context: Context) {
        val direct = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            "package:${context.packageName}".toUri(),
        )
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        launchOrFallback(context, direct, fallback)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        launchOrFallback(
            context = context,
            intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openNotificationChannelSettings(context: Context, channelId: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        }
        launchOrFallback(context, intent, Intent(Settings.ACTION_SETTINGS))
    }

    private fun launchOrFallback(context: Context, intent: Intent, fallback: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(fallback)
            } catch (_: Exception) {
                // Nothing else to open. The UI keeps showing the missing-access warning.
            }
        } catch (_: Exception) {
            // Permission screen unavailable on this OEM; leave the warning visible.
        }
    }
}
