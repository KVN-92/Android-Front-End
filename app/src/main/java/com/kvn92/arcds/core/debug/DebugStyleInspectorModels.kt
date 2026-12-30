package com.kvn92.arcds.core.debug

import androidx.compose.runtime.Immutable
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPlacement
import java.util.Locale

enum class DebugTargetScreen(val label: String, val shortLabel: String) {
    PRIMARY("Primary (Top)", "Primary"),
    SECONDARY("2nd Screen (Bottom)", "2nd Screen");

    fun opposite(): DebugTargetScreen = if (this == PRIMARY) SECONDARY else PRIMARY
}

enum class DebugDisplayProfile(val label: String, val shortLabel: String) {
    SINGLE_SCREEN("Single-Screen", "Single"),
    DUAL_SCREEN("Dual-Screen", "Dual")
}

enum class DebugStylePageId(
    val displayName: String,
    val screenOwner: DebugTargetScreen? // null = applies to both screens as global baseline
) {
    GLOBAL_APP("Global App Baseline", null),

    // Primary Screen core views & overlays
    PRIMARY_CONSOLE_DECK("Console Library", DebugTargetScreen.PRIMARY),
    PRIMARY_GAMES_LIBRARY("Games Library", DebugTargetScreen.PRIMARY),
    PRIMARY_GAME_DETAIL_MODAL("Game Detail / Actions", DebugTargetScreen.PRIMARY),
    PRIMARY_APPS_DRAWER("Apps Drawer", DebugTargetScreen.PRIMARY),
    PRIMARY_ROMM_HUB("RomM Cloud Hub", DebugTargetScreen.PRIMARY),
    PRIMARY_RA_HUB("RetroAchievements Hub", DebugTargetScreen.PRIMARY),
    PRIMARY_DOWNLOADS_HUB("Downloads Hub", DebugTargetScreen.PRIMARY),
    PRIMARY_LEFT_PAGES_MENU("Left Pages Menu", DebugTargetScreen.PRIMARY),
    PRIMARY_QUICK_PANEL("Start Quick Panel", DebugTargetScreen.PRIMARY),
    PRIMARY_SEARCH_OVERLAY("Global Search Overlay", DebugTargetScreen.PRIMARY),
    PRIMARY_PERMISSIONS_MODAL("Permissions Checklist", DebugTargetScreen.PRIMARY),

    // Separate Settings Sub-Pages
    SETTINGS_MAIN("Settings • Main Menu", DebugTargetScreen.PRIMARY),
    SETTINGS_EMULATOR_PROFILES("Settings • Emulator Profiles", DebugTargetScreen.PRIMARY),
    SETTINGS_SCREEN_ROUTING("Settings • Screen Routing", DebugTargetScreen.PRIMARY),
    SETTINGS_CREDENTIALS("Settings • Credentials & Logins", DebugTargetScreen.PRIMARY),
    SETTINGS_SHIZUKU_GUIDE("Settings • Shizuku Guide", DebugTargetScreen.PRIMARY),
    SETTINGS_CUSTOMIZATION_HUB("Settings • Customization Hub", DebugTargetScreen.PRIMARY),
    SETTINGS_SCREEN_STUDIO("Settings • Screen Studio", DebugTargetScreen.PRIMARY),

    // Secondary (Companion) Screen views
    COMPANION_BROWSE_CONSOLE("Companion • Console Preview", DebugTargetScreen.SECONDARY),
    COMPANION_BROWSE_GAME("Companion • Game Showcase", DebugTargetScreen.SECONDARY),
    COMPANION_ACTIVE_GAME("Companion • Active Game HUD", DebugTargetScreen.SECONDARY),
    COMPANION_APP_DRAWER("Companion • App Drawer", DebugTargetScreen.SECONDARY),
    COMPANION_HUB_PREVIEW("Companion • Hub Preview", DebugTargetScreen.SECONDARY);

    fun isLibraryPage(): Boolean =
        this == PRIMARY_CONSOLE_DECK || this == PRIMARY_GAMES_LIBRARY

    companion object {
        fun fromStored(raw: String?): DebugStylePageId? =
            entries.firstOrNull { it.name == raw }

        fun pagesForScreen(screen: DebugTargetScreen): List<DebugStylePageId> =
            listOf(GLOBAL_APP) + entries.filter { it.screenOwner == screen }
    }
}

