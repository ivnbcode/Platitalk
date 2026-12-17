package com.platitalk.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.workers.BudgetCheckWorker
import com.platitalk.app.workers.SubscriptionWorker
import com.platitalk.app.workers.UpdateCheckWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var preferencesDataStore: PreferencesDataStore
    @Inject lateinit var reminderScheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = preferencesDataStore.getSnapshot()
                reminderScheduler.rescheduleAll(prefs.reminderConfig)
                SubscriptionWorker.schedulePeriodic(context)
                UpdateCheckWorker.schedulePeriodic(context)
                BudgetCheckWorker.schedulePeriodic(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
