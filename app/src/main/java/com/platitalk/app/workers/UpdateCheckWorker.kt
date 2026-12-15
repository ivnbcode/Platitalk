package com.platitalk.app.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.platitalk.app.data.update.AppUpdateManager
import com.platitalk.app.data.update.UpdateCheckResult
import com.platitalk.app.notifications.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class UpdateCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val appUpdateManager: AppUpdateManager,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (val result = appUpdateManager.checkForUpdate()) {
            is UpdateCheckResult.Available -> {
                notificationHelper.showUpdateAvailableNotification(
                    versionName = result.info.versionName,
                    changelog = result.info.changelog
                )
                Result.success()
            }
            UpdateCheckResult.UpToDate, UpdateCheckResult.OfflineOrError -> Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "platitalk_update_check"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
