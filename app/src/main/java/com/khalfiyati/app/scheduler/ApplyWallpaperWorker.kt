package com.khalfiyati.app.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.khalfiyati.app.KhalfiyatiApp
import com.khalfiyati.app.data.local.HistoryEntity
import com.khalfiyati.app.domain.ScheduleTimeCalculator
import com.khalfiyati.app.domain.WallpaperSelector
import com.khalfiyati.app.domain.model.ScheduleSourceType
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.domain.model.WallpaperSourceType

class ApplyWallpaperWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as KhalfiyatiApp
        val mode = inputData.getString(KEY_MODE) ?: MODE_PERIODIC

        return when (mode) {
            MODE_SCHEDULE -> handleSchedule(app)
            MODE_PERIODIC -> handlePeriodic(app, triggerLabel = "تغيير دوري")
            MODE_MANUAL_NEXT -> handlePeriodic(app, triggerLabel = "تبديل يدوي فوري")
            MODE_MANUAL_WALLPAPER -> handleManualWallpaper(app)
            else -> Result.success()
        }
    }

    private suspend fun handleSchedule(app: KhalfiyatiApp): Result {
        val scheduleId = inputData.getLong(KEY_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return Result.failure()

        val schedule = app.database.scheduleDao().getById(scheduleId) ?: return Result.success()
        // Always reschedule the next occurrence first so even a transient error won't break the daily alarm.
        if (schedule.isEnabled) {
            app.alarmScheduler.schedule(schedule)
        } else {
            return Result.success()
        }

        val target = schedule.targetEnum()
        val timeText = ScheduleTimeCalculator.formatTime12hAr(schedule.hour, schedule.minute)
        val label = "${schedule.label} ($timeText)"

        val outcome = when (schedule.sourceEnum()) {
            ScheduleSourceType.SPECIFIC_WALLPAPER -> {
                val wp = schedule.wallpaperId?.let { app.database.wallpaperDao().getById(it) }
                if (wp != null) {
                    app.wallpaperEngine.applyWallpaperEntity(wp, targetOverride = target, triggerLabel = label)
                } else {
                    rotateFromPool(app, target, label)
                }
            }
            ScheduleSourceType.DIRECT_URL -> {
                val url = schedule.onlineUrl?.trim().orEmpty()
                if (url.isNotEmpty()) {
                    app.wallpaperEngine.applyOnlineUrl(
                        url = url,
                        title = schedule.label,
                        target = target,
                        isApi = !schedule.apiJsonField.isNullOrBlank(),
                        jsonField = schedule.apiJsonField,
                        sourceSummary = "$label • رابط أونلاين"
                    )
                } else {
                    rotateFromPool(app, target, label)
                }
            }
            ScheduleSourceType.POOL -> rotateFromPool(app, target, label)
        }

        app.database.scheduleDao().updateLastTriggered(schedule.id, System.currentTimeMillis())
        return if (outcome.isSuccess) Result.success() else Result.retry()
    }

    private suspend fun handlePeriodic(app: KhalfiyatiApp, triggerLabel: String): Result {
        val settings = app.settingsRepository.getSnapshot()
        val outcome = rotateFromPool(
            app = app,
            target = settings.periodicConfig.targetScreen,
            triggerLabel = triggerLabel
        )
        return if (outcome.isSuccess) Result.success() else Result.success()
    }

    private suspend fun handleManualWallpaper(app: KhalfiyatiApp): Result {
        val wpId = inputData.getLong(KEY_WALLPAPER_ID, -1L)
        if (wpId <= 0L) return Result.failure()
        val targetName = inputData.getString(KEY_TARGET_SCREEN)
        val targetOverride = targetName?.let { runCatching { TargetScreen.valueOf(it) }.getOrNull() }
        val wp = app.database.wallpaperDao().getById(wpId) ?: return Result.failure()
        val res = app.wallpaperEngine.applyWallpaperEntity(wp, targetOverride, "تطبيق يدوي")
        return if (res.isSuccess) Result.success() else Result.failure()
    }

    private suspend fun rotateFromPool(
        app: KhalfiyatiApp,
        target: TargetScreen,
        triggerLabel: String
    ): kotlin.Result<String> {
        val pool = app.database.wallpaperDao().getAllOrdered()
        if (pool.isEmpty()) {
            app.database.historyDao().insert(
                HistoryEntity(
                    title = "المكتبة فارغة",
                    targetScreen = target.name,
                    sourceSummary = triggerLabel,
                    success = false,
                    message = "أضف صور من الجهاز أو روابط أونلاين لتفعيل التبديل التلقائي"
                )
            )
            return kotlin.Result.failure(IllegalStateException("لا توجد خلفيات في المكتبة"))
        }

        val config = app.settingsRepository.getSnapshot().periodicConfig
        val nextIndex = WallpaperSelector.pickNextIndex(
            size = pool.size,
            lastIndex = config.lastIndex,
            order = config.order
        )
        val chosen = pool[nextIndex]
        app.settingsRepository.updateLastIndex(nextIndex)

        // If Wi-Fi only is enabled on periodic trigger and chosen item is online, note clearly inside engine/fetcher errors.
        val isOnline = chosen.sourceEnum() != WallpaperSourceType.LOCAL
        val summarySuffix = if (isOnline) "أونلاين" else "من الجهاز"
        return app.wallpaperEngine.applyWallpaperEntity(
            wallpaper = chosen,
            targetOverride = target,
            triggerLabel = "$triggerLabel ($summarySuffix)"
        )
    }

    companion object {
        const val KEY_MODE = "mode"
        const val KEY_SCHEDULE_ID = "schedule_id"
        const val KEY_WALLPAPER_ID = "wallpaper_id"
        const val KEY_TARGET_SCREEN = "target_screen"

        const val MODE_SCHEDULE = "mode_schedule"
        const val MODE_PERIODIC = "mode_periodic"
        const val MODE_MANUAL_NEXT = "mode_manual_next"
        const val MODE_MANUAL_WALLPAPER = "mode_manual_wallpaper"
    }
}
