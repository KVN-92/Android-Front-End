package com.kvn92.androidfrontend.core.system

import android.content.Context
import android.os.Build
import com.kvn92.androidfrontend.BuildConfig
import com.kvn92.androidfrontend.core.json.SimpleJson
import com.kvn92.androidfrontend.core.json.arr
import com.kvn92.androidfrontend.core.json.longVal
import com.kvn92.androidfrontend.core.json.str
import com.kvn92.androidfrontend.data.model.DeveloperLogEntry
import com.kvn92.androidfrontend.data.model.DeveloperLogFormatter
import com.kvn92.androidfrontend.data.model.DeveloperLogSanitizer
import com.kvn92.androidfrontend.data.model.DeveloperLogSeverity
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
    private val writerScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _entries = MutableStateFlow<List<DeveloperLogEntry>>(loadEntriesFromDisk())
    val entries: StateFlow<List<DeveloperLogEntry>> = _entries.asStateFlow()

    private val deviceLabel: String =
        "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})"

    private val appVersionLabel: String =
        "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})"

    fun installUncaughtExceptionHandler() {
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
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
            val targetDir = storageManager.defaultLogsDir() ?: privateLogsDir.apply { mkdirs() }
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
            storageManager.defaultLogsDir()?.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".log") || file.name.endsWith(".txt"))) {
                    file.delete()
                }
            }
        }
    }

    fun preferredLogFolderDisplay(): String {
        val publicDir = runCatching { storageManager.defaultLogsDir() }.getOrNull()
        return if (publicDir != null) {
            "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
        } else {
            "${privateLogsDir.absolutePath} (app-private)"
        }
    }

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
        runCatching {
            if (!privateLogsDir.exists()) privateLogsDir.mkdirs()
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
            val tmp = File(privateLogsDir, "$PRIVATE_JSON_FILE_NAME.tmp")
            tmp.writeText(SimpleJson.stringify(payload), Charsets.UTF_8)
            if (privateJsonFile.exists()) privateJsonFile.delete()
            if (!tmp.renameTo(privateJsonFile)) {
                tmp.copyTo(privateJsonFile, overwrite = true)
                tmp.delete()
            }
        }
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
            storageManager.defaultLogsDir()?.let { publicDir ->
                File(publicDir, fileName).writeText(body, Charsets.UTF_8)
            }
        }
    }

    private fun writePublicLogSync(entries: List<DeveloperLogEntry>) {
        runCatching {
            val publicDir = storageManager.defaultLogsDir() ?: return@runCatching
            val text = DeveloperLogFormatter.formatAllForClipboard(
                entries = entries,
                logPathDisplay = "/${AppStorageLayout.ROOT_FOLDER_NAME}/${AppStorageLayout.SUBDIR_LOGS}"
            )
            File(publicDir, PUBLIC_LOG_FILE_NAME).writeText(text, Charsets.UTF_8)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun loadEntriesFromDisk(): List<DeveloperLogEntry> = runCatching {
        if (!privateJsonFile.exists()) return@runCatching emptyList()
        val parsed = SimpleJson.parse(privateJsonFile.readText(Charsets.UTF_8)) as? List<*>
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
    }
}
