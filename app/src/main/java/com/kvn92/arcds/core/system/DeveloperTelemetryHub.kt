package com.kvn92.arcds.core.system

import android.os.SystemClock
import com.kvn92.arcds.data.local.LauncherPreferences
import com.kvn92.arcds.data.model.DeveloperBreadcrumb
import com.kvn92.arcds.data.model.DeveloperBreadcrumbRing
import com.kvn92.arcds.data.model.DeveloperLogSanitizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.ReferenceQueue
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class LiveInputDebugState(
    val lastKeyLabel: String = "—",
    val lastAction: String = "IDLE",
    val dispatchLatencyMs: Float = 0f,
    val activeHub: String = "LIBRARY",
    val focusedTargetLabel: String = "—",
    val timestampEpochMs: Long = 0L
)

data class ArtworkDebugMeta(
    val sourceTag: String, // MEM, DISK, NET
    val widthPx: Int,
    val heightPx: Int,
    val decodeMs: Long,
    val isOversized: Boolean
) {
    fun formatPill(): String = "${sourceTag} ${widthPx}x${heightPx}"
}

data class DualScreenDebugState(
    val primaryDisplayId: Int = 0,
    val primaryHasFocus: Boolean = true,
    val companionDisplayId: Int? = null,
    val companionHasFocus: Boolean = false,
    val activeModeName: String = "SINGLE_LANDSCAPE",
    val lastEvent: String = "INIT"
)

data class RetainedObjectReport(
    val tag: String,
    val className: String,
    val retainedMs: Long
) {
    fun formatTechnical(): String = "RETAINED_REF tag=$tag class=$className ageMs=$retainedMs"
}

/**
 * Central low-overhead hub coordinating Developer Mode volatile fast-path flags,
 * the 24-entry breadcrumb ring, live debug overlay states, WeakReference leak tracking,
 * active app thread stack dumps, and the 5 toggleable subsystem tracers.
 */
