package com.khalfiyati.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.khalfiyati.app.KhalfiyatiApp
import com.khalfiyati.app.data.local.HistoryEntity
import com.khalfiyati.app.data.local.ScheduleEntity
import com.khalfiyati.app.data.local.WallpaperEntity
import com.khalfiyati.app.domain.ScheduleTimeCalculator
import com.khalfiyati.app.domain.WallpaperSelector
import com.khalfiyati.app.R
import com.khalfiyati.app.domain.FirstScheduleMode
import com.khalfiyati.app.domain.FirstSchedulePlan
import com.khalfiyati.app.domain.OnboardingStarterLogic
import com.khalfiyati.app.domain.model.AppSettings
import com.khalfiyati.app.domain.model.DaysMask
import com.khalfiyati.app.domain.model.PeriodicConfig
import com.khalfiyati.app.domain.model.ScheduleSourceType
import com.khalfiyati.app.domain.model.ScaleMode
import com.khalfiyati.app.domain.model.TargetScreen
import com.khalfiyati.app.domain.model.WallpaperSourceType
import com.khalfiyati.app.scheduler.NotificationHelper
import com.khalfiyati.app.update.UpdateCheckResult
import com.khalfiyati.app.update.UpdateInfo
import com.khalfiyati.app.wallpaper.OnlinePresets
import com.khalfiyati.app.wallpaper.PresetOnlineSource
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: UpdateInfo? = null,
    val showDialog: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Int = 0,
    val errorMessage: String? = null,
    val needsInstallPermission: Boolean = false,
    val statusText: String? = null
)

