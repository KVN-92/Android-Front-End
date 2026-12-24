package com.kvn92.androidfrontend.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.kvn92.androidfrontend.data.model.UiSoundPack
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

    fun generateFocusTick(
        pitchMultiplier: Float = 1.0f,
        pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE
    ): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthTick(pitchMultiplier, baseHz = 520.0, dropHz = 180.0, overHz = 1080.0, durationMs = 16, gain = 0.28, decayRate = 4.8)
            UiSoundPack.GLASS_CHIME -> synthTick(pitchMultiplier, baseHz = 880.0, dropHz = 40.0, overHz = 1760.0, durationMs = 26, gain = 0.22, decayRate = 3.2)
            UiSoundPack.RETRO_CLICK -> synthRetroTick(pitchMultiplier)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateConfirmChime(pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthTwoNote(523.25, 783.99, durationMs = 75, gain = 0.30)
            UiSoundPack.GLASS_CHIME -> synthTwoNote(659.25, 987.77, durationMs = 95, gain = 0.24)
            UiSoundPack.RETRO_CLICK -> synthTwoNote(440.0, 880.0, durationMs = 60, gain = 0.26, retroHarmonic = true)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateBackChime(pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthTwoNote(587.33, 440.0, durationMs = 65, gain = 0.24)
            UiSoundPack.GLASS_CHIME -> synthTwoNote(783.99, 523.25, durationMs = 82, gain = 0.20)
            UiSoundPack.RETRO_CLICK -> synthTwoNote(587.33, 293.66, durationMs = 55, gain = 0.23, retroHarmonic = true)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateBladeSwoosh(
        rising: Boolean,
        pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE
    ): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        val durationMs = if (pack == UiSoundPack.GLASS_CHIME) 90 else 70
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        var lcg = if (rising) 1337L else 7331L
        val low = when (pack) {
            UiSoundPack.GLASS_CHIME -> 420.0
            UiSoundPack.RETRO_CLICK -> 240.0
            else -> 320.0
        }
        val span = if (pack == UiSoundPack.RETRO_CLICK) 560.0 else 440.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val sweep = if (rising) low + span * t else (low + span) - span * t
            phase += 2.0 * PI * sweep / SAMPLE_RATE
            lcg = (lcg * 6364136223846793005L + 1442695040888963407L)
            val noise = ((lcg ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) - 1.0
            val arch = sin(PI * t)
            raw[i] = when (pack) {
                UiSoundPack.GLASS_CHIME -> (0.68 * sin(phase) + 0.08 * noise) * arch
                UiSoundPack.RETRO_CLICK -> (0.50 * sin(phase) + 0.20 * sin(phase * 3.0) + 0.14 * noise) * arch
                else -> (0.58 * sin(phase) + 0.18 * noise) * arch
            }
        }
        return finishWaveform(raw, gain = 0.20, edgeSamples = 96)
    }

    private fun synthTick(
        pitchMultiplier: Float,
        baseHz: Double,
        dropHz: Double,
        overHz: Double,
        durationMs: Int,
        gain: Double,
        decayRate: Double
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        var overtonePhase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val bodyFreq = (baseHz - dropHz * t) * pitchMultiplier
            val overtoneFreq = overHz * pitchMultiplier
            phase += 2.0 * PI * bodyFreq / SAMPLE_RATE
            overtonePhase += 2.0 * PI * overtoneFreq / SAMPLE_RATE
            val decay = exp(-t * decayRate)
            raw[i] = (0.72 * sin(phase) + 0.22 * sin(overtonePhase)) * decay
        }
        return finishWaveform(raw, gain = gain, edgeSamples = 36)
    }

    private fun synthRetroTick(pitchMultiplier: Float): ShortArray {
        val durationMs = 14
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val freq = (940.0 - 300.0 * t) * pitchMultiplier
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val body = sin(phase) + 0.32 * sin(phase * 3.0)
            raw[i] = body * exp(-t * 6.0)
        }
        return finishWaveform(raw, gain = 0.24, edgeSamples = 20)
    }

    private fun synthTwoNote(
        hz1: Double,
        hz2: Double,
        durationMs: Int,
        gain: Double,
        retroHarmonic: Boolean = false
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val split = (sampleCount * 0.44).toInt()
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            if (i < split) {
                p1 += 2.0 * PI * hz1 / SAMPLE_RATE
                val localT = i.toDouble() / split.coerceAtLeast(1)
                val h = if (retroHarmonic) 0.26 * sin(p1 * 3.0) else 0.16 * sin(p1 * 2.0)
                raw[i] = (0.75 * sin(p1) + h) * exp(-localT * 2.2)
            } else {
                p2 += 2.0 * PI * hz2 / SAMPLE_RATE
                val localT = (i - split).toDouble() / (sampleCount - split).coerceAtLeast(1)
                val h = if (retroHarmonic) 0.24 * sin(p2 * 3.0) else 0.14 * sin(p2 * 2.0)
                raw[i] = (0.78 * sin(p2) + h) * exp(-localT * 2.8)
            }
            raw[i] *= (1.0 - 0.15 * t)
        }
        return finishWaveform(raw, gain = gain, edgeSamples = 60)
    }

    private fun finishWaveform(
        samples: DoubleArray,
        gain: Double,
        edgeSamples: Int
    ): ShortArray {
        val out = ShortArray(samples.size)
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
 * Non-blocking static-AudioTrack player supporting Pass 4B selectable sound packs
 * and an independent SFX volume multiplier.
 */
class ConsoleUiSoundPlayer {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var activePack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE

    @Volatile
    private var sfxVolume: Float = 0.80f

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
            prepareTracks(activePack)
            for (cue in cueChannel) {
                if (released || !enabled || activePack == UiSoundPack.MUTED || sfxVolume <= 0.01f) continue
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

    fun configure(pack: UiSoundPack, volume: Float, systemVolumeStep: Int) {
        val clampedVol = volume.coerceIn(0f, 1f)
        this.sfxVolume = clampedVol
        this.enabled = systemVolumeStep > 0 && pack != UiSoundPack.MUTED && clampedVol > 0.01f
        if (pack != activePack && !released) {
            activePack = pack
            scope.launch {
                releaseTracksOnly()
                prepareTracks(pack)
            }
        } else {
            applyTrackVolumes(clampedVol)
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
        releaseTracksOnly()
        scope.cancel()
    }

    private fun releaseTracksOnly() {
        val tracksToClose = tickTracks + listOfNotNull(confirmTrack, backTrack, swooshUpTrack, swooshDownTrack)
        tickTracks = emptyList()
        confirmTrack = null
        backTrack = null
        swooshUpTrack = null
        swooshDownTrack = null
        tracksToClose.forEach { track ->
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun applyTrackVolumes(vol: Float) {
        (tickTracks + listOfNotNull(confirmTrack, backTrack, swooshUpTrack, swooshDownTrack)).forEach { track ->
            runCatching { track.setVolume(vol) }
        }
    }

    private fun prepareTracks(pack: UiSoundPack) {
        if (pack == UiSoundPack.MUTED) return
        tickTracks = listOf(0.97f, 1.00f, 1.035f).mapNotNull { pitch ->
            createStaticTrack(ConsoleWaveforms.generateFocusTick(pitch, pack))
        }
        confirmTrack = createStaticTrack(ConsoleWaveforms.generateConfirmChime(pack))
        backTrack = createStaticTrack(ConsoleWaveforms.generateBackChime(pack))
        swooshUpTrack = createStaticTrack(ConsoleWaveforms.generateBladeSwoosh(rising = true, pack = pack))
        swooshDownTrack = createStaticTrack(ConsoleWaveforms.generateBladeSwoosh(rising = false, pack = pack))
    }

    private fun createStaticTrack(samples: ShortArray): AudioTrack? = runCatching {
        if (samples.isEmpty()) return@runCatching null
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
                track.setVolume(sfxVolume)
            }
    }.getOrNull()

    private fun playStatic(track: AudioTrack) {
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.setVolume(sfxVolume)
            track.play()
        }
    }

    companion object {
        private const val TICK_MIN_INTERVAL_MS = 38L
    }
}
