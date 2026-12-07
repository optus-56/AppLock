package com.lockly.app.ui.lockscreen

import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.doOnPreDraw
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import com.lockly.app.LocklyApplication
import com.lockly.app.R
import com.lockly.app.data.preferences.LockRepository
import com.lockly.app.monitoring.LockCover
import com.lockly.app.monitoring.LockScreenState
import com.lockly.app.security.AppLockManager
import com.lockly.app.security.BiometricAuthenticator
import com.lockly.app.security.BiometricEvent
import com.lockly.app.system.ProtectionAccess
import com.lockly.app.ui.theme.LocklyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory cache of app labels and icons so repeat locks render instantly.
 */
object IconCache {
    private val labels = ConcurrentHashMap<String, String>()
    private val icons = ConcurrentHashMap<String, ImageBitmap>()

    fun label(pkg: String): String? = labels[pkg]
    fun icon(pkg: String): ImageBitmap? = icons[pkg]

    fun put(pkg: String, label: String, icon: ImageBitmap?) {
        labels[pkg] = label
        if (icon != null) icons[pkg] = icon
    }
}

/**
 * Full-screen verification surface shown above a protected app.
 *
 * Security properties:
 *  - It is a separate task and is excluded from Recents.
 *  - FLAG_SECURE blocks screenshots and screen recording of the lock screen.
 *  - Success is the only path that authorizes the target package. Cancel, failure, timeout,
 *    lockout, process death, and Back all leave the app locked.
 *  - Back closes the protected app (goes Home) instead of revealing it.
 */
class LockActivity : FragmentActivity() {

    private lateinit var appLockManager: AppLockManager
    private lateinit var authenticator: BiometricAuthenticator
    private lateinit var lockRepository: LockRepository

    private var targetPackage: String = ""
    private var appLabel: String = ""
    private var completed = false
    private var authInFlight = false
    private var autoPromptHandled = false
    private var credentialInFlight = false
    private var lastCredentialAttemptAt = 0L
    private var resumeGeneration = 0
    private var successJob: Job? = null
    private var targetGeneration = 0

    private var uiState by mutableStateOf(LockScreenUiState())

