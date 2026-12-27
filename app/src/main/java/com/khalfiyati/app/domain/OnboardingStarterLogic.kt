package com.khalfiyati.app.domain

import com.khalfiyati.app.wallpaper.PresetOnlineSource

enum class FirstScheduleMode {
    DAILY_TIME,
    PERIODIC
}

data class FirstSchedulePlan(
    val mode: FirstScheduleMode,
    val hour: Int = 8,
    val minute: Int = 0,
    val intervalMinutes: Int = 60
)

/**
 * Pure domain helpers for Stage 1 onboarding and default starter API seeding.
 */
object OnboardingStarterLogic {
    const val DEFAULT_STARTER_URL = "https://picsum.photos/1080/2400"

    fun defaultSelectedPresetUrls(presets: List<PresetOnlineSource>): Set<String> {
        val defaultUrls = presets.filter { it.isDefaultStarter }.map { it.url }.toSet()
        if (defaultUrls.isNotEmpty()) return defaultUrls
        return presets.firstOrNull()?.let { setOf(it.url) } ?: emptySet()
    }

    /**
     * Returns true ONLY when starter seeding has never run and the user's library is empty.
     * Once seeded, deleting the default starter API must NEVER cause it to be re-added.
     */
    fun shouldSeedDefaultStarter(
        defaultStarterSeeded: Boolean,
        existingWallpaperCount: Int
    ): Boolean {
        return !defaultStarterSeeded && existingWallpaperCount == 0
    }

    /**
     * Determines whether onboarding should be displayed automatically on startup.
     * Existing users upgrading with saved wallpapers or schedules are not interrupted;
     * they can always re-open onboarding from Settings.
     */
    fun shouldShowOnboardingOnLaunch(
        onboardingCompleted: Boolean,
        existingWallpaperCount: Int,
        existingScheduleCount: Int
    ): Boolean {
        if (onboardingCompleted) return false
        return existingWallpaperCount == 0 && existingScheduleCount == 0
    }

    /**
     * Filters selected presets so URLs already present in the library are never duplicated.
     */
    fun selectNewPresetsToInsert(
        existingUrls: Collection<String>,
        selectedPresets: List<PresetOnlineSource>
    ): List<PresetOnlineSource> {
        val normalizedExisting = existingUrls.map { normalizeUrl(it) }.toMutableSet()
        val toInsert = mutableListOf<PresetOnlineSource>()
        for (preset in selectedPresets) {
            val key = normalizeUrl(preset.url)
            if (normalizedExisting.add(key)) {
                toInsert.add(preset)
            }
        }
        return toInsert
    }

    fun normalizeUrl(url: String): String = url.trim().trimEnd('/').lowercase()
}
