package com.lockly.app.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorizationPolicyTest {

    private val protectedApps = setOf("com.example.bank", "com.example.photos")
    private val thirtySeconds = 30_000L

    private fun AuthorizationPolicy.evaluate(
        packageName: String,
        now: Long,
        locked: Set<String> = protectedApps,
        timeout: Long = thirtySeconds,
    ) = evaluate(
        foregroundPackage = packageName,
        lockedPackages = locked,
        relockTimeoutMillis = timeout,
        nowMillis = now,
    )

    @Test
    fun `protected app without authorization must lock`() {
        val policy = AuthorizationPolicy()
        assertEquals(LockDecision.LOCK, policy.evaluate("com.example.bank", now = 1_000L))
    }

    @Test
    fun `non protected app is ignored`() {
        val policy = AuthorizationPolicy()
        assertEquals(LockDecision.IGNORE, policy.evaluate("com.example.notes", now = 1_000L))
    }

    @Test
    fun `successful authorization allows the same app`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertTrue(policy.isAuthorized("com.example.bank"))
        assertEquals(LockDecision.ALLOW, policy.evaluate("com.example.bank", now = 1_000L))
    }

    @Test
    fun `authorization never carries over to another protected app`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(LockDecision.LOCK, policy.evaluate("com.example.photos", now = 1_000L))
        assertFalse(policy.isAuthorized("com.example.photos"))
    }

    @Test
    fun `brief app switch inside the grace period keeps authorization`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        // User checks a notification or another app briefly.
        assertEquals(LockDecision.IGNORE, policy.evaluate("com.example.notes", now = 1_000L))
        assertEquals(LockDecision.ALLOW, policy.evaluate("com.example.bank", now = 20_000L))
        assertTrue(policy.isAuthorized("com.example.bank"))
    }

    @Test
    fun `returning after the grace period requires a new verification`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(LockDecision.IGNORE, policy.evaluate("com.example.notes", now = 1_000L))
        // Still away when the timeout expires.
        assertEquals(LockDecision.IGNORE, policy.evaluate("com.example.notes", now = 31_000L))

        assertEquals(LockDecision.LOCK, policy.evaluate("com.example.bank", now = 31_400L))
        assertFalse(policy.isAuthorized("com.example.bank"))
    }

    @Test
    fun `returning exactly at the timeout boundary relocks`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(LockDecision.IGNORE, policy.evaluate("com.example.notes", now = 1_000L))
        assertEquals(
            LockDecision.LOCK,
            policy.evaluate("com.example.bank", now = 1_000L + thirtySeconds),
        )
    }

    @Test
    fun `immediate mode relocks on the next observed transition`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(
            LockDecision.IGNORE,
            policy.evaluate("com.example.notes", now = 1_000L, timeout = 0L),
        )
        assertEquals(
            LockDecision.LOCK,
            policy.evaluate("com.example.bank", now = 1_350L, timeout = 0L),
        )
    }

    @Test
    fun `unselecting an authorized app revokes its session`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        val remaining = setOf("com.example.photos")
        assertEquals(
            LockDecision.LOCK,
            policy.evaluate("com.example.photos", now = 1_000L, locked = remaining),
        )
        assertFalse(policy.isAuthorized("com.example.bank"))
    }

    @Test
    fun `revoke clears authorization immediately`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")
        policy.revoke()

        assertFalse(policy.isAuthorized("com.example.bank"))
        assertEquals(LockDecision.LOCK, policy.evaluate("com.example.bank", now = 2_000L))
    }

    @Test
    fun `switching from authorized app to a locked app locks the new app`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(
            LockDecision.LOCK,
            policy.evaluate("com.example.photos", now = 1_000L),
        )
        // The original authorization is still recoverable inside the grace period.
        assertEquals(
            LockDecision.ALLOW,
            policy.evaluate("com.example.bank", now = 2_000L),
        )
    }

    @Test
    fun `authorization for an app that is no longer protected is dropped`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        val empty = emptySet<String>()
        assertEquals(
            LockDecision.IGNORE,
            policy.evaluate("com.example.notes", now = 1_000L, locked = empty),
        )
        assertFalse(policy.isAuthorized("com.example.bank"))
    }

    @Test
    fun `sub-second roundtrip in immediate mode relocks when intermediate transition is fed`() {
        val policy = AuthorizationPolicy()
        policy.authorize("com.example.bank")

        assertEquals(
            LockDecision.IGNORE,
            policy.evaluate("com.sec.android.app.launcher", now = 1_000L, timeout = 0L),
        )
        assertEquals(
            LockDecision.LOCK,
            policy.evaluate("com.example.bank", now = 1_150L, timeout = 0L),
        )
    }
}
