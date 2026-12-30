package com.kvn92.arcds.core.system

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import com.kvn92.arcds.BuildConfig
import com.kvn92.arcds.core.json.SimpleJson
import com.kvn92.arcds.core.json.arr
import com.kvn92.arcds.core.json.longVal
import com.kvn92.arcds.core.json.str
import com.kvn92.arcds.data.model.DeveloperBreadcrumb
import com.kvn92.arcds.data.model.DeveloperLogEntry
import com.kvn92.arcds.data.model.DeveloperLogFormatter
import com.kvn92.arcds.data.model.DeveloperLogSanitizer
import com.kvn92.arcds.data.model.DeveloperLogSeverity
import com.kvn92.arcds.data.model.PerformanceTelemetrySnapshot
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Records uncaught app crashes, caught errors, and warnings both in app-private storage
 * (`filesDir/logs/developer_issues.json`) and as human-readable text files inside the user's
 * root folder (`/ArcDS/logs/`) whenever storage access is available.
 *
 * Credentials, API keys, and tokens are scrubbed before persistence or clipboard export.
 */
class DeveloperLogRecorder(
    context: Context,
    private val storageManager: AppStorageManager,
    private val contextSummaryProvider: () -> String = { "" }
) {
    @Volatile
    private var breadcrumbsProvider: () -> List<DeveloperBreadcrumb> = { emptyList() }

    fun setBreadcrumbsProvider(provider: () -> List<DeveloperBreadcrumb>) {
        breadcrumbsProvider = provider
    }
    private val appContext = context.applicationContext
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS)
    private val privateJsonFile = File(privateLogsDir, PRIVATE_JSON_FILE_NAME)
    private val lock = Any()
    private val crashHandlerInstalled = AtomicBoolean(false)
    private var previousCrashHandler: Thread.UncaughtExceptionHandler? = null
    private var lastEventSignature: String = ""
    private var lastEventTimeMs: Long = 0L
    private var clearedSinceInit: Boolean = false

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val writerScope = CoroutineScope(
        SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, throwable ->
            if (throwable is VirtualMachineError) throw throwable
        }
    )

    @Volatile
    private var cachedExternalLogsDisplayPath: String? = null

    private val _entries = MutableStateFlow<List<DeveloperLogEntry>>(emptyList())
    val entries: StateFlow<List<DeveloperLogEntry>> = _entries.asStateFlow()

    init {
        writerScope.launch {
            runCatching { if (!privateLogsDir.exists()) privateLogsDir.mkdirs() }
            val diskEntries = loadEntriesFromDisk()
            if (diskEntries.isNotEmpty()) {
                synchronized(lock) {
                    if (!clearedSinceInit) {
                        val current = _entries.value
                        val seenIds = HashSet<String>(current.size + diskEntries.size)
                        val merged = ArrayList<DeveloperLogEntry>(current.size + diskEntries.size)
                        current.forEach { entry ->
                            if (seenIds.add(entry.id)) merged.add(entry)
                        }
                        diskEntries.forEach { entry ->
                            if (seenIds.add(entry.id)) merged.add(entry)
                        }
                        _entries.value = merged
                            .sortedByDescending { it.timestampEpochMs }
                            .take(MAX_ENTRIES)
                    }
                }
            }
            cachedExternalLogsDisplayPath = runCatching {
                appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.absolutePath
            }.getOrNull()
        }
    }

    private val deviceLabel: String =
        "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})"

    private val appVersionLabel: String =
        "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"

    fun installUncaughtExceptionHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        activeRecorder = this
        val baseHandler = systemUncaughtHandler ?: Thread.getDefaultUncaughtExceptionHandler().also {
            systemUncaughtHandler = it
        }
        previousCrashHandler = baseHandler
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val contextInfo = runCatching { contextSummaryProvider() }.getOrDefault("")
                val recentBreadcrumbs = runCatching { breadcrumbsProvider() }.getOrDefault(emptyList())
                val details = buildString {
                    appendLine("thread=${thread.name} tid=${thread.id} state=${thread.state}")
                    if (contextInfo.isNotBlank()) {
                        appendLine("context=$contextInfo")
                    }
                    if (recentBreadcrumbs.isNotEmpty()) {
                        appendLine(DeveloperLogFormatter.formatBreadcrumbs(recentBreadcrumbs))
                    }
                    appendLine()
                    append(throwable.stackTraceToString())
                }
                val entry = buildEntry(
                    severity = DeveloperLogSeverity.CRASH,
                    source = "UncaughtException",
                    summary = throwable.javaClass.simpleName +
                        (throwable.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""),
                    details = details
                )
                val updated = synchronized(lock) {
                    val list = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
                    _entries.value = list
                    list
                }
                persistJsonSync(updated)
                writeCrashFileSync(entry)
                writePublicLogSync(updated)
            }
            previousCrashHandler?.uncaughtException(thread, throwable)
        }
    }

    fun recordError(
        source: String,
        summary: String,
        throwable: Throwable? = null,
        extraDetails: String? = null
    ) {
        recordInternal(
            severity = DeveloperLogSeverity.ERROR,
            source = source,
            summary = summary,
            throwable = throwable,
            extraDetails = extraDetails
        )
    }

    fun recordWarning(
        source: String,
        summary: String,
        details: String? = null
    ) {
        recordInternal(
            severity = DeveloperLogSeverity.WARNING,
            source = source,
            summary = summary,
            throwable = null,
            extraDetails = details
        )
    }

    fun recordInfo(
        source: String,
        summary: String,
        details: String? = null
    ) {
        recordInternal(
            severity = DeveloperLogSeverity.INFO,
            source = source,
            summary = summary,
            throwable = null,
            extraDetails = details
        )
    }

    /**
     * Imports Android 11+ (API 30+) historical OS process exits (`LOW_MEMORY`, `CRASH_NATIVE`,
     * `ANR`, `EXCESSIVE_RESOURCE_USAGE`) that terminated the previous app process outside Java.
     */
    fun importHistoricalProcessExitReasons() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        writerScope.launch {
            runCatching {
                val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching
                val markerFile = File(privateLogsDir, LAST_EXIT_TS_FILE_NAME)
                val lastImportedTs = runCatching { markerFile.readText().trim().toLongOrNull() ?: 0L }.getOrDefault(0L)
                val exits = am.getHistoricalProcessExitReasons(appContext.packageName, 0, 8)
                var newestTs = lastImportedTs
                for (exit in exits.sortedBy { it.timestamp }) {
                    if (exit.timestamp <= lastImportedTs) continue
                    if (exit.timestamp > newestTs) newestTs = exit.timestamp
                    val reason = exit.reason
                    val isDiagnosticExit = reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                        reason == ApplicationExitInfo.REASON_ANR ||
                        reason == ApplicationExitInfo.REASON_LOW_MEMORY ||
                        reason == ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE ||
                        reason == ApplicationExitInfo.REASON_CRASH
                    if (!isDiagnosticExit) continue
                    val reasonLabel = when (reason) {
                        ApplicationExitInfo.REASON_CRASH_NATIVE -> "REASON_CRASH_NATIVE"
                        ApplicationExitInfo.REASON_ANR -> "REASON_ANR"
                        ApplicationExitInfo.REASON_LOW_MEMORY -> "REASON_LOW_MEMORY"
                        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "REASON_EXCESSIVE_RESOURCE_USAGE"
                        ApplicationExitInfo.REASON_CRASH -> "REASON_CRASH"
                        else -> "REASON_$reason"
                    }
                    val severity = if (reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                        reason == ApplicationExitInfo.REASON_LOW_MEMORY ||
                        reason == ApplicationExitInfo.REASON_CRASH
                    ) {
                        DeveloperLogSeverity.CRASH
                    } else {
                        DeveloperLogSeverity.ERROR
                    }
                    val summary = "OS_EXIT $reasonLabel status=${exit.status} pss=${exit.pss}KB rss=${exit.rss}KB"
                    val details = buildString {
                        appendLine("reason=$reasonLabel($reason) status=${exit.status} importance=${exit.importance}")
                        appendLine("pid=${exit.pid} process=${exit.processName} exitEpochMs=${exit.timestamp}")
                        appendLine("pssKb=${exit.pss} rssKb=${exit.rss}")
                        if (!exit.description.isNullOrBlank()) {
                            appendLine("description=${exit.description}")
                        }
                        val traceText = runCatching {
                            exit.traceInputStream?.bufferedReader()?.use { it.readText().take(4_000) }
                        }.getOrNull()
                        if (!traceText.isNullOrBlank()) {
                            appendLine()
                            appendLine("trace:")
                            append(traceText)
                        }
                    }.trimEnd()
                    recordInternal(
                        severity = severity,
                        source = "ProcessExit",
                        summary = summary,
                        throwable = null,
                        extraDetails = details
                    )
                }
                if (newestTs > lastImportedTs) {
                    runCatching { markerFile.writeText(newestTs.toString()) }
                }
            }
        }
    }

    suspend fun exportToPublicFolder(): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val snapshot = synchronized(lock) { _entries.value }
            val targetDir = resolveExportDir()
            val outFile = File(targetDir, PUBLIC_LOG_FILE_NAME)
            val text = DeveloperLogFormatter.formatAllForClipboard(
                entries = snapshot,
                logPathDisplay = displayPathFor(targetDir)
            )
            outFile.writeText(text, Charsets.UTF_8)
            "${displayPathFor(targetDir)}/$PUBLIC_LOG_FILE_NAME"
        }
    }

    suspend fun exportFullDiagnosticBundle(
        activeFlagsSummary: String,
        preferencesSummary: String,
        breadcrumbs: List<DeveloperBreadcrumb>,
        performanceSnapshot: PerformanceTelemetrySnapshot
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val snapshot = synchronized(lock) { _entries.value }
            val targetDir = resolveExportDir()
            val stamp = synchronized(DATE_FORMAT_LOCK) {
                CRASH_FILE_FORMAT.format(Date(System.currentTimeMillis()))
            }
            val fileName = com.kvn92.arcds.data.model.ArcDsBrand.diagnosticReportFileName(stamp)
            val outFile = File(targetDir, fileName)
            val displayDir = displayPathFor(targetDir)
            val bundleText = DeveloperLogFormatter.formatFullDiagnosticBundle(
                appVersion = appVersionLabel,
                deviceInfo = deviceLabel,
                logPathDisplay = displayDir,
                activeFlagsSummary = activeFlagsSummary,
                preferencesSummary = preferencesSummary,
                breadcrumbs = breadcrumbs,
                performanceSnapshot = performanceSnapshot,
                entries = snapshot
            )
            outFile.writeText(bundleText, Charsets.UTF_8)
            // Also refresh standard rolling log files alongside the bundle.
            runCatching {
                File(targetDir, PUBLIC_LOG_FILE_NAME).writeText(
                    DeveloperLogFormatter.formatAllForClipboard(snapshot, displayDir, performanceSnapshot),
                    Charsets.UTF_8
                )
            }
            "$displayDir/$fileName"
        }
    }

    suspend fun clearAll() = withContext(ioDispatcher) {
        synchronized(lock) {
            clearedSinceInit = true
            _entries.value = emptyList()
            lastEventSignature = ""
            lastEventTimeMs = 0L
        }
        runCatching {
            privateLogsDir.listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
        runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".log") || file.name.endsWith(".txt") || file.name.endsWith(".json"))) {
                    file.delete()
                }
            }
        }
        runCatching {
            storageManager.defaultLogsDir()?.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".log") || file.name.endsWith(".txt"))) {
                    file.delete()
                }
            }
        }
    }

    fun preferredLogFolderDisplay(): String {
        if (storageManager.storageState.value.hasAllFilesAccess || storageManager.hasAllFilesAccess()) {
            return "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
        }
        cachedExternalLogsDisplayPath?.let { return it }
        return "${privateLogsDir.absolutePath} (app-private)"
    }

    private fun resolveExportDir(): File =
        runCatching { storageManager.defaultLogsDir() }.getOrNull()
            ?: runCatching { appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() } }.getOrNull()
            ?: privateLogsDir.apply { mkdirs() }

    private fun recordInternal(
        severity: DeveloperLogSeverity,
        source: String,
        summary: String,
        throwable: Throwable?,
        extraDetails: String?
    ) {
        val safeSummary = DeveloperLogSanitizer.redact(summary.trim().ifBlank { "Unexpected issue" }).take(240)
        val safeSource = source.trim().ifBlank { "App" }.take(64)
        val now = System.currentTimeMillis()
        val signature = "${severity.name}:$safeSource:$safeSummary"

        val updated = synchronized(lock) {
            if (signature == lastEventSignature && now - lastEventTimeMs < DEDUPE_WINDOW_MS) {
                return
            }
            lastEventSignature = signature
            lastEventTimeMs = now

            val contextInfo = runCatching { contextSummaryProvider() }.getOrDefault("")
            val details = buildString {
                if (contextInfo.isNotBlank()) {
                    appendLine("Context: $contextInfo")
                }
                if (!extraDetails.isNullOrBlank()) {
                    appendLine(extraDetails.trim())
                }
                if (throwable != null) {
                    if (isNotEmpty()) appendLine()
                    append(throwable.stackTraceToString())
                }
            }.trim()

            val entry = buildEntry(
                severity = severity,
                source = safeSource,
                summary = safeSummary,
                details = details
            )
            val list = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
            _entries.value = list
            list
        }

        writerScope.launch {
            persistJsonSync(updated)
            writePublicLogSync(updated)
        }
    }

    private fun buildEntry(
        severity: DeveloperLogSeverity,
        source: String,
        summary: String,
        details: String
    ): DeveloperLogEntry {
        val now = System.currentTimeMillis()
        val formattedTime = synchronized(DATE_FORMAT_LOCK) {
            DISPLAY_TIME_FORMAT.format(Date(now))
        }
        return DeveloperLogEntry(
            id = UUID.randomUUID().toString(),
            timestampEpochMs = now,
            formattedTime = formattedTime,
            severity = severity,
            source = source,
            summary = DeveloperLogSanitizer.redact(summary).take(240),
            details = DeveloperLogSanitizer.redact(details).take(MAX_DETAILS_CHARS),
            appVersion = appVersionLabel,
            deviceInfo = deviceLabel
        )
    }

    private fun persistJsonSync(entries: List<DeveloperLogEntry>) {
        writeEntriesJsonAtomic(privateLogsDir, entries)
    }

    private fun writeCrashFileSync(entry: DeveloperLogEntry) {
        val stamp = synchronized(DATE_FORMAT_LOCK) {
            CRASH_FILE_FORMAT.format(Date(entry.timestampEpochMs))
        }
        val fileName = "crash_$stamp.txt"
        val body = DeveloperLogFormatter.formatSingleForClipboard(entry)
        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
            File(privateLogsDir, fileName).writeText(body, Charsets.UTF_8)
        }
        runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.let { extDir ->
                if (!extDir.exists()) extDir.mkdirs()
                File(extDir, fileName).writeText(body, Charsets.UTF_8)
            }
        }
        runCatching {
            storageManager.defaultLogsDir()?.let { publicDir ->
                File(publicDir, fileName).writeText(body, Charsets.UTF_8)
            }
        }
    }

    private fun writePublicLogSync(entries: List<DeveloperLogEntry>) {
        runCatching {
            val targetDir = runCatching { storageManager.defaultLogsDir() }.getOrNull()
                ?: runCatching { appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.apply { mkdirs() } }.getOrNull()
                ?: return@runCatching
            val text = DeveloperLogFormatter.formatAllForClipboard(
                entries = entries,
                logPathDisplay = displayPathFor(targetDir)
            )
            File(targetDir, PUBLIC_LOG_FILE_NAME).writeText(text, Charsets.UTF_8)
        }
    }

    suspend fun writeLayoutDefaultsLog(body: String): String = withContext(ioDispatcher) {
        val stamp = synchronized(DATE_FORMAT_LOCK) { CRASH_FILE_FORMAT.format(Date()) }
        val latestName = LayoutDefaultsLogFormatter.LATEST_LOG_FILE_NAME
        val snapshotName = "${LayoutDefaultsLogFormatter.SNAPSHOT_FILE_PREFIX}$stamp.log"

        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
            File(privateLogsDir, latestName).writeText(body, Charsets.UTF_8)
            File(privateLogsDir, snapshotName).writeText(body, Charsets.UTF_8)
        }

        var externalAppDir: File? = null
        runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.let { extDir ->
                if (!extDir.exists()) extDir.mkdirs()
                File(extDir, latestName).writeText(body, Charsets.UTF_8)
                File(extDir, snapshotName).writeText(body, Charsets.UTF_8)
                externalAppDir = extDir
            }
        }

        var publicDirWritten: File? = null
        runCatching {
            storageManager.defaultLogsDir()?.let { publicDir ->
                File(publicDir, latestName).writeText(body, Charsets.UTF_8)
                File(publicDir, snapshotName).writeText(body, Charsets.UTF_8)
                publicDirWritten = publicDir
            }
        }

        val chosenDir = publicDirWritten ?: externalAppDir ?: privateLogsDir
        "${displayPathFor(chosenDir)}/$latestName"
    }

    data class DebugExportFiles(
        val styleDisplayPath: String,
        val journalDisplayPath: String,
        val shareableStyleFile: File,
        val shareableJournalFile: File
    )

    suspend fun writeDebugStyleAndJournalLogs(
        styleBody: String,
        journalBody: String
    ): DebugExportFiles = withContext(ioDispatcher) {
        val stamp = synchronized(DATE_FORMAT_LOCK) { CRASH_FILE_FORMAT.format(Date()) }
        val styleLatest = com.kvn92.arcds.core.debug.DebugStyleLogFormatter.STYLE_LATEST_FILE_NAME
        val styleSnap = "${com.kvn92.arcds.core.debug.DebugStyleLogFormatter.STYLE_SNAPSHOT_PREFIX}$stamp.txt"
        val journalLatest = com.kvn92.arcds.core.debug.DebugStyleLogFormatter.JOURNAL_LATEST_FILE_NAME
        val journalSnap = "${com.kvn92.arcds.core.debug.DebugStyleLogFormatter.JOURNAL_SNAPSHOT_PREFIX}$stamp.txt"

        runCatching { if (!privateLogsDir.exists()) privateLogsDir.mkdirs() }
        val privateStyleFile = File(privateLogsDir, styleLatest).also { f ->
            runCatching {
                f.writeText(styleBody, Charsets.UTF_8)
                File(privateLogsDir, styleSnap).writeText(styleBody, Charsets.UTF_8)
            }
        }
        val privateJournalFile = File(privateLogsDir, journalLatest).also { f ->
            runCatching {
                f.writeText(journalBody, Charsets.UTF_8)
                File(privateLogsDir, journalSnap).writeText(journalBody, Charsets.UTF_8)
            }
        }

        var externalAppDir: File? = null
        runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.let { extDir ->
                if (!extDir.exists()) extDir.mkdirs()
                File(extDir, styleLatest).writeText(styleBody, Charsets.UTF_8)
                File(extDir, styleSnap).writeText(styleBody, Charsets.UTF_8)
                File(extDir, journalLatest).writeText(journalBody, Charsets.UTF_8)
                File(extDir, journalSnap).writeText(journalBody, Charsets.UTF_8)
                externalAppDir = extDir
            }
        }

        var publicDirWritten: File? = null
        runCatching {
            storageManager.defaultLogsDir()?.let { publicDir ->
                File(publicDir, styleLatest).writeText(styleBody, Charsets.UTF_8)
                File(publicDir, styleSnap).writeText(styleBody, Charsets.UTF_8)
                File(publicDir, journalLatest).writeText(journalBody, Charsets.UTF_8)
                File(publicDir, journalSnap).writeText(journalBody, Charsets.UTF_8)
                publicDirWritten = publicDir
            }
        }

        val chosenDir = publicDirWritten ?: externalAppDir ?: privateLogsDir
        val chosenStyleFile = File(chosenDir, styleLatest).takeIf { it.exists() } ?: privateStyleFile
        val chosenJournalFile = File(chosenDir, journalLatest).takeIf { it.exists() } ?: privateJournalFile
        DebugExportFiles(
            styleDisplayPath = "${displayPathFor(chosenDir)}/$styleLatest",
            journalDisplayPath = "${displayPathFor(chosenDir)}/$journalLatest",
            shareableStyleFile = chosenStyleFile,
            shareableJournalFile = chosenJournalFile
        )
    }

    suspend fun writeDebugScreenshotPng(
        pageSlug: String,
        pngBytes: ByteArray
    ): Pair<String, String> = withContext(ioDispatcher) {
        val stamp = synchronized(DATE_FORMAT_LOCK) { CRASH_FILE_FORMAT.format(Date()) }
        val safeSlug = pageSlug.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(32)
        val fileName = "${com.kvn92.arcds.core.debug.DebugStyleLogFormatter.SCREENSHOT_FILE_PREFIX}${safeSlug}_$stamp.png"

        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
            File(privateLogsDir, fileName).writeBytes(pngBytes)
        }
        var externalAppDir: File? = null
        runCatching {
            appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.let { extDir ->
                if (!extDir.exists()) extDir.mkdirs()
                File(extDir, fileName).writeBytes(pngBytes)
                externalAppDir = extDir
            }
        }
        var publicDirWritten: File? = null
        runCatching {
            storageManager.defaultLogsDir()?.let { publicDir ->
                File(publicDir, fileName).writeBytes(pngBytes)
                publicDirWritten = publicDir
            }
        }
        val chosenDir = publicDirWritten ?: externalAppDir ?: privateLogsDir
        fileName to "${displayPathFor(chosenDir)}/$fileName"
    }

    private fun loadEntriesFromDisk(): List<DeveloperLogEntry> =
        readEntriesFromDir(privateLogsDir)

    private fun displayPathFor(dir: File): String =
        if (dir.absolutePath.endsWith("/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}")) {
            "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
        } else {
            dir.absolutePath
        }

    companion object {
        private const val PRIVATE_JSON_FILE_NAME = "developer_issues.json"
        private const val PUBLIC_LOG_FILE_NAME = "arcds_issues.log"
        private const val LAST_EXIT_TS_FILE_NAME = "last_imported_exit_ts.txt"
        const val MAX_ENTRIES = 250
        private const val MAX_DETAILS_CHARS = 18_000
        private const val DEDUPE_WINDOW_MS = 1_200L
        private val DATE_FORMAT_LOCK = Any()
        private val DISPLAY_TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        private val CRASH_FILE_FORMAT = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

        private val bootstrapInstalled = AtomicBoolean(false)
        private val watchdogInstalled = AtomicBoolean(false)

        @Volatile
        private var systemUncaughtHandler: Thread.UncaughtExceptionHandler? = null

        @Volatile
        private var activeRecorder: DeveloperLogRecorder? = null

        fun installBootstrapCrashHandler(context: Context) {
            val appCtx = context.applicationContext ?: context
            val deviceLabel =
                "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})"
            val appVersionLabel = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"

            if (bootstrapInstalled.compareAndSet(false, true)) {
                if (systemUncaughtHandler == null) {
                    systemUncaughtHandler = Thread.getDefaultUncaughtExceptionHandler()
                }

                Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                    if (activeRecorder == null) {
                        runCatching {
                            val now = System.currentTimeMillis()
                            val formattedTime = synchronized(DATE_FORMAT_LOCK) {
                                DISPLAY_TIME_FORMAT.format(Date(now))
                            }
                            val stamp = synchronized(DATE_FORMAT_LOCK) {
                                CRASH_FILE_FORMAT.format(Date(now))
                            }
                            val details = buildString {
                                appendLine("Thread: ${thread.name}")
                                appendLine("Phase: StartupBootstrap (before AppContainer ready)")
                                appendLine()
                                append(throwable.stackTraceToString())
                            }
                            val entry = DeveloperLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestampEpochMs = now,
                                formattedTime = formattedTime,
                                severity = DeveloperLogSeverity.CRASH,
                                source = "StartupBootstrap",
                                summary = DeveloperLogSanitizer.redact(
                                    throwable.javaClass.simpleName +
                                        (throwable.message?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "")
                                ).take(240),
                                details = DeveloperLogSanitizer.redact(details).take(MAX_DETAILS_CHARS),
                                appVersion = appVersionLabel,
                                deviceInfo = deviceLabel
                            )
                            val body = DeveloperLogFormatter.formatSingleForClipboard(entry)
                            val fileName = "crash_$stamp.txt"
                            writeDiagnosticSync(appCtx, fileName, body, entry)
                        }
                    }
                    systemUncaughtHandler?.uncaughtException(thread, throwable)
                }
            }
            startAnrWatchdog(appCtx, deviceLabel, appVersionLabel)
        }

        private fun startAnrWatchdog(
            appCtx: Context,
            deviceLabel: String,
            appVersionLabel: String
        ) {
            val mainLooper = runCatching { Looper.getMainLooper() }.getOrNull() ?: return
            if (!watchdogInstalled.compareAndSet(false, true)) return
            val mainHandler = Handler(mainLooper)
            val pong = AtomicBoolean(true)
            val pongRunnable = Runnable { pong.set(true) }

            val thread = Thread({
                while (!Thread.currentThread().isInterrupted) {
                    try {
                        pong.set(false)
                        mainHandler.post(pongRunnable)
                        Thread.sleep(4_000L)
                        if (!pong.get()) {
                            val now = System.currentTimeMillis()
                            val formattedTime = synchronized(DATE_FORMAT_LOCK) {
                                DISPLAY_TIME_FORMAT.format(Date(now))
                            }
                            val mainThread = mainLooper.thread
                            val details = buildString {
                                appendLine("Phase: MainThreadANR (blocked >= 4000ms)")
                                appendLine("Main Thread (${mainThread.name}, state=${mainThread.state}):")
                                mainThread.stackTrace.forEach { frame ->
                                    appendLine("    at $frame")
                                }
                                val otherAppThreads = runCatching {
                                    Thread.getAllStackTraces().entries.filter { (t, frames) ->
                                        t != mainThread && frames.any {
                                            it.className.startsWith("com.kvn92.arcds")
                                        }
                                    }
                                }.getOrDefault(emptyList())
                                if (otherAppThreads.isNotEmpty()) {
                                    appendLine()
                                    appendLine("Other active app threads:")
                                    otherAppThreads.forEach { (t, frames) ->
                                        appendLine("- ${t.name} (state=${t.state}):")
                                        frames.take(24).forEach { frame ->
                                            appendLine("    at $frame")
                                        }
                                    }
                                }
                            }
                            val entry = DeveloperLogEntry(
                                id = UUID.randomUUID().toString(),
                                timestampEpochMs = now,
                                formattedTime = formattedTime,
                                severity = DeveloperLogSeverity.ERROR,
                                source = "ANRWatchdog",
                                summary = "Main thread blocked for >= 4s (state=${mainThread.state})",
                                details = DeveloperLogSanitizer.redact(details).take(MAX_DETAILS_CHARS),
                                appVersion = appVersionLabel,
                                deviceInfo = deviceLabel
                            )
                            val body = DeveloperLogFormatter.formatSingleForClipboard(entry)
                            writeDiagnosticSync(appCtx, "anr_main_thread.txt", body, entry)
                            runCatching {
                                activeRecorder?.recordError(
                                    source = "ANRWatchdog",
                                    summary = entry.summary,
                                    extraDetails = entry.details
                                )
                            }
                            while (!pong.get() && !Thread.currentThread().isInterrupted) {
                                Thread.sleep(1_000L)
                            }
                        }
                    } catch (_: InterruptedException) {
                        break
                    } catch (err: Throwable) {
                        if (err is VirtualMachineError) throw err
                    }
                }
            }, "cfe-anr-watchdog").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
            runCatching { thread.start() }
        }

        private fun writeDiagnosticSync(
            appCtx: Context,
            fileName: String,
            body: String,
            entry: DeveloperLogEntry
        ) {
            val candidateDirs = listOfNotNull(
                runCatching {
                    @Suppress("DEPRECATION")
                    File(
                        Environment.getExternalStorageDirectory(),
                        "${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
                    )
                }.getOrNull(),
                runCatching {
                    appCtx.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)
                }.getOrNull(),
                runCatching {
                    File(appCtx.filesDir, AppStorageLayout.SUBDIR_LOGS)
                }.getOrNull()
            )
            candidateDirs.forEach { dir ->
                runCatching {
                    if (!dir.exists()) dir.mkdirs()
                    File(dir, fileName).writeText(body, Charsets.UTF_8)
                    val existing = readEntriesFromDir(dir)
                    val updated = (listOf(entry) + existing).take(MAX_ENTRIES)
                    writeEntriesJsonAtomic(dir, updated)
                }
            }
        }

        private fun writeEntriesJsonAtomic(dir: File, entries: List<DeveloperLogEntry>) {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val jsonFile = File(dir, PRIVATE_JSON_FILE_NAME)
                val payload = entries.map { entry ->
                    mapOf(
                        "id" to entry.id,
                        "timestampEpochMs" to entry.timestampEpochMs,
                        "formattedTime" to entry.formattedTime,
                        "severity" to entry.severity.name,
                        "source" to entry.source,
                        "summary" to entry.summary,
                        "details" to entry.details,
                        "appVersion" to entry.appVersion,
                        "deviceInfo" to entry.deviceInfo
                    )
                }
                val tmp = File(dir, "$PRIVATE_JSON_FILE_NAME.tmp")
                tmp.writeText(SimpleJson.stringify(payload), Charsets.UTF_8)
                if (jsonFile.exists()) jsonFile.delete()
                if (!tmp.renameTo(jsonFile)) {
                    tmp.copyTo(jsonFile, overwrite = true)
                    tmp.delete()
                }
            }
        }

        @Suppress("UNCHECKED_CAST")
        private fun readEntriesFromDir(dir: File): List<DeveloperLogEntry> = runCatching {
            val jsonFile = File(dir, PRIVATE_JSON_FILE_NAME)
            if (!jsonFile.exists()) return@runCatching emptyList()
            val parsed = SimpleJson.parse(jsonFile.readText(Charsets.UTF_8)) as? List<*>
                ?: return@runCatching emptyList()
            parsed.mapNotNull { item ->
                val obj = item as? Map<String, Any?> ?: return@mapNotNull null
                val severityName = obj.str("severity").orEmpty()
                val severity = DeveloperLogSeverity.entries.firstOrNull { it.name == severityName }
                    ?: DeveloperLogSeverity.ERROR
                DeveloperLogEntry(
                    id = obj.str("id") ?: UUID.randomUUID().toString(),
                    timestampEpochMs = obj.longVal("timestampEpochMs") ?: 0L,
                    formattedTime = obj.str("formattedTime").orEmpty(),
                    severity = severity,
                    source = obj.str("source").orEmpty().ifBlank { "App" },
                    summary = obj.str("summary").orEmpty(),
                    details = obj.str("details").orEmpty(),
                    appVersion = obj.str("appVersion").orEmpty(),
                    deviceInfo = obj.str("deviceInfo").orEmpty()
                )
            }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }
}
