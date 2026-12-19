package com.platitalk.app.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockManagerTest {

    @Test
    fun `locks on cold launch when enabled and unlocks cleanly`() {
        var nowMs = 1_000L
        val manager = AppLockManager { nowMs }

        manager.syncInitialState(lockEnabled = true)
        assertTrue(manager.isLocked.value)

        manager.markUnlocked()
        assertFalse(manager.isLocked.value)
    }

    @Test
    fun `respects timeout duration and ignores configuration changes`() {
        var nowMs = 10_000L
        val manager = AppLockManager { nowMs }
        manager.syncInitialState(lockEnabled = true)
        manager.markUnlocked()

        // Rotation / configuration change must NOT trigger lock
        manager.onActivityStopped(lockEnabled = true, isChangingConfigurations = true)
        nowMs += 120_000L
        manager.onActivityStarted(lockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertFalse(manager.isLocked.value)

        // Real background below 1 minute threshold stays unlocked
        manager.onActivityStopped(lockEnabled = true, isChangingConfigurations = false)
        nowMs += 30_000L
        manager.onActivityStarted(lockEnabled = true, timeout = AutoLockTimeout.ONE_MINUTE)
        assertFalse(manager.isLocked.value)

        // Real background >= 1 minute threshold locks
        manager.onActivityStopped(lockEnabled = true, isChangingConfigurations = false)
        nowMs += 60_000L
        manager.onActivityStarted(lockEnabled = true, timeout = AutoLockTimeout.ONE_MINUTE)
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `suppressNextBackgroundLock skips one background transition for SAF pickers`() {
        var nowMs = 5_000L
        val manager = AppLockManager { nowMs }
        manager.syncInitialState(lockEnabled = true)
        manager.markUnlocked()

        manager.suppressNextBackgroundLock()
        manager.onActivityStopped(lockEnabled = true, isChangingConfigurations = false)
        nowMs += 10_000L
        manager.onActivityStarted(lockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertFalse(manager.isLocked.value)

        // Subsequent normal background transition DOES lock immediately
        manager.onActivityStopped(lockEnabled = true, isChangingConfigurations = false)
        nowMs += 100L
        manager.onActivityStarted(lockEnabled = true, timeout = AutoLockTimeout.IMMEDIATE)
        assertTrue(manager.isLocked.value)
    }
}