@Immutable
data class DebugPageProfileKey(
    val pageId: DebugStylePageId,
    val displayProfile: DebugDisplayProfile
) {
    val storageKey: String get() = "${pageId.name}::${displayProfile.name}"

    val displayLabel: String get() = "${pageId.displayName} [${displayProfile.shortLabel}]"

    companion object {
        fun fromStorageKey(raw: String): DebugPageProfileKey? {
            val parts = raw.split("::")
            if (parts.size != 2) return null
            val page = DebugStylePageId.fromStored(parts[0]) ?: return null
            val profile = DebugDisplayProfile.entries.firstOrNull { it.name == parts[1] } ?: return null
            return DebugPageProfileKey(page, profile)
        }
    }
}

enum class DebugFontFamilyChoice(val label: String) {
    DEFAULT("Default (App)"),
    SPACE_GROTESK("Space Grotesk"),
    JETBRAINS_MONO("JetBrains Mono"),
    SYSTEM_SANS("System Sans"),
    EDITORIAL_SERIF("Editorial Serif"),
    SYSTEM_MONO("System Mono");

    companion object {
        fun fromStored(raw: String?): DebugFontFamilyChoice =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}

enum class DebugFontWeightBias(val label: String) {
    LIGHTER("Lighter"),
    NORMAL("Normal"),
    BOLDER("Bolder");

