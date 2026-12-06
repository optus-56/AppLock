package com.lockly.app.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.lockly.app.domain.model.LockSettings
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Single source of truth for app selections and protection preferences.
 * DataStore writes are atomic and survive process death and reboots.
 */
class LockRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<LockSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences ->
            LockSettings(
                lockedPackages = preferences[Keys.LockedPackages].orEmpty(),
                protectionEnabled = preferences[Keys.ProtectionEnabled] ?: false,
                relockTimeoutSeconds = LockSettings.normalizeRelockTimeout(
                    preferences[Keys.RelockTimeoutSeconds] ?: LockSettings.DEFAULT_RELOCK_SECONDS,
                ),
            )
        }
        .distinctUntilChanged()

    suspend fun currentSettings(): LockSettings = settings.first()

    suspend fun isLocked(packageName: String): Boolean =
        currentSettings().lockedPackages.contains(packageName)

    suspend fun setLocked(packageName: String, locked: Boolean) {
        if (packageName.isBlank()) return
        dataStore.edit { preferences ->
            val current = preferences[Keys.LockedPackages].orEmpty()
            preferences[Keys.LockedPackages] = if (locked) {
                current + packageName
            } else {
                current - packageName
            }
        }
    }

    suspend fun toggleLocked(packageName: String) {
        if (packageName.isBlank()) return
        dataStore.edit { preferences ->
            val current = preferences[Keys.LockedPackages].orEmpty()
            preferences[Keys.LockedPackages] = if (packageName in current) {
                current - packageName
            } else {
                current + packageName
            }
        }
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.ProtectionEnabled] = enabled
        }
    }

    suspend fun setRelockTimeout(seconds: Long) {
        val normalized = LockSettings.normalizeRelockTimeout(seconds)
        dataStore.edit { preferences ->
            preferences[Keys.RelockTimeoutSeconds] = normalized
        }
    }

    private object Keys {
        val LockedPackages = stringSetPreferencesKey("locked_packages")
        val ProtectionEnabled = booleanPreferencesKey("protection_enabled")
        val RelockTimeoutSeconds = longPreferencesKey("relock_timeout_seconds")
    }
}
