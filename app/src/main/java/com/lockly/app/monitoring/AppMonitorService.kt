package com.lockly.app.monitoring

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lockly.app.LocklyApplication
import com.lockly.app.MainActivity
import com.lockly.app.R
import com.lockly.app.domain.model.LockSettings
import com.lockly.app.security.AppLockManager
import com.lockly.app.security.LockDecision
import com.lockly.app.system.AccessRepository
import com.lockly.app.system.AccessSnapshot
import com.lockly.app.ui.lockscreen.LockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext

/**
 * Long-running foreground service that watches for protected apps becoming visible and shows
 * the biometric lock screen above them.
 *
 * Reliability notes:
 *  - Android requires Usage access to identify the foreground app.
 *  - Android requires "Display over other apps" for a background service to reliably launch the
 *    lock screen. Without it, Android may silently deny the activity start.
 *  - The service pauses polling while the screen is off and revokes authorization on screen off.
 */
class AppMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var lockRepository: com.lockly.app.data.preferences.LockRepository
    private lateinit var installedAppsRepository: com.lockly.app.data.repository.InstalledAppsRepository
    private lateinit var appLockManager: AppLockManager
    private lateinit var accessRepository: AccessRepository
    private lateinit var detector: ForegroundAppDetector
    private lateinit var notificationManager: NotificationManager
    private lateinit var privacyCover: PrivacyCover

    private val screenOn = MutableStateFlow(true)
    private val pollWakeSignal = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var settings: LockSettings? = null

    @Volatile
    private var lastNotificationSignature: String? = null

    private var lastLockAttemptAt = 0L
    private var lastLockPackage: String? = null
    private var lastLockEventTimestamp = 0L
    private var lastDebugState: String? = null

    // Cached list of packages that can never be locked. Refreshing it on every poll is slow.
    private var cachedExcluded: Collection<String> = emptySet()
    private var excludedLoadedAt = 0L
    private var cachedSelectedPackages: Set<String>? = null
    private var cachedEffectiveLocked: Set<String> = emptySet()

    private val isDebuggable: Boolean by lazy {
        applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn.value = false
                    // A locked screen means a fresh verification is required afterward.
                    appLockManager.revokeAll()
                    lastLockPackage = null
                    lastLockEventTimestamp = 0L
                    debugState("screen off")
                    privacyCover.hide()
                }

                Intent.ACTION_USER_PRESENT -> {
                    // Only after the keyguard is dismissed is a protected app really visible.
                    screenOn.value = true
                    pollWakeSignal.trySend(Unit)
                    debugState("user present")
                }

                Intent.ACTION_SCREEN_ON -> {
                    // Do not resume polling until USER_PRESENT; otherwise the service can try
                    // to draw a lock screen while the system keyguard is still showing.
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as LocklyApplication
        lockRepository = app.container.lockRepository
        installedAppsRepository = app.container.installedAppsRepository
        appLockManager = app.container.appLockManager
        accessRepository = app.container.accessRepository
        detector = ForegroundAppDetector(this)
        notificationManager = getSystemService(NotificationManager::class.java)
        privacyCover = PrivacyCover(this)
        val keyguard = getSystemService(KeyguardManager::class.java)
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        screenOn.value = interactive && keyguard?.isKeyguardLocked != true
        debugState("service created interactive=$interactive screenOn=${screenOn.value}")

        createNotificationChannel()
        startForegroundCompat(buildNotification(accessRepository.access.value))
        MonitorRuntime.onServiceStarted()

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            screenFilter,
            ContextCompat.RECEIVER_EXPORTED,
        )

        serviceScope.launch {
            lockRepository.settings.collect { latest ->
                settings = latest
                if (latest.protectionEnabled) {
                    if (latest.lockedPackages.isEmpty()) {
                        appLockManager.revokeAll()
                    }
                    updateNotificationIfNeeded()
                } else {
                    stopSelf()
                }
            }
        }

        serviceScope.launch {
            // Refresh special-access state so the notification can warn when it is revoked.
            while (isActive) {
                accessRepository.refresh()
                val access = accessRepository.access.value
                if (!access.deviceSecure) appLockManager.revokeAll()
                updateNotificationIfNeeded()
                delay(ACCESS_REFRESH_MS)
            }
        }

        serviceScope.launch {
            // Wait for the persisted settings before the first evaluation.
            settings = lockRepository.currentSettings()
            // Warm the excluded-packages cache so the first poll is not slowed down.
            effectiveLockedPackages(settings?.lockedPackages.orEmpty(), SystemClock.elapsedRealtime())
            while (isActive) {
                if (!screenOn.value) {
                    screenOn.first { it }
                }
                val pollStartedAt = SystemClock.elapsedRealtime()
                evaluateForeground()
                // Query and dispatch time count toward the interval rather than extending it.
                val remainingMillis = (POLL_INTERVAL_MS -
                    (SystemClock.elapsedRealtime() - pollStartedAt)).coerceAtLeast(1L)
                withTimeoutOrNull(remainingMillis) {
                    pollWakeSignal.receive()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        updateNotificationIfNeeded()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        privacyCover.hide()
        runCatching { unregisterReceiver(screenReceiver) }
        MonitorRuntime.onServiceStopped()
        super.onDestroy()
    }

    private fun effectiveLockedPackages(selectedPackages: Set<String>, now: Long): Set<String> {
        if (excludedLoadedAt == 0L || now - excludedLoadedAt > EXCLUDED_REFRESH_MS) {
            cachedExcluded = installedAppsRepository.nonLockablePackages()
            excludedLoadedAt = now
            cachedSelectedPackages = null
        }
        if (cachedSelectedPackages != selectedPackages) {
            cachedEffectiveLocked = selectedPackages - cachedExcluded
            cachedSelectedPackages = selectedPackages
        }
        return cachedEffectiveLocked
    }

    private suspend fun evaluateForeground() {
        val latest = settings ?: return
        if (!latest.protectionEnabled) {
            stopSelf()
            return
        }
        if (LockScreenState.visiblePackage != null) {
            debugState("visible=${LockScreenState.visiblePackage}")
            return
        }

        val access = accessRepository.access.value
        if (!access.usageAccess || !access.deviceSecure) {
            debugState("missing access usage=${access.usageAccess} secure=${access.deviceSecure}")
            return
        }

        val pollResult = detector.pollForeground()
        val current = pollResult.current ?: return
        val now = SystemClock.elapsedRealtime()
        val effectiveLocked = effectiveLockedPackages(latest.lockedPackages, now)
        val timeoutMillis = latest.relockTimeoutSeconds * 1_000L

        val decision: LockDecision
        val targetSample: ForegroundSample
        if (pollResult.transitions.isNotEmpty()) {
            var latestDecision = LockDecision.IGNORE
            var latestSample = current
            for (transition in pollResult.transitions) {
                val ageMillis = if (transition.eventTimestamp > 0L &&
                    pollResult.queryWallMillis >= transition.eventTimestamp
                ) {
                    pollResult.queryWallMillis - transition.eventTimestamp
                } else {
                    0L
                }
                val transitionMonotonic = (now - ageMillis).coerceAtLeast(0L)
                latestDecision = appLockManager.onForeground(
                    foregroundPackage = transition.packageName,
                    lockedPackages = effectiveLocked,
                    relockTimeoutMillis = timeoutMillis,
                    nowMillis = transitionMonotonic,
                )
                latestSample = transition
            }
            decision = latestDecision
            targetSample = latestSample
        } else {
            decision = appLockManager.onForeground(
                foregroundPackage = current.packageName,
                lockedPackages = effectiveLocked,
                relockTimeoutMillis = timeoutMillis,
                nowMillis = now,
            )
            targetSample = current
        }

        val foreground = targetSample.packageName
        if (isDebuggable) {
            debugState(
                "fg=$foreground decision=$decision authorized=${appLockManager.isAuthorized(foreground)} " +
                    "protected=${foreground in effectiveLocked}",
            )
        }

        if (decision == LockDecision.LOCK) {
            val isNewTarget = foreground != lastLockPackage
            val isNewEvent = targetSample.eventTimestamp > 0L &&
                targetSample.eventTimestamp != lastLockEventTimestamp
            if (isNewTarget || isNewEvent || now - lastLockAttemptAt >= LOCK_RETRY_INTERVAL_MS) {
                lastLockPackage = foreground
                lastLockEventTimestamp = targetSample.eventTimestamp
                lastLockAttemptAt = now
                launchLockScreen(foreground)
            }
        } else {
            lastLockPackage = null
            lastLockEventTimestamp = 0L
        }
    }

    private suspend fun launchLockScreen(packageName: String) = withContext(Dispatchers.Main.immediate) {
        // The settings or screen state may have changed while this work was dispatched.
        val latest = settings ?: return@withContext
        if (!screenOn.value || !latest.protectionEnabled ||
            packageName !in latest.lockedPackages || LockScreenState.visiblePackage != null ||
            appLockManager.isAuthorized(packageName)
        ) return@withContext
        val intent = LockActivity.createIntent(this@AppMonitorService, packageName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        privacyCover.show()
        try {
            startActivity(intent)
        } catch (error: Exception) {
            privacyCover.dismissToHome()
            Log.w(TAG, "Could not launch lock screen", error)
        }
        debugState("launch lock screen for $packageName")
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            ProtectionNotification.CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(access: AccessSnapshot): Notification {
        val lockedCount = settings?.lockedPackages?.size ?: 0
        val warningText = when {
            !access.usageAccess -> getString(R.string.notification_warning_usage)
            !access.overlayAccess -> getString(R.string.notification_warning_overlay)
            !access.deviceSecure -> getString(R.string.notification_warning_screen_lock)
            else -> null
        }

        val title = if (warningText != null) {
            getString(R.string.notification_warning_title)
        } else {
            getString(R.string.notification_active_title)
        }
        val text = warningText ?: if (lockedCount == 0) {
            getString(R.string.notification_no_apps_text)
        } else {
            resources.getQuantityString(
                R.plurals.notification_active_text,
                lockedCount,
                lockedCount,
            )
        }

        val openIntent = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, ProtectionNotification.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setColor(ContextCompat.getColor(this, R.color.lockly_accent))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.notification_action_review), openIntent)
            .build()
    }

    private fun updateNotificationIfNeeded() {
        val access = accessRepository.access.value
        val lockedCount = settings?.lockedPackages?.size ?: 0
        val signature = "${access.usageAccess}|${access.overlayAccess}|${access.deviceSecure}|$lockedCount"
        if (signature == lastNotificationSignature) return
        lastNotificationSignature = signature
        notificationManager.notify(NOTIFICATION_ID, buildNotification(access))
    }

    private fun debugState(message: String) {
        if (!isDebuggable) return
        if (message == lastDebugState) return
        lastDebugState = message
        Log.d(TAG, message)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "LocklyService"
        private const val NOTIFICATION_ID = 4101
        private const val REQUEST_OPEN_APP = 4102
        private const val ACTION_START = "com.lockly.app.action.START"
        private const val ACTION_STOP = "com.lockly.app.action.STOP"

        private const val POLL_INTERVAL_MS = 30L
        private const val LOCK_RETRY_INTERVAL_MS = 2_000L
        private const val ACCESS_REFRESH_MS = 5_000L
        private const val EXCLUDED_REFRESH_MS = 30_000L

        fun start(context: Context) {
            val intent = Intent(context, AppMonitorService::class.java).setAction(ACTION_START)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (error: Exception) {
                Log.w(TAG, "Foreground service start was denied", error)
                val denied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    error.javaClass.name.contains("ForegroundServiceStartNotAllowed", ignoreCase = true)
                MonitorRuntime.onStartFailed(
                    if (denied) MonitorStartError.START_DENIED else MonitorStartError.UNKNOWN,
                )
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, AppMonitorService::class.java))
            } catch (_: Exception) {
                // Service already stopped.
            }
        }
    }
}
