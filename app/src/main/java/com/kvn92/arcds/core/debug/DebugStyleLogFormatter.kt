package com.kvn92.arcds.core.debug

import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.data.local.LauncherPreferences
import java.util.Locale

/**
 * Pure-Kotlin dual exporter generating:
 * 1. `arcds_debug_style_tweaks.txt` — strict DIFF / KEY=VALUE / JSON blocks per modified
 *    (Page, Single|Dual) profile + embedded library configs + full voice journal section.
 * 2. `arcds_debug_voice_journal.txt` — clean Markdown checklist (`- [ ] **[BUG]** ...`)
 *    with category counts, auto-stamped runtime context, and linked screenshot filenames.
 */
object DebugStyleLogFormatter {

    const val STYLE_LATEST_FILE_NAME = "arcds_debug_style_tweaks.txt"
    const val STYLE_SNAPSHOT_PREFIX = "arcds_debug_style_tweaks_"
    const val JOURNAL_LATEST_FILE_NAME = "arcds_debug_voice_journal.txt"
    const val JOURNAL_SNAPSHOT_PREFIX = "arcds_debug_voice_journal_"
    const val SCREENSHOT_FILE_PREFIX = "arcds_debug_shot_"

    fun formatVoiceJournalMarkdown(
        entries: List<DebugVoiceJournalEntry>,
        appVersionLabel: String = "ArcDS",
        deviceLabel: String = "Android",
        exportedAtDisplay: String = ""
    ): String {
        val bugs = entries.count { it.category == DebugVoiceTag.BUG }
        val fixes = entries.count { it.category == DebugVoiceTag.FIX }
        val features = entries.count { it.category == DebugVoiceTag.FEATURE }
        val uiTweaks = entries.count { it.category == DebugVoiceTag.UI }

        return buildString {
            appendLine("# ArcDS Developer Voice Journal")
            appendLine()
            if (exportedAtDisplay.isNotBlank()) appendLine("- **Exported At:** $exportedAtDisplay")
            appendLine("- **App Version:** $appVersionLabel")
            appendLine("- **Device:** $deviceLabel")
            appendLine(
                "- **Summary Counts:** ${entries.size} total " +
                    "(`BUG`: $bugs | `FIX`: $fixes | `FEATURE`: $features | `UI`: $uiTweaks)"
            )
            appendLine()

            if (entries.isEmpty()) {
                appendLine("_No voice or typed journal entries recorded in this session._")
                return@buildString
            }

            appendLine("## Actionable Checklist (Chronological)")
            appendLine()
            entries.forEachIndexed { idx, entry ->
                val metaParts = buildList {
                    add(entry.targetScreen.shortLabel)
                    add(entry.pageLabel)
                    add(entry.displayProfile.shortLabel)
                    if (entry.activeConsoleName.isNotBlank()) add("Console=${entry.activeConsoleName}")
                    if (entry.focusedItemLabel.isNotBlank()) add("Focus=${entry.focusedItemLabel}")
                    if (entry.activeViewEngine.isNotBlank()) add("View=${entry.activeViewEngine}")
                    if (entry.resolutionDpiLabel.isNotBlank()) add(entry.resolutionDpiLabel)
                }
                appendLine(
                    "- [ ] **[${entry.category.badgeText}]** `${entry.formattedTimestamp}` " +
                        "(${metaParts.joinToString(" • ")})"
                )
                appendLine("  ${entry.transcriptText.trim()}")
                if (!entry.screenshotFileName.isNullOrBlank()) {
                    appendLine("  - Screenshot: `${entry.screenshotFileName}`")
                }
                if (idx != entries.lastIndex) appendLine()
            }
        }
    }

