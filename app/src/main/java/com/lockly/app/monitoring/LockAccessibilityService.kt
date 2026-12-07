package com.lockly.app.monitoring

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.lockly.app.LocklyApplication
import com.lockly.app.domain.model.LockSettings
import com.lockly.app.security.AppLockManager
import com.lockly.app.security.LockDecision
import com.lockly.app.ui.lockscreen.LockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Fast trigger for the lock screen.
 *
 * When a protected app's window appears, this service:
 *  1. Immediately adds a black full-screen cover (takes a few milliseconds).
 *  2. Starts LockActivity underneath it.
 *  3. Removes the cover once LockActivity is visible (or after a safety timeout).
 *
 * Everything else (relock timeouts, screen off handling, notification, fallback polling)
 * stays in AppMonitorService.
 */
class LockAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var appLockManager: AppLockManager
    private lateinit var privacyCover: PrivacyCover

    @Volatile
    private var settings: LockSettings? = null

    @Volatile
    private var excluded: Collection<String> = emptySet()

    private var lastLaunchAt = 0L
    private var lastLaunchPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        privacyCover = PrivacyCover(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)

        val container = (application as LocklyApplication).container
        appLockManager = container.appLockManager
        val lockRepository = container.lockRepository
        val installedAppsRepository = container.installedAppsRepository

        // Keep everything the event handler needs in memory so it never waits on I/O.
        scope.launch {
            settings = lockRepository.currentSettings()
            lockRepository.settings.collect { settings = it }
        }
        scope.launch {
            while (isActive) {
                excluded = installedAppsRepository.nonLockablePackages()
                delay(EXCLUDED_REFRESH_MS)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        val current = settings ?: return
        if (!current.protectionEnabled) return
        if (pkg !in current.lockedPackages || pkg in excluded) return
        if (LockScreenState.visiblePackage != null) return

        val now = SystemClock.elapsedRealtime()
        val decision = appLockManager.onForeground(
            foregroundPackage = pkg,
            lockedPackages = current.lockedPackages - excluded,
            relockTimeoutMillis = current.relockTimeoutSeconds * 1_000L,
            nowMillis = now,
        )
        if (decision != LockDecision.LOCK) return

        // Several window events can arrive back to back for the same app.
        if (pkg == lastLaunchPackage && now - lastLaunchAt < LAUNCH_GUARD_MS) return
        lastLaunchPackage = pkg
        lastLaunchAt = now

        // Cover first, so the protected app is hidden before the Activity even starts.
        privacyCover.show()

        val intent = LockActivity.createIntent(this, pkg).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) privacyCover.dismissToHome()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::privacyCover.isInitialized) privacyCover.hide()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val LAUNCH_GUARD_MS = 400L
        const val EXCLUDED_REFRESH_MS = 30_000L
    }
}
