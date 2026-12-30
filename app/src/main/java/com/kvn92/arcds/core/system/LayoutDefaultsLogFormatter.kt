package com.kvn92.arcds.core.system

import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.CarouselCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenCustomizationConfig
import com.kvn92.arcds.data.model.LibraryScreenScope
import com.kvn92.arcds.viewmodel.UnifiedScreenStudioUiState
import java.util.Locale

/**
 * Pure-Kotlin dev-time exporter that snapshots every menu, theme, and library layout setting
 * into a human-readable + machine-exact log so tweaked on-device layouts can be promoted into
 * ArcDS's built-in defaults. Deliberately excludes all API keys, credentials, and personal URIs.
 */
object LayoutDefaultsLogFormatter {

    const val LATEST_LOG_FILE_NAME = "arcds_layout_defaults.log"
    const val SNAPSHOT_FILE_PREFIX = "arcds_layout_defaults_"

    fun formatSnapshot(
        preferences: LauncherPreferences,
        studioDraft: UnifiedScreenStudioUiState? = null,
        activeDisplayModeLabel: String = "UNKNOWN",
        appVersionLabel: String = "ArcDS",
        deviceLabel: String = "Android",
        timestampDisplay: String = ""
    ): String {
        val activeStudio = studioDraft?.takeIf { it.isOpen }
        val includesDraft = activeStudio?.hasUnsavedChanges == true

        val effectiveConsoleSingle = if (activeStudio?.scope == LibraryScreenScope.CONSOLE_SCREEN) {
            activeStudio.draftSingleConfig.sanitized()
        } else {
            preferences.singleScreenConsoleConfig.sanitized()
        }
        val effectiveConsoleDual = if (activeStudio?.scope == LibraryScreenScope.CONSOLE_SCREEN) {
            activeStudio.draftDualConfig.sanitized()
        } else {
            preferences.dualScreenConsoleConfig.sanitized()
        }
        val effectiveGamesSingle = if (activeStudio?.scope == LibraryScreenScope.GAMES_SCREEN) {
            activeStudio.draftSingleConfig.sanitized()
        } else {
            preferences.singleScreenGamesConfig.sanitized()
        }
        val effectiveGamesDual = if (activeStudio?.scope == LibraryScreenScope.GAMES_SCREEN) {
            activeStudio.draftDualConfig.sanitized()
        } else {
            preferences.dualScreenGamesConfig.sanitized()
        }
        val effectiveOverrides = if (activeStudio?.scope == LibraryScreenScope.GAMES_SCREEN) {
            activeStudio.draftOverrides
        } else {
            preferences.gamesPerConsoleOverrides
        }

        return buildString {
            appendLine("========================================================================")
            appendLine("ARCDS DEV LAYOUT & MENU DEFAULTS LOG")
            appendLine("========================================================================")
            if (timestampDisplay.isNotBlank()) appendLine("ExportedAt            : $timestampDisplay")
            appendLine("AppVersion            : $appVersionLabel")
            appendLine("Device                : $deviceLabel")
            appendLine("ActiveDisplayMode     : $activeDisplayModeLabel")
            if (activeStudio != null) {
                appendLine(
                    "ExportSource          : Studio (${activeStudio.scope.label}, " +
                        "${if (activeStudio.activeProfileSingleScreen) "Single-Screen" else "Dual-Screen"}, " +
                        "unsavedDraft=$includesDraft)"
                )
            } else {
                appendLine("ExportSource          : Library Customization Hub / Saved Preferences")
            }
            appendLine()

            appendLine("[GLOBAL_APPEARANCE_AND_MENU]")
            appendLine("themePack                      = ${preferences.themePack.name}")
            appendLine("animatedBackground             = ${preferences.animatedBackground.name}")
            appendLine("consoleLogoVariant             = ${preferences.consoleLogoVariant.name}")
            appendLine("layoutDensity                  = ${preferences.layoutDensity.name}")
            appendLine("hasCustomWallpaper             = ${!preferences.customWallpaperUri.isNullOrBlank()}")
            appendLine("screenModePreference           = ${preferences.screenModePreference.name}")
            appendLine("swapDisplays                   = ${preferences.swapDisplays}")
            appendLine("immersiveModeEnabled           = ${preferences.immersiveModeEnabled}")
            appendLine("showLibraryAllFolder           = ${preferences.showLibraryAllFolder}")
            appendLine("showLibraryRecentFolder        = ${preferences.showLibraryRecentFolder}")
            appendLine("showLibraryFavouritesFolder    = ${preferences.showLibraryFavouritesFolder}")
            appendLine("defaultAppLaunchScreen         = ${preferences.defaultAppLaunchScreen.name}")
            appendLine("defaultEmulatorLaunchScreen    = ${preferences.defaultEmulatorLaunchScreen.name}")
            appendLine("companionGameDimMode           = ${preferences.companionGameDimMode.name}")
            appendLine("companionSpoilerGuardEnabled   = ${preferences.companionSpoilerGuardEnabled}")
            appendLine("buttonGlyphStyle               = ${preferences.buttonGlyphStyle.name}")
            appendLine("swapFaceButtons                = ${preferences.swapFaceButtons}")
            appendLine("showFloatingPrompts            = ${preferences.showFloatingPrompts}")
            appendLine("floatingPromptMode             = ${preferences.floatingPromptMode.name}")
            appendLine("reduceMotion                   = ${preferences.reduceMotion}")
            appendLine("batterySaverMode               = ${preferences.batterySaverMode}")
            appendLine("hapticsEnabled                 = ${preferences.hapticsEnabled}")
            appendLine("hapticsIntensity               = ${fmtFloat(preferences.hapticsIntensity)}")
            appendLine("uiSoundPack                    = ${preferences.uiSoundPack.name}")
            appendLine("uiSfxEnabled                   = ${preferences.uiSfxEnabled}")
            appendLine("uiSfxVolume                    = ${fmtFloat(preferences.uiSfxVolume)}")
            appendLine("ambientBgmEnabled              = ${preferences.ambientBgmEnabled}")
            appendLine("ambientBgmVolume               = ${fmtFloat(preferences.ambientBgmVolume)}")
            appendLine("shortcutL3Action               = ${preferences.shortcutL3Action.name}")
            appendLine("shortcutR3Action               = ${preferences.shortcutR3Action.name}")
            appendLine("optimizationProfileMode        = ${preferences.optimizationProfileMode.name}")
            appendLine("wallpaperPerformanceMode       = ${preferences.wallpaperPerformanceMode.name}")
            appendLine("refreshRateLockMode            = ${preferences.refreshRateLockMode.name}")
            appendLine()

            appendScreenSection(
                header = "CONSOLE_SCREEN_SINGLE",
                config = effectiveConsoleSingle,
                baseline = LibraryScreenCustomizationConfig.DefaultConsoleSingleScreen.sanitized()
            )
            appendScreenSection(
                header = "CONSOLE_SCREEN_DUAL",
                config = effectiveConsoleDual,
                baseline = LibraryScreenCustomizationConfig.DefaultConsoleDualScreen.sanitized()
            )
            appendScreenSection(
                header = "GAMES_SCREEN_SINGLE",
                config = effectiveGamesSingle,
                baseline = LibraryScreenCustomizationConfig.DefaultGamesSingleScreen.sanitized()
            )
            appendScreenSection(
                header = "GAMES_SCREEN_DUAL",
                config = effectiveGamesDual,
                baseline = LibraryScreenCustomizationConfig.DefaultGamesDualScreen.sanitized()
            )

            if (effectiveOverrides.isNotEmpty()) {
                appendLine("[GAMES_PER_CONSOLE_OVERRIDES]")
                effectiveOverrides.toSortedMap().forEach { (key, overrideCfg) ->
                    val sanitized = overrideCfg.sanitized()
                    appendLine("override.$key.summary = ${sanitized.shortSummary()}")
                    appendLine("override.$key.json    = ${sanitized.toJson()}")
                }
                appendLine()
            }

            val consoleSlots = preferences.customConsoleSlots()
            val gamesSlots = preferences.customGamesSlots()
            if (consoleSlots.any { it != null } || gamesSlots.any { it != null }) {
                appendLine("[CUSTOM_SLOTS]")
                consoleSlots.forEachIndexed { idx, slot ->
                    if (slot != null) {
                        val s = slot.sanitized()
                        appendLine("consoleSlot${idx + 1}.summary = ${s.shortSummary()}")
                        appendLine("consoleSlot${idx + 1}.json    = ${s.toJson()}")
                    }
                }
                gamesSlots.forEachIndexed { idx, slot ->
                    if (slot != null) {
                        val s = slot.sanitized()
                        appendLine("gamesSlot${idx + 1}.summary   = ${s.shortSummary()}")
                        appendLine("gamesSlot${idx + 1}.json      = ${s.toJson()}")
                    }
                }
                appendLine()
            }

            appendLine("========================================================================")
            appendLine("END OF ARCDS LAYOUT DEFAULTS LOG")
            appendLine("========================================================================")
        }
    }