data class MainUiState(
    val isInitialized: Boolean = false,
    val showOnboarding: Boolean = false,
    val wallpapers: List<WallpaperEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isBusy: Boolean = false,
    val busyText: String? = null,
    val updateState: UpdateUiState = UpdateUiState()
) {
    val nextSchedulePair: Pair<ScheduleEntity, Long>?
        get() {
            val now = System.currentTimeMillis()
            return schedules
                .filter { it.isEnabled }
                .map { it to ScheduleTimeCalculator.nextTriggerMillis(it.hour, it.minute, it.daysMask, now) }
                .minByOrNull { it.second }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KhalfiyatiApp
    private val wallpaperDao = app.database.wallpaperDao()
    private val scheduleDao = app.database.scheduleDao()
    private val historyDao = app.database.historyDao()
    private val settingsRepo = app.settingsRepository

    private val busyState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    private val updateUiState = MutableStateFlow(UpdateUiState())
    private val onboardingGate = MutableStateFlow(false to false) // initialized to showOnboarding
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            wallpaperDao.observeAll(),
            scheduleDao.observeAll(),
            historyDao.observeRecent(),
            settingsRepo.settingsFlow
        ) { wallpapers, schedules, history, settings ->
            Quad(wallpapers, schedules, history, settings)
        },
        busyState,
        updateUiState,
        onboardingGate
    ) { data, busy, update, gate ->
        MainUiState(
            isInitialized = gate.first,
            showOnboarding = gate.second,
            wallpapers = data.first,
            schedules = data.second,
            history = data.third,
            settings = data.fourth,
            isBusy = busy.first,
            busyText = busy.second,
            updateState = update
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    init {
        viewModelScope.launch {
            val settings = settingsRepo.getSnapshot()
            val wpCount = wallpaperDao.count()
            val schCount = scheduleDao.count()

            val showOnboarding = OnboardingStarterLogic.shouldShowOnboardingOnLaunch(
                onboardingCompleted = settings.onboardingCompleted,
                existingWallpaperCount = wpCount,
                existingScheduleCount = schCount
            )
            // If onboarding is NOT shown (e.g., returning/upgrading user with empty library who never got seeded),
            // make sure the one-time starter flag respects prior data without re-adding deleted items.
            if (!showOnboarding && !settings.onboardingCompleted) {
                settingsRepo.setOnboardingCompleted(true)
            }
            if (!showOnboarding && OnboardingStarterLogic.shouldSeedDefaultStarter(settings.defaultStarterSeeded, wpCount)) {
                seedDefaultStarterWallpaper()
                settingsRepo.markDefaultStarterSeeded()
            }
            onboardingGate.value = true to showOnboarding
        }
    }

    private suspend fun seedDefaultStarterWallpaper() {
        val starter = OnlinePresets.defaultStarter()
        wallpaperDao.insert(
            WallpaperEntity(
                title = starter.title,
                sourceType = if (starter.isApi) WallpaperSourceType.ONLINE_API.name else WallpaperSourceType.ONLINE_URL.name,
                pathOrUrl = starter.url,
                defaultTarget = TargetScreen.BOTH.name,
                apiJsonField = starter.jsonField
            )
        )
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            val settings = settingsRepo.getSnapshot()
            val wpCount = wallpaperDao.count()
            if (OnboardingStarterLogic.shouldSeedDefaultStarter(settings.defaultStarterSeeded, wpCount)) {
                seedDefaultStarterWallpaper()
            }
            settingsRepo.markDefaultStarterSeeded()
            settingsRepo.setOnboardingCompleted(true)
            onboardingGate.value = true to false
        }
    }

    fun completeOnboarding(
        selectedPresets: List<PresetOnlineSource>,
        localUris: List<Uri>,
        targetScreen: TargetScreen,
        plan: FirstSchedulePlan,
        applyFirstNow: Boolean
    ) {
        viewModelScope.launch {
            setBusy(true, app.getString(R.string.busy_default))

            // 1. Insert selected online presets (deduplicated against existing library)
            val existingUrls = wallpaperDao.getAllOrdered().map { it.pathOrUrl }
            val toInsert = OnboardingStarterLogic.selectNewPresetsToInsert(existingUrls, selectedPresets)
            toInsert.forEach { preset ->
                wallpaperDao.insert(
                    WallpaperEntity(
                        title = preset.title,
                        sourceType = if (preset.isApi) WallpaperSourceType.ONLINE_API.name else WallpaperSourceType.ONLINE_URL.name,
                        pathOrUrl = preset.url,
                        defaultTarget = targetScreen.name,
                        apiJsonField = preset.jsonField
                    )
                )
            }

            // 2. Import any optional device photos chosen during onboarding
            for (uri in localUris) {
                app.wallpaperStorage.importFromUri(uri).onSuccess { fileInfo ->
                    wallpaperDao.insert(
                        WallpaperEntity(
                            title = fileInfo.displayName,
                            sourceType = WallpaperSourceType.LOCAL.name,
                            pathOrUrl = fileInfo.localPath,
                            defaultTarget = targetScreen.name
                        )
                    )
                }
            }

            // 3. Configure the user's first schedule (daily exact alarm or periodic WorkManager)
            when (plan.mode) {
                FirstScheduleMode.DAILY_TIME -> {
                    val existingSchedules = scheduleDao.count()
                    if (existingSchedules == 0) {
                        val sch = ScheduleEntity(
                            label = app.getString(R.string.onboarding_default_schedule_label),
                            hour = plan.hour,
                            minute = plan.minute,
                            daysMask = DaysMask.ALL_DAYS,
                            targetScreen = targetScreen.name,
                            sourceType = ScheduleSourceType.POOL.name,
                            isEnabled = true
                        )
                        val savedId = scheduleDao.insert(sch)
                        app.alarmScheduler.schedule(sch.copy(id = savedId))
                    }
                }
                FirstScheduleMode.PERIODIC -> {
                    val current = settingsRepo.getSnapshot().periodicConfig
                    val updated = current.copy(
                        enabled = true,
                        intervalMinutes = plan.intervalMinutes.coerceAtLeast(15),
                        targetScreen = targetScreen
                    )
                    settingsRepo.updatePeriodicConfig(updated)
                    app.periodicScheduler.sync(updated)
                }
            }

            settingsRepo.markDefaultStarterSeeded()
            settingsRepo.setOnboardingCompleted(true)
            onboardingGate.value = true to false

            if (applyFirstNow) {
                val pool = wallpaperDao.getAllOrdered()
                val first = pool.firstOrNull()
                if (first != null) {
                    app.wallpaperEngine.applyWallpaperEntity(
                        wallpaper = first,
                        targetOverride = targetScreen,
                        triggerLabel = "بداية سريعة"
                    ).fold(
                        onSuccess = { _messages.tryEmit(it) },
                        onFailure = { _messages.tryEmit(it.message ?: "تعذّر تطبيق الخلفية الأولى") }
                    )
                }
            } else {
                _messages.tryEmit("تم إعداد خَلفيتي بنجاح ✨")
            }

            setBusy(false)
        }
    }

    fun reopenOnboarding() {
        onboardingGate.value = true to true
    }

    fun importLocalImages(uris: List<Uri>, defaultTarget: TargetScreen = TargetScreen.BOTH) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            setBusy(true, "جاري استيراد الصور...")
            var successCount = 0
            for (uri in uris) {
                val imported = app.wallpaperStorage.importFromUri(uri)
                imported.onSuccess { fileInfo ->
                    wallpaperDao.insert(
                        WallpaperEntity(
                            title = fileInfo.displayName,
                            sourceType = WallpaperSourceType.LOCAL.name,
                            pathOrUrl = fileInfo.localPath,
                            defaultTarget = defaultTarget.name
                        )
                    )
                    successCount++
                }
            }
            setBusy(false)
            if (successCount > 0) {
                _messages.tryEmit("تمت إضافة $successCount صورة للمكتبة بنجاح")
            } else {
                _messages.tryEmit("تعذّر استيراد الصور المختارة")
            }
        }
    }

    fun addOnlineWallpaper(
        title: String,
        url: String,
        isApi: Boolean,
        jsonField: String?,
        defaultTarget: TargetScreen
    ) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            _messages.tryEmit("من فضلك أدخل رابط يبدأ بـ https://")
            return
        }
        viewModelScope.launch {
            wallpaperDao.insert(
                WallpaperEntity(
                    title = title.trim().ifBlank { if (isApi) "مصدر API أونلاين" else "خلفية أونلاين" },
                    sourceType = if (isApi) WallpaperSourceType.ONLINE_API.name else WallpaperSourceType.ONLINE_URL.name,
                    pathOrUrl = cleanUrl,
                    defaultTarget = defaultTarget.name,
                    apiJsonField = jsonField?.trim()?.takeIf { isApi && it.isNotBlank() }
                )
            )
            _messages.tryEmit("تم حفظ الخلفية الأونلاين في المكتبة")
        }
    }

    fun addPreset(preset: PresetOnlineSource, defaultTarget: TargetScreen = TargetScreen.BOTH) {
        addOnlineWallpaper(
            title = preset.title,
            url = preset.url,
            isApi = preset.isApi,
            jsonField = preset.jsonField,
            defaultTarget = defaultTarget
        )
    }

    fun addAllQuickPresets() {
        viewModelScope.launch {
            OnlinePresets.SUGGESTIONS.forEach { preset ->
                wallpaperDao.insert(
                    WallpaperEntity(
                        title = preset.title,
                        sourceType = if (preset.isApi) WallpaperSourceType.ONLINE_API.name else WallpaperSourceType.ONLINE_URL.name,
                        pathOrUrl = preset.url,
                        defaultTarget = TargetScreen.BOTH.name,
                        apiJsonField = preset.jsonField
                    )
                )
            }
            _messages.tryEmit("تمت إضافة ${OnlinePresets.SUGGESTIONS.size} مصادر أونلاين جاهزة")
        }
    }

    fun updateWallpaperTarget(wallpaper: WallpaperEntity, newTarget: TargetScreen) {
        viewModelScope.launch {
            wallpaperDao.update(wallpaper.copy(defaultTarget = newTarget.name))
            _messages.tryEmit("تم تحديث الشاشة المستهدفة لـ \"${wallpaper.title}\"")
        }
    }

    fun deleteWallpaper(wallpaper: WallpaperEntity) {
        viewModelScope.launch {
            if (wallpaper.sourceEnum() == WallpaperSourceType.LOCAL) {
                app.wallpaperStorage.deleteIfOwnedLocalFile(wallpaper.pathOrUrl)
            }
            wallpaperDao.delete(wallpaper)
            _messages.tryEmit("تم حذف الخلفية")
        }
    }

    fun applyWallpaperNow(wallpaper: WallpaperEntity, targetOverride: TargetScreen? = null) {
        viewModelScope.launch {
            setBusy(true, "جاري تطبيق الخلفية...")
            val result = app.wallpaperEngine.applyWallpaperEntity(
                wallpaper = wallpaper,
                targetOverride = targetOverride,
                triggerLabel = "تطبيق فوري"
            )
            setBusy(false)
            result.fold(
                onSuccess = { _messages.tryEmit(it) },
                onFailure = { _messages.tryEmit(it.message ?: "تعذّر تطبيق الخلفية") }
            )
        }
    }

    fun changeToNextNow() {
        viewModelScope.launch {
            val pool = wallpaperDao.getAllOrdered()
            if (pool.isEmpty()) {
                _messages.tryEmit("أضف خلفيات للمكتبة الأول (صور من الجهاز أو رابط أونلاين)")
                return@launch
            }
            setBusy(true, "جاري تغيير الخلفية...")
            val config = settingsRepo.getSnapshot().periodicConfig
            val nextIdx = WallpaperSelector.pickNextIndex(pool.size, config.lastIndex, config.order)
            val chosen = pool[nextIdx]
            settingsRepo.updateLastIndex(nextIdx)
            val result = app.wallpaperEngine.applyWallpaperEntity(
                wallpaper = chosen,
                targetOverride = config.targetScreen,
                triggerLabel = "تبديل فوري"
            )
            setBusy(false)
            result.fold(
                onSuccess = { _messages.tryEmit(it) },
                onFailure = { _messages.tryEmit(it.message ?: "تعذّر تغيير الخلفية") }
            )
        }
    }

    fun saveSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            val savedId = if (schedule.id == 0L) {
                scheduleDao.insert(schedule)
            } else {
                scheduleDao.update(schedule)
                schedule.id
            }
            val finalSchedule = schedule.copy(id = savedId)
            val triggerAt = app.alarmScheduler.schedule(finalSchedule)
            if (triggerAt != null) {
                val countdown = ScheduleTimeCalculator.formatCountdownAr(triggerAt)
                _messages.tryEmit("تم حفظ الموعد • التنفيذ القادم $countdown")
            } else {
                _messages.tryEmit("تم حفظ الموعد (غير مفعّل حالياً)")
            }
        }
    }

    fun toggleSchedule(schedule: ScheduleEntity, enabled: Boolean) {
        viewModelScope.launch {
            scheduleDao.setEnabled(schedule.id, enabled)
            if (enabled) {
                val triggerAt = app.alarmScheduler.schedule(schedule.copy(isEnabled = true))
                if (triggerAt != null) {
                    _messages.tryEmit("مفعّل • التنفيذ القادم ${ScheduleTimeCalculator.formatCountdownAr(triggerAt)}")
                }
            } else {
                app.alarmScheduler.cancel(schedule.id)
                _messages.tryEmit("تم إيقاف الموعد مؤقتاً")
            }
        }
    }

    fun deleteSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            app.alarmScheduler.cancel(schedule.id)
            scheduleDao.delete(schedule)
            _messages.tryEmit("تم حذف الموعد")
        }
    }

    fun updatePeriodicConfig(newConfig: PeriodicConfig) {
        viewModelScope.launch {
            settingsRepo.updatePeriodicConfig(newConfig)
            app.periodicScheduler.sync(newConfig)
        }
    }

    fun updateScaleMode(mode: ScaleMode) {
        viewModelScope.launch {
            settingsRepo.updateScaleMode(mode)
        }
    }

    fun updateNotifyOnChange(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateNotifyOnChange(enabled)
        }
    }

    fun updateNotifyOnAppUpdate(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateNotifyOnAppUpdate(enabled)
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (updateUiState.value.isChecking || updateUiState.value.isDownloading) return
        viewModelScope.launch {
            updateUiState.value = updateUiState.value.copy(
                isChecking = true,
                errorMessage = null,
                statusText = "جاري البحث عن تحديثات..."
            )
            val result = app.updateChecker.checkForUpdate()
            settingsRepo.recordUpdateCheck(System.currentTimeMillis())

            when (result) {
                is UpdateCheckResult.Available -> {
                    val info = result.info
                    val settings = settingsRepo.getSnapshot()
                    val key = if (info.versionCode > 0) info.versionCode else info.versionName.hashCode()
                    if (settings.notifyOnAppUpdate && settings.lastNotifiedUpdateVersion != key) {
                        NotificationHelper.showAppUpdateNotification(
                            context = app,
                            title = "إصدار جديد متاح من خَلفيتي (v${info.versionName}) 🚀",
                            message = info.notes.take(160)
                        )
                        settingsRepo.recordNotifiedUpdateVersion(key)
                    }
                    updateUiState.value = UpdateUiState(
                        isChecking = false,
                        availableUpdate = info,
                        showDialog = true,
                        needsInstallPermission = !app.updateDownloader.canInstallPackages(),
                        statusText = "يتوفر إصدار جديد: v${info.versionName}"
                    )
                }
                is UpdateCheckResult.UpToDate -> {
                    updateUiState.value = updateUiState.value.copy(
                        isChecking = false,
                        availableUpdate = null,
                        showDialog = false,
                        statusText = "أنت تستخدم أحدث إصدار (v${result.currentVersionName})"
                    )
                    if (manual) {
                        _messages.tryEmit("التطبيق محدّث لأحدث إصدار (v${result.currentVersionName}) ✓")
                    }
                }
                is UpdateCheckResult.Error -> {
                    updateUiState.value = updateUiState.value.copy(
                        isChecking = false,
                        statusText = result.message
                    )
                    if (manual) {
                        _messages.tryEmit(result.message)
                    }
                }
            }
        }
    }

    fun startUpdateDownloadAndInstall() {
        val info = updateUiState.value.availableUpdate ?: return
        if (!app.updateDownloader.canInstallPackages()) {
            updateUiState.value = updateUiState.value.copy(needsInstallPermission = true)
            return
        }

        viewModelScope.launch {
            updateUiState.value = updateUiState.value.copy(
                isDownloading = true,
                downloadProgress = 0,
                errorMessage = null,
                needsInstallPermission = false
            )
            val result = app.updateDownloader.downloadApk(info.apkUrl) { pct ->
                updateUiState.value = updateUiState.value.copy(downloadProgress = pct)
            }
            result.fold(
                onSuccess = { file ->
                    updateUiState.value = updateUiState.value.copy(
                        isDownloading = false,
                        downloadProgress = 100
                    )
                    val launch = app.updateDownloader.launchInstaller(file)
                    if (launch.isFailure) {
                        updateUiState.value = updateUiState.value.copy(
                            errorMessage = "تعذّر فتح المثبّت: ${launch.exceptionOrNull()?.message.orEmpty()}"
                        )
                    }
                },
                onFailure = { error ->
                    updateUiState.value = updateUiState.value.copy(
                        isDownloading = false,
                        errorMessage = error.message ?: "فشل تحميل التحديث"
                    )
                }
            )
        }
    }

    fun openInstallPermissionSettings() {
        app.updateDownloader.openInstallPermissionSettings()
    }

    fun refreshInstallPermissionState() {
        if (updateUiState.value.showDialog) {
            updateUiState.value = updateUiState.value.copy(
                needsInstallPermission = !app.updateDownloader.canInstallPackages()
            )
        }
    }

    fun dismissUpdateDialog() {
        updateUiState.value = updateUiState.value.copy(showDialog = false)
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyDao.clearAll()
            _messages.tryEmit("تم مسح السجل")
        }
    }

    private fun setBusy(busy: Boolean, text: String? = null) {
        busyState.value = busy to text
    }
}
