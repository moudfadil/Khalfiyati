package com.khalfiyati.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.khalfiyati.app.data.local.ScheduleEntity
import com.khalfiyati.app.domain.ScheduleTimeCalculator

class ScheduleAlarmManager(private val context: Context) {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(schedule: ScheduleEntity): Long? {
        if (!schedule.isEnabled) {
            cancel(schedule.id)
            return null
        }

        val triggerAt = ScheduleTimeCalculator.nextTriggerMillis(
            hour = schedule.hour,
            minute = schedule.minute,
            daysMask = schedule.daysMask
        )
        val pendingIntent = buildPendingIntent(schedule.id)

        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
        return triggerAt
    }

    fun cancel(scheduleId: Long) {
        alarmManager.cancel(buildPendingIntent(scheduleId))
    }

    private fun buildPendingIntent(scheduleId: Long): PendingIntent {
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_SCHEDULE
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        val requestCode = (scheduleId % Int.MAX_VALUE).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_TRIGGER_SCHEDULE = "com.khalfiyati.app.ACTION_TRIGGER_SCHEDULE"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    }
}