    fun formatStyleTweaksLog(
        state: DebugInspectorUiState,
        preferences: LauncherPreferences? = null,
        appVersionLabel: String = "ArcDS",
        deviceLabel: String = "Android",
        exportedAtDisplay: String = ""
    ): String {
        val modifiedProfiles = state.profiles.entries
            .mapNotNull { (key, override) ->
                val parsedKey = DebugPageProfileKey.fromStorageKey(key) ?: return@mapNotNull null
                if (!override.hasAnyContent()) return@mapNotNull null
                parsedKey to override
            }
            .sortedWith(compareBy({ it.first.pageId.ordinal }, { it.first.displayProfile.ordinal }))

        val activeKey = state.activeProfileKey
        val profilesToWrite = if (modifiedProfiles.any { it.first == activeKey }) {
            modifiedProfiles
        } else {
            modifiedProfiles + (activeKey to state.activePageOverride)
        }

        return buildString {
            appendLine("========================================================================")
            appendLine("ARCDS DEVELOPER DEBUG STYLE INSPECTOR & VOICE JOURNAL LOG")
            appendLine("========================================================================")
            if (exportedAtDisplay.isNotBlank()) appendLine("ExportedAt            : $exportedAtDisplay")
            appendLine("AppVersion            : $appVersionLabel")
            appendLine("Device                : $deviceLabel")
            appendLine("ActiveDisplayMode     : ${state.runtimeContext.displayModeLabel} (${state.runtimeContext.displayProfile.label})")
            appendLine("PrimaryResolution     : ${state.runtimeContext.primaryResolutionLabel.ifBlank { "unknown" }}")
            if (state.runtimeContext.secondaryResolutionLabel.isNotBlank()) {
                appendLine("SecondaryResolution   : ${state.runtimeContext.secondaryResolutionLabel}")
            }
            appendLine("ActiveTargetScreen    : ${state.targetScreen.label}")
            appendLine("ActiveDetectedPage    : ${activeKey.displayLabel}")
            appendLine("ModifiedProfilesCount : ${modifiedProfiles.size}")
            appendLine("TotalStyleChanges     : ${state.totalStyleChangesCount}")
            appendLine("VoiceJournalEntries   : ${state.journalEntries.size}")
            appendLine()

            if (modifiedProfiles.isNotEmpty()) {
                appendLine("[MODIFIED_PAGES_INDEX]")
                modifiedProfiles.forEach { (key, override) ->
                    appendLine(
                        "${key.storageKey} = ${override.changeCount()} style changes" +
                            (if (override.developerNote.isNotBlank()) ", note=yes" else "") +
                            (if (override.linkedScreenshots.isNotEmpty()) ", screenshots=${override.linkedScreenshots.size}" else "")
                    )
                }
                appendLine()
            }

            profilesToWrite.forEach { (key, override) ->
                val diffs = override.diffMap()
                appendLine("[PAGE_STYLE::${key.storageKey}]")
                appendLine("pageLabel = ${key.pageId.displayName}")
                appendLine("screenOwner = ${key.pageId.screenOwner?.name ?: "GLOBAL"}")
                appendLine("displayProfile = ${key.displayProfile.name}")
                appendLine("changedCountVsDefault = ${diffs.size}")

                if (diffs.isNotEmpty()) {
                    appendLine("# --- DIFF VS DEFAULT ---")
                    diffs.forEach { (prop, pair) ->
                        appendLine("DIFF $prop = ${pair.first}   (was ${pair.second})")
                    }
                }

                appendLine("# --- FULL RESOLVED OVERRIDE VALUES ---")
                val resolved = state.effectiveOverrideFor(key.pageId, key.displayProfile)
                appendResolvedKeyValues(resolved)

                if (override.developerNote.isNotBlank()) {
                    appendLine("developerNote = ${override.developerNote.replace("\n", " | ")}")
                }
                if (override.linkedScreenshots.isNotEmpty()) {
                    appendLine("linkedScreenshots = ${override.linkedScreenshots.joinToString(", ")}")
                }
                appendLine("json = ${SimpleJson.stringify(overrideToMap(override))}")
                appendLine()
            }

            if (preferences != null) {
                appendLine("[ACTIVE_LIBRARY_BASE_CONFIGS]")
                appendLine("themePack = ${preferences.themePack.name}")
                appendLine("animatedBackground = ${preferences.animatedBackground.name}")
                appendLine("layoutDensity = ${preferences.layoutDensity.name}")
                appendLine("consoleSingle.json = ${preferences.singleScreenConsoleConfig.sanitized().toJson()}")
                appendLine("consoleDual.json   = ${preferences.dualScreenConsoleConfig.sanitized().toJson()}")
                appendLine("gamesSingle.json   = ${preferences.singleScreenGamesConfig.sanitized().toJson()}")
                appendLine("gamesDual.json     = ${preferences.dualScreenGamesConfig.sanitized().toJson()}")
                appendLine()
            }

            appendLine("[VOICE_JOURNAL_MARKDOWN]")
            appendLine(
                formatVoiceJournalMarkdown(
                    entries = state.journalEntries,
                    appVersionLabel = appVersionLabel,
                    deviceLabel = deviceLabel,
                    exportedAtDisplay = exportedAtDisplay
                ).trimEnd()
            )
            appendLine()
            appendLine("========================================================================")
            appendLine("END OF ARCDS DEBUG STYLE INSPECTOR LOG")
            appendLine("========================================================================")
        }
    }

