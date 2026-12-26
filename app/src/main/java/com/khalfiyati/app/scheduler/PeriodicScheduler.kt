package com.khalfiyati.app.scheduler

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.khalfiyati.app.domain.model.PeriodicConfig
import java.util.concurrent.TimeUnit

class PeriodicScheduler(private val context: Context) {

    fun sync(config: PeriodicConfig) {
        val workManager = WorkManager.getInstance(context)
        if (!config.enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            return
        }

        val intervalMinutes = config.intervalMinutes.coerceAtLeast(15).toLong()
        val constraintsBuilder = Constraints.Builder()
        if (config.wifiOnlyForOnline) {
            constraintsBuilder.setRequiredNetworkType(NetworkType.UNMETERED)
        }

        val request = PeriodicWorkRequestBuilder<ApplyWallpaperWorker>(
            intervalMinutes,
            TimeUnit.MINUTES
        )
            .setConstraints(constraintsBuilder.build())
            .setInputData(
                workDataOf(ApplyWallpaperWorker.KEY_MODE to ApplyWallpaperWorker.MODE_PERIODIC)
            )
            .setInitialDelay(intervalMinutes, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_PERIODIC_WORK)
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "khalfiyati_periodic_rotation"
    }
}
