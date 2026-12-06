package com.lockly.app

import android.content.Context
import com.lockly.app.data.preferences.LockRepository
import com.lockly.app.data.preferences.locklyDataStore
import com.lockly.app.data.repository.InstalledAppsRepository
import com.lockly.app.security.AppLockManager
import com.lockly.app.security.ProtectionController
import com.lockly.app.system.AccessRepository

/**
 * Manual dependency container. Deliberately small: no DI framework needed for an app this size.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val lockRepository: LockRepository = LockRepository(appContext.locklyDataStore)
    val installedAppsRepository: InstalledAppsRepository = InstalledAppsRepository(appContext)
    val accessRepository: AccessRepository = AccessRepository(appContext)
    val appLockManager: AppLockManager = AppLockManager()
    val protectionController: ProtectionController = ProtectionController(
        context = appContext,
        lockRepository = lockRepository,
        accessRepository = accessRepository,
        appLockManager = appLockManager,
    )
}
