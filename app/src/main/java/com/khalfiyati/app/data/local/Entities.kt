package com.khalfiyati.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.khalfiyati.app.domain.model.DaysMask
import com.khalfiyati.app.domain.model.ScheduleSourceType
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.domain.model.WallpaperSourceType

@Entity(tableName = "wallpapers")
data class WallpaperEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceType: String = WallpaperSourceType.LOCAL.name,
    val pathOrUrl: String,
    val defaultTarget: String = TargetScreen.BOTH.name,
    val apiJsonField: String? = null,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun targetEnum(): TargetScreen = runCatching { TargetScreen.valueOf(defaultTarget) }
        .getOrDefault(TargetScreen.BOTH)

    fun sourceEnum(): WallpaperSourceType = runCatching { WallpaperSourceType.valueOf(sourceType) }
        .getOrDefault(WallpaperSourceType.LOCAL)
}

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val hour: Int,
    val minute: Int,
    val daysMask: Int = DaysMask.ALL_DAYS,
    val targetScreen: String = TargetScreen.BOTH.name,
    val sourceType: String = ScheduleSourceType.POOL.name,
    val wallpaperId: Long? = null,
    val onlineUrl: String? = null,
    val apiJsonField: String? = null,
    val isEnabled: Boolean = true,
    val lastTriggeredAt: Long = 0L
) {
    fun targetEnum(): TargetScreen = runCatching { TargetScreen.valueOf(targetScreen) }
        .getOrDefault(TargetScreen.BOTH)

    fun sourceEnum(): ScheduleSourceType = runCatching { ScheduleSourceType.valueOf(sourceType) }
        .getOrDefault(ScheduleSourceType.POOL)
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val targetScreen: String,
    val sourceSummary: String,
    val success: Boolean,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun targetEnum(): TargetScreen = runCatching { TargetScreen.valueOf(targetScreen) }
        .getOrDefault(TargetScreen.BOTH)
}
