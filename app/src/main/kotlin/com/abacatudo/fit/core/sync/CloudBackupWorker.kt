package com.abacatudo.fit.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.abacatudo.fit.AbacatudoFitApplication
import java.util.concurrent.TimeUnit

class CloudBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? AbacatudoFitApplication)?.container
            ?: return Result.success()

        if (container.settingsDataStore.getSession() == null) {
            return Result.success()
        }

        container.supabaseClient.refreshSessionIfNeeded()
        container.socialCheckinRepository.flushPendingCheckins()
        val ok = container.cloudBackupCoordinator.triggerAutoBackupFromWorker()
        return if (ok || runAttemptCount >= 4) Result.success() else Result.retry()
    }
}

object CloudBackupScheduler {
    private const val PERIODIC_WORK_NAME = "abacatudo_fit_periodic_wifi_backup"
    private const val PENDING_WORK_NAME = "abacatudo_fit_pending_wifi_backup"

    fun ensurePeriodicScheduled(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }

    fun enqueuePendingWifiSync(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .build()
            val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                PENDING_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