    private fun StringBuilder.appendScreenSection(
        header: String,
        config: LibraryScreenCustomizationConfig,
        baseline: LibraryScreenCustomizationConfig
    ) {
        val currentMap = screenPropertiesMap(config)
        val baselineMap = screenPropertiesMap(baseline)
        val diffs = currentMap.entries.filter { (k, v) -> baselineMap[k] != v }

        appendLine("[$header]")
        appendLine("summary = ${config.shortSummary()}")
        appendLine("changedCountVsDefault = ${diffs.size}")
        if (diffs.isNotEmpty()) {
            appendLine("# --- CHANGED FROM CURRENT DEFAULT ---")
            diffs.forEach { (key, value) ->
                appendLine("DIFF $key = $value   (was ${baselineMap[key]})")
            }
        }
        appendLine("# --- ALL PROPERTIES ---")
        currentMap.forEach { (key, value) ->
            appendLine("$key = $value")
        }
        appendLine("json = ${config.toJson()}")
        appendLine("shareCode = ${config.toShareCode()}")
        appendLine()
    }

    private fun screenPropertiesMap(c: LibraryScreenCustomizationConfig): LinkedHashMap<String, String> {
        val map = LinkedHashMap<String, String>(96)
        // Layout & Engine
        map["viewEngine"] = c.viewEngine.name
        map["metadataPlacement"] = c.metadataPlacement.name
        map["metadataPaneSide"] = c.metadataPaneSide.name
        map["splitLeftPaneWeight"] = fmtFloat(c.splitLeftPaneWeight)
        map["artMetadataHeightSplit"] = fmtFloat(c.artMetadataHeightSplit)
        map["outerMarginDp"] = fmtFloat(c.outerMarginDp)
        map["topHubBarMode"] = c.topHubBarMode.name
        map["dualScreenCompanionMode"] = c.dualScreenCompanionMode.name
        map["consoleSortOrder"] = c.consoleSortOrder.name
        map["smartFoldersPlacement"] = c.smartFoldersPlacement.name
        // Grid / List / Cover Strip
        map["gridColumns"] = c.gridColumns.toString()
        map["cardScalePercent"] = c.cardScalePercent.toString()
        map["boxArtAspect"] = c.boxArtAspect.name
        map["mixedAspectAlignment"] = c.mixedAspectAlignment.name
        map["tileSpacingDp"] = fmtFloat(c.tileSpacingDp)
        map["listRowStyle"] = c.listRowStyle.name
        map["listRowDensity"] = c.listRowDensity.name
        map["tileArtSource"] = c.tileArtSource.name
        map["boxArtFitMode"] = c.boxArtFitMode.name
        map["missingArtFallback"] = c.missingArtFallback.name
        // Card Frame & Typography
        map["cardFinish"] = c.cardFinish.name
        map["accentColorSource"] = c.accentColorSource.name
        map["focusBorderStyle"] = c.focusBorderStyle.name
        map["borderThicknessDp"] = fmtFloat(c.borderThicknessDp)
        map["cornerRadiusDp"] = fmtFloat(c.cornerRadiusDp)
        map["focusZoomScale"] = fmtFloat(c.focusZoomScale)
        map["focusGlowPercent"] = c.focusGlowPercent.toString()
        map["animatedBorderLightSweep"] = c.animatedBorderLightSweep.toString()
        map["cardDropShadowPercent"] = c.cardDropShadowPercent.toString()
        map["subtle3DTiltOnFocus"] = c.subtle3DTiltOnFocus.toString()
        map["showClearLogoOverlayOnTiles"] = c.showClearLogoOverlayOnTiles.toString()
        map["titleFontScalePercent"] = c.titleFontScalePercent.toString()
        map["longTitleMode"] = c.longTitleMode.name
        // Backdrop & Atmosphere
        map["showDynamicBackdrop"] = c.showDynamicBackdrop.toString()
        map["backdropMotionMode"] = c.backdropMotionMode.name
        map["backdropDimPercent"] = c.backdropDimPercent.toString()
        map["backdropBlurDp"] = fmtFloat(c.backdropBlurDp)
        map["showAmbientTileGlow"] = c.showAmbientTileGlow.toString()
        map["unfocusedDimPercent"] = c.unfocusedDimPercent.toString()
        map["unfocusedMonochromeFade"] = c.unfocusedMonochromeFade.toString()
        // Motion & Interaction
        map["focusAnimation"] = c.focusAnimation.name
        map["scrollBehavior"] = c.scrollBehavior.name
        map["scrollAnchorMode"] = c.scrollAnchorMode.name
        map["wrapRowEdges"] = c.wrapRowEdges.toString()
        map["folderTransition"] = c.folderTransition.name
        map["tileTapBehavior"] = c.tileTapBehavior.name
        map["idleScreenshotCycle"] = c.idleScreenshotCycle.toString()
        // Modular HUD & Screen Toggles
        map["titleDisplayMode"] = c.titleDisplayMode.name
        map["badgeVisibilityMode"] = c.badgeVisibilityMode.name
        map["badgeCornerPlacement"] = c.badgeCornerPlacement.name
        map["showFolderHeaderBar"] = c.showFolderHeaderBar.toString()
        map["showGameCountBadges"] = c.showGameCountBadges.toString()
        map["showConsoleSpecsAndYear"] = c.showConsoleSpecsAndYear.toString()
        map["showRecentlyPlayedShelf"] = c.showRecentlyPlayedShelf.toString()
        map["showControllerHints"] = c.showControllerHints.toString()
        map["showSortFilterChip"] = c.showSortFilterChip.toString()
        map["showAlphabetRail"] = c.showAlphabetRail.toString()
        map["showSynopsisInPane"] = c.showSynopsisInPane.toString()
        map["metadataHeaderStyle"] = c.metadataHeaderStyle.name
        map["showPlaytimeAndRaStats"] = c.showPlaytimeAndRaStats.toString()
        map["showStatusBadges"] = c.showStatusBadges.toString()
        map["showRatingYearPill"] = c.showRatingYearPill.toString()
        map["showRaProgressBadge"] = c.showRaProgressBadge.toString()
        map["showMultiDiscBadge"] = c.showMultiDiscBadge.toString()
        map["showEmulatorPill"] = c.showEmulatorPill.toString()
        map["showListThumbnails"] = c.showListThumbnails.toString()
        map["showPositionCounter"] = c.showPositionCounter.toString()
        // Embedded 3D Carousel Config
        appendCarouselProperties(map, c.carouselConfig)
        return map
    }

