package com.kvn92.arcds.core.system

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

/**
 * Pure-Kotlin, zero-I/O, R8-safe in-memory pinpoint telemetry hub used by the Surgical Stress
 * Test & Pinpoint Profiler.
 *
 * When [isActive] is `false`, all hooks short-circuit on a single volatile read with zero
 * allocations or lock contention. When active during a stress run, it collects:
 * 1. Plain-English per-component recomposition counts (survives R8/ProGuard minification).
 * 2. Slow, oversized, and duplicate multi-size Coil artwork decodes.
 * 3. Active visual-quality invariant flags & runtime native-resource counters.
 */
object PinpointTelemetry {
    private val active = AtomicBoolean(false)
    private val recompCounts = ConcurrentHashMap<String, AtomicLong>()
    private val phaseRecompSnapshot = ConcurrentHashMap<String, Long>()

    private val decodeLock = Any()
    private val slowDecodes = ArrayList<ArtworkDecodeRecord>(64)
    private val oversizedDecodes = ArrayList<ArtworkDecodeRecord>(64)
    private val decodeSizesByUrl = HashMap<String, MutableSet<String>>(128)
    private val totalDecodes = AtomicInteger(0)
    private val diskDecodes = AtomicInteger(0)
    private val memoryHits = AtomicInteger(0)

    // Runtime quality-invariant & native-subsystem trackers (always maintained cheaply)
    private val webViewLoadedEver = AtomicBoolean(false)
    private val webViewSingletonAttached = AtomicBoolean(false)
    private val activePhysicalBoxBitmaps = AtomicInteger(0)
    private val backdropScrollPauseEvents = AtomicLong(0L)
    private val fastScrollDeferredDecodes = AtomicLong(0L)
    private val bakedReliefActive = AtomicBoolean(true)
    private val centerReflectionsActive = AtomicBoolean(true)

    data class ArtworkDecodeRecord(
        val key: String,
        val sourceTag: String,
        val widthPx: Int,
        val heightPx: Int,
        val decodeMs: Long,
        val oversized: Boolean
    )

    data class DuplicateDecodeRecord(
        val key: String,
        val sizes: List<String>
    )

    data class ArtworkAuditSummary(
        val totalDecodes: Int,
        val diskDecodes: Int,
        val memoryHits: Int,
        val oversizedCount: Int,
        val duplicateKeyCount: Int,
        val topSlowDecodes: List<ArtworkDecodeRecord>,
        val topOversizedDecodes: List<ArtworkDecodeRecord>,
        val topDuplicates: List<DuplicateDecodeRecord>
    )

    data class QualityInvariantsSnapshot(
        val bakedConsole3dRelief: Boolean,
        val centerReflectionsEnabled: Boolean,
        val scaleFitSpineBounds: Boolean,
        val unifiedCoverBuckets: Boolean,
        val zeroRelayoutAppDrawer: Boolean,
        val webViewLoadedInProcess: Boolean,
        val webViewSingletonReused: Boolean,
        val activePhysicalBoxBitmaps: Int,
        val backdropScrollPauses: Long,
        val fastScrollDeferredSecondaryLoads: Long
    ) {
        fun summaryBadges(): List<String> = buildList {
            if (bakedConsole3dRelief) add("Baked 3D Relief (0 FBO)")
            if (centerReflectionsEnabled) add("Center ±2 Reflections")
            if (scaleFitSpineBounds) add("Scale.FIT Spines")
            if (unifiedCoverBuckets) add("Unified 512px Covers")
            if (zeroRelayoutAppDrawer) add("GPU Rail App Drawer")
            add(if (webViewLoadedInProcess) "WebView: Loaded (Reused)" else "WebView: 0 MB (Unloaded)")
        }
    }

    val isActive: Boolean
        get() = active.get()

    fun beginSession() {
        recompCounts.clear()
        phaseRecompSnapshot.clear()
        synchronized(decodeLock) {
            slowDecodes.clear()
            oversizedDecodes.clear()
            decodeSizesByUrl.clear()
        }
        totalDecodes.set(0)
        diskDecodes.set(0)
        memoryHits.set(0)
        backdropScrollPauseEvents.set(0L)
        fastScrollDeferredDecodes.set(0L)
        active.set(true)
    }

    fun endSession() {
        active.set(false)
    }

    fun markPhaseStart() {
        phaseRecompSnapshot.clear()
        for ((k, v) in recompCounts) {
            phaseRecompSnapshot[k] = v.get()
        }
    }

    fun collectPhaseRecompDeltas(limit: Int = 5): List<Pair<String, Long>> {
        if (recompCounts.isEmpty()) return emptyList()
        val out = ArrayList<Pair<String, Long>>(recompCounts.size)
        for ((k, v) in recompCounts) {
            val prev = phaseRecompSnapshot[k] ?: 0L
            val delta = max(0L, v.get() - prev)
            if (delta > 0L) {
                out.add(k to delta)
            }
        }
        out.sortByDescending { it.second }
        return if (out.size > limit) out.subList(0, limit) else out
    }