    private fun StringBuilder.appendResolvedKeyValues(o: DebugPageStyleOverride) {
        fun f(v: Float?): String = if (v == null) "default" else String.format(Locale.US, "%.2f", v)
        appendLine("paddingTopDp = ${f(o.paddingTopDp)}")
        appendLine("paddingBottomDp = ${f(o.paddingBottomDp)}")
        appendLine("paddingStartDp = ${f(o.paddingStartDp)}")
        appendLine("paddingEndDp = ${f(o.paddingEndDp)}")
        appendLine("offsetXDp = ${f(o.offsetXDp)}")
        appendLine("offsetYDp = ${f(o.offsetYDp)}")
        appendLine("contentScale = ${f(o.contentScale)}")
        appendLine("uiDensityScale = ${f(o.uiDensityScale)}")
        appendLine("cornerRadiusDp = ${f(o.cornerRadiusDp)}")
        appendLine("borderWidthDp = ${f(o.borderWidthDp)}")
        appendLine("spacingScale = ${f(o.spacingScale)}")
        appendLine("containerWidthFraction = ${f(o.containerWidthFraction)}")
        appendLine("topBarHeightDp = ${f(o.topBarHeightDp)}")
        appendLine("bottomBarHeightDp = ${f(o.bottomBarHeightDp)}")
        appendLine("cardAspectRatio = ${f(o.cardAspectRatio)}")
        appendLine("fontFamilyChoice = ${(o.fontFamilyChoice ?: DebugFontFamilyChoice.DEFAULT).name}")
        appendLine("fontScale = ${f(o.fontScale)}")
        appendLine("titleFontScale = ${f(o.titleFontScale)}")
        appendLine("bodyFontScale = ${f(o.bodyFontScale)}")
        appendLine("letterSpacingDeltaSp = ${f(o.letterSpacingDeltaSp)}")
        appendLine("lineHeightScale = ${f(o.lineHeightScale)}")
        appendLine("fontWeightBias = ${(o.fontWeightBias ?: DebugFontWeightBias.NORMAL).name}")
        appendLine("primaryAccentHex = ${o.primaryAccentHex ?: "default"}")
        appendLine("secondaryAccentHex = ${o.secondaryAccentHex ?: "default"}")
        appendLine("backgroundHex = ${o.backgroundHex ?: "default"}")
        appendLine("surfaceHex = ${o.surfaceHex ?: "default"}")
        appendLine("glassSurfaceAlpha = ${f(o.glassSurfaceAlpha)}")
        appendLine("glassBorderAlpha = ${f(o.glassBorderAlpha)}")
        appendLine("rimLightAlpha = ${f(o.rimLightAlpha)}")
        appendLine("scrimAlpha = ${f(o.scrimAlpha)}")
        appendLine("textSecondaryAlpha = ${f(o.textSecondaryAlpha)}")
        appendLine("bloomMultiplier = ${f(o.bloomMultiplier)}")
        appendLine("backdropDimAlpha = ${f(o.backdropDimAlpha)}")
        appendLine("vignetteAlpha = ${f(o.vignetteAlpha)}")
        appendLine("showSilkWavesOverride = ${o.showSilkWavesOverride?.toString() ?: "default"}")
        appendLine("waveIntensity = ${f(o.waveIntensity)}")
        appendLine("showBokehOverride = ${o.showBokehOverride?.toString() ?: "default"}")
        appendLine("showScanlinesOverride = ${o.showScanlinesOverride?.toString() ?: "default"}")
        appendLine("saturation = ${f(o.saturation)}")
        appendLine("brightnessOffset = ${f(o.brightnessOffset)}")
    }