    private fun appendCarouselProperties(
        map: LinkedHashMap<String, String>,
        cc: CarouselCustomizationConfig
    ) {
        map["carousel.orientationMode"] = cc.orientationMode.name
        map["carousel.heroScale"] = fmtFloat(cc.heroScale)
        map["carousel.unfocusedScale"] = fmtFloat(cc.unfocusedScale)
        map["carousel.cardAspect"] = cc.cardAspect.name
        map["carousel.singleScreenCarouselWeight"] = fmtFloat(cc.singleScreenCarouselWeight)
        map["carousel.tiltDirection"] = cc.tiltDirection.name
        map["carousel.tiltAngleDegrees"] = fmtFloat(cc.tiltAngleDegrees)
        map["carousel.overlapPercent"] = fmtFloat(cc.overlapPercent)
        map["carousel.slabThicknessDp"] = fmtFloat(cc.slabThicknessDp)
        map["carousel.visibleCardCount"] = cc.visibleCardCount.toString()
        map["carousel.infiniteLoop"] = cc.infiniteLoop.toString()
        map["carousel.cornerRadiusDp"] = fmtFloat(cc.cornerRadiusDp)
        map["carousel.monochromeFadeOuter"] = cc.monochromeFadeOuter.toString()
        map["carousel.parallaxDepthDp"] = fmtFloat(cc.parallaxDepthDp)
        map["carousel.heroRimGlowPercent"] = cc.heroRimGlowPercent.toString()
        map["carousel.reflectionShadowPercent"] = cc.reflectionShadowPercent.toString()
        map["carousel.activeSpecularSheen"] = cc.activeSpecularSheen.toString()
        map["carousel.backdropBrightnessPercent"] = cc.backdropBrightnessPercent.toString()
        map["carousel.animationStyle"] = cc.animationStyle.name
        map["carousel.idleEffect"] = cc.idleEffect.name
        map["carousel.animationSpeed"] = fmtFloat(cc.animationSpeed)
        map["carousel.cameraPerspectivePercent"] = cc.cameraPerspectivePercent.toString()
        map["carousel.curveArchDp"] = fmtFloat(cc.curveArchDp)
        map["carousel.unfocusedDimPercent"] = cc.unfocusedDimPercent.toString()
        map["carousel.edgeFadePercent"] = cc.edgeFadePercent.toString()
        map["carousel.stageOffsetDp"] = fmtFloat(cc.stageOffsetDp)
        map["carousel.cardBorderStyle"] = cc.cardBorderStyle.name
        map["carousel.cardBorderThicknessDp"] = fmtFloat(cc.cardBorderThicknessDp)
        map["carousel.cardFinish"] = cc.cardFinish.name
        map["carousel.outerDepthBlur"] = cc.outerDepthBlur.toString()
        map["carousel.artworkScalePercent"] = cc.artworkScalePercent.toString()
        map["carousel.heroBorderLightSweep"] = cc.heroBorderLightSweep.toString()
        map["carousel.heroBacklightHaloPercent"] = cc.heroBacklightHaloPercent.toString()
        map["carousel.stageVignettePercent"] = cc.stageVignettePercent.toString()
        map["carousel.momentumFriction"] = fmtFloat(cc.momentumFriction)
        map["carousel.reverseScroll"] = cc.reverseScroll.toString()
        map["carousel.arrivalPopPercent"] = cc.arrivalPopPercent.toString()
        map["carousel.showHeroGameCount"] = cc.showHeroGameCount.toString()
        map["carousel.showHeroConsoleTitle"] = cc.showHeroConsoleTitle.toString()
        map["carousel.positionIndicator"] = cc.positionIndicator.name
    }

    private fun fmtFloat(value: Float): String = String.format(Locale.US, "%.2f", value)
}