    fun collectSessionRecompLeaderboard(limit: Int = 8): List<Pair<String, Long>> {
        if (recompCounts.isEmpty()) return emptyList()
        return recompCounts.entries
            .map { it.key to it.value.get() }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(limit)
    }

    fun recordRecomposition(componentName: String) {
        if (!active.get()) return
        recompCounts.computeIfAbsent(componentName) { AtomicLong(0L) }.incrementAndGet()
    }

    fun recordArtworkDecode(
        key: String,
        sourceTag: String,
        widthPx: Int,
        heightPx: Int,
        decodeMs: Long,
        oversized: Boolean
    ) {
        if (!active.get()) return
        totalDecodes.incrementAndGet()
        when (sourceTag) {
            "MEM" -> memoryHits.incrementAndGet()
            "DISK", "NET" -> diskDecodes.incrementAndGet()
        }
        val cleanKey = key.substringAfterLast('/').ifBlank { key }.take(90)
        val sizeTag = "${widthPx}x${heightPx}"
        val rec = ArtworkDecodeRecord(
            key = cleanKey,
            sourceTag = sourceTag,
            widthPx = widthPx,
            heightPx = heightPx,
            decodeMs = decodeMs,
            oversized = oversized
        )
        synchronized(decodeLock) {
            if (widthPx > 0 && heightPx > 0 && decodeSizesByUrl.size < 400) {
                decodeSizesByUrl.getOrPut(cleanKey) { LinkedHashSet() }.add(sizeTag)
            }
            if (oversized && oversizedDecodes.size < 64) {
                oversizedDecodes.add(rec)
            }
            if (sourceTag != "MEM" && decodeMs >= 40L) {
                if (slowDecodes.size < 64) {
                    slowDecodes.add(rec)
                } else {
                    val minIdx = slowDecodes.indices.minByOrNull { slowDecodes[it].decodeMs } ?: -1
                    if (minIdx >= 0 && decodeMs > slowDecodes[minIdx].decodeMs) {
                        slowDecodes[minIdx] = rec
                    }
                }
            }
        }
    }

    fun collectArtworkAudit(limit: Int = 5): ArtworkAuditSummary {
        synchronized(decodeLock) {
            val topSlow = slowDecodes.sortedByDescending { it.decodeMs }.take(limit)
            val topOversized = oversizedDecodes
                .sortedByDescending { it.widthPx.toLong() * it.heightPx.toLong() }
                .take(limit)
            val duplicates = decodeSizesByUrl.entries
                .filter { it.value.size > 1 }
                .map { DuplicateDecodeRecord(it.key, it.value.toList().sorted()) }
                .sortedByDescending { it.sizes.size }
            return ArtworkAuditSummary(
                totalDecodes = totalDecodes.get(),
                diskDecodes = diskDecodes.get(),
                memoryHits = memoryHits.get(),
                oversizedCount = oversizedDecodes.size,
                duplicateKeyCount = duplicates.size,
                topSlowDecodes = topSlow,
                topOversizedDecodes = topOversized,
                topDuplicates = duplicates.take(limit)
            )
        }
    }

    fun markWebViewLoaded(reusedSingleton: Boolean = true) {
        webViewLoadedEver.set(true)
        webViewSingletonAttached.set(reusedSingleton)
    }

    fun isWebViewLoadedInProcess(): Boolean = webViewLoadedEver.get()

    fun adjustPhysicalBoxBitmaps(delta: Int) {
        activePhysicalBoxBitmaps.updateAndGet { (it + delta).coerceAtLeast(0) }
    }

    fun recordBackdropScrollPause() {
        if (active.get()) backdropScrollPauseEvents.incrementAndGet()
    }

    fun recordFastScrollDeferredDecode() {
        if (active.get()) fastScrollDeferredDecodes.incrementAndGet()
    }

    fun setBakedReliefActive(enabled: Boolean) {
        bakedReliefActive.set(enabled)
    }

    fun setCenterReflectionsActive(enabled: Boolean) {
        centerReflectionsActive.set(enabled)
    }

    fun snapshotQualityInvariants(): QualityInvariantsSnapshot = QualityInvariantsSnapshot(
        bakedConsole3dRelief = bakedReliefActive.get(),
        centerReflectionsEnabled = centerReflectionsActive.get(),
        scaleFitSpineBounds = true,
        unifiedCoverBuckets = true,
        zeroRelayoutAppDrawer = true,
        webViewLoadedInProcess = webViewLoadedEver.get(),
        webViewSingletonReused = webViewSingletonAttached.get(),
        activePhysicalBoxBitmaps = activePhysicalBoxBitmaps.get(),
        backdropScrollPauses = backdropScrollPauseEvents.get(),
        fastScrollDeferredSecondaryLoads = fastScrollDeferredDecodes.get()
    )
}
