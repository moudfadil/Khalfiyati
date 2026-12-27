package com.khalfiyati.app.domain.model

import android.app.WallpaperManager
import java.util.Calendar

enum class TargetScreen(val labelAr: String, val shortLabelAr: String) {
    HOME("الشاشة الرئيسية", "الرئيسية"),
    LOCK("شاشة القفل", "القفل"),
    BOTH("الرئيسية والقفل معاً", "الاتنين");

    fun toWallpaperFlags(): Int = when (this) {
        HOME -> WallpaperManager.FLAG_SYSTEM
        LOCK -> WallpaperManager.FLAG_LOCK
        BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
    }
}

enum class WallpaperSourceType(val labelAr: String) {
    LOCAL("من الجهاز"),
    ONLINE_URL("رابط صورة"),
    ONLINE_API("API أونلاين")
}

enum class ScheduleSourceType(val labelAr: String) {
    SPECIFIC_WALLPAPER("صورة من المكتبة"),
    DIRECT_URL("رابط أو API مباشر"),
    POOL("دوران من المكتبة")
}

enum class RotationOrder(val labelAr: String) {
    SEQUENTIAL("بالتسلسل"),
    RANDOM("عشوائي")
}

enum class ScaleMode(val labelAr: String) {
    CENTER_CROP("ملء الشاشة (قص متوازن)"),
    FIT_CENTER("ملاءمة كاملة")
}

/**
 * Bitmask helpers for days of week (matches Calendar.SUNDAY=1 .. Calendar.SATURDAY=7).
 * Bit index = calendarDay - 1.
 */
object DaysMask {
    const val ALL_DAYS: Int = 0b1111111

    val ORDERED_AR = listOf(
        Calendar.SATURDAY to "س",
        Calendar.SUNDAY to "ح",
        Calendar.MONDAY to "ن",
        Calendar.TUESDAY to "ث",
        Calendar.WEDNESDAY to "ر",
        Calendar.THURSDAY to "خ",
        Calendar.FRIDAY to "ج"
    )

    val FULL_NAMES_AR = mapOf(
        Calendar.SATURDAY to "السبت",
        Calendar.SUNDAY to "الأحد",
        Calendar.MONDAY to "الاثنين",
        Calendar.TUESDAY to "الثلاثاء",
        Calendar.WEDNESDAY to "الأربعاء",
        Calendar.THURSDAY to "الخميس",
        Calendar.FRIDAY to "الجمعة"
    )

    fun contains(mask: Int, calendarDay: Int): Boolean {
        val bit = 1 shl (calendarDay - 1)
        return (mask and bit) != 0
    }

    fun toggle(mask: Int, calendarDay: Int): Int {
        val bit = 1 shl (calendarDay - 1)
        return mask xor bit
    }

    fun formatSummary(mask: Int): String {
        if (mask == ALL_DAYS || mask == 0) return "كل يوم"
        val weekdays = (1 shl (Calendar.SUNDAY - 1)) or
            (1 shl (Calendar.MONDAY - 1)) or
            (1 shl (Calendar.TUESDAY - 1)) or
            (1 shl (Calendar.WEDNESDAY - 1)) or
            (1 shl (Calendar.THURSDAY - 1))
        val weekend = (1 shl (Calendar.FRIDAY - 1)) or (1 shl (Calendar.SATURDAY - 1))
        return when (mask) {
            weekdays -> "أيام الأسبوع (الأحد - الخميس)"
            weekend -> "عطلة نهاية الأسبوع (الجمعة والسبت)"
            else -> ORDERED_AR.filter { contains(mask, it.first) }
                .joinToString("، ") { FULL_NAMES_AR[it.first] ?: it.second }
        }
    }
}

data class PeriodicConfig(
    val enabled: Boolean = false,
    val intervalMinutes: Int = 60,
    val targetScreen: TargetScreen = TargetScreen.BOTH,
    val order: RotationOrder = RotationOrder.SEQUENTIAL,
    val wifiOnlyForOnline: Boolean = false,
    val lastIndex: Int = -1
)

data class AppSettings(
    val periodicConfig: PeriodicConfig = PeriodicConfig(),
    val scaleMode: ScaleMode = ScaleMode.CENTER_CROP,
    val notifyOnChange: Boolean = true,
    val notifyOnAppUpdate: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val defaultStarterSeeded: Boolean = false,
    val lastUpdateCheckAt: Long = 0L,
    val lastNotifiedUpdateVersion: Int = 0,
    val lastAppliedTitle: String? = null,
    val lastAppliedPreview: String? = null,
    val lastAppliedTarget: String? = null,
    val lastAppliedAt: Long = 0L
)
