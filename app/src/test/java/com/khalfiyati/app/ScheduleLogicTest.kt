package com.khalfiyati.app

import com.khalfiyati.app.domain.ScheduleTimeCalculator
import com.khalfiyati.app.domain.WallpaperSelector
import com.khalfiyati.app.domain.model.DaysMask
import com.khalfiyati.app.domain.model.RotationOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

class ScheduleLogicTest {

    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun nextTrigger_sameDayWhenTimeIsInFuture() {
        val now = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 26, 7, 30, 0) // Saturday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val next = ScheduleTimeCalculator.nextTriggerMillis(
            hour = 8,
            minute = 0,
            daysMask = DaysMask.ALL_DAYS,
            nowMs = now,
            timeZone = utc
        )

        val cal = Calendar.getInstance(utc).apply { timeInMillis = next }
        assertEquals(26, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
    }

    @Test
    fun nextTrigger_advancesToTomorrowWhenTimePassed() {
        val now = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 26, 9, 0, 0) // Saturday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val next = ScheduleTimeCalculator.nextTriggerMillis(
            hour = 8,
            minute = 15,
            daysMask = DaysMask.ALL_DAYS,
            nowMs = now,
            timeZone = utc
        )

        val cal = Calendar.getInstance(utc).apply { timeInMillis = next }
        assertEquals(27, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, cal.get(Calendar.MINUTE))
    }

    @Test
    fun nextTrigger_respectsSpecificDayMask() {
        // Saturday Dec 26, 2026 -> only Monday allowed
        val now = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 26, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mondayOnly = 1 shl (Calendar.MONDAY - 1)

        val next = ScheduleTimeCalculator.nextTriggerMillis(
            hour = 18,
            minute = 0,
            daysMask = mondayOnly,
            nowMs = now,
            timeZone = utc
        )

        val cal = Calendar.getInstance(utc).apply { timeInMillis = next }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(18, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun formatTime12hAr_formatsMorningNoonMidnightEvening() {
        assertEquals("12:00 ص", ScheduleTimeCalculator.formatTime12hAr(0, 0))
        assertEquals("8:05 ص", ScheduleTimeCalculator.formatTime12hAr(8, 5))
        assertEquals("12:30 م", ScheduleTimeCalculator.formatTime12hAr(12, 30))
        assertEquals("6:45 م", ScheduleTimeCalculator.formatTime12hAr(18, 45))
    }

    @Test
    fun selector_sequentialWrapsAround() {
        assertEquals(0, WallpaperSelector.pickNextIndex(3, -1, RotationOrder.SEQUENTIAL))
        assertEquals(1, WallpaperSelector.pickNextIndex(3, 0, RotationOrder.SEQUENTIAL))
        assertEquals(2, WallpaperSelector.pickNextIndex(3, 1, RotationOrder.SEQUENTIAL))
        assertEquals(0, WallpaperSelector.pickNextIndex(3, 2, RotationOrder.SEQUENTIAL))
    }

    @Test
    fun selector_randomAvoidsImmediateRepeat() {
        val rng = Random(42)
        repeat(50) {
            val next = WallpaperSelector.pickNextIndex(4, 2, RotationOrder.RANDOM, rng)
            assertTrue(next in 0..3)
            assertNotEquals(2, next)
        }
    }

    @Test
    fun selector_emptyReturnsMinusOne() {
        assertEquals(-1, WallpaperSelector.pickNextIndex(0, 0, RotationOrder.RANDOM))
        assertEquals(0, WallpaperSelector.pickNextIndex(1, 0, RotationOrder.RANDOM))
    }
}
