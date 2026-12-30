package com.kvn92.arcds.core.debug

import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.intVal
import com.kvn92.arcds.core.json.longVal
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.model.LibraryViewEngine
import com.kvn92.arcds.data.model.MetadataPlacement
import java.io.File

data class PersistedDebugSession(
    val lastSavedVersionCode: Int = 0,
    val lastSavedVersionName: String = "",
    val isDevModeEnabled: Boolean = true,
    val drawerOpacity: Float = 0.84f,
    val isCompactHeight: Boolean = true,
    val profiles: Map<String, DebugPageStyleOverride> = emptyMap(),
    val journalEntries: List<DebugVoiceJournalEntry> = emptyList()
)

/**
 * Pure-Kotlin JSON codec & atomic file store for persisting debug style overrides,
 * voice journal entries, drawer preferences, and app version markers across restarts.
 */
object DebugStyleStore {

    const val SESSION_FILE_NAME = "arcds_debug_style_session.json"

    fun encode(session: PersistedDebugSession): String {
        val root = LinkedHashMap<String, Any?>()
        root["lastSavedVersionCode"] = session.lastSavedVersionCode
        root["lastSavedVersionName"] = session.lastSavedVersionName
        root["isDevModeEnabled"] = session.isDevModeEnabled
        root["drawerOpacity"] = session.drawerOpacity.toDouble()
        root["isCompactHeight"] = session.isCompactHeight
        root["profiles"] = session.profiles
            .filterValues { it.hasAnyContent() }
            .mapValues { (_, override) -> DebugStyleLogFormatter.overrideToMap(override) }
        root["journalEntries"] = session.journalEntries.map { entry ->
            linkedMapOf<String, Any?>(
                "id" to entry.id,
                "createdAtEpochMs" to entry.createdAtEpochMs,
                "formattedTimestamp" to entry.formattedTimestamp,
                "category" to entry.category.name,
                "targetScreen" to entry.targetScreen.name,
                "pageId" to entry.pageId.name,
                "pageLabel" to entry.pageLabel,
                "displayProfile" to entry.displayProfile.name,
                "resolutionDpiLabel" to entry.resolutionDpiLabel,
                "activeConsoleName" to entry.activeConsoleName,
                "focusedItemLabel" to entry.focusedItemLabel,
                "activeViewEngine" to entry.activeViewEngine,
                "transcriptText" to entry.transcriptText,
                "screenshotFileName" to entry.screenshotFileName,
                "source" to entry.source.name
            )
        }
        return SimpleJson.stringify(root, pretty = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun decode(rawJson: String): PersistedDebugSession = runCatching {
        val root = SimpleJson.parse(rawJson) as? Map<String, Any?> ?: return@runCatching PersistedDebugSession()
        val versionCode = root.intVal("lastSavedVersionCode") ?: 0
        val versionName = root.str("lastSavedVersionName").orEmpty()
        val isDevModeEnabled = (root["isDevModeEnabled"] as? Boolean) ?: true
        val drawerOpacity = ((root["drawerOpacity"] as? Number)?.toFloat() ?: 0.84f).coerceIn(0.15f, 0.96f)
        val isCompactHeight = (root["isCompactHeight"] as? Boolean) ?: true

        val profilesMap = LinkedHashMap<String, DebugPageStyleOverride>()
        val rawProfiles = root["profiles"] as? Map<String, Any?>
        rawProfiles?.forEach { (key, value) ->
            val obj = value as? Map<String, Any?> ?: return@forEach
            val parsed = parseOverride(obj)
            if (parsed.hasAnyContent()) {
                profilesMap[key] = parsed
            }
        }

        val rawJournal = root["journalEntries"] as? List<*>
        val entries = rawJournal?.mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            val text = obj.str("transcriptText")?.trim().orEmpty()
            if (text.isBlank()) return@mapNotNull null
            val pageId = DebugStylePageId.fromStored(obj.str("pageId")) ?: DebugStylePageId.GLOBAL_APP
            val screen = DebugTargetScreen.entries.firstOrNull { it.name == obj.str("targetScreen") }
                ?: DebugTargetScreen.PRIMARY
            val displayProfile = DebugDisplayProfile.entries.firstOrNull { it.name == obj.str("displayProfile") }
                ?: DebugDisplayProfile.SINGLE_SCREEN
            val source = DebugVoiceEntrySource.entries.firstOrNull { it.name == obj.str("source") }
                ?: DebugVoiceEntrySource.VOICE
            DebugVoiceJournalEntry(
                id = obj.str("id").orEmpty().ifBlank { java.util.UUID.randomUUID().toString() },
                createdAtEpochMs = obj.longVal("createdAtEpochMs") ?: 0L,
                formattedTimestamp = obj.str("formattedTimestamp").orEmpty(),
                category = DebugVoiceTag.fromStored(obj.str("category")),
                targetScreen = screen,
                pageId = pageId,
                pageLabel = obj.str("pageLabel").orEmpty().ifBlank { pageId.displayName },
                displayProfile = displayProfile,
                resolutionDpiLabel = obj.str("resolutionDpiLabel").orEmpty(),
                activeConsoleName = obj.str("activeConsoleName").orEmpty(),
                focusedItemLabel = obj.str("focusedItemLabel").orEmpty(),
                activeViewEngine = obj.str("activeViewEngine").orEmpty(),
                transcriptText = text,
                screenshotFileName = obj.str("screenshotFileName")?.takeIf { it.isNotBlank() },
                source = source
            )
        }.orEmpty()

        PersistedDebugSession(
            lastSavedVersionCode = versionCode,
            lastSavedVersionName = versionName,
            isDevModeEnabled = isDevModeEnabled,
            drawerOpacity = drawerOpacity,
            isCompactHeight = isCompactHeight,
            profiles = profilesMap,
            journalEntries = entries
        )
    }.getOrDefault(PersistedDebugSession())

    fun saveToFile(file: File, session: PersistedDebugSession) {
        runCatching {
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(encode(session), Charsets.UTF_8)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun loadFromFile(file: File): PersistedDebugSession {
        if (!file.exists()) return PersistedDebugSession()
        return runCatching { decode(file.readText(Charsets.UTF_8)) }.getOrDefault(PersistedDebugSession())
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseOverride(m: Map<String, Any?>): DebugPageStyleOverride {
        fun flt(k: String): Float? = (m[k] as? Number)?.toFloat()
        fun bool(k: String): Boolean? = m[k] as? Boolean
        val lpMap = m["libraryPreview"] as? Map<String, Any?>
        val lp = if (lpMap != null) {
            DebugLibraryPreviewOverride(
                viewEngine = lpMap.str("viewEngine")?.let { raw ->
                    LibraryViewEngine.entries.firstOrNull { it.name == raw }
                },
                gridColumns = lpMap.intVal("gridColumns"),
                cardScalePercent = lpMap.intVal("cardScalePercent"),
                tileSpacingDp = (lpMap["tileSpacingDp"] as? Number)?.toFloat(),
                metadataPlacement = lpMap.str("metadataPlacement")?.let { raw ->
                    MetadataPlacement.entries.firstOrNull { it.name == raw }
                },
                backdropDimPercent = lpMap.intVal("backdropDimPercent"),
                carouselHeroScale = (lpMap["carouselHeroScale"] as? Number)?.toFloat(),
                carouselTiltDegrees = (lpMap["carouselTiltDegrees"] as? Number)?.toFloat(),
                carouselOverlapPercent = (lpMap["carouselOverlapPercent"] as? Number)?.toFloat()
            )
        } else {
            DebugLibraryPreviewOverride()
        }

        val shots = (m["linkedScreenshots"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        return DebugPageStyleOverride(
            paddingTopDp = flt("paddingTopDp"),
            paddingBottomDp = flt("paddingBottomDp"),
            paddingStartDp = flt("paddingStartDp"),
            paddingEndDp = flt("paddingEndDp"),
            offsetXDp = flt("offsetXDp"),
            offsetYDp = flt("offsetYDp"),
            contentScale = flt("contentScale"),
            uiDensityScale = flt("uiDensityScale"),
            cornerRadiusDp = flt("cornerRadiusDp"),
            borderWidthDp = flt("borderWidthDp"),
            spacingScale = flt("spacingScale"),
            containerWidthFraction = flt("containerWidthFraction"),
            topBarHeightDp = flt("topBarHeightDp"),
            bottomBarHeightDp = flt("bottomBarHeightDp"),
            cardAspectRatio = flt("cardAspectRatio"),
            fontFamilyChoice = m.str("fontFamilyChoice")?.let { DebugFontFamilyChoice.fromStored(it) },
            fontScale = flt("fontScale"),
            titleFontScale = flt("titleFontScale"),
            bodyFontScale = flt("bodyFontScale"),
            letterSpacingDeltaSp = flt("letterSpacingDeltaSp"),
            lineHeightScale = flt("lineHeightScale"),
            fontWeightBias = m.str("fontWeightBias")?.let { DebugFontWeightBias.fromStored(it) },
            primaryAccentHex = m.str("primaryAccentHex")?.takeIf { it.isNotBlank() },
            secondaryAccentHex = m.str("secondaryAccentHex")?.takeIf { it.isNotBlank() },
            backgroundHex = m.str("backgroundHex")?.takeIf { it.isNotBlank() },
            surfaceHex = m.str("surfaceHex")?.takeIf { it.isNotBlank() },
            glassSurfaceAlpha = flt("glassSurfaceAlpha"),
            glassBorderAlpha = flt("glassBorderAlpha"),
            rimLightAlpha = flt("rimLightAlpha"),
            scrimAlpha = flt("scrimAlpha"),
            textSecondaryAlpha = flt("textSecondaryAlpha"),
            bloomMultiplier = flt("bloomMultiplier"),
            backdropDimAlpha = flt("backdropDimAlpha"),
            vignetteAlpha = flt("vignetteAlpha"),
            showSilkWavesOverride = bool("showSilkWavesOverride"),
            waveIntensity = flt("waveIntensity"),
            showBokehOverride = bool("showBokehOverride"),
            showScanlinesOverride = bool("showScanlinesOverride"),
            saturation = flt("saturation"),
            brightnessOffset = flt("brightnessOffset"),
            libraryPreview = lp,
            developerNote = m.str("developerNote").orEmpty(),
            linkedScreenshots = shots
        )
    }
}