class DeveloperTelemetryHub(
    private val logRecorder: DeveloperLogRecorder
) {
    @Volatile var spikeProfilerEnabled: Boolean = false
        private set
    @Volatile var traceInputEnabled: Boolean = false
        private set
    @Volatile var traceLaunchEnabled: Boolean = false
        private set
    @Volatile var traceNetworkMediaEnabled: Boolean = false
        private set
    @Volatile var traceDualScreenEnabled: Boolean = false
        private set
    @Volatile var traceVideoEnabled: Boolean = false
        private set
    @Volatile var overlayHudEnabled: Boolean = false
        private set
    @Volatile var overlayInputFocusEnabled: Boolean = false
        private set
    @Volatile var overlayArtworkInfoEnabled: Boolean = false
        private set
    @Volatile var overlayDisplayFocusEnabled: Boolean = false
        private set

    private val breadcrumbs = DeveloperBreadcrumbRing(capacity = 24)
    private val liveStateLock = Any()
    private var activeScreenSummary: String = "hub=LIBRARY"
    private var activeFocusSummary: String = ""
    private var activeWorkersSummary: String = ""

    private val _inputDebugState = MutableStateFlow(LiveInputDebugState())
    val inputDebugState: StateFlow<LiveInputDebugState> = _inputDebugState.asStateFlow()

    private val _artworkDebugMap = MutableStateFlow<Map<String, ArtworkDebugMeta>>(emptyMap())
    val artworkDebugMap: StateFlow<Map<String, ArtworkDebugMeta>> = _artworkDebugMap.asStateFlow()
    private val artworkMapLock = Any()
    private val artworkLru = LinkedHashMap<String, ArtworkDebugMeta>(192, 0.75f, true)

    private val _dualScreenDebugState = MutableStateFlow(DualScreenDebugState())
    val dualScreenDebugState: StateFlow<DualScreenDebugState> = _dualScreenDebugState.asStateFlow()

    private class NamedWeakRef(
        referent: Any,
        queue: ReferenceQueue<Any>,
        val id: String,
        val tag: String,
        val className: String,
        val watchedAtElapsedMs: Long
    ) : WeakReference<Any>(referent, queue)

    private val leakRefQueue = ReferenceQueue<Any>()
    private val watchedRefs = ConcurrentHashMap<String, NamedWeakRef>()
    private val alertedLeakIds = ConcurrentHashMap.newKeySet<String>()
    private var lastInputTraceMs: Long = 0L

    fun applyPreferences(prefs: LauncherPreferences) {
        spikeProfilerEnabled = prefs.developerSpikeProfilerEnabled
        traceInputEnabled = prefs.developerTraceInputEnabled
        traceLaunchEnabled = prefs.developerTraceLaunchEnabled
        traceNetworkMediaEnabled = prefs.developerTraceNetworkMediaEnabled
        traceDualScreenEnabled = prefs.developerTraceDualScreenEnabled
        traceVideoEnabled = prefs.developerTraceVideoEnabled
        overlayHudEnabled = prefs.developerOverlayHudEnabled
        overlayInputFocusEnabled = prefs.developerOverlayInputFocusEnabled
        overlayArtworkInfoEnabled = prefs.developerOverlayArtworkInfoEnabled
        overlayDisplayFocusEnabled = prefs.developerOverlayDisplayFocusEnabled
        if (!overlayArtworkInfoEnabled && !traceNetworkMediaEnabled) {
            synchronized(artworkMapLock) {
                if (artworkLru.isNotEmpty()) {
                    artworkLru.clear()
                    _artworkDebugMap.value = emptyMap()
                }
            }
        }
    }

    fun activeToggleCount(): Int = listOf(
        spikeProfilerEnabled,
        traceInputEnabled,
        traceLaunchEnabled,
        traceNetworkMediaEnabled,
        traceDualScreenEnabled,
        traceVideoEnabled,
        overlayHudEnabled,
        overlayInputFocusEnabled,
        overlayArtworkInfoEnabled,
        overlayDisplayFocusEnabled
    ).count { it }

    fun activeFlagsSummary(): String =
        "spikeProfiler=$spikeProfilerEnabled " +
            "traceInput=$traceInputEnabled traceLaunch=$traceLaunchEnabled " +
            "traceNetworkMedia=$traceNetworkMediaEnabled traceDualScreen=$traceDualScreenEnabled " +
            "traceVideo=$traceVideoEnabled " +
            "overlayHud=$overlayHudEnabled overlayInputFocus=$overlayInputFocusEnabled " +
            "overlayArtworkInfo=$overlayArtworkInfoEnabled overlayDisplayFocus=$overlayDisplayFocusEnabled"

    fun updateLiveContext(
        screenSummary: String? = null,
        focusSummary: String? = null,
        workersSummary: String? = null
    ) {
        synchronized(liveStateLock) {
            if (screenSummary != null) activeScreenSummary = screenSummary.take(96)
            if (focusSummary != null) activeFocusSummary = focusSummary.take(120)
            if (workersSummary != null) activeWorkersSummary = workersSummary.take(120)
        }
        if (overlayInputFocusEnabled && (screenSummary != null || focusSummary != null)) {
            val current = _inputDebugState.value
            _inputDebugState.value = current.copy(
                activeHub = screenSummary ?: current.activeHub,
                focusedTargetLabel = focusSummary?.takeIf { it.isNotBlank() } ?: current.focusedTargetLabel
            )
        }
    }

    fun currentContextSummary(): String = synchronized(liveStateLock) {
        listOf(activeScreenSummary, activeFocusSummary, activeWorkersSummary)
            .filter { it.isNotBlank() }
            .joinToString(" | ")
    }

    fun recordBreadcrumb(category: String, detail: String) {
        val now = System.currentTimeMillis()
        val stamp = synchronized(TIME_FMT_LOCK) { TIME_FMT.format(Date(now)) }
        breadcrumbs.record(now, stamp, category, detail)
    }

    fun snapshotBreadcrumbs(limit: Int = 12): List<DeveloperBreadcrumb> =
        breadcrumbs.snapshot(limit)

    fun clearBreadcrumbs() = breadcrumbs.clear()

    fun watchForLeak(instance: Any, tag: String) {
        if (!spikeProfilerEnabled) return
        drainClearedRefs()
        val id = "$tag@${System.identityHashCode(instance)}"
        watchedRefs[id] = NamedWeakRef(
            referent = instance,
            queue = leakRefQueue,
            id = id,
            tag = tag,
            className = instance.javaClass.name,
            watchedAtElapsedMs = SystemClock.elapsedRealtime()
        )
    }

    fun sweepRetainedObjects(
        minRetentionAgeMs: Long = 10_000L,
        onlyNewAlerts: Boolean = false
    ): List<RetainedObjectReport> {
        drainClearedRefs()
        val now = SystemClock.elapsedRealtime()
        val retained = mutableListOf<RetainedObjectReport>()
        val iterator = watchedRefs.entries.iterator()
        while (iterator.hasNext()) {
            val (id, ref) = iterator.next()
            if (ref.get() == null) {
                iterator.remove()
                alertedLeakIds.remove(id)
                continue
            }
            val age = (now - ref.watchedAtElapsedMs).coerceAtLeast(0L)
            if (age >= minRetentionAgeMs) {
                if (!onlyNewAlerts || alertedLeakIds.add(id)) {
                    retained.add(
                        RetainedObjectReport(
                            tag = ref.tag,
                            className = ref.className,
                            retainedMs = age
                        )
                    )
                }
            }
        }
        return retained
    }

    fun watchedRefCount(): Int {
        drainClearedRefs()
        return watchedRefs.size
    }

    private fun drainClearedRefs() {
        while (true) {
            val polled = leakRefQueue.poll() as? NamedWeakRef ?: break
            watchedRefs.remove(polled.id)
            alertedLeakIds.remove(polled.id)
        }
    }

    // ─── Tracer 1: Gamepad & Focus Navigation ──────────────────────────────────────────────
    fun recordInputEvent(
        keyLabel: String,
        action: String,
        dispatchLatencyMs: Float,
        hub: String,
        focusTarget: String
    ) {
        val now = System.currentTimeMillis()
        if (overlayInputFocusEnabled || traceInputEnabled) {
            _inputDebugState.value = LiveInputDebugState(
                lastKeyLabel = keyLabel,
                lastAction = action,
                dispatchLatencyMs = dispatchLatencyMs,
                activeHub = hub,
                focusedTargetLabel = focusTarget.ifBlank { activeFocusSummary.ifBlank { "—" } },
                timestampEpochMs = now
            )
        }
        if (spikeProfilerEnabled || traceInputEnabled) {
            recordBreadcrumb("INPUT", "key=$keyLabel action=$action latency=${fmt1(dispatchLatencyMs)}ms hub=$hub")
        }
        if (!traceInputEnabled) return
        if (now - lastInputTraceMs < 140L && dispatchLatencyMs < 16f) return
        lastInputTraceMs = now
        val summary = "INPUT key=$keyLabel action=$action latencyMs=${fmt1(dispatchLatencyMs)} hub=$hub"
        val details = buildString {
            appendLine("key=$keyLabel action=$action dispatchLatencyMs=${fmt2(dispatchLatencyMs)}")
            appendLine("hub=$hub focusTarget=${focusTarget.ifBlank { activeFocusSummary }}")
            appendLine("context=${currentContextSummary()}")
        }.trimEnd()
        if (dispatchLatencyMs >= 40f) {
            logRecorder.recordWarning("Trace:Input", summary, details)
        } else {
            logRecorder.recordInfo("Trace:Input", summary, details)
        }
    }

    // ─── Tracer 2: Emulator, App & Update Launch Intent Inspector ──────────────────────────
    fun traceLaunchIntent(
        kind: String,
        targetTitle: String,
        packageName: String?,
        action: String?,
        component: String?,
        uriScheme: String?,
        uriSummary: String?,
        flagsHex: String,
        extrasKeys: List<String>,
        targetDisplayId: Int?,
        launchPath: String,
        succeeded: Boolean,
        errorDetail: String? = null
    ) {
        recordBreadcrumb("LAUNCH", "kind=$kind pkg=${packageName ?: "auto"} path=$launchPath ok=$succeeded")
        if (!traceLaunchEnabled && succeeded) return
        val safeUri = DeveloperLogSanitizer.redact(uriSummary.orEmpty()).take(220)
        val summary = "LAUNCH[$kind] ok=$succeeded pkg=${packageName ?: "resolved"} displayId=${targetDisplayId ?: -1} path=$launchPath"
        val details = buildString {
            appendLine("kind=$kind title=${targetTitle.take(80)} succeeded=$succeeded")
            appendLine("launchPath=$launchPath targetDisplayId=${targetDisplayId ?: "default"}")
            appendLine("intent.action=${action ?: "null"} intent.package=${packageName ?: "null"} intent.component=${component ?: "null"}")
            appendLine("intent.flags=$flagsHex uriScheme=${uriScheme ?: "none"} uri=$safeUri")
            appendLine("intent.extraKeys=${extrasKeys.joinToString(",").ifEmpty { "none" }}")
            if (!errorDetail.isNullOrBlank()) {
                appendLine("error=$errorDetail")
            }
            appendLine("context=${currentContextSummary()}")
        }.trimEnd()
        if (succeeded) {
            if (traceLaunchEnabled) {
                logRecorder.recordInfo("Trace:Launch", summary, details)
            }
        } else {
            logRecorder.recordWarning("Trace:Launch", summary, details)
        }
    }

    // ─── Tracer 3: RomM, Scraper & Artwork Decode Timing ───────────────────────────────────
    fun recordArtworkDecode(
        key: String,
        sourceTag: String,
        widthPx: Int,
        heightPx: Int,
        decodeMs: Long
    ) {
        val pinpointOn = PinpointTelemetry.isActive
        if (!overlayArtworkInfoEnabled && !traceNetworkMediaEnabled && !pinpointOn) return
        val normalizedKey = key.trim()
        if (normalizedKey.isEmpty()) return
        val pixels = widthPx.toLong() * heightPx.toLong()
        val isOversized = pixels >= 1_200_000L || widthPx > 1400 || heightPx > 1400
        if (pinpointOn) {
            PinpointTelemetry.recordArtworkDecode(
                key = normalizedKey,
                sourceTag = sourceTag,
                widthPx = widthPx,
                heightPx = heightPx,
                decodeMs = decodeMs,
                oversized = isOversized
            )
        }
        if (!overlayArtworkInfoEnabled && !traceNetworkMediaEnabled) return
        val meta = ArtworkDebugMeta(
            sourceTag = sourceTag,
            widthPx = widthPx,
            heightPx = heightPx,
            decodeMs = decodeMs,
            isOversized = isOversized
        )
        if (overlayArtworkInfoEnabled) {
            synchronized(artworkMapLock) {
                artworkLru[normalizedKey] = meta
                while (artworkLru.size > MAX_ARTWORK_META_CACHE) {
                    val oldestKey = artworkLru.entries.firstOrNull()?.key ?: break
                    artworkLru.remove(oldestKey)
                }
                _artworkDebugMap.value = artworkLru.toMap()
            }
        }
        if (traceNetworkMediaEnabled && (isOversized || decodeMs >= 140L || sourceTag == "NET")) {
            val safeKey = DeveloperLogSanitizer.redact(normalizedKey).take(160)
            val summary = "COIL_DECODE src=$sourceTag size=${widthPx}x${heightPx} decodeMs=$decodeMs oversized=$isOversized"
            val details = buildString {
                appendLine("dataSource=$sourceTag widthPx=$widthPx heightPx=$heightPx totalPixels=$pixels decodeMs=$decodeMs oversized=$isOversized")
                appendLine("key=$safeKey")
                appendLine("context=${currentContextSummary()}")
            }.trimEnd()
            if (isOversized || decodeMs >= 250L) {
                logRecorder.recordWarning("Trace:Network", summary, details)
            } else {
                logRecorder.recordInfo("Trace:Network", summary, details)
            }
        }
    }

    fun traceNetworkCall(
        subsystem: String,
        method: String,
        endpoint: String,
        httpCode: Int,
        durationMs: Long,
        responseBytes: Long = -1L,
        errorDetail: String? = null
    ) {
        val isSlowOrError = httpCode !in 200..299 || durationMs >= 1_200L || !errorDetail.isNullOrBlank()
        if (spikeProfilerEnabled || traceNetworkMediaEnabled) {
            recordBreadcrumb("NET", "$subsystem $method http=$httpCode ${durationMs}ms")
        }
        if (!traceNetworkMediaEnabled) return
        val safeEndpoint = DeveloperLogSanitizer.redact(endpoint).take(180)
        val summary = "NET[$subsystem] $method http=$httpCode durationMs=$durationMs bytes=$responseBytes"
        val details = buildString {
            appendLine("subsystem=$subsystem method=$method httpCode=$httpCode durationMs=$durationMs responseBytes=$responseBytes")
            appendLine("endpoint=$safeEndpoint")
            if (!errorDetail.isNullOrBlank()) appendLine("error=$errorDetail")
            appendLine("context=${currentContextSummary()}")
        }.trimEnd()
        if (isSlowOrError) {
            logRecorder.recordWarning("Trace:Network", summary, details)
        } else {
            logRecorder.recordInfo("Trace:Network", summary, details)
        }
    }

    // ─── Tracer 4: Dual-Screen Display & Companion Lifecycle ───────────────────────────────
    fun updateDualScreenDebugState(
        event: String,
        primaryDisplayId: Int? = null,
        primaryHasFocus: Boolean? = null,
        companionDisplayId: Int? = null,
        clearCompanionDisplay: Boolean = false,
        companionHasFocus: Boolean? = null,
        activeModeName: String? = null,
        detail: String = ""
    ) {
        val prev = _dualScreenDebugState.value
        val next = prev.copy(
            primaryDisplayId = primaryDisplayId ?: prev.primaryDisplayId,
            primaryHasFocus = primaryHasFocus ?: prev.primaryHasFocus,
            companionDisplayId = if (clearCompanionDisplay) null else (companionDisplayId ?: prev.companionDisplayId),
            companionHasFocus = companionHasFocus ?: prev.companionHasFocus,
            activeModeName = activeModeName ?: prev.activeModeName,
            lastEvent = event
        )
        _dualScreenDebugState.value = next
        if (spikeProfilerEnabled || traceDualScreenEnabled) {
            recordBreadcrumb("DISPLAY", "$event mode=${next.activeModeName} d0Focus=${next.primaryHasFocus} d2=${next.companionDisplayId} d2Focus=${next.companionHasFocus}")
        }
        if (!traceDualScreenEnabled) return
        val summary = "DISPLAY event=$event mode=${next.activeModeName} d0=${next.primaryDisplayId}(focus=${next.primaryHasFocus}) d2=${next.companionDisplayId ?: "none"}(focus=${next.companionHasFocus})"
        val body = buildString {
            appendLine(summary)
            if (detail.isNotBlank()) appendLine("detail=$detail")
            appendLine("context=${currentContextSummary()}")
        }.trimEnd()
        logRecorder.recordInfo("Trace:Display", summary, body)
    }

    // ─── Tracer 5: Video Preview Codec & Playback ──────────────────────────────────────────
    fun traceVideoEvent(
        event: String,
        gameTitle: String,
        uriScheme: String,
        prepareMs: Long = -1L,
        videoWidth: Int = 0,
        videoHeight: Int = 0,
        whatCode: Int? = null,
        extraCode: Int? = null,
        fallbackTarget: String? = null,
        detail: String = ""
    ) {
        if (spikeProfilerEnabled || traceVideoEnabled) {
            recordBreadcrumb("VIDEO", "$event scheme=$uriScheme prepMs=$prepareMs err=${whatCode ?: 0}/${extraCode ?: 0}")
        }
        if (!traceVideoEnabled && whatCode == null) return
        val isError = whatCode != null || event.contains("ERROR", ignoreCase = true)
        val summary = buildString {
            append("VIDEO event=$event scheme=$uriScheme")
            if (prepareMs >= 0L) append(" prepareMs=$prepareMs")
            if (videoWidth > 0 && videoHeight > 0) append(" res=${videoWidth}x${videoHeight}")
            if (whatCode != null) append(" what=$whatCode extra=${extraCode ?: 0}")
            if (!fallbackTarget.isNullOrBlank()) append(" fallback=$fallbackTarget")
        }
        val body = buildString {
            appendLine("event=$event game=${gameTitle.take(80)} uriScheme=$uriScheme")
            appendLine("prepareMs=$prepareMs videoWidth=$videoWidth videoHeight=$videoHeight")
            if (whatCode != null) appendLine("mediaPlayer.what=$whatCode mediaPlayer.extra=${extraCode ?: 0}")
            if (!fallbackTarget.isNullOrBlank()) appendLine("fallbackTarget=$fallbackTarget")
            if (detail.isNotBlank()) appendLine("detail=$detail")
            appendLine("context=${currentContextSummary()}")
        }.trimEnd()
        if (isError) {
            logRecorder.recordWarning("Trace:Video", summary, body)
        } else {
            logRecorder.recordInfo("Trace:Video", summary, body)
        }
    }

    // ─── Active App Thread Stack Capture for CPU / Hitch Root-Cause Attribution ────────────
    fun captureActiveAppThreadStacks(maxThreads: Int = 6, maxFramesPerThread: Int = 18): String = runCatching {
        val nowMs = System.currentTimeMillis()
        val lastMs = lastFullStackDumpWallMs
        val withinCooldown = lastMs > 0L && (nowMs - lastMs) in 0L until FULL_STACK_DUMP_COOLDOWN_MS
        if (maxThreads <= 1 || withinCooldown) {
            val mainThread = runCatching { android.os.Looper.getMainLooper()?.thread }.getOrNull()
            if (mainThread != null) {
                val frames = mainThread.stackTrace
                return@runCatching buildString {
                    appendLine("activeAppThreads(captured=1, mode=main_only_throttled):")
                    appendLine("  thread='${mainThread.name}' id=${mainThread.id} state=${mainThread.state} prio=${mainThread.priority}")
                    frames.take(maxFramesPerThread).forEach { frame ->
                        appendLine("    at $frame")
                    }
                }.trimEnd()
            }
        }
        lastFullStackDumpWallMs = nowMs

        val all = Thread.getAllStackTraces()
        val relevant = all.entries
            .filter { (t, frames) ->
                if (t == Thread.currentThread()) return@filter false
                val isMain = t.name.equals("main", ignoreCase = true)
                val isActive = t.state == Thread.State.RUNNABLE || t.state == Thread.State.BLOCKED
                val touchesApp = frames.any { f ->
                    f.className.startsWith("com.kvn92.arcds") ||
                        f.className.startsWith("coil.") ||
                        f.className.startsWith("okhttp3.") ||
                        f.className.startsWith("androidx.room.") ||
                        f.className.contains("MediaPlayer")
                }
                isMain || (isActive && touchesApp) || (t.state == Thread.State.BLOCKED)
            }
            .sortedByDescending { (t, _) ->
                when {
                    t.name.equals("main", ignoreCase = true) -> 3
                    t.state == Thread.State.BLOCKED -> 2
                    t.state == Thread.State.RUNNABLE -> 1
                    else -> 0
                }
            }
            .take(maxThreads)

        if (relevant.isEmpty()) return@runCatching "activeAppThreads=[]"
        buildString {
            appendLine("activeAppThreads(captured=${relevant.size}, totalJvmThreads=${all.size}):")
            relevant.forEach { (thread, frames) ->
                appendLine("  thread='${thread.name}' id=${thread.id} state=${thread.state} prio=${thread.priority}")
                frames.take(maxFramesPerThread).forEach { frame ->
                    appendLine("    at $frame")
                }
            }
        }.trimEnd()
    }.getOrDefault("activeAppThreads=[capture_failed]")

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)

    companion object {
        private const val MAX_ARTWORK_META_CACHE = 160
        private const val FULL_STACK_DUMP_COOLDOWN_MS = 4_000L
        @Volatile
        private var lastFullStackDumpWallMs: Long = 0L
        private val TIME_FMT_LOCK = Any()
        private val TIME_FMT = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }
}
