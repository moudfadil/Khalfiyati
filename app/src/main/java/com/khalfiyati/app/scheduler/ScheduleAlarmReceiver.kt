package com.khalfiyati.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf

class ScheduleAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ScheduleAlarmManager.ACTION_TRIGGER_SCHEDULE) return
        val scheduleId = intent.getLongExtra(ScheduleAlarmManager.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return

        val work = OneTimeWorkRequestBuilder<ApplyWallpaperWorker>()
            .setInputData(
                workDataOf(
                    ApplyWallpaperWorker.KEY_MODE to ApplyWallpaperWorker.MODE_SCHEDULE,
                    ApplyWallpaperWorker.KEY_SCHEDULE_ID to scheduleId
                )
            )
            .build()

        WorkManager.getInstance(context).enqueue(work)
    }
}
