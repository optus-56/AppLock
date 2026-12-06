package com.lockly.app.security

/**
 * Process-wide gate shared by the monitoring service and the lock activity.
 * Authorization is intentionally memory-only: if the process dies, the user is asked again.
 */
class AppLockManager(
    private val policy: AuthorizationPolicy = AuthorizationPolicy(),
) {
    fun authorize(packageName: String) = policy.authorize(packageName)

    fun revokeAll() = policy.revoke()

    fun isAuthorized(packageName: String): Boolean = policy.isAuthorized(packageName)

    fun onForeground(
        foregroundPackage: String,
        lockedPackages: Set<String>,
        relockTimeoutMillis: Long,
        nowMillis: Long,
    ): LockDecision = policy.evaluate(
        foregroundPackage = foregroundPackage,
        lockedPackages = lockedPackages,
        relockTimeoutMillis = relockTimeoutMillis,
        nowMillis = nowMillis,
    )
}
