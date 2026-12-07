package com.lockly.app.monitoring

import android.app.usage.UsageEvents
import android.app.usage.UsageEventsQuery
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.lockly.app.ui.lockscreen.LockActivity

data class ForegroundSample(
    val packageName: String,
    val eventTimestamp: Long,
)

data class ForegroundPollResult(
    val transitions: List<ForegroundSample>,
    val current: ForegroundSample?,
    val queryWallMillis: Long,
)

/**
 * Reads the most recent foreground activity transitions from UsageStatsManager.
 *
 * A foreground service polls this while the screen is on. Usage access must be granted by
 * the user. Events report activity resumes after they happen, rather than intercepting launches.
 */
class ForegroundAppDetector(
    private val context: Context,
) {
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(UsageStatsManager::class.java)
    private val ownPackage: String = context.packageName
    private val lockActivityName: String = LockActivity::class.java.name

    private var initialized = false
    private var lastQueryWallMillis = 0L
    private var lastEventTimestamp = 0L
    private var lastEventPackage: String? = null
    private var lastForegroundSample: ForegroundSample? = null

    @Synchronized
    fun pollForeground(): ForegroundPollResult {
        val manager = usageStatsManager ?: return ForegroundPollResult(emptyList(), null, 0L)
        val now = System.currentTimeMillis()
        val begin = if (initialized) {
            (lastQueryWallMillis - QUERY_OVERLAP_MS).coerceAtMost(now)
        } else {
            now - INITIAL_LOOKBACK_MS
        }
        lastQueryWallMillis = now

        val resumeEventType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }

        val events: UsageEvents = try {
            if (Build.VERSION.SDK_INT >= 35) {
                manager.queryEvents(
                    UsageEventsQuery.Builder(begin, now)
                        .setEventTypes(resumeEventType)
                        .build(),
                )
            } else {
                manager.queryEvents(begin, now)
            }
        } catch (_: SecurityException) {
            Log.w(TAG, "Usage access is not available")
            return ForegroundPollResult(emptyList(), null, now)
        } catch (_: Exception) {
            Log.w(TAG, "Could not query usage events")
            return ForegroundPollResult(emptyList(), null, now)
        } ?: return ForegroundPollResult(emptyList(), null, now)

        val event = UsageEvents.Event()
        val rawTransitions = ArrayList<ForegroundSample>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType != resumeEventType) continue
            val packageName = event.packageName ?: continue
            if (event.timeStamp < lastEventTimestamp) continue
            if (event.timeStamp == lastEventTimestamp && packageName == lastEventPackage) continue
            if (isIgnored(packageName, event.className)) continue
            rawTransitions += ForegroundSample(packageName, event.timeStamp)
        }

        val transitions = collapseConsecutive(rawTransitions)
        if (transitions.isNotEmpty()) {
            val newest = transitions.last()
            lastForegroundSample = newest
            lastEventTimestamp = newest.eventTimestamp
            lastEventPackage = newest.packageName
        } else if (!initialized) {
            // Some OEMs deliver events sparsely. Fall back to daily stats for a rough
            // starting point; the next real transition will correct it.
            val fallbackPackage = mostRecentlyUsedPackage(manager, now)
            if (fallbackPackage != null) {
                lastForegroundSample = ForegroundSample(fallbackPackage, 0L)
            }
        }

        initialized = true
        return ForegroundPollResult(
            transitions = transitions,
            current = lastForegroundSample,
            queryWallMillis = now,
        )
    }

    @Synchronized
    fun reset() {
        initialized = false
        lastQueryWallMillis = 0L
        lastEventTimestamp = 0L
        lastEventPackage = null
        lastForegroundSample = null
    }

    private fun collapseConsecutive(samples: List<ForegroundSample>): List<ForegroundSample> {
        if (samples.size <= 1) return samples
        val result = ArrayList<ForegroundSample>(samples.size)
        for (sample in samples) {
            if (result.isNotEmpty() && result.last().packageName == sample.packageName) {
                result[result.lastIndex] = sample
            } else {
                result += sample
            }
        }
        return result
    }

    private fun mostRecentlyUsedPackage(manager: UsageStatsManager, now: Long): String? =
        try {
            manager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - INITIAL_LOOKBACK_MS,
                now,
            )
                ?.asSequence()
                ?.filter { it.lastTimeUsed > 0 }
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
                ?.takeUnless { isIgnored(it, null) }
        } catch (_: Exception) {
            null
        }

    private fun isIgnored(packageName: String, className: String?): Boolean {
        if (packageName in IGNORED_SYSTEM_PACKAGES) return true
        if (packageName == ownPackage) {
            // The lock screen sits above the protected app. Ignoring it keeps the protected
            // app as the "last external" foreground app while verification is in progress.
            if (className == null || className == lockActivityName) return true
            if (className.contains("LockActivity")) return true
        }
        return false
    }

    private companion object {
        const val TAG = "LocklyForeground"
        const val INITIAL_LOOKBACK_MS = 12 * 60 * 60 * 1000L
        const val QUERY_OVERLAP_MS = 1_500L

        /**
         * Transient system surfaces that should not count as the user leaving a protected app.
         * Deliberately excludes Settings and launchers: those are real app switches.
         */
        val IGNORED_SYSTEM_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.samsung.android.biometrics.app.setting",
            "com.android.intentresolver",
            "com.google.android.intentresolver",
            "android",
        )
    }
}
