package com.lockly.app.ui.lockscreen

import androidx.compose.ui.graphics.ImageBitmap

enum class LockPhase {
    /** Waiting for the user to start verification. */
    IDLE,

    /** A biometric or credential prompt is on screen. */
    AUTHENTICATING,

    /** The last attempt failed but another attempt is allowed. */
    FAILED,

    /** The user dismissed the prompt. */
    CANCELLED,

    /** Verification succeeded; the activity is about to close. */
    SUCCESS,

    /** No usable authenticator right now. */
    UNAVAILABLE,

    /** There is no secure device lock, so Lockly cannot verify anyone. */
    BLOCKED,
}

data class LockScreenUiState(
    val packageName: String = "",
    val appLabel: String = "",
    val appIcon: ImageBitmap? = null,
    val phase: LockPhase = LockPhase.IDLE,
    /** A string resource describing the current error or status. */
    val messageRes: Int? = null,
    /** Pre-Android 11 devices show an explicit device-credential button. */
    val showCredentialFallback: Boolean = false,
    /** Whether a device credential exists at all. */
    val deviceSecure: Boolean = true,
    val biometricAvailable: Boolean = true,
)
