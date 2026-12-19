package com.platitalk.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetPreferencesState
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
        val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_TIMES = stringPreferencesKey("reminder_times")
        val REMINDER_DAYS = stringPreferencesKey("reminder_days")
        val REMINDER_SMART_MODE = booleanPreferencesKey("reminder_smart_mode")
        val REMINDER_QUICK_REPLY = booleanPreferencesKey("reminder_quick_reply")

        // Progressive Budget & Financial Coach state
        val BUDGET_UNLOCKED = booleanPreferencesKey("budget_unlocked")
        val BUDGET_UNLOCK_CELEBRATED = booleanPreferencesKey("budget_unlock_celebrated")
        val BUDGET_HIGHEST_TIER_NOTIFIED = intPreferencesKey("budget_highest_tier_notified")
        val BUDGET_COACH_TONE = stringPreferencesKey("budget_coach_tone")
        val BUDGET_NOTIFICATIONS_ENABLED = booleanPreferencesKey("budget_notifications_enabled")
        val BUDGET_NOTIFIED_EVENTS_MONTH = stringPreferencesKey("budget_notified_events_month")
        val BUDGET_NOTIFIED_EVENTS = stringSetPreferencesKey("budget_notified_events")
        val BUDGET_LAST_VERDICT_MONTH = stringPreferencesKey("budget_last_verdict_month")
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

        val coachTone = prefs[Keys.BUDGET_COACH_TONE]
            ?.let { name -> BudgetCoachTone.entries.firstOrNull { it.name == name } }
            ?: BudgetCoachTone.CON_CARACTER

        UserPreferences(
            themeMode = theme,
            glassIntensity = intensity,
            reduceTransparency = prefs[Keys.REDUCE_TRANSPARENCY] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            reminderConfig = ReminderConfig(
                enabled = prefs[Keys.REMINDERS_ENABLED] ?: false,
                times = times,
                daysOfWeek = days,
                smartModeOnlyIfNoEntriesToday = prefs[Keys.REMINDER_SMART_MODE] ?: true,
                quickReplyEnabled = prefs[Keys.REMINDER_QUICK_REPLY] ?: true
            ),
            budget = BudgetPreferencesState(
                unlocked = prefs[Keys.BUDGET_UNLOCKED] ?: false,
                unlockCelebrated = prefs[Keys.BUDGET_UNLOCK_CELEBRATED] ?: false,
                highestTierNotified = prefs[Keys.BUDGET_HIGHEST_TIER_NOTIFIED] ?: 0,
                coachTone = coachTone,
                notificationsEnabled = prefs[Keys.BUDGET_NOTIFICATIONS_ENABLED] ?: true,
                notifiedEventsMonth = prefs[Keys.BUDGET_NOTIFIED_EVENTS_MONTH] ?: "",
                notifiedEvents = prefs[Keys.BUDGET_NOTIFIED_EVENTS] ?: emptySet(),
                lastVerdictMonth = prefs[Keys.BUDGET_LAST_VERDICT_MONTH] ?: ""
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

    suspend fun setReduceTransparency(enabled: Boolean) {
        context.platitalkDataStore.edit { it[Keys.REDUCE_TRANSPARENCY] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.platitalkDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setBudgetCoachTone(tone: BudgetCoachTone) {
        context.platitalkDataStore.edit { it[Keys.BUDGET_COACH_TONE] = tone.name }
    }

    suspend fun setBudgetNotificationsEnabled(enabled: Boolean) {
        context.platitalkDataStore.edit { it[Keys.BUDGET_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun markBudgetUnlocked(initialTierLevel: Int) {
        context.platitalkDataStore.edit { prefs ->
            prefs[Keys.BUDGET_UNLOCKED] = true
            val currentHighest = prefs[Keys.BUDGET_HIGHEST_TIER_NOTIFIED] ?: 0
            if (initialTierLevel > currentHighest) {
                prefs[Keys.BUDGET_HIGHEST_TIER_NOTIFIED] = initialTierLevel
            }
        }
    }

    suspend fun markBudgetUnlockCelebrated() {
        context.platitalkDataStore.edit { it[Keys.BUDGET_UNLOCK_CELEBRATED] = true }
    }

    suspend fun updateBudgetHighestTierNotified(tierLevel: Int) {
        context.platitalkDataStore.edit { prefs ->
            val current = prefs[Keys.BUDGET_HIGHEST_TIER_NOTIFIED] ?: 0
            if (tierLevel > current) {
                prefs[Keys.BUDGET_HIGHEST_TIER_NOTIFIED] = tierLevel
            }
        }
    }

    suspend fun recordBudgetNotifiedEvents(monthKey: String, eventKeys: Set<String>) {
        if (eventKeys.isEmpty()) return
        context.platitalkDataStore.edit { prefs ->
            val prevMonth = prefs[Keys.BUDGET_NOTIFIED_EVENTS_MONTH] ?: ""
            val existing = if (prevMonth == monthKey) {
                prefs[Keys.BUDGET_NOTIFIED_EVENTS] ?: emptySet()
            } else {
                emptySet()
            }
            prefs[Keys.BUDGET_NOTIFIED_EVENTS_MONTH] = monthKey
            prefs[Keys.BUDGET_NOTIFIED_EVENTS] = existing + eventKeys
        }
    }

    suspend fun markBudgetVerdictMonth(monthKey: String) {
        context.platitalkDataStore.edit { it[Keys.BUDGET_LAST_VERDICT_MONTH] = monthKey }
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
