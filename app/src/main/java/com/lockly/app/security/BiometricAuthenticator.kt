package com.lockly.app.security

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.lockly.app.R
import java.util.concurrent.Executor

sealed interface BiometricEvent {
    data object Succeeded : BiometricEvent
    data object FailedAttempt : BiometricEvent
    data object Cancelled : BiometricEvent
    data object CredentialRequested : BiometricEvent
    data class Error(val code: Int) : BiometricEvent
    data class Unavailable(val managerStatus: Int) : BiometricEvent
}

/**
 * Thin wrapper around AndroidX BiometricPrompt.
 *
 * Biometric verification is performed entirely by the platform. Lockly only receives a
 * success/failure callback; it never has access to biometric material.
 */
class BiometricAuthenticator(
    private val activity: FragmentActivity,
) {
    private val executor: Executor = ContextCompat.getMainExecutor(activity)
    private var prompt: BiometricPrompt? = null

    val allowedAuthenticators: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK
        }

    val supportsCredentialInPrompt: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun canAuthenticate(): Int =
        BiometricManager.from(activity).canAuthenticate(allowedAuthenticators)

    fun authenticate(
        title: String,
        subtitle: String,
        description: String,
        onEvent: (BiometricEvent) -> Unit,
    ) {
        prompt?.cancelAuthentication()
        prompt = null

        val status = canAuthenticate()
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            onEvent(BiometricEvent.Unavailable(status))
            return
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setConfirmationRequired(false)
            .apply {
                if (supportsCredentialInPrompt) {
                    setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                } else {
                    setAllowedAuthenticators(BIOMETRIC_WEAK)
                    setNegativeButtonText(activity.getString(R.string.lock_use_device_pin))
                }
            }
            .build()

        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    prompt = null
                    onEvent(BiometricEvent.Succeeded)
                }

                override fun onAuthenticationFailed() {
                    // The prompt stays open so the user can try again.
                    onEvent(BiometricEvent.FailedAttempt)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    prompt = null
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED,
                        -> onEvent(BiometricEvent.Cancelled)

                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onEvent(BiometricEvent.CredentialRequested)

                        else -> onEvent(BiometricEvent.Error(errorCode))
                    }
                }
            },
        )
        prompt = biometricPrompt
        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (_: Exception) {
            prompt = null
            onEvent(BiometricEvent.Error(BiometricPrompt.ERROR_HW_UNAVAILABLE))
        }
    }

    fun cancel() {
        prompt?.cancelAuthentication()
        prompt = null
    }
}
