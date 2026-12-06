package com.lockly.app.security

enum class LockDecision {
    /** The foreground app may remain visible. */
    ALLOW,

    /** The foreground app is protected and no valid authorization exists. */
    LOCK,

    /** Nothing to do. */
    IGNORE,
}

/**
 * Pure, deterministic authorization state machine. Kept free of Android dependencies so the
 * security-critical rules can be unit tested.
 *
 * Rules:
 *  - Only one app may be authorized at a time.
 *  - Authorization survives brief app switches for the configured grace period.
 *  - Once the grace period expires while away, authorization is revoked permanently.
 *  - Removing an app from the protected set revokes any session for it.
 */
class AuthorizationPolicy {
    private var authorizedPackage: String? = null
    private var leftAtMillis: Long? = null

    @Synchronized
    fun authorize(packageName: String) {
        authorizedPackage = packageName
        leftAtMillis = null
    }

    @Synchronized
    fun revoke() {
        authorizedPackage = null
        leftAtMillis = null
    }

    @Synchronized
    fun isAuthorized(packageName: String): Boolean =
        authorizedPackage == packageName && leftAtMillis == null

    /**
     * Evaluates a foreground transition. [nowMillis] must come from a monotonic clock
     * (SystemClock.elapsedRealtime in production).
     */
    @Synchronized
    fun evaluate(
        foregroundPackage: String,
        lockedPackages: Set<String>,
        relockTimeoutMillis: Long,
        nowMillis: Long,
    ): LockDecision {
        val authorized = authorizedPackage
        if (authorized != null && authorized !in lockedPackages) {
            // The user unselected this app while a session existed.
            revoke()
            return if (foregroundPackage in lockedPackages) LockDecision.LOCK else LockDecision.IGNORE
        }

        val timeout = relockTimeoutMillis.coerceAtLeast(0L)

        if (foregroundPackage == authorizedPackage) {
            val left = leftAtMillis
            if (left != null && nowMillis - left >= timeout) {
                revoke()
                return if (foregroundPackage in lockedPackages) {
                    LockDecision.LOCK
                } else {
                    LockDecision.IGNORE
                }
            }
            leftAtMillis = null
            return LockDecision.ALLOW
        }

        if (authorizedPackage != null) {
            val left = leftAtMillis
            if (left == null) {
                leftAtMillis = nowMillis
            } else if (nowMillis - left >= timeout) {
                revoke()
            }
        }

        return if (foregroundPackage in lockedPackages) {
            LockDecision.LOCK
        } else {
            LockDecision.IGNORE
        }
    }
}
