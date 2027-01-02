package com.kvn92.arcds.core.system

import android.os.Debug
import android.system.Os
import android.system.OsConstants
import com.kvn92.arcds.data.model.CpuThreadUsage
import com.kvn92.arcds.data.model.NativeRamBreakdown
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Low-overhead Linux `/proc/self/` probes and pure-Kotlin parsers powering Layers 2 & 3
 * of the Surgical Stress Test & Pinpoint Profiler:
 * - Per-thread CPU time attribution via `/proc/self/task/<tid>/stat`
 * - Native RAM subsystem bucketization via `/proc/self/smaps` (with `Debug.MemoryInfo` fallback)
 * - Deterministic dated & timed stress test output folder naming
 */
object NativeSystemProbes {
    data class ThreadCpuSample(
        val tid: Int,
        val name: String,
        val cpuTicks: Long
    )

    private const val DEFAULT_CLOCK_TICKS_PER_SEC = 100L
    private val FOLDER_DATE_LOCK = Any()

    /**
     * Parses a single `/proc/self/task/<tid>/stat` line into `(threadName, utime + stime)` ticks.
     * Safely handles thread names containing spaces or nested parentheses via `lastIndexOf(')')`.
     */
    fun parseProcStatCpuTicks(statLine: String): Pair<String, Long>? {
        val openIdx = statLine.indexOf('(')
        val closeIdx = statLine.lastIndexOf(')')
        if (openIdx < 0 || closeIdx <= openIdx) return null
        val name = statLine.substring(openIdx + 1, closeIdx).trim().ifBlank { "thread" }
        val remainder = statLine.substring(closeIdx + 1).trim()
        if (remainder.isEmpty()) return null
        val tokens = remainder.split(' ').filter { it.isNotEmpty() }
        // Field 3 (state) is index 0; Field 14 (utime) is index 11; Field 15 (stime) is index 12.
        if (tokens.size <= 12) return null
        val utime = tokens[11].toLongOrNull() ?: return null
        val stime = tokens[12].toLongOrNull() ?: return null
        return name to (utime + stime).coerceAtLeast(0L)
    }

    /**
     * Reads current Linux kernel `USER_HZ` (`_SC_CLK_TCK`), safely falling back to 100 Hz.
     */
    fun readClockTicksPerSec(): Long = runCatching {
        val tck = Os.sysconf(OsConstants._SC_CLK_TCK)
        if (tck in 10L..10_000L) tck else DEFAULT_CLOCK_TICKS_PER_SEC
    }.getOrDefault(DEFAULT_CLOCK_TICKS_PER_SEC)

    /**
     * Snapshots CPU tick counters for every active thread in this process from `/proc/self/task`.
     * Designed to run strictly at phase boundaries (never per frame).
     */
    fun captureThreadCpuSnapshot(): Map<Int, ThreadCpuSample> = runCatching {
        val taskDir = File("/proc/self/task")
        val entries = taskDir.listFiles() ?: return@runCatching emptyMap()
        val out = HashMap<Int, ThreadCpuSample>(entries.size * 2)
        for (dir in entries) {
            val tid = dir.name.toIntOrNull() ?: continue
            val statLine = runCatching { File(dir, "stat").readText(Charsets.UTF_8) }.getOrNull() ?: continue
            val parsed = parseProcStatCpuTicks(statLine) ?: continue
            val commName = runCatching { File(dir, "comm").readText(Charsets.UTF_8).trim() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: parsed.first
            out[tid] = ThreadCpuSample(tid = tid, name = commName, cpuTicks = parsed.second)
        }
        out
    }.getOrDefault(emptyMap())

    /**
     * Computes top CPU-consuming threads between two `/proc/self/task` snapshots.
     */
    fun computeTopCpuThreads(
        before: Map<Int, ThreadCpuSample>,
        after: Map<Int, ThreadCpuSample>,
        wallMs: Long,
        clockTicksPerSec: Long = DEFAULT_CLOCK_TICKS_PER_SEC,
        limit: Int = 5
    ): List<CpuThreadUsage> {
        if (after.isEmpty() || wallMs <= 0L || clockTicksPerSec <= 0L) return emptyList()
        val out = ArrayList<CpuThreadUsage>(after.size)
        for ((tid, endSample) in after) {
            val startTicks = before[tid]?.cpuTicks ?: 0L
            val deltaTicks = (endSample.cpuTicks - startTicks).coerceAtLeast(0L)
            if (deltaTicks <= 0L) continue
            val cpuMs = (deltaTicks.toFloat() * 1000f) / clockTicksPerSec.toFloat()
            val corePct = (cpuMs / wallMs.toFloat()) * 100f
            if (corePct >= 0.5f || cpuMs >= 8f) {
                out += CpuThreadUsage(
                    tid = tid,
                    threadName = endSample.name,
                    cpuCorePercent = corePct,
                    cpuTimeMs = cpuMs
                )
            }
        }
        out.sortByDescending { it.cpuCorePercent }
        return if (out.size > limit) out.subList(0, limit) else out
    }

    /**
     * Pure-Kotlin parser that buckets `/proc/self/smaps` `Pss:` entries into human-actionable
     * Android native memory subsystems (WebView/Chromium, GPU/Gralloc, Skia/HWUI, Bitmaps, ART/DEX, SQLite).
     */
    fun parseSmapsMemoryBreakdown(
        lines: Sequence<String>,
        label: String = "",
        summaryStats: Map<String, String> = emptyMap()
    ): NativeRamBreakdown {
        var currentBucket = RamBucket.OTHER
        var webViewKb = 0L
        var gpuKb = 0L
        var skiaNativeKb = 0L
        var bitmapsKb = 0L
        var artDexKb = 0L
        var sqliteKb = 0L
        var otherKb = 0L
        var sawAnyPss = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("Pss:", ignoreCase = false)) {
                val kb = extractLeadingLong(line, 4)
                if (kb > 0L) {
                    sawAnyPss = true
                    when (currentBucket) {
                        RamBucket.WEBVIEW -> webViewKb += kb
                        RamBucket.GPU -> gpuKb += kb
                        RamBucket.SKIA_NATIVE -> skiaNativeKb += kb
                        RamBucket.BITMAPS -> bitmapsKb += kb
                        RamBucket.ART_DEX -> artDexKb += kb
                        RamBucket.SQLITE -> sqliteKb += kb
                        RamBucket.OTHER -> otherKb += kb
                    }
                }
            } else if (isSmapsHeaderLine(line)) {
                currentBucket = classifySmapsHeader(line)
            }
        }

