package com.khalfiyati.app.domain

import com.khalfiyati.app.domain.model.DaysMask
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

object ScheduleTimeCalculator {

    /**
     * Computes the next epoch millisecond timestamp strictly after [nowMs]
     * matching [hour]:[minute] on a day enabled in [daysMask].
     * If [daysMask] is 0, treats it as every day (DaysMask.ALL_DAYS).
     */
    fun nextTriggerMillis(
        hour: Int,
        minute: Int,
        daysMask: Int,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val effectiveMask = if (daysMask == 0) DaysMask.ALL_DAYS else daysMask
        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Advance day-by-day up to 8 days to cover every possible mask including today-if-future.
        for (offset in 0..7) {
            val dayOfWeek = candidate.get(Calendar.DAY_OF_WEEK)
            val isAllowedDay = DaysMask.contains(effectiveMask, dayOfWeek)
            if (isAllowedDay && candidate.timeInMillis > nowMs + 1_000L) {
                return candidate.timeInMillis
            }
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }

        // Defensive fallback: tomorrow at requested time
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatTime12hAr(hour: Int, minute: Int): String {
        val period = if (hour < 12) "ص" else "م"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "%d:%02d %s".format(displayHour, minute, period)
    }

    fun formatCountdownAr(targetMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffMs = max(0L, targetMs - nowMs)
        val totalMinutes = (diffMs / 60_000L).toInt()
        if (totalMinutes <= 0) return "خلال أقل من دقيقة"
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val minutes = totalMinutes % 60
        val parts = mutableListOf<String>()
        if (days > 0) parts += "$days ي"
        if (hours > 0) parts += "$hours س"
        if (minutes > 0 && days == 0) parts += "$minutes د"
        return "بعد ${parts.joinToString(" و ")}"
    }

    fun formatIntervalAr(minutes: Int): String {
        return when {
            minutes < 60 -> "كل $minutes دقيقة"
            minutes == 60 -> "كل ساعة"
            minutes % 60 == 0 -> {
                val hours = minutes / 60
                when (hours) {
                    2 -> "كل ساعتين"
                    in 3..10 -> "كل $hours ساعات"
                    else -> "كل $hours ساعة"
                }
            }
            else -> {
                val h = minutes / 60
                val m = minutes % 60
                "كل $h س و $m د"
            }
        }
    }
}