    private val credentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        credentialInFlight = false
        if (completed) return@registerForActivityResult
        if (result.resultCode == RESULT_OK) {
            onAuthenticated()
        } else {
            authInFlight = false
            updateState(
                phase = LockPhase.CANCELLED,
                messageRes = R.string.lock_error_cancelled,
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Remove the open/close animation so the protected app is not visible while the
        // lock screen animates in.
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setBackgroundDrawableResource(R.color.lockly_black)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val container = (application as LocklyApplication).container
        appLockManager = container.appLockManager
        lockRepository = container.lockRepository
        authenticator = BiometricAuthenticator(this)

        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (packageName.isBlank()) {
            finish()
            return
        }
        loadTarget(packageName)
        debug("created target=$packageName phase=${uiState.phase} secure=${uiState.deviceSecure}")

        setContent {
            LocklyTheme {
                LockScreen(
                    state = uiState,
                    onAuthenticate = { startAuthentication() },
                    onUseDeviceCredential = { launchDeviceCredential(force = true) },
                    onClose = { closeProtectedApp() },
                    onOpenSecuritySettings = {
                        ProtectionAccess.openSecuritySettings(this)
                    },
                )
            }
        }

        onBackPressedDispatcher.addCallback(this) {
            closeProtectedApp()
        }

        LockScreenState.onShown(packageName)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (packageName.isBlank()) return
        // A credential result must stay attached to the app named in its prompt.
        if (credentialInFlight) return
        if (packageName == targetPackage && !completed) {
            setIntent(intent)
            return
        }

        setIntent(intent)
        successJob?.cancel()
        authenticator.cancel()
        authInFlight = false
        completed = false
        autoPromptHandled = false
        credentialInFlight = false
        loadTarget(packageName)
        LockScreenState.onShown(packageName)
        maybeAutoPrompt()
    }

    override fun onResume() {
        super.onResume()
        resumeGeneration++
        // Wait for an actual draw, rather than counting vsync callbacks while startup is busy.
        // The next animation callback runs after this frame has been submitted for display.
        window.decorView.doOnPreDraw { view ->
            view.postOnAnimation {
                if (!isFinishing && !isDestroyed) LockCover.hide()
            }
        }
        if (completed) return

        lifecycleScope.launch {
            val settings = (application as LocklyApplication).container
                .lockRepository.currentSettings()
            if (!settings.protectionEnabled || targetPackage !in settings.lockedPackages) {
                // Protection was switched off or this app was unselected while the lock
                // screen was visible. Nothing left to guard.
                debug("finish: protection=${settings.protectionEnabled} locked=${targetPackage in settings.lockedPackages}")
                finish()
                return@launch
            }
            if (!ProtectionAccess.isDeviceSecure(this@LockActivity)) {
                updateState(
                    phase = LockPhase.BLOCKED,
                    messageRes = R.string.lock_no_screen_lock_body,
                    deviceSecure = false,
                )
                return@launch
            }
            if (uiState.phase == LockPhase.BLOCKED) {
                // The user may have just returned from adding a screen lock.
                updateState(
                    phase = LockPhase.IDLE,
                    messageRes = R.string.lock_tap_biometric,
                    deviceSecure = true,
                    biometricAvailable = authenticator.canAuthenticate() ==
                        BiometricManager.BIOMETRIC_SUCCESS,
                )
                autoPromptHandled = false
            }
            maybeAutoPrompt()
        }
    }

    override fun onPause() {
        super.onPause()
        debug("paused finishing=$isFinishing completed=$completed")
        if (isFinishing) {
            authenticator.cancel()
        }
    }

    override fun onStop() {
        super.onStop()
        // If the user leaves the lock screen (Home, Recents, screen off) we do not keep a
        // dangling "visible" flag that would stop the service from locking other apps. The
        // device-credential flow is the one legitimate reason to be stopped while still active.
        debug(
            "stopped changingConfig=$isChangingConfigurations completed=$completed " +
                "credential=$credentialInFlight phase=${uiState.phase}",
        )
        if (isChangingConfigurations) return
        if (completed) {
            // Leaving during the success message cancels any pending authorization.
            successJob?.cancel()
            if (!isFinishing) finish()
            return
        }
        if (credentialInFlight) {
            val generation = resumeGeneration
            lifecycleScope.launch {
                delay(CREDENTIAL_WATCHDOG_MS)
                if (generation == resumeGeneration &&
                    credentialInFlight &&
                    !completed &&
                    !isFinishing
                ) {
                    credentialInFlight = false
                    finish()
                }
            }
            return
        }
        authenticator.cancel()
        finish()
    }

    override fun onDestroy() {
        debug("destroyed changingConfig=$isChangingConfigurations completed=$completed")
        authenticator.cancel()
        if (!isChangingConfigurations && LockScreenState.visiblePackage == targetPackage) {
            LockScreenState.onHidden()
        }
        super.onDestroy()
    }

    /**
     * Shows the lock UI immediately. Label and icon come from [IconCache] when available;
     * otherwise they are loaded off the main thread and filled in once ready.
     */
    private fun loadTarget(packageName: String) {
        targetGeneration++
        targetPackage = packageName

        val cachedLabel = IconCache.label(packageName)
        val cachedIcon = IconCache.icon(packageName)
        appLabel = cachedLabel ?: packageName

        // Drop any icon left over from a previously shown package.
        if (cachedIcon == null) {
            uiState = uiState.copy(appIcon = null)
        }

        val deviceSecure = ProtectionAccess.isDeviceSecure(this)

        updateState(
            packageName = packageName,
            appLabel = appLabel,
            appIcon = cachedIcon,
            phase = if (deviceSecure) LockPhase.IDLE else LockPhase.BLOCKED,
            messageRes = if (deviceSecure) R.string.lock_tap_biometric else R.string.lock_no_screen_lock_body,
            showCredentialFallback = Build.VERSION.SDK_INT < Build.VERSION_CODES.R,
            deviceSecure = deviceSecure,
        )

        if (cachedLabel != null && cachedIcon != null) return

        val pm = packageManager
        lifecycleScope.launch(Dispatchers.Default) {
            val info = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
            val label = info?.let {
                runCatching { pm.getApplicationLabel(it).toString() }.getOrNull()
            }?.takeIf { it.isNotBlank() } ?: packageName
            val icon = info?.let {
                runCatching {
                    pm.getApplicationIcon(it)
                        .toBitmap(width = 144, height = 144)
                        .asImageBitmap()
                }.getOrNull()
            }
            IconCache.put(packageName, label, icon)

            withContext(Dispatchers.Main) {
                // Ignore stale results if the target changed while loading.
                if (targetPackage != packageName) return@withContext
                appLabel = label
                // Copy directly so we don't clear the current status message or phase.
                uiState = uiState.copy(
                    appLabel = label,
                    appIcon = icon ?: uiState.appIcon,
                )
            }
        }
    }

    private fun maybeAutoPrompt() {
        if (completed || authInFlight || autoPromptHandled) return
        autoPromptHandled = true
        if (uiState.phase == LockPhase.BLOCKED) return
        debug("auto prompt scheduled")
        // Give the window a moment to become resumed before BiometricPrompt attaches.
        window.decorView.postDelayed({
            if (!isFinishing && !completed && !isDestroyed) {
                startAuthentication()
            }
        }, AUTO_PROMPT_DELAY_MS)
    }

    private fun startAuthentication() {
        if (completed || authInFlight) return
        if (credentialInFlight) return

        if (!ProtectionAccess.isDeviceSecure(this)) {
            updateState(
                phase = LockPhase.BLOCKED,
                messageRes = R.string.lock_no_screen_lock_body,
                deviceSecure = false,
            )
            return
        }

        val status = authenticator.canAuthenticate()
        debug("auth requested status=$status credentialInPrompt=${authenticator.supportsCredentialInPrompt}")
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            val biometricAvailable = false
            updateState(
                phase = LockPhase.UNAVAILABLE,
                messageRes = statusMessage(status),
                biometricAvailable = biometricAvailable,
            )
            if (!authenticator.supportsCredentialInPrompt) {
                // Android 9-10 cannot combine biometrics and device credential in one prompt.
                launchDeviceCredential()
            }
            return
        }

        authInFlight = true
        updateState(
            phase = LockPhase.AUTHENTICATING,
            messageRes = null,
            biometricAvailable = true,
        )

        val generation = targetGeneration
        authenticator.authenticate(
            title = getString(R.string.lock_biometric_prompt_title, appLabel),
            subtitle = getString(R.string.lock_biometric_prompt_subtitle),
            description = getString(R.string.lock_biometric_prompt_description),
        ) { event ->
            if (generation != targetGeneration || isFinishing || isDestroyed) return@authenticate
            authInFlight = false
            debug("auth event=$event")
            when (event) {
                is BiometricEvent.Succeeded -> onAuthenticated()

                is BiometricEvent.FailedAttempt -> updateState(
                    phase = LockPhase.FAILED,
                    messageRes = R.string.lock_error_failed,
                )

                is BiometricEvent.Cancelled -> updateState(
                    phase = LockPhase.CANCELLED,
                    messageRes = R.string.lock_error_cancelled,
                )

                is BiometricEvent.CredentialRequested -> launchDeviceCredential()

                is BiometricEvent.Unavailable -> {
                    updateState(
                        phase = LockPhase.UNAVAILABLE,
                        messageRes = statusMessage(event.managerStatus),
                        biometricAvailable = false,
                    )
                    if (!authenticator.supportsCredentialInPrompt) {
                        launchDeviceCredential()
                    }
                }

                is BiometricEvent.Error -> handlePromptError(event.code)
            }
        }
    }