        val summaryJavaMb = parseStatKbToMb(summaryStats["summary.java-heap"])
        val summaryNativeMb = parseStatKbToMb(summaryStats["summary.native-heap"])
        val summaryGraphicsMb = parseStatKbToMb(summaryStats["summary.graphics"])
        val summaryCodeMb = parseStatKbToMb(summaryStats["summary.code"])
        val summaryPrivateOtherMb = parseStatKbToMb(summaryStats["summary.private-other"])

        if (!sawAnyPss) {
            val fallbackTotal = summaryJavaMb + summaryNativeMb + summaryGraphicsMb + summaryCodeMb + summaryPrivateOtherMb
            return NativeRamBreakdown(
                label = label,
                totalPssMb = fallbackTotal,
                webViewChromiumMb = 0f,
                gpuGrallocKgslMb = summaryGraphicsMb,
                skiaHwuiNativeHeapMb = summaryNativeMb,
                bitmapsAshmemMb = summaryJavaMb,
                artDexCodeMb = summaryCodeMb,
                sqliteRoomMb = 0f,
                otherMb = summaryPrivateOtherMb,
                summaryJavaHeapMb = summaryJavaMb,
                summaryNativeHeapMb = summaryNativeMb,
                summaryGraphicsMb = summaryGraphicsMb,
                summaryCodeMb = summaryCodeMb,
                summaryPrivateOtherMb = summaryPrivateOtherMb,
                parsedFromSmaps = false
            )
        }

