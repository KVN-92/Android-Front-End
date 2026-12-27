package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DeveloperLogFormatter
import com.kvn92.androidfrontend.data.model.DeveloperLogSanitizer
import com.kvn92.androidfrontend.data.model.DeveloperLogSeverity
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
 * root folder (`/ConsoleFrontEnd/logs/`) whenever storage access is available.
 *
 * Credentials, API keys, and tokens are scrubbed before persistence or clipboard export.
 */
class DeveloperLogRecorder(
    context: Context,
    private val storageManager: AppStorageManager,
    private val contextSummaryProvider: () -> String = { "" }
) {
    private val appContext = context.applicationContext
    private val privateLogsDir = File(appContext.filesDir, AppStorageLayout.SUBDIR_LOGS).apply { mkdirs() }
    private val privateJsonFile = File(privateLogsDir, PRIVATE_JSON_FILE_NAME)
    private val lock = Any()
    private val crashHandlerInstalled = AtomicBoolean(false)
    private var previousCrashHandler: Thread.UncaughtExceptionHandler? = null
    private var lastEventSignature: String = ""
    private var lastEventTimeMs: Long = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val writerScope = CoroutineScope(
        SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, throwable ->
            if (throwable is VirtualMachineError) throw throwable
        }
    )

    @Volatile
    private var cachedExternalLogsDisplayPath: String? = null

    init {
        writerScope.launch {
            cachedExternalLogsDisplayPath = runCatching {
                appContext.getExternalFilesDir(AppStorageLayout.SUBDIR_LOGS)?.absolutePath
            }.getOrNull()
        }
    }

    private val _entries = MutableStateFlow<List<DeveloperLogEntry>>(loadEntriesFromDisk())
    val entries: StateFlow<List<DeveloperLogEntry>> = _entries.asStateFlow()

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
                val details = buildString {
                    appendLine("Thread: ${thread.name}")
                    if (contextInfo.isNotBlank()) {
                        appendLine("Context: $contextInfo")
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

    suspend fun clearAll() = withContext(ioDispatcher) {
        synchronized(lock) {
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
        private const val PUBLIC_LOG_FILE_NAME = "console_frontend_issues.log"
        private const val MAX_ENTRIES = 100
        private const val MAX_DETAILS_CHARS = 16_000
        private const val DEDUPE_WINDOW_MS = 2_000L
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
                                            it.className.startsWith("com.kvn92.androidfrontend")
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
