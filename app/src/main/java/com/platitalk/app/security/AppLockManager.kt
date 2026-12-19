package com.platitalk.app.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates app lock state across foreground/background transitions using monotonic
 * elapsed time (immune to wall-clock changes) and supports temporary lock suppression
 * for in-app system flows such as SAF file pickers and permission dialogs.
 */
@Singleton
class AppLockManager internal constructor(
    private val elapsedRealtimeProvider: () -> Long
) {
    @Inject
    constructor() : this({ SystemClock.elapsedRealtime() })

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var hasUnlockedInSession = false
    private var backgroundedAtElapsedMs: Long? = null
    private var suppressNextBackgroundLock = false

    /**
     * Synchronizes lock state once [SecuritySettings] are loaded on cold launch or setting change.
     */
    fun syncInitialState(lockEnabled: Boolean) {
        if (!lockEnabled) {
            _isLocked.value = false
            backgroundedAtElapsedMs = null
            return
        }
        if (!hasUnlockedInSession) {
            _isLocked.value = true
        }
    }

    /**
     * Called when the activity is stopped (not for configuration changes like rotation).
     */
    fun onActivityStopped(lockEnabled: Boolean, isChangingConfigurations: Boolean) {
        if (isChangingConfigurations || !lockEnabled) return
        if (suppressNextBackgroundLock) {
            suppressNextBackgroundLock = false
            backgroundedAtElapsedMs = null
            return
        }
        backgroundedAtElapsedMs = elapsedRealtimeProvider()
    }

    /**
     * Called when the activity returns to the foreground.
     */
    fun onActivityStarted(lockEnabled: Boolean, timeout: AutoLockTimeout) {
        // Clear any unconsumed suppression flag once the user is back in the app.
        suppressNextBackgroundLock = false

        if (!lockEnabled) {
            _isLocked.value = false
            backgroundedAtElapsedMs = null
            return
        }

        if (!hasUnlockedInSession) {
            _isLocked.value = true
            return
        }

        val leftAt = backgroundedAtElapsedMs
        backgroundedAtElapsedMs = null
        if (leftAt != null) {
            val elapsedMs = (elapsedRealtimeProvider() - leftAt).coerceAtLeast(0L)
            val thresholdMs = timeout.seconds * 1000L
            if (elapsedMs >= thresholdMs) {
                _isLocked.value = true
            }
        }
    }

    /**
     * Prevents the very next `onStop` (e.g., launching Android SAF document picker or permission prompt)
     * from triggering a redundant lock prompt upon immediate return.
     */
    fun suppressNextBackgroundLock() {
        suppressNextBackgroundLock = true
    }

    fun markUnlocked() {
        hasUnlockedInSession = true
        backgroundedAtElapsedMs = null
        _isLocked.value = false
    }

    fun lockNow() {
        backgroundedAtElapsedMs = null
        _isLocked.value = true
    }

    fun onLockEnabledToggled(enabled: Boolean) {
        if (enabled) {
            // The user just authenticated to turn App Lock on, so keep current session unlocked.
            hasUnlockedInSession = true
            backgroundedAtElapsedMs = null
            _isLocked.value = false
        } else {
            hasUnlockedInSession = false
            backgroundedAtElapsedMs = null
            _isLocked.value = false
        }
    }
}