    private fun handlePromptError(code: Int) {
        val message = when (code) {
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_CANCELED,
            -> R.string.lock_error_cancelled

            BiometricPrompt.ERROR_NEGATIVE_BUTTON -> {
                launchDeviceCredential()
                return
            }

            BiometricPrompt.ERROR_LOCKOUT -> R.string.lock_error_lockout
            BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> R.string.lock_error_lockout_permanent
            BiometricPrompt.ERROR_NO_BIOMETRICS -> R.string.lock_error_none_enrolled
            BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED -> R.string.lock_error_security_update
            BiometricPrompt.ERROR_TIMEOUT -> R.string.lock_error_timeout
            BiometricPrompt.ERROR_HW_NOT_PRESENT,
            BiometricPrompt.ERROR_HW_UNAVAILABLE,
            -> R.string.lock_error_unavailable

            else -> R.string.lock_error_generic
        }

        val needsCredential = Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
            (code == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                code == BiometricPrompt.ERROR_LOCKOUT ||
                code == BiometricPrompt.ERROR_LOCKOUT_PERMANENT)

        updateState(
            phase = if (message == R.string.lock_error_cancelled) {
                LockPhase.CANCELLED
            } else {
                LockPhase.FAILED
            },
            messageRes = message,
        )

        if (needsCredential) {
            launchDeviceCredential()
        }
    }

