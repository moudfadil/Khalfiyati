package com.khalfiyati.app

import android.app.Application
import com.khalfiyati.app.data.WallpaperStorage
import com.khalfiyati.app.data.local.AppDatabase
import com.khalfiyati.app.data.preferences.SettingsRepository
import com.khalfiyati.app.scheduler.NotificationHelper
import com.khalfiyati.app.scheduler.PeriodicScheduler
import com.khalfiyati.app.scheduler.ScheduleAlarmManager
import com.khalfiyati.app.update.UpdateChecker
import com.khalfiyati.app.update.UpdateDownloader
import com.khalfiyati.app.update.UpdateScheduler
import com.khalfiyati.app.wallpaper.OnlineImageFetcher
import com.khalfiyati.app.wallpaper.WallpaperEngine

class KhalfiyatiApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val wallpaperStorage: WallpaperStorage by lazy { WallpaperStorage(this) }
    val onlineImageFetcher: OnlineImageFetcher by lazy { OnlineImageFetcher(wallpaperStorage) }
    val wallpaperEngine: WallpaperEngine by lazy {
        WallpaperEngine(
            context = this,
            storage = wallpaperStorage,
            fetcher = onlineImageFetcher,
            historyDao = database.historyDao(),
            settingsRepository = settingsRepository
        )
    }
    val alarmScheduler: ScheduleAlarmManager by lazy { ScheduleAlarmManager(this) }
    val periodicScheduler: PeriodicScheduler by lazy { PeriodicScheduler(this) }
    val updateChecker: UpdateChecker by lazy { UpdateChecker() }
    val updateDownloader: UpdateDownloader by lazy { UpdateDownloader(this) }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        UpdateScheduler.schedulePeriodicCheck(this)
    }
}
