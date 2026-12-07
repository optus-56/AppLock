package com.lockly.app.monitoring

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.MainThread
import androidx.core.view.doOnPreDraw

/** The lock activity removes all temporary covers after its first frame has drawn. */
object LockCover {
    private val visibleCovers = mutableSetOf<PrivacyCover>()

    @MainThread
    internal fun register(cover: PrivacyCover) { visibleCovers.add(cover) }

    @MainThread
    internal fun unregister(cover: PrivacyCover) { visibleCovers.remove(cover) }

    @MainThread
    fun hide() { visibleCovers.toList().forEach { it.hide() } }
}

/**
 * A lightweight opaque window that covers activity startup after detection. This cannot hide
 * frames rendered before Android delivers a foreground event. All window work runs on main.
 */
class PrivacyCover(
    private val context: Context,
    windowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val view = View(context).apply {
        setBackgroundColor(Color.BLACK)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val params = WindowManager.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
        windowType,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SECURE,
        PixelFormat.OPAQUE,
    ).apply {
        title = "Lockly privacy cover"
        layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            setFitInsetsTypes(0)
        }
    }
    private var shown = false
    private var shownAt = 0L
    private val hideRunnable = Runnable { hide() }
    private val timeoutRunnable = Runnable { dismissToHome() }

    @MainThread
    fun show() {
        if (shown) return
        shown = runCatching { windowManager.addView(view, params) }.isSuccess
        if (shown) {
            shownAt = SystemClock.elapsedRealtime()
            debug("shown type=${params.type}")
            view.doOnPreDraw {
                debug("drawing cover ${view.width}x${view.height}")
            }
            LockCover.register(this)
            handler.postDelayed(timeoutRunnable, STARTUP_TIMEOUT_MS)
        }
    }

    /** A failed activity launch must not leave an opaque, touch-blocking window stuck on top. */
    @MainThread
    fun dismissToHome() {
        if (!shown) return
        debug("startup failed or timed out; returning Home")
        handler.removeCallbacks(timeoutRunnable)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        // Keep the app covered during the transition to Home as well.
        handler.postDelayed(hideRunnable, HOME_TRANSITION_MS)
    }

    @MainThread
    fun hide() {
        handler.removeCallbacks(timeoutRunnable)
        handler.removeCallbacks(hideRunnable)
        if (!shown) return
        shown = false
        debug("hidden after ${SystemClock.elapsedRealtime() - shownAt}ms")
        LockCover.unregister(this)
        runCatching { windowManager.removeViewImmediate(view) }
    }

    private fun debug(message: String) {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d("LocklyCover", message)
        }
    }

    private companion object {
        const val STARTUP_TIMEOUT_MS = 5_000L
        const val HOME_TRANSITION_MS = 300L
    }
}
