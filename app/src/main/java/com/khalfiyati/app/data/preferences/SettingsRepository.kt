package com.khalfiyati.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.khalfiyati.app.domain.model.AppSettings
import com.khalfiyati.app.domain.model.PeriodicConfig
import com.khalfiyati.app.domain.model.RotationOrder
import com.khalfiyati.app.domain.model.ScaleMode
import com.khalfiyati.app.domain.model.TargetScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "khalfiyati_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PERIODIC_ENABLED = booleanPreferencesKey("periodic_enabled")
        val PERIODIC_INTERVAL_MINUTES = intPreferencesKey("periodic_interval_minutes")
        val PERIODIC_TARGET = stringPreferencesKey("periodic_target")
        val PERIODIC_ORDER = stringPreferencesKey("periodic_order")
        val PERIODIC_WIFI_ONLY = booleanPreferencesKey("periodic_wifi_only")
        val PERIODIC_LAST_INDEX = intPreferencesKey("periodic_last_index")
        val SCALE_MODE = stringPreferencesKey("scale_mode")
        val NOTIFY_ON_CHANGE = booleanPreferencesKey("notify_on_change")
        val NOTIFY_ON_APP_UPDATE = booleanPreferencesKey("notify_on_app_update")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEFAULT_STARTER_SEEDED = booleanPreferencesKey("default_starter_seeded")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val LAST_NOTIFIED_UPDATE_VERSION = intPreferencesKey("last_notified_update_version")
        val LAST_APPLIED_TITLE = stringPreferencesKey("last_applied_title")
        val LAST_APPLIED_PREVIEW = stringPreferencesKey("last_applied_preview")
        val LAST_APPLIED_TARGET = stringPreferencesKey("last_applied_target")
        val LAST_APPLIED_AT = longPreferencesKey("last_applied_at")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val periodic = PeriodicConfig(
            enabled = prefs[Keys.PERIODIC_ENABLED] ?: false,
            intervalMinutes = (prefs[Keys.PERIODIC_INTERVAL_MINUTES] ?: 60).coerceAtLeast(15),
            targetScreen = parseEnum(prefs[Keys.PERIODIC_TARGET], TargetScreen.BOTH),
            order = parseEnum(prefs[Keys.PERIODIC_ORDER], RotationOrder.SEQUENTIAL),
            wifiOnlyForOnline = prefs[Keys.PERIODIC_WIFI_ONLY] ?: false,
            lastIndex = prefs[Keys.PERIODIC_LAST_INDEX] ?: -1
        )
        AppSettings(
            periodicConfig = periodic,
            scaleMode = parseEnum(prefs[Keys.SCALE_MODE], ScaleMode.CENTER_CROP),
            notifyOnChange = prefs[Keys.NOTIFY_ON_CHANGE] ?: true,
            notifyOnAppUpdate = prefs[Keys.NOTIFY_ON_APP_UPDATE] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            defaultStarterSeeded = prefs[Keys.DEFAULT_STARTER_SEEDED] ?: false,
            lastUpdateCheckAt = prefs[Keys.LAST_UPDATE_CHECK_AT] ?: 0L,
            lastNotifiedUpdateVersion = prefs[Keys.LAST_NOTIFIED_UPDATE_VERSION] ?: 0,
            lastAppliedTitle = prefs[Keys.LAST_APPLIED_TITLE],
            lastAppliedPreview = prefs[Keys.LAST_APPLIED_PREVIEW],
            lastAppliedTarget = prefs[Keys.LAST_APPLIED_TARGET],
            lastAppliedAt = prefs[Keys.LAST_APPLIED_AT] ?: 0L
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun updatePeriodicConfig(config: PeriodicConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PERIODIC_ENABLED] = config.enabled
            prefs[Keys.PERIODIC_INTERVAL_MINUTES] = config.intervalMinutes.coerceAtLeast(15)
            prefs[Keys.PERIODIC_TARGET] = config.targetScreen.name
            prefs[Keys.PERIODIC_ORDER] = config.order.name
            prefs[Keys.PERIODIC_WIFI_ONLY] = config.wifiOnlyForOnline
        }
    }

    suspend fun updateLastIndex(index: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PERIODIC_LAST_INDEX] = index
        }
    }

    suspend fun updateScaleMode(scaleMode: ScaleMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SCALE_MODE] = scaleMode.name
        }
    }

    suspend fun updateNotifyOnChange(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_ON_CHANGE] = enabled
        }
    }

    suspend fun updateNotifyOnAppUpdate(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.NOTIFY_ON_APP_UPDATE] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun markDefaultStarterSeeded() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_STARTER_SEEDED] = true
        }
    }

    suspend fun recordUpdateCheck(timestamp: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_AT] = timestamp
        }
    }

    suspend fun recordNotifiedUpdateVersion(versionKey: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_UPDATE_VERSION] = versionKey
        }
    }

    suspend fun recordLastApplied(title: String, previewPath: String?, target: TargetScreen) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_APPLIED_TITLE] = title
            if (previewPath != null) {
                prefs[Keys.LAST_APPLIED_PREVIEW] = previewPath
            }
            prefs[Keys.LAST_APPLIED_TARGET] = target.name
            prefs[Keys.LAST_APPLIED_AT] = System.currentTimeMillis()
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, default: T): T {
        if (value == null) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }
}