    private fun launchDeviceCredential(force: Boolean = false) {
        if (completed || credentialInFlight) return
        val keyguardManager = getSystemService<KeyguardManager>()
        if (keyguardManager == null || !keyguardManager.isDeviceSecure) {
            updateState(
                phase = LockPhase.BLOCKED,
                messageRes = R.string.lock_no_screen_lock_body,
                deviceSecure = false,
            )
            return
        }

        val now = System.currentTimeMillis()
        if (force) {
            lastCredentialAttemptAt = now
        } else if (now - lastCredentialAttemptAt < CREDENTIAL_RETRY_GUARD_MS) {
            return
        } else {
            lastCredentialAttemptAt = now
        }

        authenticator.cancel()
        val credentialIntent = keyguardManager.createConfirmDeviceCredentialIntent(
            getString(R.string.lock_device_credential_title),
            getString(R.string.lock_device_credential_desc),
        )
        if (credentialIntent == null) {
            updateState(
                phase = LockPhase.BLOCKED,
                messageRes = R.string.lock_no_screen_lock_body,
                deviceSecure = false,
            )
            return
        }

        credentialInFlight = true
        debug("launching device credential force=$force")
        updateState(phase = LockPhase.AUTHENTICATING, messageRes = null)
        val launched = runCatching { credentialLauncher.launch(credentialIntent) }.isSuccess
        if (!launched) {
            credentialInFlight = false
            authInFlight = false
            updateState(
                phase = LockPhase.UNAVAILABLE,
                messageRes = R.string.lock_error_unavailable,
            )
        }
    }

    private fun onAuthenticated() {
        if (completed) return
        debug("authenticated; granting after policy re-check")
        completed = true
        authInFlight = false
        credentialInFlight = false
        authenticator.cancel()
        updateState(phase = LockPhase.SUCCESS, messageRes = R.string.lock_unlocked)
        successJob = lifecycleScope.launch {
            delay(SUCCESS_VISIBLE_MS)
            // Re-check the persisted policy before granting access: protection may have been
            // switched off or this app unselected while the prompt was open. Also refuse to
            // authorize if the screen went off, which always requires a new verification.
            val settings = lockRepository.currentSettings()
            val interactive = getSystemService<PowerManager>()?.isInteractive != false
            if (!isFinishing && interactive && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                settings.protectionEnabled &&
                targetPackage in settings.lockedPackages
            ) {
                appLockManager.authorize(targetPackage)
            }
            finish()
        }
    }

    private fun closeProtectedApp() {
        debug("close requested")
        authenticator.cancel()
        if (credentialInFlight) return
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val opened = runCatching { startActivity(home) }.isSuccess
        if (!opened) {
            Toast.makeText(this, R.string.lock_error_unavailable, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    private fun statusMessage(status: Int): Int = when (status) {
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> R.string.lock_error_none_enrolled
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> R.string.lock_error_unavailable
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> R.string.lock_error_unavailable
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
            R.string.lock_error_security_update

        else -> R.string.lock_error_unavailable
    }

    private fun debug(message: String) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d(TAG, message)
        }
    }

    private fun updateState(
        packageName: String? = null,
        appLabel: String? = null,
        appIcon: ImageBitmap? = null,
        phase: LockPhase? = null,
        messageRes: Int? = null,
        showCredentialFallback: Boolean? = null,
        deviceSecure: Boolean? = null,
        biometricAvailable: Boolean? = null,
    ) {
        uiState = uiState.copy(
            packageName = packageName ?: uiState.packageName,
            appLabel = appLabel ?: uiState.appLabel,
            appIcon = appIcon ?: uiState.appIcon,
            phase = phase ?: uiState.phase,
            messageRes = messageRes,
            showCredentialFallback = showCredentialFallback ?: uiState.showCredentialFallback,
            deviceSecure = deviceSecure ?: uiState.deviceSecure,
            biometricAvailable = biometricAvailable ?: uiState.biometricAvailable,
        )
    }

    companion object {
        private const val TAG = "LocklyLock"
        private const val EXTRA_PACKAGE = "extra_package"
        private const val AUTO_PROMPT_DELAY_MS = 100L
        private const val CREDENTIAL_RETRY_GUARD_MS = 1_200L
        private const val CREDENTIAL_WATCHDOG_MS = 90_000L
        private const val SUCCESS_VISIBLE_MS = 380L

        fun createIntent(
            context: android.content.Context,
            packageName: String,
        ): Intent =
            Intent(context, LockActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE, packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
