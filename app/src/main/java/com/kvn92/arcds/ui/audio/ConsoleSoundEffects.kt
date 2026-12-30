package com.kvn92.arcds.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.kvn92.arcds.data.model.UiSoundPack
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
            UiSoundPack.SWITCH_SNAP -> synthTick(pitchMultiplier, baseHz = 690.0, dropHz = 360.0, overHz = 1950.0, durationMs = 12, gain = 0.30, decayRate = 6.2)
            UiSoundPack.XMB_CRYSTAL -> synthTick(pitchMultiplier, baseHz = 1174.66, dropHz = 30.0, overHz = 2349.32, durationMs = 30, gain = 0.19, decayRate = 3.0)
            UiSoundPack.DREAM_CHIME -> synthTick(pitchMultiplier, baseHz = 440.0, dropHz = 60.0, overHz = 1320.0, durationMs = 28, gain = 0.24, decayRate = 3.5)
            UiSoundPack.ARCADE_CHIP -> synthRetroTick(pitchMultiplier * 1.28f)
            UiSoundPack.MECHANICAL_SWITCH -> synthTick(pitchMultiplier, baseHz = 310.0, dropHz = 140.0, overHz = 1480.0, durationMs = 14, gain = 0.32, decayRate = 5.8)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateConfirmChime(pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthTwoNote(523.25, 783.99, durationMs = 75, gain = 0.30)
            UiSoundPack.GLASS_CHIME -> synthTwoNote(659.25, 987.77, durationMs = 95, gain = 0.24)
            UiSoundPack.RETRO_CLICK -> synthTwoNote(440.0, 880.0, durationMs = 60, gain = 0.26, retroHarmonic = true)
            UiSoundPack.SWITCH_SNAP -> synthTwoNote(587.33, 880.00, durationMs = 52, gain = 0.30)
            UiSoundPack.XMB_CRYSTAL -> synthChord(doubleArrayOf(659.25, 987.77, 1318.51, 1479.98), doubleArrayOf(0.34, 0.26, 0.22, 0.16), 130, 0.24, 3.0, false)
            UiSoundPack.DREAM_CHIME -> synthTwoNote(392.00, 587.33, durationMs = 105, gain = 0.28)
            UiSoundPack.ARCADE_CHIP -> synthArpChord(doubleArrayOf(523.25, 659.25, 1046.50), durationMs = 95, gain = 0.24)
            UiSoundPack.MECHANICAL_SWITCH -> synthTick(1.12f, baseHz = 380.0, dropHz = 180.0, overHz = 1720.0, durationMs = 20, gain = 0.34, decayRate = 4.6)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateBackChime(pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthTwoNote(587.33, 440.0, durationMs = 65, gain = 0.24)
            UiSoundPack.GLASS_CHIME -> synthTwoNote(783.99, 523.25, durationMs = 82, gain = 0.20)
            UiSoundPack.RETRO_CLICK -> synthTwoNote(587.33, 293.66, durationMs = 55, gain = 0.23, retroHarmonic = true)
            UiSoundPack.SWITCH_SNAP -> synthTwoNote(659.25, 440.00, durationMs = 46, gain = 0.25)
            UiSoundPack.XMB_CRYSTAL -> synthTwoNote(987.77, 659.25, durationMs = 92, gain = 0.21)
            UiSoundPack.DREAM_CHIME -> synthTwoNote(523.25, 349.23, durationMs = 96, gain = 0.24)
            UiSoundPack.ARCADE_CHIP -> synthTwoNote(783.99, 392.00, durationMs = 58, gain = 0.22, retroHarmonic = true)
            UiSoundPack.MECHANICAL_SWITCH -> synthTick(0.82f, baseHz = 270.0, dropHz = 120.0, overHz = 1120.0, durationMs = 18, gain = 0.28, decayRate = 5.2)
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    fun generateBladeSwoosh(
        rising: Boolean,
        pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE
    ): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        val durationMs = when (pack) {
            UiSoundPack.GLASS_CHIME, UiSoundPack.XMB_CRYSTAL, UiSoundPack.DREAM_CHIME -> 96
            UiSoundPack.SWITCH_SNAP, UiSoundPack.MECHANICAL_SWITCH -> 56
            UiSoundPack.ARCADE_CHIP -> 62
            else -> 70
        }
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        var phase = 0.0
        var lcg = if (rising) 1337L else 7331L
        val low = when (pack) {
            UiSoundPack.GLASS_CHIME, UiSoundPack.XMB_CRYSTAL -> 460.0
            UiSoundPack.DREAM_CHIME -> 300.0
            UiSoundPack.RETRO_CLICK -> 240.0
            UiSoundPack.ARCADE_CHIP -> 340.0
            UiSoundPack.MECHANICAL_SWITCH -> 190.0
            else -> 320.0
        }
        val span = when (pack) {
            UiSoundPack.RETRO_CLICK -> 560.0
            UiSoundPack.ARCADE_CHIP -> 720.0
            UiSoundPack.XMB_CRYSTAL -> 620.0
            else -> 440.0
        }
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val sweep = if (rising) low + span * t else (low + span) - span * t
            phase += 2.0 * PI * sweep / SAMPLE_RATE
            lcg = (lcg * 6364136223846793005L + 1442695040888963407L)
            val noise = ((lcg ushr 33).toDouble() / Int.MAX_VALUE.toDouble()) - 1.0
            val arch = sin(PI * t)
            raw[i] = when (pack) {
                UiSoundPack.GLASS_CHIME, UiSoundPack.XMB_CRYSTAL -> (0.68 * sin(phase) + 0.08 * noise) * arch
                UiSoundPack.RETRO_CLICK -> (0.50 * sin(phase) + 0.20 * sin(phase * 3.0) + 0.14 * noise) * arch
                UiSoundPack.ARCADE_CHIP -> (0.48 * sin(phase) + 0.24 * sin(phase * 3.0) + 0.12 * sin(phase * 5.0) + 0.10 * noise) * arch
                UiSoundPack.MECHANICAL_SWITCH -> (0.44 * sin(phase) + 0.30 * noise) * arch
                else -> (0.58 * sin(phase) + 0.18 * noise) * arch
            }
        }
        return finishWaveform(raw, gain = 0.20, edgeSamples = 96)
    }

    fun generateLaunchIgnitionChord(pack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE): ShortArray {
        if (pack == UiSoundPack.MUTED) return ShortArray(0)
        return when (pack) {
            UiSoundPack.OBSIDIAN_TACTILE -> synthChord(
                freqs = doubleArrayOf(261.63, 392.00, 523.25, 659.25),
                amps = doubleArrayOf(0.36, 0.28, 0.24, 0.14),
                durationMs = 230,
                gain = 0.30,
                decayRate = 2.8,
                retroHarmonic = false
            )
            UiSoundPack.GLASS_CHIME -> synthChord(
                freqs = doubleArrayOf(293.66, 440.00, 587.33, 739.99),
                amps = doubleArrayOf(0.32, 0.28, 0.26, 0.16),
                durationMs = 250,
                gain = 0.26,
                decayRate = 2.5,
                retroHarmonic = false
            )
            UiSoundPack.RETRO_CLICK -> synthArpChord(
                freqs = doubleArrayOf(261.63, 392.00, 523.25),
                durationMs = 210,
                gain = 0.26
            )
            UiSoundPack.SWITCH_SNAP -> synthChord(
                freqs = doubleArrayOf(349.23, 523.25, 698.46, 880.00),
                amps = doubleArrayOf(0.32, 0.28, 0.22, 0.14),
                durationMs = 190,
                gain = 0.28,
                decayRate = 3.2,
                retroHarmonic = false
            )
            UiSoundPack.XMB_CRYSTAL -> synthArpChord(
                freqs = doubleArrayOf(392.00, 493.88, 587.33, 783.99),
                durationMs = 280,
                gain = 0.24
            )
            UiSoundPack.DREAM_CHIME -> synthChord(
                freqs = doubleArrayOf(220.00, 329.63, 440.00, 554.37, 659.25),
                amps = doubleArrayOf(0.28, 0.24, 0.22, 0.16, 0.14),
                durationMs = 290,
                gain = 0.27,
                decayRate = 2.3,
                retroHarmonic = false
            )
            UiSoundPack.ARCADE_CHIP -> synthArpChord(
                freqs = doubleArrayOf(329.63, 440.00, 523.25, 659.25),
                durationMs = 200,
                gain = 0.25
            )
            UiSoundPack.MECHANICAL_SWITCH -> synthChord(
                freqs = doubleArrayOf(246.94, 369.99, 493.88),
                amps = doubleArrayOf(0.38, 0.30, 0.22),
                durationMs = 175,
                gain = 0.30,
                decayRate = 3.8,
                retroHarmonic = false
            )
            UiSoundPack.MUTED -> ShortArray(0)
        }
    }

    private fun synthChord(
        freqs: DoubleArray,
        amps: DoubleArray,
        durationMs: Int,
        gain: Double,
        decayRate: Double,
        retroHarmonic: Boolean
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            val attack = (t / 0.10).coerceAtMost(1.0)
            val env = attack * exp(-t * decayRate)
            var sum = 0.0
            for (v in freqs.indices) {
                phases[v] += 2.0 * PI * freqs[v] / SAMPLE_RATE
                val s = sin(phases[v])
                val over = if (retroHarmonic) 0.18 * sin(phases[v] * 3.0) else 0.08 * sin(phases[v] * 2.0)
                sum += (s + over) * amps[v]
            }
            raw[i] = sum * env
        }
        return finishWaveform(raw, gain = gain, edgeSamples = 140)
    }

    private fun synthArpChord(
        freqs: DoubleArray,
        durationMs: Int,
        gain: Double
    ): ShortArray {
        val sampleCount = (SAMPLE_RATE * durationMs) / 1000
        val raw = DoubleArray(sampleCount)
        val phases = DoubleArray(freqs.size)
        for (i in 0 until sampleCount) {
            val t = i.toDouble() / sampleCount
            var sum = 0.0
            for (v in freqs.indices) {
                val start = v * 0.14
                if (t < start) continue
                val localT = ((t - start) / (1.0 - start)).coerceIn(0.0, 1.0)
                phases[v] += 2.0 * PI * freqs[v] / SAMPLE_RATE
                val env = (localT / 0.08).coerceAtMost(1.0) * exp(-localT * 3.0)
                sum += (0.72 * sin(phases[v]) + 0.24 * sin(phases[v] * 3.0)) * env * 0.36
            }
            raw[i] = sum
        }
        return finishWaveform(raw, gain = gain, edgeSamples = 100)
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
    data object LaunchIgnition : ConsoleCue
    data class Configure(val pack: UiSoundPack, val volume: Float, val enabled: Boolean) : ConsoleCue
}