    companion object {
        fun fromStored(raw: String?): DebugFontWeightBias =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DebugInspectorTab(val label: String) {
    LAYOUT("Layout"),
    TYPOGRAPHY("Type"),
    COLORS_GLASS("Colors"),
    ATMOSPHERE("FX & Guides"),
    JOURNAL("Journal"),
    LOG_DIFF("Log & Export")
}

enum class DebugVoiceTag(val label: String, val badgeText: String) {
    BUG("Bug", "BUG"),
    FIX("Fix", "FIX"),
    FEATURE("Feature", "FEATURE"),
    UI("UI", "UI");

    companion object {
        fun fromStored(raw: String?): DebugVoiceTag =
            entries.firstOrNull { it.name == raw } ?: BUG

        private val SPOKEN_PREFIX_REGEX =
            Regex("^\\s*(bug|fix|feature|ui)(?:\\s*[:\\-,]\\s*|\\s+)(.+)$", RegexOption.IGNORE_CASE)

        /**
         * If the spoken sentence starts with "Bug ...", "Fix ...", "Feature ...", or "UI ...",
         * extracts the matching tag and strips the spoken prefix cleanly.
         */
        fun parseSpokenPrefix(rawTranscript: String): Pair<DebugVoiceTag?, String> {
            val trimmed = rawTranscript.trim()
            if (trimmed.isBlank()) return null to ""
            val match = SPOKEN_PREFIX_REGEX.matchEntire(trimmed) ?: return null to trimmed
            val keyword = match.groupValues[1].uppercase(Locale.US)
            val remainder = match.groupValues[2].trim()
            val tag = when (keyword) {
                "BUG" -> BUG
                "FIX" -> FIX
                "FEATURE" -> FEATURE
                "UI" -> UI
                else -> null
            }
            return if (tag != null && remainder.isNotBlank()) {
                tag to remainder.replaceFirstChar { it.titlecase(Locale.US) }
            } else {
                null to trimmed
            }
        }
    }
}

enum class DebugVoiceEntrySource {
    VOICE,
    TYPED
}

@Immutable
data class DebugRulerOptions(
    val showGrid8dp: Boolean = false,
    val showSafeAreaBounds: Boolean = false,
    val showResolutionReadout: Boolean = false,
    val showCenterCrosshairs: Boolean = false
) {
    val anyEnabled: Boolean
        get() = showGrid8dp || showSafeAreaBounds || showResolutionReadout || showCenterCrosshairs
}

@Immutable
data class DebugLibraryPreviewOverride(
    val viewEngine: LibraryViewEngine? = null,
    val gridColumns: Int? = null,
    val cardScalePercent: Int? = null,
    val tileSpacingDp: Float? = null,
    val metadataPlacement: MetadataPlacement? = null,
    val backdropDimPercent: Int? = null,
    val carouselHeroScale: Float? = null,
    val carouselTiltDegrees: Float? = null,
    val carouselOverlapPercent: Float? = null
) {
    fun isEmpty(): Boolean =
        viewEngine == null &&
            gridColumns == null &&
            cardScalePercent == null &&
            tileSpacingDp == null &&
            metadataPlacement == null &&
            backdropDimPercent == null &&
            carouselHeroScale == null &&
            carouselTiltDegrees == null &&
            carouselOverlapPercent == null

    fun mergeOver(base: DebugLibraryPreviewOverride): DebugLibraryPreviewOverride =
        DebugLibraryPreviewOverride(
            viewEngine = viewEngine ?: base.viewEngine,
            gridColumns = gridColumns ?: base.gridColumns,
            cardScalePercent = cardScalePercent ?: base.cardScalePercent,
            tileSpacingDp = tileSpacingDp ?: base.tileSpacingDp,
            metadataPlacement = metadataPlacement ?: base.metadataPlacement,
            backdropDimPercent = backdropDimPercent ?: base.backdropDimPercent,
            carouselHeroScale = carouselHeroScale ?: base.carouselHeroScale,
            carouselTiltDegrees = carouselTiltDegrees ?: base.carouselTiltDegrees,
            carouselOverlapPercent = carouselOverlapPercent ?: base.carouselOverlapPercent
        )
}

@Immutable
data class DebugPageStyleOverride(
    // Layout & Bars
    val paddingTopDp: Float? = null,
    val paddingBottomDp: Float? = null,
    val paddingStartDp: Float? = null,
    val paddingEndDp: Float? = null,
    val offsetXDp: Float? = null,
    val offsetYDp: Float? = null,
    val contentScale: Float? = null,
    val uiDensityScale: Float? = null,
    val cornerRadiusDp: Float? = null,
    val borderWidthDp: Float? = null,
    val spacingScale: Float? = null,
    val containerWidthFraction: Float? = null,
    val topBarHeightDp: Float? = null,
    val bottomBarHeightDp: Float? = null,
    val cardAspectRatio: Float? = null,

    // Typography
    val fontFamilyChoice: DebugFontFamilyChoice? = null,
    val fontScale: Float? = null,
    val titleFontScale: Float? = null,
    val bodyFontScale: Float? = null,
    val letterSpacingDeltaSp: Float? = null,
    val lineHeightScale: Float? = null,
    val fontWeightBias: DebugFontWeightBias? = null,

    // Colors & Glass
    val primaryAccentHex: String? = null,
    val secondaryAccentHex: String? = null,
    val backgroundHex: String? = null,
    val surfaceHex: String? = null,
    val glassSurfaceAlpha: Float? = null,
    val glassBorderAlpha: Float? = null,
    val rimLightAlpha: Float? = null,
    val scrimAlpha: Float? = null,
    val textSecondaryAlpha: Float? = null,
    val bloomMultiplier: Float? = null,

    // Atmosphere & FX
    val backdropDimAlpha: Float? = null,
    val vignetteAlpha: Float? = null,
    val showSilkWavesOverride: Boolean? = null,
    val waveIntensity: Float? = null,
    val showBokehOverride: Boolean? = null,
    val showScanlinesOverride: Boolean? = null,
    val saturation: Float? = null,
    val brightnessOffset: Float? = null,

    // Debug-layered Library Preview Overrides (Console / Games screens only)
    val libraryPreview: DebugLibraryPreviewOverride = DebugLibraryPreviewOverride(),

    // Developer Note & Linked Screenshots
    val developerNote: String = "",
    val linkedScreenshots: List<String> = emptyList()
) {
    /**
     * Page override replaces global override property-by-property (never multiplies).
     */
    fun replaceOver(global: DebugPageStyleOverride): DebugPageStyleOverride =
        DebugPageStyleOverride(
            paddingTopDp = paddingTopDp ?: global.paddingTopDp,
            paddingBottomDp = paddingBottomDp ?: global.paddingBottomDp,
            paddingStartDp = paddingStartDp ?: global.paddingStartDp,
            paddingEndDp = paddingEndDp ?: global.paddingEndDp,
            offsetXDp = offsetXDp ?: global.offsetXDp,
            offsetYDp = offsetYDp ?: global.offsetYDp,
            contentScale = contentScale ?: global.contentScale,
            uiDensityScale = uiDensityScale ?: global.uiDensityScale,
            cornerRadiusDp = cornerRadiusDp ?: global.cornerRadiusDp,
            borderWidthDp = borderWidthDp ?: global.borderWidthDp,
            spacingScale = spacingScale ?: global.spacingScale,
            containerWidthFraction = containerWidthFraction ?: global.containerWidthFraction,
            topBarHeightDp = topBarHeightDp ?: global.topBarHeightDp,
            bottomBarHeightDp = bottomBarHeightDp ?: global.bottomBarHeightDp,
            cardAspectRatio = cardAspectRatio ?: global.cardAspectRatio,
            fontFamilyChoice = fontFamilyChoice ?: global.fontFamilyChoice,
            fontScale = fontScale ?: global.fontScale,
            titleFontScale = titleFontScale ?: global.titleFontScale,
            bodyFontScale = bodyFontScale ?: global.bodyFontScale,
            letterSpacingDeltaSp = letterSpacingDeltaSp ?: global.letterSpacingDeltaSp,
            lineHeightScale = lineHeightScale ?: global.lineHeightScale,
            fontWeightBias = fontWeightBias ?: global.fontWeightBias,
            primaryAccentHex = primaryAccentHex ?: global.primaryAccentHex,
            secondaryAccentHex = secondaryAccentHex ?: global.secondaryAccentHex,
            backgroundHex = backgroundHex ?: global.backgroundHex,
            surfaceHex = surfaceHex ?: global.surfaceHex,
            glassSurfaceAlpha = glassSurfaceAlpha ?: global.glassSurfaceAlpha,
            glassBorderAlpha = glassBorderAlpha ?: global.glassBorderAlpha,
            rimLightAlpha = rimLightAlpha ?: global.rimLightAlpha,
            scrimAlpha = scrimAlpha ?: global.scrimAlpha,
            textSecondaryAlpha = textSecondaryAlpha ?: global.textSecondaryAlpha,
            bloomMultiplier = bloomMultiplier ?: global.bloomMultiplier,
            backdropDimAlpha = backdropDimAlpha ?: global.backdropDimAlpha,
            vignetteAlpha = vignetteAlpha ?: global.vignetteAlpha,
            showSilkWavesOverride = showSilkWavesOverride ?: global.showSilkWavesOverride,
            waveIntensity = waveIntensity ?: global.waveIntensity,
            showBokehOverride = showBokehOverride ?: global.showBokehOverride,
            showScanlinesOverride = showScanlinesOverride ?: global.showScanlinesOverride,
            saturation = saturation ?: global.saturation,
            brightnessOffset = brightnessOffset ?: global.brightnessOffset,
            libraryPreview = libraryPreview.mergeOver(global.libraryPreview),
            developerNote = developerNote.ifBlank { global.developerNote },
            linkedScreenshots = (linkedScreenshots + global.linkedScreenshots).distinct()
        )

    fun diffMap(): LinkedHashMap<String, Pair<String, String>> {
        val diffs = LinkedHashMap<String, Pair<String, String>>()
        fun addFloat(key: String, v: Float?, def: String, suffix: String = "") {
            if (v != null) diffs[key] = "${String.format(Locale.US, "%.2f", v)}$suffix" to def
        }
        fun addInt(key: String, v: Int?, def: String, suffix: String = "") {
            if (v != null) diffs[key] = "$v$suffix" to def
        }
        fun addStr(key: String, v: String?, def: String) {
            if (!v.isNullOrBlank()) diffs[key] = v to def
        }
        fun addBool(key: String, v: Boolean?, def: String) {
            if (v != null) diffs[key] = v.toString() to def
        }

        addFloat("paddingTopDp", paddingTopDp, "0.00dp", "dp")
        addFloat("paddingBottomDp", paddingBottomDp, "0.00dp", "dp")
        addFloat("paddingStartDp", paddingStartDp, "0.00dp", "dp")
        addFloat("paddingEndDp", paddingEndDp, "0.00dp", "dp")
        addFloat("offsetXDp", offsetXDp, "0.00dp", "dp")
        addFloat("offsetYDp", offsetYDp, "0.00dp", "dp")
        addFloat("contentScale", contentScale, "1.00x", "x")
        addFloat("uiDensityScale", uiDensityScale, "1.00x", "x")
        addFloat("cornerRadiusDp", cornerRadiusDp, "default", "dp")
        addFloat("borderWidthDp", borderWidthDp, "default", "dp")
        addFloat("spacingScale", spacingScale, "1.00x", "x")
        addFloat("containerWidthFraction", containerWidthFraction, "1.00")
        addFloat("topBarHeightDp", topBarHeightDp, "default", "dp")
        addFloat("bottomBarHeightDp", bottomBarHeightDp, "default", "dp")
        addFloat("cardAspectRatio", cardAspectRatio, "default")

        if (fontFamilyChoice != null && fontFamilyChoice != DebugFontFamilyChoice.DEFAULT) {
            diffs["fontFamilyChoice"] = fontFamilyChoice.name to "DEFAULT"
        }
        addFloat("fontScale", fontScale, "1.00x", "x")
        addFloat("titleFontScale", titleFontScale, "1.00x", "x")
        addFloat("bodyFontScale", bodyFontScale, "1.00x", "x")
        addFloat("letterSpacingDeltaSp", letterSpacingDeltaSp, "0.00sp", "sp")
        addFloat("lineHeightScale", lineHeightScale, "1.00x", "x")
        if (fontWeightBias != null && fontWeightBias != DebugFontWeightBias.NORMAL) {
            diffs["fontWeightBias"] = fontWeightBias.name to "NORMAL"
        }

        addStr("primaryAccentHex", primaryAccentHex, "theme_default")
        addStr("secondaryAccentHex", secondaryAccentHex, "theme_default")
        addStr("backgroundHex", backgroundHex, "theme_default")
        addStr("surfaceHex", surfaceHex, "theme_default")
        addFloat("glassSurfaceAlpha", glassSurfaceAlpha, "theme_default")
        addFloat("glassBorderAlpha", glassBorderAlpha, "theme_default")
        addFloat("rimLightAlpha", rimLightAlpha, "theme_default")
        addFloat("scrimAlpha", scrimAlpha, "theme_default")
        addFloat("textSecondaryAlpha", textSecondaryAlpha, "theme_default")
        addFloat("bloomMultiplier", bloomMultiplier, "1.00x", "x")

        addFloat("backdropDimAlpha", backdropDimAlpha, "0.00")
        addFloat("vignetteAlpha", vignetteAlpha, "0.00")
        addBool("showSilkWavesOverride", showSilkWavesOverride, "theme_default")
        addFloat("waveIntensity", waveIntensity, "theme_default")
        addBool("showBokehOverride", showBokehOverride, "theme_default")
        addBool("showScanlinesOverride", showScanlinesOverride, "theme_default")
        addFloat("saturation", saturation, "1.00")
        addFloat("brightnessOffset", brightnessOffset, "0.00")

        libraryPreview.viewEngine?.let { diffs["libraryPreview.viewEngine"] = it.name to "saved_config" }
        addInt("libraryPreview.gridColumns", libraryPreview.gridColumns, "saved_config")
        addInt("libraryPreview.cardScalePercent", libraryPreview.cardScalePercent, "saved_config", "%")
        addFloat("libraryPreview.tileSpacingDp", libraryPreview.tileSpacingDp, "saved_config", "dp")
        libraryPreview.metadataPlacement?.let { diffs["libraryPreview.metadataPlacement"] = it.name to "saved_config" }
        addInt("libraryPreview.backdropDimPercent", libraryPreview.backdropDimPercent, "saved_config", "%")
        addFloat("libraryPreview.carouselHeroScale", libraryPreview.carouselHeroScale, "saved_config")
        addFloat("libraryPreview.carouselTiltDegrees", libraryPreview.carouselTiltDegrees, "saved_config", "deg")
        addFloat("libraryPreview.carouselOverlapPercent", libraryPreview.carouselOverlapPercent, "saved_config")

        return diffs
    }

    fun changeCount(): Int = diffMap().size

    fun hasAnyContent(): Boolean =
        changeCount() > 0 || developerNote.isNotBlank() || linkedScreenshots.isNotEmpty()

    companion object {
        val Empty = DebugPageStyleOverride()
    }
}

@Immutable
data class DebugVoiceJournalEntry(
    val id: String,
    val createdAtEpochMs: Long,
    val formattedTimestamp: String,
    val category: DebugVoiceTag,
    val targetScreen: DebugTargetScreen,
    val pageId: DebugStylePageId,
    val pageLabel: String,
    val displayProfile: DebugDisplayProfile,
    val resolutionDpiLabel: String = "",
    val activeConsoleName: String = "",
    val focusedItemLabel: String = "",
    val activeViewEngine: String = "",
    val transcriptText: String,
    val screenshotFileName: String? = null,
    val source: DebugVoiceEntrySource = DebugVoiceEntrySource.VOICE
)

@Immutable
data class DebugRuntimeContext(
    val displayProfile: DebugDisplayProfile = DebugDisplayProfile.SINGLE_SCREEN,
    val displayModeLabel: String = "SINGLE_LANDSCAPE",
    val primaryPageId: DebugStylePageId = DebugStylePageId.PRIMARY_CONSOLE_DECK,
    val secondaryPageId: DebugStylePageId = DebugStylePageId.COMPANION_BROWSE_CONSOLE,
    val primaryResolutionLabel: String = "",
    val secondaryResolutionLabel: String = "",
    val activeConsoleName: String = "",
    val focusedItemLabel: String = "",
    val activeViewEngine: String = "",
    val activeConsoleAccentHex: String? = null,
    val isGameplayActive: Boolean = false
) {
    fun detectedPageFor(screen: DebugTargetScreen): DebugStylePageId =
        if (screen == DebugTargetScreen.PRIMARY) primaryPageId else secondaryPageId

    fun resolutionFor(screen: DebugTargetScreen): String =
        if (screen == DebugTargetScreen.PRIMARY) primaryResolutionLabel else secondaryResolutionLabel
}

@Immutable
data class DebugVoiceCaptureState(
    val isRecording: Boolean = false,
    val isAppendMode: Boolean = false,
    val partialTranscript: String = "",
    val stitchedTranscript: String = "",
    val rmsLevel: Float = 0f,
    val statusMessage: String? = null,
    val needsMicPermissionBannerOnSecondary: Boolean = false,
    val isSpeechAvailable: Boolean = true,
    val showOfflineHint: Boolean = false
) {
    val combinedLivePreview: String
        get() = listOf(stitchedTranscript.trim(), partialTranscript.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

@Immutable
data class DebugInlineEditorState(
    val isOpen: Boolean = false,
    val title: String = "",
    val targetEntryId: String? = null, // null -> new journal entry or page note
    val isPageDeveloperNote: Boolean = false,
    val isHexColorInput: Boolean = false,
    val hexColorFieldKey: String? = null,
    val text: String = ""
)

@Immutable
data class DebugInspectorUiState(
    val isDevModeEnabled: Boolean = true,
    val isOpen: Boolean = false,
    val targetScreen: DebugTargetScreen = DebugTargetScreen.PRIMARY,
    val activeTab: DebugInspectorTab = DebugInspectorTab.LAYOUT,
    val drawerOpacity: Float = 0.84f,
    val isCompactHeight: Boolean = true,
    val isPeekHidden: Boolean = false,
    val isComparingOriginal: Boolean = false,
    val autoDetectPage: Boolean = true,
    val manualPageId: DebugStylePageId? = null,
    val rulerOptions: DebugRulerOptions = DebugRulerOptions(),
    val activeVoiceTag: DebugVoiceTag = DebugVoiceTag.BUG,
    val runtimeContext: DebugRuntimeContext = DebugRuntimeContext(),
    val profiles: Map<String, DebugPageStyleOverride> = emptyMap(),
    val journalEntries: List<DebugVoiceJournalEntry> = emptyList(),
    val voiceState: DebugVoiceCaptureState = DebugVoiceCaptureState(),
    val inlineEditor: DebugInlineEditorState = DebugInlineEditorState(),
    val canUndo: Boolean = false,
    val versionRolloverPrompt: String? = null,
    val lastExportStylePath: String? = null,
    val lastExportJournalPath: String? = null,
    val lastScreenshotFileName: String? = null,
    val statusBanner: String? = null
) {
    val activePageId: DebugStylePageId
        get() = if (!autoDetectPage && manualPageId != null) {
            manualPageId
        } else {
            runtimeContext.detectedPageFor(targetScreen)
        }

    val activeProfileKey: DebugPageProfileKey
        get() = DebugPageProfileKey(activePageId, runtimeContext.displayProfile)

    val activePageOverride: DebugPageStyleOverride
        get() = profiles[activeProfileKey.storageKey] ?: DebugPageStyleOverride.Empty

    val totalModifiedProfilesCount: Int
        get() = profiles.values.count { it.hasAnyContent() }

    val totalStyleChangesCount: Int
        get() = profiles.values.sumOf { it.changeCount() }

    fun effectiveOverrideFor(
        pageId: DebugStylePageId,
        displayProfile: DebugDisplayProfile = runtimeContext.displayProfile
    ): DebugPageStyleOverride {
        if (!isDevModeEnabled || isComparingOriginal) return DebugPageStyleOverride.Empty
        val globalKey = DebugPageProfileKey(DebugStylePageId.GLOBAL_APP, displayProfile).storageKey
        val pageKey = DebugPageProfileKey(pageId, displayProfile).storageKey
        val global = profiles[globalKey] ?: DebugPageStyleOverride.Empty
        val page = profiles[pageKey] ?: DebugPageStyleOverride.Empty
        return if (pageId == DebugStylePageId.GLOBAL_APP) global else page.replaceOver(global)
    }

    /**
     * Dual-screen opposite placement:
     * - Single-screen: Drawer renders on Primary screen.
     * - Dual-screen: Drawer renders on the screen OPPOSITE to [targetScreen].
     */
    fun shouldRenderDrawerOn(screen: DebugTargetScreen): Boolean {
        if (!isDevModeEnabled || !isOpen) return false
        return if (runtimeContext.displayProfile == DebugDisplayProfile.SINGLE_SCREEN) {
            screen == DebugTargetScreen.PRIMARY
        } else {
            screen == targetScreen.opposite()
        }
    }
}
