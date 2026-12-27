package com.khalfiyati.app

import com.khalfiyati.app.domain.OnboardingStarterLogic
import com.khalfiyati.app.wallpaper.OnlinePresets
import com.khalfiyati.app.wallpaper.PresetOnlineSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStarterLogicTest {

    @Test
    fun defaultSelectedPresets_selectsPicsum1080x2400ByDefault() {
        val selected = OnboardingStarterLogic.defaultSelectedPresetUrls(OnlinePresets.SUGGESTIONS)
        assertEquals(setOf(OnboardingStarterLogic.DEFAULT_STARTER_URL), selected)
        assertEquals("https://picsum.photos/1080/2400", OnlinePresets.defaultStarter().url)
    }

    @Test
    fun shouldSeedDefaultStarter_onlyRunsOnceWhenEmpty() {
        assertTrue(OnboardingStarterLogic.shouldSeedDefaultStarter(defaultStarterSeeded = false, existingWallpaperCount = 0))
        // After seeding once, deleting all wallpapers must NOT re-seed it
        assertFalse(OnboardingStarterLogic.shouldSeedDefaultStarter(defaultStarterSeeded = true, existingWallpaperCount = 0))
        // Existing non-empty library must NOT be seeded
        assertFalse(OnboardingStarterLogic.shouldSeedDefaultStarter(defaultStarterSeeded = false, existingWallpaperCount = 2))
    }

    @Test
    fun shouldShowOnboardingOnLaunch_respectsCompletionAndExistingData() {
        // Fresh install
        assertTrue(
            OnboardingStarterLogic.shouldShowOnboardingOnLaunch(
                onboardingCompleted = false,
                existingWallpaperCount = 0,
                existingScheduleCount = 0
            )
        )
        // Already completed or skipped
        assertFalse(
            OnboardingStarterLogic.shouldShowOnboardingOnLaunch(
                onboardingCompleted = true,
                existingWallpaperCount = 0,
                existingScheduleCount = 0
            )
        )
        // Upgrading user with existing data is not interrupted
        assertFalse(
            OnboardingStarterLogic.shouldShowOnboardingOnLaunch(
                onboardingCompleted = false,
                existingWallpaperCount = 1,
                existingScheduleCount = 0
            )
        )
        assertFalse(
            OnboardingStarterLogic.shouldShowOnboardingOnLaunch(
                onboardingCompleted = false,
                existingWallpaperCount = 0,
                existingScheduleCount = 1
            )
        )
    }

    @Test
    fun selectNewPresetsToInsert_deduplicatesUrlsAndHandlesCaseAndTrailingSlash() {
        val existing = listOf("https://picsum.photos/1080/2400/")
        val selected = listOf(
            PresetOnlineSource("Starter", "", "HTTPS://PICSUM.PHOTOS/1080/2400", isDefaultStarter = true),
            PresetOnlineSource("Blur", "", "https://picsum.photos/1080/2400?blur=2"),
            PresetOnlineSource("Blur duplicate", "", "https://picsum.photos/1080/2400?blur=2/")
        )

        val toInsert = OnboardingStarterLogic.selectNewPresetsToInsert(existing, selected)
        assertEquals(1, toInsert.size)
        assertEquals("https://picsum.photos/1080/2400?blur=2", toInsert.first().url)
    }
}