/**
 * Non-blocking static-AudioTrack player supporting Pass 4B selectable sound packs,
 * polyphonic 2-voice round-robin pools, launch ignition chord, and independent SFX volume.
 */
class ConsoleUiSoundPlayer {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var activePack: UiSoundPack = UiSoundPack.OBSIDIAN_TACTILE

    @Volatile
    private var sfxVolume: Float = 0.80f

    private var lastConfiguredPack: UiSoundPack? = null
    private var lastConfiguredVolume: Float = -1f
    private var lastConfiguredEnabled: Boolean? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cueChannel = Channel<ConsoleCue>(capacity = 32)

    @Volatile
    private var released = false
    private var tickTracks: List<AudioTrack> = emptyList()
    private var confirmTracks: List<AudioTrack> = emptyList()
    private var backTracks: List<AudioTrack> = emptyList()
    private var swooshUpTracks: List<AudioTrack> = emptyList()
    private var swooshDownTracks: List<AudioTrack> = emptyList()
    private var launchIgnitionTrack: AudioTrack? = null
    private var tickVariantIndex = 0
    private var confirmVoiceIndex = 0
    private var backVoiceIndex = 0
    private var swooshUpVoiceIndex = 0
    private var swooshDownVoiceIndex = 0
    private var lastTickTimeMs = 0L

