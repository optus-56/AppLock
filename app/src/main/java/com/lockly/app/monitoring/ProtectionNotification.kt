package com.lockly.app.monitoring

/**
 * Identifiers shared between the foreground service and the settings screen, so the UI can
 * report and manage the same notification channel the service actually posts to.
 */
object ProtectionNotification {
    const val CHANNEL_ID = "lockly_protection"
}
