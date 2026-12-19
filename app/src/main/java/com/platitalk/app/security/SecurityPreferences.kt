package com.platitalk.app.security

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.platitalkSecurityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "platitalk_security_prefs"
)

enum class AutoLockTimeout(val seconds: Int, val label: String) {
    IMMEDIATE(0, "Inmediato"),
    ONE_MINUTE(60, "1 min"),
    FIVE_MINUTES(300, "5 min");

    companion object {
        fun fromSeconds(seconds: Int): AutoLockTimeout =
            entries.firstOrNull { it.seconds == seconds } ?: IMMEDIATE
    }
}

@Immutable
data class SecuritySettings(
    val appLockEnabled: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val screenSecurityEnabled: Boolean = false,
    val hideAmountsInNotifications: Boolean = false,
    val allowQuickReplyWhenLocked: Boolean = true
)

/**
 * Device-local security preferences stored in a dedicated DataStore excluded from
 * Android cloud backup and device-to-device transfers.
 */
@Singleton
class SecurityPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val AUTO_LOCK_TIMEOUT_SECONDS = intPreferencesKey("auto_lock_timeout_seconds")
        val SCREEN_SECURITY_ENABLED = booleanPreferencesKey("screen_security_enabled")
        val HIDE_AMOUNTS_IN_NOTIFICATIONS = booleanPreferencesKey("hide_amounts_in_notifications")
        val ALLOW_QUICK_REPLY_WHEN_LOCKED = booleanPreferencesKey("allow_quick_reply_when_locked")
    }

    val settings: Flow<SecuritySettings> = context.platitalkSecurityDataStore.data.map { prefs ->
        SecuritySettings(
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            autoLockTimeout = AutoLockTimeout.fromSeconds(
                prefs[Keys.AUTO_LOCK_TIMEOUT_SECONDS] ?: AutoLockTimeout.IMMEDIATE.seconds
            ),
            screenSecurityEnabled = prefs[Keys.SCREEN_SECURITY_ENABLED] ?: false,
            hideAmountsInNotifications = prefs[Keys.HIDE_AMOUNTS_IN_NOTIFICATIONS] ?: false,
            allowQuickReplyWhenLocked = prefs[Keys.ALLOW_QUICK_REPLY_WHEN_LOCKED] ?: true
        )
    }

    suspend fun getSnapshot(): SecuritySettings = settings.first()

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.platitalkSecurityDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        context.platitalkSecurityDataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT_SECONDS] = timeout.seconds }
    }

    suspend fun setScreenSecurityEnabled(enabled: Boolean) {
        context.platitalkSecurityDataStore.edit { it[Keys.SCREEN_SECURITY_ENABLED] = enabled }
    }

    suspend fun setHideAmountsInNotifications(enabled: Boolean) {
        context.platitalkSecurityDataStore.edit { it[Keys.HIDE_AMOUNTS_IN_NOTIFICATIONS] = enabled }
    }

    suspend fun setAllowQuickReplyWhenLocked(allowed: Boolean) {
        context.platitalkSecurityDataStore.edit { it[Keys.ALLOW_QUICK_REPLY_WHEN_LOCKED] = allowed }
    }
}
