package com.lockly.app.domain.model

/**
 * Everything Lockly persists. Biometric data is intentionally absent: Android owns it.
 */
data class LockSettings(
    val lockedPackages: Set<String> = emptySet(),
    val protectionEnabled: Boolean = false,
    val relockTimeoutSeconds: Long = DEFAULT_RELOCK_SECONDS,
) {
    companion object {
        const val DEFAULT_RELOCK_SECONDS = 30L

        val RelockOptions: List<Long> = listOf(0L, 15L, 30L, 60L, 300L)

        val Default = LockSettings()

        fun normalizeRelockTimeout(seconds: Long): Long =
            if (seconds in RelockOptions) seconds else DEFAULT_RELOCK_SECONDS
    }
}
