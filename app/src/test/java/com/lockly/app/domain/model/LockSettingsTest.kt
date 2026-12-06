package com.lockly.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LockSettingsTest {

    @Test
    fun `valid relock options are preserved`() {
        for (option in LockSettings.RelockOptions) {
            assertEquals(option, LockSettings.normalizeRelockTimeout(option))
        }
    }

    @Test
    fun `unsupported relock values fall back to default`() {
        assertEquals(LockSettings.DEFAULT_RELOCK_SECONDS, LockSettings.normalizeRelockTimeout(-1L))
        assertEquals(LockSettings.DEFAULT_RELOCK_SECONDS, LockSettings.normalizeRelockTimeout(5L))
        assertEquals(LockSettings.DEFAULT_RELOCK_SECONDS, LockSettings.normalizeRelockTimeout(999L))
    }
}
