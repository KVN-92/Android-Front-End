package com.kvn92.androidfrontend.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin procedural waveform synthesizer for warm, non-fatiguing console UI foley
 * (zero Android imports for JVM unit testing).
 */
object ConsoleWaveforms {
    const val SAMPLE_RATE = 24_000

    fun generateFocusTick(pitchMultiplier: Float = 1.0f): ShortArray {
        val durationMs = 16
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        var overtonePhase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val bodyFreq = (520.0 - 180.0 * t) * pitchMultiplier
            val overtoneFreq = 1080.0 * pitchMultiplier
            phase += 2.0 * PI * bodyFreq / SAMPLE_RATE
            overtonePhase += 2.0 * PI * overtoneFreq / SAMPLE_RATE
            val decay = exp(-t * 4.8)
            raw[i] = (0.72 * sin(phase) + 0.22 * sin(overtonePhase)) * decay
        }
        return finishWaveform(raw, gain = 0.28, edgeSamples = 36)
    }

    fun generateConfirmChime(): ShortArray {
        val durationMs = 75
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val split = (sampleCount * 0.42).toInt()
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            if (i < split) {
                p1 += 2.0 * PI * 523.25 / SAMPLE_RATE
                val localT = i.toDouble() / split.coerceAtLeast(1)
                raw[i] = (0.75 * sin(p1) + 0.16 * sin(p1 * 2.0)) * exp(-localT * 2.2)
            } else {
                p2 += 2.0 * PI * 783.99 / SAMPLE_RATE
                val localT = (i - split).toDouble() / (sampleCount - split).coerceAtLeast(1)
                raw[i] = (0.78 * sin(p2) + 0.14 * sin(p2 * 2.0)) * exp(-localT * 2.8)
            }
            raw[i] *= (1.0 - 0.15 * t)
        }
        return finishWaveform(raw, gain = 0.30, edgeSamples = 60)
    }

    fun generateBackChime(): ShortArray {
        val durationMs = 65
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val split = (sampleCount * 0.45).toInt()
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until sampleCount) {
            if (i < split) {
                p1 += 2.0 * PI * 587.33 / SAMPLE_RATE
                val localT = i.toDouble() / split.coerceAtLeast(1)
                raw[i] = 0.72 * sin(p1) * exp(-localT * 2.5)
            } else {
                p2 += 2.0 * PI * 440.0 / SAMPLE_RATE
                val localT = (i - split).toDouble() / (sampleCount - split).coerceAtLeast(1)
                raw[i] = 0.74 * sin(p2) * exp(-localT * 3.1)
            }
        }
        return finishWaveform(raw, gain = 0.24, edgeSamples = 60)
    }

    fun generateBladeSwoosh(rising: Boolean): ShortArray {
        val durationMs = 70
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        var lcg = if (rising) 1337L else 7331L
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val sweep = if (rising) 320.0 + 440.0 * t else 760.0 - 440.0 * t
            phase += 2.0 * PI * sweep / SAMPLE_RATE
            lcg = (lcg * 6364136223846793005L + 1442695040888963407L)
            val noise = ((lcg ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) - 1.0
            val arch = sin(PI * t)
            raw[i] = (0.58 * sin(phase) + 0.18 * noise) * arch
        }
        return finishWaveform(raw, gain = 0.20, edgeSamples = 96)
    }

    private fun finishWaveform(
        samples: DoubleArray,
        gain: Double,
        edgeSamples: Int
    ): ShortArray {
        val out = ShortArray(samples.size)
        // Warm one-pole low-pass filter (~1,800 Hz cutoff) rolling off piercing highs.
        val rc = 1.0 / (2.0 * PI * 1800.0)
        val dt = 1.0 / SAMPLE_RATE
        val alpha = dt / (rc + dt)
        var prev = 0.0
        val safeEdge = edgeSamples.coerceAtMost(samples.size / 2)

        for (i in samples.indices) {
            val filtered = prev + alpha * (samples[i] - prev)
            prev = filtered

            var env = 1.0
            if (safeEdge > 0 && i < safeEdge) {
                env = 0.5 * (1.0 - kotlin.math.cos(PI * i / safeEdge))
            } else if (safeEdge > 0 && i >= samples.size - safeEdge) {
                val rem = samples.size - 1 - i
                env = 0.5 * (1.0 - kotlin.math.cos(PI * rem / safeEdge))
            }

            val scaled = (filtered * env * gain * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }
}

sealed interface ConsoleCue {
    data object Tick : ConsoleCue
    data object Confirm : ConsoleCue
    data object Back : ConsoleCue
    data class Swoosh(val rising: Boolean) : ConsoleCue
}

/**
 * Non-blocking static-AudioTrack player for Pass 3 console UI cues.
 * Respects `enabled` (auto-muted when device media volume is 0) and rate-limits
 * rapid focus ticks (`>= 38ms`) to avoid stutter during hold-scrolling.
 */
class ConsoleUiSoundPlayer {
    @Volatile
    var enabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cueChannel = Channel<ConsoleCue>(capacity = 16)

    @Volatile
    private var released = false
    private var tickTracks: List<AudioTrack> = emptyList()
    private var confirmTrack: AudioTrack? = null
    private var backTrack: AudioTrack? = null
    private var swooshUpTrack: AudioTrack? = null
    private var swooshDownTrack: AudioTrack? = null
    private var tickVariantIndex = 0
    private var lastTickTimeMs = 0L

    init {
        scope.launch {
            prepareTracks()
            for (cue in cueChannel) {
                if (released || !enabled) continue
                when (cue) {
                    ConsoleCue.Tick -> {
                        val now = System.currentTimeMillis()
                        if (now - lastTickTimeMs < TICK_MIN_INTERVAL_MS) continue
                        lastTickTimeMs = now
                        if (tickTracks.isNotEmpty()) {
                            val track = tickTracks[tickVariantIndex % tickTracks.size]
                            tickVariantIndex++
                            playStatic(track)
                        }
                    }
                    ConsoleCue.Confirm -> confirmTrack?.let(::playStatic)
                    ConsoleCue.Back -> backTrack?.let(::playStatic)
                    is ConsoleCue.Swoosh -> {
                        (if (cue.rising) swooshUpTrack else swooshDownTrack)?.let(::playStatic)
                    }
                }
            }
        }
    }

    fun playTick() {
        if (enabled && !released) cueChannel.trySend(ConsoleCue.Tick)
    }

    fun playConfirm() {
        if (enabled && !released) cueChannel.trySend(ConsoleCue.Confirm)
    }

    fun playBack() {
        if (enabled && !released) cueChannel.trySend(ConsoleCue.Back)
    }

    fun playSwoosh(rising: Boolean) {
        if (enabled && !released) cueChannel.trySend(ConsoleCue.Swoosh(rising))
    }

    fun release() {
        if (released) return
        released = true
        cueChannel.close()
        val tracksToClose = tickTracks + listOfNotNull(confirmTrack, backTrack, swooshUpTrack, swooshDownTrack)
        tickTracks = emptyList()
        confirmTrack = null
        backTrack = null
        swooshUpTrack = null
        swooshDownTrack = null
        scope.cancel()
        tracksToClose.forEach { track ->
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun prepareTracks() {
        tickTracks = listOf(0.97f, 1.00f, 1.035f).mapNotNull { pitch ->
            createStaticTrack(ConsoleWaveforms.generateFocusTick(pitch))
        }
        confirmTrack = createStaticTrack(ConsoleWaveforms.generateConfirmChime())
        backTrack = createStaticTrack(ConsoleWaveforms.generateBackChime())
        swooshUpTrack = createStaticTrack(ConsoleWaveforms.generateBladeSwoosh(rising = true))
        swooshDownTrack = createStaticTrack(ConsoleWaveforms.generateBladeSwoosh(rising = false))
    }

    private fun createStaticTrack(samples: ShortArray): AudioTrack? = runCatching {
        val byteSize = samples.size * 2
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(ConsoleWaveforms.SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(byteSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .also { track ->
                track.write(samples, 0, samples.size)
            }
    }.getOrNull()

    private fun playStatic(track: AudioTrack) {
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        }
    }

    companion object {
        private const val TICK_MIN_INTERVAL_MS = 38L
    }
}
