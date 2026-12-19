package com.platitalk.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.security.SecurityPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var preferencesDataStore: PreferencesDataStore
    @Inject lateinit var securityPreferences: SecurityPreferences
    @Inject lateinit var transactionRepository: TransactionRepository
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var reminderScheduler: ReminderScheduler

    companion object {
        const val ACTION_DAILY_REMINDER = "com.platitalk.app.ACTION_DAILY_REMINDER"
        const val ACTION_SNOOZE_1H = "com.platitalk.app.ACTION_SNOOZE_1H"
        const val EXTRA_SLOT_TIME = "extra_slot_time"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SNOOZE_1H) {
            notificationHelper.dismissReminderNotification()
            reminderScheduler.scheduleSnoozeOneHour()
            return
        }

        val pendingResult = goAsync()
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = preferencesDataStore.getSnapshot()
                val security = securityPreferences.getSnapshot()
                val config = prefs.reminderConfig
                if (!config.enabled && !isSnooze) return@launch

                val today = LocalDate.now()
                val todayIso = today.format(DateTimeFormatter.ISO_LOCAL_DATE)

                val shouldSkipSmart = config.smartModeOnlyIfNoEntriesToday &&
                    transactionRepository.countByDate(todayIso) > 0

                if (!shouldSkipSmart) {
                    val effectiveQuickReply = config.quickReplyEnabled &&
                        (!security.appLockEnabled || security.allowQuickReplyWhenLocked)
                    notificationHelper.showDailyReminderNotification(
                        quickReplyEnabled = effectiveQuickReply
                    )
                }

                if (!isSnooze && config.enabled) {
                    reminderScheduler.rescheduleAll(config)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
