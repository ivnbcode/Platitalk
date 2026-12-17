package com.platitalk.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.platitalk.app.notifications.NotificationHelper
import com.platitalk.app.workers.BudgetCheckWorker
import com.platitalk.app.workers.SubscriptionWorker
import com.platitalk.app.workers.UpdateCheckWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class PlatitalkApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notificationHelper: NotificationHelper

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannels()
        SubscriptionWorker.schedulePeriodic(this)
        UpdateCheckWorker.schedulePeriodic(this)
        BudgetCheckWorker.schedulePeriodic(this)
    }
}
