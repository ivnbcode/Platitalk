package com.platitalk.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.ReminderConfig
import com.platitalk.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.platitalkDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "platitalk_preferences"
)

@Singleton
class PreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GLASS_INTENSITY = stringPreferencesKey("glass_intensity")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_TIMES = stringPreferencesKey("reminder_times")
        val REMINDER_DAYS = stringPreferencesKey("reminder_days")
        val REMINDER_SMART_MODE = booleanPreferencesKey("reminder_smart_mode")
        val REMINDER_QUICK_REPLY = booleanPreferencesKey("reminder_quick_reply")
    }

    val userPreferences: Flow<UserPreferences> = context.platitalkDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]
            ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
            ?: AppThemeMode.SISTEMA

        val intensity = prefs[Keys.GLASS_INTENSITY]
            ?.let { name -> GlassIntensity.entries.firstOrNull { it.name == name } }
            ?: GlassIntensity.EQUILIBRADO

        val times = prefs[Keys.REMINDER_TIMES]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.matches(Regex("^\\d{2}:\\d{2}$")) }
            ?.distinct()
            ?.sorted()
            ?: listOf("13:30", "20:30")

        val days = prefs[Keys.REMINDER_DAYS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it in 1..7 }
            ?.toSet()
            ?: setOf(1, 2, 3, 4, 5, 6, 7)

        UserPreferences(
            themeMode = theme,
            glassIntensity = intensity,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            reminderConfig = ReminderConfig(
                enabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
                times = times,
                daysOfWeek = days,
                smartModeOnlyIfNoEntriesToday = prefs[Keys.REMINDER_SMART_MODE] ?: true,
                quickReplyEnabled = prefs[Keys.REMINDER_QUICK_REPLY] ?: true
            )
        )
    }

    suspend fun getSnapshot(): UserPreferences = userPreferences.first()

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.platitalkDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGlassIntensity(intensity: GlassIntensity) {
        context.platitalkDataStore.edit { it[Keys.GLASS_INTENSITY] = intensity.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.platitalkDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun updateReminderConfig(transform: (ReminderConfig) -> ReminderConfig): ReminderConfig {
        var updated = ReminderConfig()
        context.platitalkDataStore.edit { prefs ->
            val currentTimes = prefs[Keys.REMINDER_TIMES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.matches(Regex("^\\d{2}:\\d{2}$")) }
                ?: listOf("13:30", "20:30")
            val currentDays = prefs[Keys.REMINDER_DAYS]
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.filter { it in 1..7 }
                ?.toSet()
                ?: setOf(1, 2, 3, 4, 5, 6, 7)

            val current = ReminderConfig(
                enabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
                times = currentTimes,
                daysOfWeek = currentDays,
                smartModeOnlyIfNoEntriesToday = prefs[Keys.REMINDER_SMART_MODE] ?: true,
                quickReplyEnabled = prefs[Keys.REMINDER_QUICK_REPLY] ?: true
            )
            updated = transform(current)
            prefs[Keys.REMINDERS_ENABLED] = updated.enabled
            prefs[Keys.REMINDER_TIMES] = updated.times.distinct().sorted().joinToString(",")
            prefs[Keys.REMINDER_DAYS] = updated.daysOfWeek.sorted().joinToString(",")
            prefs[Keys.REMINDER_SMART_MODE] = updated.smartModeOnlyIfNoEntriesToday
            prefs[Keys.REMINDER_QUICK_REPLY] = updated.quickReplyEnabled
        }
        return updated
    }
}
