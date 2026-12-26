package com.khalfiyati.app.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.khalfiyati.app.KhalfiyatiApp
import com.khalfiyati.app.scheduler.NotificationHelper
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as KhalfiyatiApp
        val settings = app.settingsRepository.getSnapshot()
        if (!settings.notifyOnAppUpdate) return Result.success()

        val result = app.updateChecker.checkForUpdate()
        app.settingsRepository.recordUpdateCheck(System.currentTimeMillis())

        if (result is UpdateCheckResult.Available) {
            val info = result.info
            val effectiveKey = if (info.versionCode > 0) info.versionCode else info.versionName.hashCode()
            if (settings.lastNotifiedUpdateVersion != effectiveKey) {
                NotificationHelper.showAppUpdateNotification(
                    context = app,
                    title = "إصدار جديد متاح من خَلفيتي (v${info.versionName}) 🚀",
                    message = info.notes.take(180).ifBlank { "اضغط هنا لتحميل وتثبيت التحديث الجديد." }
                )
                app.settingsRepository.recordNotifiedUpdateVersion(effectiveKey)
            }
        }
        return Result.success()
    }
}

object UpdateScheduler {
    private const val UNIQUE_UPDATE_CHECK_WORK = "khalfiyati_update_check"

    fun schedulePeriodicCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_UPDATE_CHECK_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
