package com.lockly.app.monitoring

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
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
 * Lets LockActivity tell the accessibility service that it is on screen, so the black cover
 * can be removed.
 */
object LockCover {
    @Volatile
    var hideAction: (() -> Unit)? = null

    fun hide() {
        hideAction?.invoke()
    }
}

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
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var appLockManager: AppLockManager
    private lateinit var windowManager: WindowManager

    @Volatile
    private var settings: LockSettings? = null

    @Volatile
    private var excluded: Collection<String> = emptySet()

    private var coverShown = false
    private val hideRunnable = Runnable { hideCover() }

    private var lastLaunchAt = 0L
    private var lastLaunchPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WindowManager::class.java)
        // Build the cover up front so showing it later is a single addView call.
        coverView
        coverParams
        LockCover.hideAction = { mainHandler.post { hideCover() } }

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
        showCover()

        val intent = LockActivity.createIntent(this, pkg).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) hideCover()
    }

    private val coverView: View by lazy {
        View(this).apply { setBackgroundColor(Color.BLACK) }
    }

    private val coverParams: WindowManager.LayoutParams by lazy {
        WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.OPAQUE,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun showCover() {
        mainHandler.removeCallbacks(hideRunnable)
        if (!coverShown) {
            coverShown = runCatching { windowManager.addView(coverView, coverParams) }.isSuccess
        }
        // Safety net: never leave the screen covered if LockActivity fails to appear.
        if (coverShown) mainHandler.postDelayed(hideRunnable, COVER_TIMEOUT_MS)
    }

    private fun hideCover() {
        mainHandler.removeCallbacks(hideRunnable)
        if (!coverShown) return
        coverShown = false
        runCatching { windowManager.removeView(coverView) }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        LockCover.hideAction = null
        hideCover()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val LAUNCH_GUARD_MS = 400L
        const val EXCLUDED_REFRESH_MS = 30_000L
        const val COVER_TIMEOUT_MS = 1_500L
    }
}