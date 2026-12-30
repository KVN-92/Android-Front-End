package com.kvn92.arcds

import com.kvn92.arcds.core.system.LayoutDefaultsLogFormatter
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.BoxArtAspectMode
import com.kvn92.arcds.data.model.CarouselOrientationMode
import com.kvn92.arcds.data.model.ConsoleThemePack
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPlacement
import com.kvn92.arcds.viewmodel.LibraryCustomizationHubRow
import com.kvn92.arcds.viewmodel.ScreenStudioRow
import com.kvn92.arcds.viewmodel.StudioTab
import com.kvn92.arcds.viewmodel.UnifiedScreenStudioReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutDefaultsLogFormatterTest {

    @Test
    fun formatSnapshotIncludesAllConsoleAndGamesSectionsWithDiffsAndExactJson() {
        val customConsoleSingle = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.copy(
            viewEngine = LibraryViewEngine.GRID,
            gridColumns = 5,
            metadataPlacement = MetadataPlacement.BOTTOM_COMPACT,
            carouselConfig = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.carouselConfig.copy(
                orientationMode = CarouselOrientationMode.HORIZONTAL
            )
        ).sanitized()
        val customGamesDual = LibraryScreenCustomizationConfig.DefaultGamesDualScreen.copy(
            viewEngine = LibraryViewEngine.CAROUSEL_3D,
            boxArtAspect = BoxArtAspectMode.SQUARE_1_1
        ).sanitized()
        val prefs = LauncherPreferences(
            themePack = ConsoleThemePack.XMB_SILK_WAVE,
            singleScreenConsoleConfig = customConsoleSingle,
            dualScreenGamesConfig = customGamesDual,
            gamesPerConsoleOverrides = mapOf("single:ps1" to customGamesDual),
            customConsoleSlot1 = customConsoleSingle
        )

        val log = LayoutDefaultsLogFormatter.formatSnapshot(
            preferences = prefs,
            activeDisplayModeLabel = "DUAL_SCREEN",
            appVersionLabel = "1.2.3",
            deviceLabel = "AYN Thor",
            timestampDisplay = "2026-12-30 12:00:00"
        )

        assertTrue(log.contains("ARCDS DEV LAYOUT & MENU DEFAULTS LOG"))
        assertTrue(log.contains("[GLOBAL_APPEARANCE_AND_MENU]"))
        assertTrue(log.contains("themePack                      = XMB_SILK_WAVE"))
        assertTrue(log.contains("[CONSOLE_SCREEN_SINGLE]"))
        assertTrue(log.contains("[CONSOLE_SCREEN_DUAL]"))
        assertTrue(log.contains("[GAMES_SCREEN_SINGLE]"))
        assertTrue(log.contains("[GAMES_SCREEN_DUAL]"))
        assertTrue(log.contains("DIFF viewEngine = GRID"))
        assertTrue(log.contains("DIFF gridColumns = 5"))
        assertTrue(log.contains("DIFF boxArtAspect = SQUARE_1_1"))
        assertTrue(log.contains("[GAMES_PER_CONSOLE_OVERRIDES]"))
        assertTrue(log.contains("override.single:ps1.json"))
        assertTrue(log.contains("[CUSTOM_SLOTS]"))
        assertTrue(log.contains("consoleSlot1.json"))

        // Verify the exported JSON line parses back into the exact sanitized config
        val consoleJsonLine = log.lineSequence()
            .dropWhile { it != "[CONSOLE_SCREEN_SINGLE]" }
            .first { it.startsWith("json = ") }
            .removePrefix("json = ")
        val parsed = LibraryScreenCustomizationConfig.fromJson(
            consoleJsonLine,
            LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen
        )
        assertEquals(customConsoleSingle, parsed)
    }

    @Test
    fun formatSnapshotMergesLiveUnsavedStudioDraftForActiveScope() {
        val prefs = LauncherPreferences()
        var studio = UnifiedScreenStudioReducer.open(
            scope = LibraryScreenScope.GAMES_SCREEN,
            isSingleScreen = true,
            savedSingle = prefs.singleScreenGamesConfig,
            savedDual = prefs.dualScreenGamesConfig,
            savedOverrides = emptyMap(),
            customSlots = listOf(null, null, null),
            availableOverrideConsoles = listOf("snes" to "Super Nintendo")
        )
        studio = UnifiedScreenStudioReducer.updateActiveConfig(studio) {
            it.copy(
                viewEngine = LibraryViewEngine.GRID,
                gridColumns = 6,
                tileSpacingDp = 14f
            )
        }
        studio = studio.copy(overrideConsoleId = "snes")
        studio = UnifiedScreenStudioReducer.updateActiveConfig(studio) {
            it.copy(boxArtAspect = BoxArtAspectMode.WIDE_16_9)
        }

        val log = LayoutDefaultsLogFormatter.formatSnapshot(
            preferences = prefs,
            studioDraft = studio
        )

        assertTrue(log.contains("ExportSource          : Studio (Games Screen, Single-Screen, unsavedDraft=true)"))
        assertTrue(log.contains("DIFF gridColumns = 6"))
        assertTrue(log.contains("DIFF tileSpacingDp = 14.00"))
        assertTrue(log.contains("override.single:snes.json"))
    }

    @Test
    fun formatSnapshotExcludesSensitiveCredentialsAndWallpaperUris() {
        val prefs = LauncherPreferences(
            rommUsername = "secret_user",
            rommPassword = "super_secret_password_99",
            rommApiToken = "tok_live_secret_token_88",
            raApiKey = "ra_secret_key_77",
            customWallpaperUri = "content://private/secret_wallpaper.png"
        )

        val log = LayoutDefaultsLogFormatter.formatSnapshot(preferences = prefs)

        assertFalse(log.contains("super_secret_password_99"))
        assertFalse(log.contains("tok_live_secret_token_88"))
        assertFalse(log.contains("ra_secret_key_77"))
        assertFalse(log.contains("content://private/secret_wallpaper.png"))
        assertTrue(log.contains("hasCustomWallpaper             = true"))
    }

    @Test
    fun exportLayoutLogRowIsExposedInHubAndStudioPresetsTab() {
        assertTrue(LibraryCustomizationHubRow.EXPORT_LAYOUT_LOG in LibraryCustomizationHubRow.entries)
        val studio = UnifiedScreenStudioReducer.open(
            scope = LibraryScreenScope.CONSOLE_SCREEN,
            isSingleScreen = true,
            savedSingle = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen,
            savedDual = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen,
            savedOverrides = emptyMap(),
            customSlots = listOf(null, null, null),
            availableOverrideConsoles = emptyList()
        )
        val presetsTabState = UnifiedScreenStudioReducer.selectTab(studio, StudioTab.PRESETS)
        assertTrue(ScreenStudioRow.EXPORT_LAYOUT_LOG in presetsTabState.visibleRows)
    }
}
