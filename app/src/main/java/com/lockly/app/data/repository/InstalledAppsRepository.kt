package com.lockly.app.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.lockly.app.data.model.InstalledApp
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Reads launchable applications. Only launcher activities are queried (see <queries> in the
 * manifest), which avoids the broad QUERY_ALL_PACKAGES permission.
 */
class InstalledAppsRepository(
    private val context: Context,
) {
    private val packageManager: PackageManager = context.packageManager
    private val cacheMutex = Mutex()
    private var cachedApps: List<InstalledApp> = emptyList()
    private var cachedAt: Long = 0L

    suspend fun loadApps(force: Boolean = false): List<InstalledApp> = withContext(Dispatchers.IO) {
        cacheMutex.withLock {
            val now = SystemClock.elapsedRealtime()
            if (!force && cachedApps.isNotEmpty() && now - cachedAt < CACHE_TTL_MS) {
                return@withLock cachedApps
            }

            val excludedPackages = nonLockablePackages()

            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            val resolved = packageManager.queryIntentActivities(intent, 0)

            val seen = HashSet<String>(resolved.size)
            val apps = ArrayList<InstalledApp>(resolved.size)
            for (info in resolved) {
                val activityInfo = info.activityInfo ?: continue
                val packageName = activityInfo.packageName ?: continue
                if (packageName in excludedPackages || !seen.add(packageName)) continue

                val label = runCatching { info.loadLabel(packageManager)?.toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: packageName

                val icon: ImageBitmap? = runCatching {
                    info.loadIcon(packageManager)
                        .toBitmap(width = ICON_SIZE_PX, height = ICON_SIZE_PX)
                        .asImageBitmap()
                }.getOrNull()

                val applicationInfo = activityInfo.applicationInfo
                val isSystem = applicationInfo != null &&
                    (applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                apps += InstalledApp(
                    packageName = packageName,
                    label = label,
                    icon = icon,
                    isSystemApp = isSystem,
                )
            }

            cachedApps = apps.sortedBy { it.label.lowercase(Locale.getDefault()) }
            cachedAt = now
            cachedApps
        }
    }

    suspend fun installedPackages(): Set<String> =
        loadApps().mapTo(HashSet()) { it.packageName }

    fun invalidate() {
        cachedAt = 0L
    }

    /**
     * Launchers, Settings, and Lockly itself cannot be locked: locking a launcher breaks
     * "Close protected app" (Home) into a loop, and locking Settings can strand the user.
     */
    fun nonLockablePackages(): Set<String> {
        val excluded = hashSetOf(
            context.packageName,
            "com.android.settings",
            "com.android.systemui",
        )
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val homeActivities = runCatching {
            packageManager.queryIntentActivities(homeIntent, 0)
        }.getOrDefault(emptyList())
        for (info in homeActivities) {
            val pkg = info.activityInfo?.packageName
            if (!pkg.isNullOrBlank()) {
                excluded += pkg
            }
        }
        return excluded
    }

    private companion object {
        const val CACHE_TTL_MS = 60_000L
        const val ICON_SIZE_PX = 128
    }
}
