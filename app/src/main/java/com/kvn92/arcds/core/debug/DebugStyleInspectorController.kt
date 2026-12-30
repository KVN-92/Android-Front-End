package com.kvn92.arcds.core.debug

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.content.FileProvider
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.system.AppStorageLayout
import com.kvn92.arcds.core.system.DeveloperLogRecorder
import com.kvn92.arcds.data.local.LauncherPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Shared state manager for the Select+Start Debug Style Inspector and Voice Journal.
 * Synchronizes state across Primary (Display 0) and Companion (Display 1) hosts.
 */
class DebugStyleInspectorController(
    context: Context,
    private val scope: CoroutineScope,
    private val developerLogRecorder: DeveloperLogRecorder,
    private val preferencesProvider: () -> LauncherPreferences?,
    private val copyToClipboard: (label: String, text: String) -> Unit,
    private val postToast: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val sessionFile = File(
        File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS),
        DebugStyleStore.SESSION_FILE_NAME
    )
    private val undoStack = ArrayDeque<Map<String, DebugPageStyleOverride>>()

    private val _uiState = MutableStateFlow(DebugInspectorUiState())
    val uiState: StateFlow<DebugInspectorUiState> = _uiState.asStateFlow()

    @Volatile
    private var primaryScreenshotCapturer: (suspend () -> Bitmap?)? = null

    @Volatile
    private var secondaryScreenshotCapturer: (suspend () -> Bitmap?)? = null

    @Volatile
    private var lastExportedStyleFile: File? = null

    @Volatile
    private var lastExportedJournalFile: File? = null

    @Volatile
    private var lastSavedVersionCode: Int = BuildConfig.VERSION_CODE

    @Volatile
    private var lastSavedVersionName: String = BuildConfig.VERSION_NAME

    init {
        scope.launch(Dispatchers.IO) {
            val loaded = DebugStyleStore.loadFromFile(sessionFile)
            val hasStoredWork = loaded.profiles.isNotEmpty() || loaded.journalEntries.isNotEmpty()
            val versionChanged = loaded.lastSavedVersionCode > 0 && (
                loaded.lastSavedVersionCode != BuildConfig.VERSION_CODE ||
                    (loaded.lastSavedVersionName.isNotBlank() && loaded.lastSavedVersionName != BuildConfig.VERSION_NAME)
                )
            val prompt = if (hasStoredWork && versionChanged) {
                val prev = loaded.lastSavedVersionName.ifBlank { "build ${loaded.lastSavedVersionCode}" }
                "New build v${BuildConfig.VERSION_NAME} detected (previous: v$prev). Archive & clear old dev overrides/notes or keep them?"
            } else {
                null
            }
            lastSavedVersionCode = if (loaded.lastSavedVersionCode > 0) loaded.lastSavedVersionCode else BuildConfig.VERSION_CODE
            lastSavedVersionName = loaded.lastSavedVersionName.ifBlank { BuildConfig.VERSION_NAME }
            _uiState.update {
                it.copy(
                    isDevModeEnabled = loaded.isDevModeEnabled,
                    drawerOpacity = loaded.drawerOpacity,
                    isCompactHeight = loaded.isCompactHeight,
                    profiles = loaded.profiles,
                    journalEntries = loaded.journalEntries,
                    versionRolloverPrompt = prompt
                )
            }
        }
    }

    fun registerScreenshotCapturer(screen: DebugTargetScreen, capturer: (suspend () -> Bitmap?)?) {
        if (screen == DebugTargetScreen.PRIMARY) {
            primaryScreenshotCapturer = capturer
        } else {
            secondaryScreenshotCapturer = capturer
        }
    }

    fun setDevModeEnabled(enabled: Boolean) {
        _uiState.update {
            it.copy(
                isDevModeEnabled = enabled,
                isOpen = if (enabled) it.isOpen else false,
                isComparingOriginal = false
            )
        }
        persistAsync()
    }

    fun toggleOpen(): Boolean {
        val current = _uiState.value
        if (!current.isDevModeEnabled || current.runtimeContext.isGameplayActive) return false
        val nextOpen = !current.isOpen
        _uiState.update {
            it.copy(
                isOpen = nextOpen,
                isPeekHidden = false,
                isComparingOriginal = false,
                statusBanner = if (nextOpen) {
                    "Debug Inspector • Editing ${it.targetScreen.shortLabel}: ${it.activePageId.displayName}"
                } else {
                    null
                }
            )
        }
        return nextOpen
    }

    fun close() {
        _uiState.update {
            it.copy(
                isOpen = false,
                isPeekHidden = false,
                isComparingOriginal = false,
                inlineEditor = DebugInlineEditorState()
            )
        }
    }

    fun swapTargetScreen() {
        _uiState.update { current ->
            val nextTarget = current.targetScreen.opposite()
            val nextPage = current.runtimeContext.detectedPageFor(nextTarget)
            current.copy(
                targetScreen = nextTarget,
                autoDetectPage = true,
                manualPageId = null,
                statusBanner = "Editing ${nextTarget.shortLabel} • ${nextPage.displayName}"
            )
        }
    }

    fun setTab(tab: DebugInspectorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setDrawerOpacity(opacity: Float) {
        _uiState.update { it.copy(drawerOpacity = opacity.coerceIn(0.15f, 0.96f)) }
        persistAsync()
    }

    fun toggleCompactHeight() {
        _uiState.update { it.copy(isCompactHeight = !it.isCompactHeight) }
        persistAsync()
    }

    fun togglePeekHidden() {
        _uiState.update { it.copy(isPeekHidden = !it.isPeekHidden) }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun selectManualPage(pageId: DebugStylePageId?) {
        _uiState.update {
            if (pageId == null) {
                it.copy(autoDetectPage = true, manualPageId = null)
            } else {
                it.copy(autoDetectPage = false, manualPageId = pageId)
            }
        }
    }

    fun updateRulerOptions(transform: (DebugRulerOptions) -> DebugRulerOptions) {
        _uiState.update { it.copy(rulerOptions = transform(it.rulerOptions)) }
    }

    fun updateRuntimeContext(transform: (DebugRuntimeContext) -> DebugRuntimeContext) {
        _uiState.update { current ->
            val nextCtx = transform(current.runtimeContext)
            if (nextCtx == current.runtimeContext) {
                current
            } else {
                val forceClose = nextCtx.isGameplayActive && current.isOpen
                val nextTarget = if (nextCtx.displayProfile == DebugDisplayProfile.SINGLE_SCREEN) {
                    DebugTargetScreen.PRIMARY
                } else {
                    current.targetScreen
                }
                current.copy(
                    runtimeContext = nextCtx,
                    targetScreen = nextTarget,
                    isOpen = if (forceClose) false else current.isOpen
                )
            }
        }
    }

    fun updateActiveOverride(transform: (DebugPageStyleOverride) -> DebugPageStyleOverride) {
        _uiState.update { current ->
            val key = current.activeProfileKey.storageKey
            val prevOverride = current.profiles[key] ?: DebugPageStyleOverride.Empty
            val nextOverride = transform(prevOverride)
            if (nextOverride == prevOverride) return@update current
            pushUndoSnapshot(current.profiles)
            val nextProfiles = current.profiles.toMutableMap()
            if (nextOverride.hasAnyContent()) {
                nextProfiles[key] = nextOverride
            } else {
                nextProfiles.remove(key)
            }
            current.copy(
                profiles = nextProfiles,
                canUndo = synchronized(undoStack) { undoStack.isNotEmpty() }
            )
        }
        persistAsync()
    }

    fun undoLastChange() {
        val snapshot = synchronized(undoStack) {
            if (undoStack.isEmpty()) null else undoStack.removeLast()
        } ?: return
        _uiState.update {
            it.copy(
                profiles = snapshot,
                canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                statusBanner = "Undid last style change"
            )
        }
        persistAsync()
    }

    fun resetActivePage() {
        _uiState.update { current ->
            val key = current.activeProfileKey.storageKey
            if (!current.profiles.containsKey(key)) return@update current
            pushUndoSnapshot(current.profiles)
            val nextProfiles = current.profiles.toMutableMap().apply { remove(key) }
            current.copy(
                profiles = nextProfiles,
                canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                statusBanner = "Reset ${current.activeProfileKey.displayLabel} to defaults"
            )
        }
        persistAsync()
    }

    fun resetAllPages() {
        _uiState.update { current ->
            if (current.profiles.isEmpty()) return@update current
            pushUndoSnapshot(current.profiles)
            current.copy(
                profiles = emptyMap(),
                canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                statusBanner = "Reset all page style overrides"
            )
        }
        persistAsync()
    }

    fun setActiveVoiceTag(tag: DebugVoiceTag) {
        _uiState.update { it.copy(activeVoiceTag = tag) }
    }

    fun updateVoiceCaptureState(transform: (DebugVoiceCaptureState) -> DebugVoiceCaptureState) {
        _uiState.update { it.copy(voiceState = transform(it.voiceState)) }
    }

    fun commitVoiceTranscript(
        rawTranscript: String,
        isAppend: Boolean = false,
        source: DebugVoiceEntrySource = DebugVoiceEntrySource.VOICE
    ) {
        val cleanedRaw = rawTranscript.trim()
        if (cleanedRaw.isBlank()) return

        _uiState.update { current ->
            val (spokenTag, strippedText) = DebugVoiceTag.parseSpokenPrefix(cleanedRaw)
            val finalTag = spokenTag ?: current.activeVoiceTag
            val finalText = strippedText.ifBlank { cleanedRaw }

            if (isAppend && current.journalEntries.isNotEmpty()) {
                val target = current.journalEntries.first()
                val appended = target.copy(
                    transcriptText = "${target.transcriptText.trimEnd()} $finalText",
                    category = spokenTag ?: target.category
                )
                val nextList = listOf(appended) + current.journalEntries.drop(1)
                current.copy(
                    activeVoiceTag = finalTag,
                    journalEntries = nextList,
                    statusBanner = "Appended to last [${appended.category.badgeText}] note"
                )
            } else {
                val now = System.currentTimeMillis()
                val ctx = current.runtimeContext
                val pageId = current.activePageId
                val entry = DebugVoiceJournalEntry(
                    id = UUID.randomUUID().toString(),
                    createdAtEpochMs = now,
                    formattedTimestamp = formatTimestamp(now),
                    category = finalTag,
                    targetScreen = current.targetScreen,
                    pageId = pageId,
                    pageLabel = pageId.displayName,
                    displayProfile = ctx.displayProfile,
                    resolutionDpiLabel = ctx.resolutionFor(current.targetScreen),
                    activeConsoleName = ctx.activeConsoleName,
                    focusedItemLabel = ctx.focusedItemLabel,
                    activeViewEngine = ctx.activeViewEngine,
                    transcriptText = finalText,
                    source = source
                )
                current.copy(
                    activeVoiceTag = finalTag,
                    journalEntries = listOf(entry) + current.journalEntries,
                    statusBanner = "Saved [${finalTag.badgeText}] note for ${pageId.displayName}"
                )
            }
        }
        persistAsync()
    }

    fun updateJournalEntryTag(entryId: String, tag: DebugVoiceTag) {
        _uiState.update { current ->
            current.copy(
                journalEntries = current.journalEntries.map {
                    if (it.id == entryId) it.copy(category = tag) else it
                }
            )
        }
        persistAsync()
    }

    fun deleteJournalEntry(entryId: String) {
        _uiState.update { current ->
            current.copy(
                journalEntries = current.journalEntries.filterNot { it.id == entryId },
                statusBanner = "Deleted journal note"
            )
        }
        persistAsync()
    }

    fun clearJournalEntries() {
        _uiState.update {
            it.copy(
                journalEntries = emptyList(),
                statusBanner = "Cleared voice journal entries"
            )
        }
        persistAsync()
    }

    fun openInlineEditorForNewNote() {
        _uiState.update {
            it.copy(
                inlineEditor = DebugInlineEditorState(
                    isOpen = true,
                    title = "Add [${it.activeVoiceTag.badgeText}] Note • ${it.activePageId.displayName}",
                    text = ""
                )
            )
        }
    }

    fun openInlineEditorForEntry(entry: DebugVoiceJournalEntry) {
        _uiState.update {
            it.copy(
                inlineEditor = DebugInlineEditorState(
                    isOpen = true,
                    title = "Edit [${entry.category.badgeText}] Note",
                    targetEntryId = entry.id,
                    text = entry.transcriptText
                )
            )
        }
    }

    fun openInlineEditorForPageNote() {
        _uiState.update {
            it.copy(
                inlineEditor = DebugInlineEditorState(
                    isOpen = true,
                    title = "Page Note • ${it.activeProfileKey.displayLabel}",
                    isPageDeveloperNote = true,
                    text = it.activePageOverride.developerNote
                )
            )
        }
    }

    fun openInlineEditorForHexColor(fieldKey: String, fieldLabel: String, currentHex: String?) {
        _uiState.update {
            it.copy(
                inlineEditor = DebugInlineEditorState(
                    isOpen = true,
                    title = "Hex Color • $fieldLabel (#RRGGBB or #AARRGGBB)",
                    isHexColorInput = true,
                    hexColorFieldKey = fieldKey,
                    text = currentHex.orEmpty().ifBlank { "#" }
                )
            )
        }
    }

    fun updateInlineEditorText(newText: String) {
        _uiState.update { it.copy(inlineEditor = it.inlineEditor.copy(text = newText)) }
    }

    fun dismissInlineEditor() {
        _uiState.update { it.copy(inlineEditor = DebugInlineEditorState()) }
    }

    fun commitInlineEditor() {
        val editor = _uiState.value.inlineEditor
        if (!editor.isOpen) return
        val value = editor.text.trim()
        when {
            editor.isHexColorInput -> {
                val normalized = normalizeHexColorOrNull(value)
                if (normalized == null && value.isNotBlank() && value != "#") {
                    _uiState.update { it.copy(statusBanner = "Invalid hex color (use #RRGGBB or #AARRGGBB)") }
                    return
                }
                updateActiveOverride { o ->
                    when (editor.hexColorFieldKey) {
                        "primaryAccentHex" -> o.copy(primaryAccentHex = normalized)
                        "secondaryAccentHex" -> o.copy(secondaryAccentHex = normalized)
                        "backgroundHex" -> o.copy(backgroundHex = normalized)
                        "surfaceHex" -> o.copy(surfaceHex = normalized)
                        else -> o
                    }
                }
            }
            editor.isPageDeveloperNote -> {
                updateActiveOverride { it.copy(developerNote = value) }
            }
            editor.targetEntryId != null -> {
                if (value.isNotBlank()) {
                    _uiState.update { current ->
                        current.copy(
                            journalEntries = current.journalEntries.map {
                                if (it.id == editor.targetEntryId) it.copy(transcriptText = value) else it
                            },
                            statusBanner = "Updated journal note"
                        )
                    }
                    persistAsync()
                }
            }
            else -> {
                if (value.isNotBlank()) {
                    commitVoiceTranscript(value, isAppend = false, source = DebugVoiceEntrySource.TYPED)
                }
            }
        }
        dismissInlineEditor()
    }

    fun snapTargetScreenshot() {
        scope.launch {
            val state = _uiState.value
            val capturer = if (state.targetScreen == DebugTargetScreen.PRIMARY) {
                primaryScreenshotCapturer
            } else {
                secondaryScreenshotCapturer ?: primaryScreenshotCapturer
            }
            if (capturer == null) {
                _uiState.update { it.copy(statusBanner = "Screenshot capture not ready on ${state.targetScreen.shortLabel}") }
                return@launch
            }
            val bitmap = runCatching { capturer() }.getOrNull()
            if (bitmap == null) {
                _uiState.update { it.copy(statusBanner = "Could not capture ${state.targetScreen.shortLabel} bitmap") }
                return@launch
            }
            val pngBytes = withContext(Dispatchers.Default) {
                ByteArrayOutputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
                    out.toByteArray()
                }
            }
            bitmap.recycle()
            val (fileName, displayPath) = developerLogRecorder.writeDebugScreenshotPng(
                pageSlug = state.activePageId.name,
                pngBytes = pngBytes
            )
            updateActiveOverride { o ->
                o.copy(linkedScreenshots = (o.linkedScreenshots + fileName).distinct())
            }
            _uiState.update { cur ->
                val updatedEntries = if (cur.journalEntries.isNotEmpty() &&
                    cur.journalEntries.first().pageId == cur.activePageId &&
                    cur.journalEntries.first().screenshotFileName == null
                ) {
                    listOf(cur.journalEntries.first().copy(screenshotFileName = fileName)) +
                        cur.journalEntries.drop(1)
                } else {
                    cur.journalEntries
                }
                cur.copy(
                    journalEntries = updatedEntries,
                    lastScreenshotFileName = fileName,
                    statusBanner = "Saved screenshot: $displayPath"
                )
            }
            persistAsync()
            postToast("Screenshot saved: $fileName")
        }
    }

    fun exportAllLogs(shareStyleAfter: Boolean = false, shareJournalAfter: Boolean = false) {
        scope.launch {
            val state = _uiState.value
            val nowDisplay = formatTimestamp(System.currentTimeMillis())
            val versionLabel = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})"

            val styleText = DebugStyleLogFormatter.formatStyleTweaksLog(
                state = state,
                preferences = preferencesProvider(),
                appVersionLabel = versionLabel,
                deviceLabel = deviceLabel,
                exportedAtDisplay = nowDisplay
            )
            val journalText = DebugStyleLogFormatter.formatVoiceJournalMarkdown(
                entries = state.journalEntries,
                appVersionLabel = versionLabel,
                deviceLabel = deviceLabel,
                exportedAtDisplay = nowDisplay
            )

            val files = developerLogRecorder.writeDebugStyleAndJournalLogs(
                styleBody = styleText,
                journalBody = journalText
            )
            lastExportedStyleFile = files.shareableStyleFile
            lastExportedJournalFile = files.shareableJournalFile

            if (shareJournalAfter) {
                copyToClipboard("ArcDS Voice Journal", journalText)
            } else {
                copyToClipboard("ArcDS Debug Style Log", styleText)
            }

            _uiState.update {
                it.copy(
                    lastExportStylePath = files.styleDisplayPath,
                    lastExportJournalPath = files.journalDisplayPath,
                    statusBanner = "Saved both logs to ${files.styleDisplayPath.substringBeforeLast('/')}/ (copied to clipboard)"
                )
            }
            postToast("Saved debug style + voice journal logs!")

            if (shareStyleAfter) {
                shareLogFile(files.shareableStyleFile, "Share ArcDS Debug Style Log")
            } else if (shareJournalAfter) {
                shareLogFile(files.shareableJournalFile, "Share ArcDS Voice Journal")
            }
        }
    }

    fun shareLatestLog(journalOnly: Boolean = false) {
        val existing = if (journalOnly) lastExportedJournalFile else lastExportedStyleFile
        if (existing != null && existing.exists()) {
            shareLogFile(
                existing,
                if (journalOnly) "Share ArcDS Voice Journal" else "Share ArcDS Debug Style Log"
            )
        } else {
            exportAllLogs(shareStyleAfter = !journalOnly, shareJournalAfter = journalOnly)
        }
    }

    fun archiveAndStartNewSession() {
        scope.launch {
            val cur = _uiState.value
            if (cur.profiles.isNotEmpty() || cur.journalEntries.isNotEmpty()) {
                val nowDisplay = formatTimestamp(System.currentTimeMillis())
                val versionLabel = "v$lastSavedVersionName (build $lastSavedVersionCode)"
                val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}"
                val styleText = DebugStyleLogFormatter.formatStyleTweaksLog(
                    state = cur,
                    preferences = preferencesProvider(),
                    appVersionLabel = versionLabel,
                    deviceLabel = deviceLabel,
                    exportedAtDisplay = nowDisplay
                )
                val journalText = DebugStyleLogFormatter.formatVoiceJournalMarkdown(
                    entries = cur.journalEntries,
                    appVersionLabel = versionLabel,
                    deviceLabel = deviceLabel,
                    exportedAtDisplay = nowDisplay
                )
                runCatching {
                    developerLogRecorder.writeDebugStyleAndJournalLogs(styleText, journalText)
                }
            }
            synchronized(undoStack) { undoStack.clear() }
            lastSavedVersionCode = BuildConfig.VERSION_CODE
            lastSavedVersionName = BuildConfig.VERSION_NAME
            _uiState.update {
                it.copy(
                    profiles = emptyMap(),
                    journalEntries = emptyList(),
                    canUndo = false,
                    versionRolloverPrompt = null,
                    statusBanner = "Archived previous session & started fresh for v${BuildConfig.VERSION_NAME}"
                )
            }
            persistAsync()
            postToast("Archived old debug session & started fresh!")
        }
    }

    fun keepExistingSessionOnNewBuild() {
        lastSavedVersionCode = BuildConfig.VERSION_CODE
        lastSavedVersionName = BuildConfig.VERSION_NAME
        _uiState.update {
            it.copy(
                versionRolloverPrompt = null,
                statusBanner = "Kept previous dev overrides & notes for v${BuildConfig.VERSION_NAME}"
            )
        }
        persistAsync()
    }

    private fun shareLogFile(file: File, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }.onFailure { err ->
            _uiState.update {
                it.copy(statusBanner = "Share failed (${err.message}); log is still saved in /ArcDS/logs/ & clipboard")
            }
        }
    }

    private fun pushUndoSnapshot(snapshot: Map<String, DebugPageStyleOverride>) {
        synchronized(undoStack) {
            undoStack.addLast(snapshot)
            while (undoStack.size > MAX_UNDO_DEPTH) {
                undoStack.removeFirst()
            }
        }
    }

    private fun persistAsync() {
        val snap = _uiState.value
        val session = PersistedDebugSession(
            lastSavedVersionCode = BuildConfig.VERSION_CODE,
            lastSavedVersionName = BuildConfig.VERSION_NAME,
            isDevModeEnabled = snap.isDevModeEnabled,
            drawerOpacity = snap.drawerOpacity,
            isCompactHeight = snap.isCompactHeight,
            profiles = snap.profiles,
            journalEntries = snap.journalEntries
        )
        scope.launch(Dispatchers.IO) {
            DebugStyleStore.saveToFile(sessionFile, session)
        }
    }

    companion object {
        private const val MAX_UNDO_DEPTH = 30
        private val TIME_FORMAT_LOCK = Any()
        private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        private fun formatTimestamp(epochMs: Long): String =
            synchronized(TIME_FORMAT_LOCK) { TIME_FORMAT.format(Date(epochMs)) }

        fun normalizeHexColorOrNull(raw: String): String? {
            val cleaned = raw.trim().removePrefix("#").uppercase(Locale.US)
            if (cleaned.length != 6 && cleaned.length != 8) return null
            if (!cleaned.all { it in '0'..'9' || it in 'A'..'F' }) return null
            return if (cleaned.length == 6) "#FF$cleaned" else "#$cleaned"
        }
    }
}