    init {
        scope.launch {
            try {
                prepareTracks(activePack)
                for (cue in cueChannel) {
                    if (released) break
                    if (cue is ConsoleCue.Configure) {
                        val packChanged = cue.pack != activePack
                        activePack = cue.pack
                        sfxVolume = cue.volume
                        enabled = cue.enabled
                        if (packChanged) {
                            releaseTracksOnly()
                            prepareTracks(cue.pack)
                        } else {
                            applyTrackVolumes(cue.volume)
                        }
                        continue
                    }
                    if (!enabled || activePack == UiSoundPack.MUTED || sfxVolume <= 0.01f) continue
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
                        ConsoleCue.Confirm -> {
                            if (confirmTracks.isNotEmpty()) {
                                playStatic(confirmTracks[confirmVoiceIndex % confirmTracks.size])
                                confirmVoiceIndex++
                            }
                        }
                        ConsoleCue.Back -> {
                            if (backTracks.isNotEmpty()) {
                                playStatic(backTracks[backVoiceIndex % backTracks.size])
                                backVoiceIndex++
                            }
                        }
                        is ConsoleCue.Swoosh -> {
                            val pool = if (cue.rising) swooshUpTracks else swooshDownTracks
                            if (pool.isNotEmpty()) {
                                val idx = if (cue.rising) swooshUpVoiceIndex++ else swooshDownVoiceIndex++
                                playStatic(pool[idx % pool.size])
                            }
                        }
                        ConsoleCue.LaunchIgnition -> launchIgnitionTrack?.let(::playStatic)
                        is ConsoleCue.Configure -> Unit
                    }
                }
            } finally {
                releaseTracksOnly()
                scope.cancel()
            }
        }
    }

    fun configure(pack: UiSoundPack, volume: Float, systemVolumeStep: Int) {
        if (released) return
        val clampedVol = volume.coerceIn(0f, 1f)
        val newEnabled = systemVolumeStep > 0 && pack != UiSoundPack.MUTED && clampedVol > 0.01f
        if (pack == lastConfiguredPack &&
            clampedVol == lastConfiguredVolume &&
            newEnabled == lastConfiguredEnabled
        ) {
            return
        }
        lastConfiguredPack = pack
        lastConfiguredVolume = clampedVol
        lastConfiguredEnabled = newEnabled
        this.sfxVolume = clampedVol
        this.enabled = newEnabled
        cueChannel.trySend(ConsoleCue.Configure(pack, clampedVol, newEnabled))
    }

    fun playTick() {
        if (enabled && !released && !micCaptureMuted) cueChannel.trySend(ConsoleCue.Tick)
    }

    fun playConfirm() {
        if (enabled && !released && !micCaptureMuted) cueChannel.trySend(ConsoleCue.Confirm)
    }

    fun playBack() {
        if (enabled && !released && !micCaptureMuted) cueChannel.trySend(ConsoleCue.Back)
    }

    fun playSwoosh(rising: Boolean) {
        if (enabled && !released && !micCaptureMuted) cueChannel.trySend(ConsoleCue.Swoosh(rising))
    }

    fun playLaunchIgnition() {
        if (enabled && !released && !micCaptureMuted) cueChannel.trySend(ConsoleCue.LaunchIgnition)
    }

    fun release() {
        if (released) return
        released = true
        cueChannel.close()
    }

    private fun releaseTracksOnly() {
        val tracksToClose = tickTracks + confirmTracks + backTracks +
            swooshUpTracks + swooshDownTracks + listOfNotNull(launchIgnitionTrack)
        tickTracks = emptyList()
        confirmTracks = emptyList()
        backTracks = emptyList()
        swooshUpTracks = emptyList()
        swooshDownTracks = emptyList()
        launchIgnitionTrack = null
        tracksToClose.forEach { track ->
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    private fun applyTrackVolumes(vol: Float) {
        val all = tickTracks + confirmTracks + backTracks +
            swooshUpTracks + swooshDownTracks + listOfNotNull(launchIgnitionTrack)
        all.forEach { track ->
            runCatching { track.setVolume(vol) }
        }
    }

    private fun prepareTracks(pack: UiSoundPack) {
        if (pack == UiSoundPack.MUTED) return
        tickTracks = listOf(0.97f, 1.00f, 1.035f).mapNotNull { pitch ->
            createStaticTrack(ConsoleWaveforms.generateFocusTick(pitch, pack))
        }
        val confirmSamples = ConsoleWaveforms.generateConfirmChime(pack)
        val backSamples = ConsoleWaveforms.generateBackChime(pack)
        val swooshUpSamples = ConsoleWaveforms.generateBladeSwoosh(rising = true, pack = pack)
        val swooshDownSamples = ConsoleWaveforms.generateBladeSwoosh(rising = false, pack = pack)
        confirmTracks = listOfNotNull(createStaticTrack(confirmSamples), createStaticTrack(confirmSamples))
        backTracks = listOfNotNull(createStaticTrack(backSamples), createStaticTrack(backSamples))
        swooshUpTracks = listOfNotNull(createStaticTrack(swooshUpSamples), createStaticTrack(swooshUpSamples))
        swooshDownTracks = listOfNotNull(createStaticTrack(swooshDownSamples), createStaticTrack(swooshDownSamples))
        launchIgnitionTrack = createStaticTrack(ConsoleWaveforms.generateLaunchIgnitionChord(pack))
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

        @Volatile
        var micCaptureMuted: Boolean = false
    }
}