    internal fun overrideToMap(o: DebugPageStyleOverride): Map<String, Any?> {
        val m = LinkedHashMap<String, Any?>()
        o.paddingTopDp?.let { m["paddingTopDp"] = it.toDouble() }
        o.paddingBottomDp?.let { m["paddingBottomDp"] = it.toDouble() }
        o.paddingStartDp?.let { m["paddingStartDp"] = it.toDouble() }
        o.paddingEndDp?.let { m["paddingEndDp"] = it.toDouble() }
        o.offsetXDp?.let { m["offsetXDp"] = it.toDouble() }
        o.offsetYDp?.let { m["offsetYDp"] = it.toDouble() }
        o.contentScale?.let { m["contentScale"] = it.toDouble() }
        o.uiDensityScale?.let { m["uiDensityScale"] = it.toDouble() }
        o.cornerRadiusDp?.let { m["cornerRadiusDp"] = it.toDouble() }
        o.borderWidthDp?.let { m["borderWidthDp"] = it.toDouble() }
        o.spacingScale?.let { m["spacingScale"] = it.toDouble() }
        o.containerWidthFraction?.let { m["containerWidthFraction"] = it.toDouble() }
        o.topBarHeightDp?.let { m["topBarHeightDp"] = it.toDouble() }
        o.bottomBarHeightDp?.let { m["bottomBarHeightDp"] = it.toDouble() }
        o.cardAspectRatio?.let { m["cardAspectRatio"] = it.toDouble() }
        o.fontFamilyChoice?.let { m["fontFamilyChoice"] = it.name }
        o.fontScale?.let { m["fontScale"] = it.toDouble() }
        o.titleFontScale?.let { m["titleFontScale"] = it.toDouble() }
        o.bodyFontScale?.let { m["bodyFontScale"] = it.toDouble() }
        o.letterSpacingDeltaSp?.let { m["letterSpacingDeltaSp"] = it.toDouble() }
        o.lineHeightScale?.let { m["lineHeightScale"] = it.toDouble() }
        o.fontWeightBias?.let { m["fontWeightBias"] = it.name }
        o.primaryAccentHex?.let { m["primaryAccentHex"] = it }
        o.secondaryAccentHex?.let { m["secondaryAccentHex"] = it }
        o.backgroundHex?.let { m["backgroundHex"] = it }
        o.surfaceHex?.let { m["surfaceHex"] = it }
        o.glassSurfaceAlpha?.let { m["glassSurfaceAlpha"] = it.toDouble() }
        o.glassBorderAlpha?.let { m["glassBorderAlpha"] = it.toDouble() }
        o.rimLightAlpha?.let { m["rimLightAlpha"] = it.toDouble() }
        o.scrimAlpha?.let { m["scrimAlpha"] = it.toDouble() }
        o.textSecondaryAlpha?.let { m["textSecondaryAlpha"] = it.toDouble() }
        o.bloomMultiplier?.let { m["bloomMultiplier"] = it.toDouble() }
        o.backdropDimAlpha?.let { m["backdropDimAlpha"] = it.toDouble() }
        o.vignetteAlpha?.let { m["vignetteAlpha"] = it.toDouble() }
        o.showSilkWavesOverride?.let { m["showSilkWavesOverride"] = it }
        o.waveIntensity?.let { m["waveIntensity"] = it.toDouble() }
        o.showBokehOverride?.let { m["showBokehOverride"] = it }
        o.showScanlinesOverride?.let { m["showScanlinesOverride"] = it }
        o.saturation?.let { m["saturation"] = it.toDouble() }
        o.brightnessOffset?.let { m["brightnessOffset"] = it.toDouble() }
        if (!o.libraryPreview.isEmpty()) {
            val lp = LinkedHashMap<String, Any?>()
            o.libraryPreview.viewEngine?.let { lp["viewEngine"] = it.name }
            o.libraryPreview.gridColumns?.let { lp["gridColumns"] = it }
            o.libraryPreview.cardScalePercent?.let { lp["cardScalePercent"] = it }
            o.libraryPreview.tileSpacingDp?.let { lp["tileSpacingDp"] = it.toDouble() }
            o.libraryPreview.metadataPlacement?.let { lp["metadataPlacement"] = it.name }
            o.libraryPreview.backdropDimPercent?.let { lp["backdropDimPercent"] = it }
            o.libraryPreview.carouselHeroScale?.let { lp["carouselHeroScale"] = it.toDouble() }
            o.libraryPreview.carouselTiltDegrees?.let { lp["carouselTiltDegrees"] = it.toDouble() }
            o.libraryPreview.carouselOverlapPercent?.let { lp["carouselOverlapPercent"] = it.toDouble() }
            m["libraryPreview"] = lp
        }
        if (o.developerNote.isNotBlank()) m["developerNote"] = o.developerNote
        if (o.linkedScreenshots.isNotEmpty()) m["linkedScreenshots"] = o.linkedScreenshots
        return m
    }
}