        val totalKb = webViewKb + gpuKb + skiaNativeKb + bitmapsKb + artDexKb + sqliteKb + otherKb
        return NativeRamBreakdown(
            label = label,
            totalPssMb = totalKb / 1024f,
            webViewChromiumMb = webViewKb / 1024f,
            gpuGrallocKgslMb = gpuKb / 1024f,
            skiaHwuiNativeHeapMb = skiaNativeKb / 1024f,
            bitmapsAshmemMb = bitmapsKb / 1024f,
            artDexCodeMb = artDexKb / 1024f,
            sqliteRoomMb = sqliteKb / 1024f,
            otherMb = otherKb / 1024f,
            summaryJavaHeapMb = summaryJavaMb,
            summaryNativeHeapMb = summaryNativeMb,
            summaryGraphicsMb = summaryGraphicsMb,
            summaryCodeMb = summaryCodeMb,
            summaryPrivateOtherMb = summaryPrivateOtherMb,
            parsedFromSmaps = true
        )
    }

    /**
     * Captures a live Native RAM subsystem breakdown using `/proc/self/smaps` paired with
     * `Debug.MemoryInfo.getMemoryStats()`. Intended to run only 3 times per stress test
     * (Preflight, Peak, Post-GC) so it adds zero overhead during timed UI frames.
     */
    fun captureNativeRamBreakdown(label: String): NativeRamBreakdown {
        val memInfo = Debug.MemoryInfo()
        val stats: Map<String, String> = runCatching {
            Debug.getMemoryInfo(memInfo)
            memInfo.memoryStats
        }.getOrDefault(emptyMap())

        val smapsFile = File("/proc/self/smaps")
        val parsed = runCatching {
            if (!smapsFile.exists() || !smapsFile.canRead()) return@runCatching null
            smapsFile.bufferedReader(Charsets.UTF_8).use { reader ->
                parseSmapsMemoryBreakdown(
                    lines = reader.lineSequence(),
                    label = label,
                    summaryStats = stats
                )
            }
        }.getOrNull()

        if (parsed != null && parsed.totalPssMb > 0.1f) {
            return parsed
        }
        val totalPssMb = (memInfo.totalPss.coerceAtLeast(0)) / 1024f
        val fallback = parseSmapsMemoryBreakdown(emptySequence(), label = label, summaryStats = stats)
        return if (totalPssMb > fallback.totalPssMb) {
            fallback.copy(totalPssMb = totalPssMb)
        } else {
            fallback
        }
    }

    /**
     * Formats a dated & timed run directory name placed inside `/ArcDS/logs/`:
     * - Full suite: `stress_test_2027-01-01_18-26-40`
     * - Targeted probe: `stress_test_2027-01-01_18-26-40_carousel`
     */
    fun formatDatedStressFolderName(
        epochMs: Long,
        targetSlug: String? = null,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val stamp = synchronized(FOLDER_DATE_LOCK) {
            SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).apply {
                this.timeZone = timeZone
            }.format(Date(epochMs))
        }
        val cleanSlug = targetSlug
            ?.trim()
            ?.lowercase(Locale.US)
            ?.replace(Regex("[^a-z0-9_-]"), "")
            ?.takeIf { it.isNotEmpty() && it != "full" }
        return if (cleanSlug != null) {
            "stress_test_${stamp}_$cleanSlug"
        } else {
            "stress_test_$stamp"
        }
    }

    private enum class RamBucket {
        WEBVIEW,
        GPU,
        SKIA_NATIVE,
        BITMAPS,
        ART_DEX,
        SQLITE,
        OTHER
    }

    private fun isSmapsHeaderLine(line: String): Boolean {
        val dashIdx = line.indexOf('-')
        if (dashIdx !in 4..16) return false
        val spaceIdx = line.indexOf(' ', startIndex = dashIdx + 1)
        if (spaceIdx <= dashIdx + 4) return false
        return line.substring(0, dashIdx).all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    private fun classifySmapsHeader(headerLine: String): RamBucket {
        // Mapping path starts after the 5th whitespace-delimited column (addr, perms, offset, dev, inode)
        var col = 0
        var i = 0
        val n = headerLine.length
        while (i < n && col < 5) {
            while (i < n && headerLine[i] != ' ') i++
            while (i < n && headerLine[i] == ' ') i++
            col++
        }
        val path = if (i < n) headerLine.substring(i).trim().lowercase(Locale.US) else ""
        if (path.isEmpty()) return RamBucket.OTHER
        return when {
            path.contains("monochrome") ||
                path.contains("webview") ||
                path.contains("trichrome") ||
                path.contains("chromium") ||
                path.contains("libv8") ||
                path.contains("v8_") ||
                path.contains("blink") -> RamBucket.WEBVIEW

            path.contains("kgsl") ||
                path.contains("dmabuf") ||
                path.contains("gralloc") ||
                path.contains("mali") ||
                path.contains("adreno") ||
                path.contains("/dev/dri") ||
                path.contains("vulkan") ||
                path.contains("ion") ||
                path.contains("gfx") ||
                path.contains("gpu") -> RamBucket.GPU

            path.contains("scudo") ||
                path.contains("libc_malloc") ||
                path.contains("jemalloc") ||
                path.contains("[heap]") ||
                path.contains("hwui") ||
                path.contains("skia") -> RamBucket.SKIA_NATIVE

            path.contains("ashmem") ||
                path.contains("bitmap") ||
                path.contains("dalvik-large object") ||
                path.contains("dalvik-non moving") ||
                path.contains("dalvik-main space") -> RamBucket.BITMAPS

            path.contains(".db") ||
                path.contains("sqlite") -> RamBucket.SQLITE

            path.contains(".oat") ||
                path.contains(".vdex") ||
                path.contains(".odex") ||
                path.contains(".dex") ||
                path.contains(".art") ||
                path.contains(".apk") ||
                path.contains(".so") ||
                path.contains("dalvik-jit") -> RamBucket.ART_DEX

            else -> RamBucket.OTHER
        }
    }

    private fun extractLeadingLong(line: String, startOffset: Int): Long {
        var i = startOffset
        val n = line.length
        while (i < n && (line[i] == ' ' || line[i] == '\t')) i++
        var value = 0L
        var found = false
        while (i < n && line[i] in '0'..'9') {
            value = value * 10L + (line[i] - '0')
            found = true
            i++
        }
        return if (found) value else 0L
    }

    private fun parseStatKbToMb(raw: String?): Float =
        (raw?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L) / 1024f
}
