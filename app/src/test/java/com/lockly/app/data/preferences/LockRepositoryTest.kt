package com.lockly.app.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lockly.app.domain.model.LockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LockRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `defaults are safe and disabled`() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.newFolder(), "lockly.preferences_pb") },
            )
            val repo = LockRepository(store)
            assertEquals(LockSettings.Default, repo.currentSettings())
            assertFalse(repo.currentSettings().protectionEnabled)
            assertTrue(repo.currentSettings().lockedPackages.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `selections protection flag and relock timeout persist across repository instances`() = runTest {
        val dir = tempFolder.newFolder()
        val file = File(dir, "lockly_persist.preferences_pb")

        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store1 = PreferenceDataStoreFactory.create(scope = scope1, produceFile = { file })
            val repo1 = LockRepository(store1)
            repo1.setLocked("com.example.bank", true)
            repo1.toggleLocked("com.example.photos")
            repo1.toggleLocked("   ")
            repo1.setProtectionEnabled(true)
            repo1.setRelockTimeout(15L)

            val saved = repo1.currentSettings()
            assertEquals(setOf("com.example.bank", "com.example.photos"), saved.lockedPackages)
            assertTrue(saved.protectionEnabled)
            assertEquals(15L, saved.relockTimeoutSeconds)
        } finally {
            scope1.cancel()
        }

        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store2 = PreferenceDataStoreFactory.create(scope = scope2, produceFile = { file })
            val repo2 = LockRepository(store2)
            repo2.toggleLocked("com.example.photos")

            val restored = repo2.currentSettings()
            assertEquals(setOf("com.example.bank"), restored.lockedPackages)
            assertTrue(restored.protectionEnabled)
            assertEquals(15L, restored.relockTimeoutSeconds)
            assertTrue(repo2.isLocked("com.example.bank"))
            assertFalse(repo2.isLocked("com.example.photos"))
        } finally {
            scope2.cancel()
        }
    }
}
