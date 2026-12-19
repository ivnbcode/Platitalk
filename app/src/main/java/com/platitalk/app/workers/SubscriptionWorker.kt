package com.platitalk.app.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.platitalk.app.domain.usecase.ProcessSubscriptionsUseCase
import com.platitalk.app.notifications.NotificationHelper
import com.platitalk.app.security.SecurityPreferences
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class SubscriptionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val processSubscriptionsUseCase: ProcessSubscriptionsUseCase,
    private val notificationHelper: NotificationHelper,
    private val securityPreferences: SecurityPreferences
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val hideAmounts = securityPreferences.getSnapshot().hideAmountsInNotifications
            val registered = processSubscriptionsUseCase()
            registered.forEach { result ->
                notificationHelper.showSubscriptionRegisteredNotification(
                    description = result.subscription.description,
                    amount = result.transaction.amount,
                    hideAmounts = hideAmounts
                )
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "platitalk_monthly_subscriptions"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SubscriptionWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
