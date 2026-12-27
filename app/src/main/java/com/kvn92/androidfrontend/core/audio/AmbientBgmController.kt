package com.kvn92.androidfrontend.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure Kotlin generator producing a click-free looping ambient console menu track
 * featuring a warm 4-chord progression (Fmaj7 → G6 → Em7 → Am9), soft sub-bass,
 * gentle plucked celesta arpeggios, and a modulo-wrapped echo tail.
 */
object AmbientSynthLoopGenerator {
    const val SAMPLE_RATE = 16_000

    private data class Chord(
        val bassHz: Double,
        val padHz: DoubleArray,
        val arpHz: DoubleArray
    )

    private val PROGRESSION = listOf(
        Chord(
            bassHz = 87.31, // F2
            padHz = doubleArrayOf(174.61, 220.00, 261.63, 329.63), // F3 A3 C4 E4 (Fmaj7)
            arpHz = doubleArrayOf(523.25, 659.25, 587.33, 440.00, 659.25, 523.25)
        ),
        Chord(
            bassHz = 98.00, // G2
            padHz = doubleArrayOf(196.00, 246.94, 293.66, 329.63), // G3 B3 D4 E4 (G6)
            arpHz = doubleArrayOf(587.33, 659.25, 783.99, 659.25, 587.33, 493.88)
        ),
        Chord(
            bassHz = 82.41, // E2
            padHz = doubleArrayOf(164.81, 196.00, 246.94, 293.66), // E3 G3 B3 D4 (Em7)
            arpHz = doubleArrayOf(493.88, 587.33, 659.25, 783.99, 659.25, 493.88)
        ),
        Chord(
            bassHz = 110.00, // A2
            padHz = doubleArrayOf(164.81, 196.00, 246.94, 261.63), // E3 G3 B3 C4 (Am9 upper)
            arpHz = doubleArrayOf(523.25, 493.88, 440.00, 392.00, 493.88, 523.25)
        )
    )

    fun generateSeamlessPadLoopPcm(durationSeconds: Int = 24): ShortArray {
        val safeDuration = durationSeconds.coerceIn(4, 32)
        val totalSamples = SAMPLE_RATE * safeDuration
        val dry = DoubleArray(totalSamples)

        val chordLen = totalSamples / PROGRESSION.size
        val crossfadeSamples = (chordLen * 0.22).toInt().coerceAtLeast(1)

        // 1. Warm Rhodes/pad chords & soft evolving sub-bass with smooth cosine crossfades
        for (cIdx in PROGRESSION.indices) {
            val chord = PROGRESSION[cIdx]
            val start = cIdx * chordLen
            val end = if (cIdx == PROGRESSION.lastIndex) totalSamples else (cIdx + 1) * chordLen
            val span = (end - start).coerceAtLeast(1)
            val extStart = start
            val extEnd = end + crossfadeSamples

            val bassCycles = kotlin.math.round(chord.bassHz * safeDuration).coerceAtLeast(1.0)
            val padCycles = chord.padHz.map { hz -> kotlin.math.round(hz * safeDuration).coerceAtLeast(1.0) }

            for (rawIdx in extStart until extEnd) {
                val i = rawIdx % totalSamples
                val local = rawIdx - start
                val env = when {
                    local < crossfadeSamples -> {
                        val t = local.toDouble() / crossfadeSamples
                        0.5 - 0.5 * kotlin.math.cos(PI * t)
                    }
                    local >= span -> {
                        val t = (crossfadeSamples - (local - span)).toDouble() / crossfadeSamples
                        0.5 - 0.5 * kotlin.math.cos(PI * t)
                    }
                    else -> 1.0
                }
                if (env <= 0.0001) continue

                val tNorm = i.toDouble() / totalSamples.toDouble()
                val lfo = 0.84 + 0.16 * sin(2.0 * PI * 4.0 * tNorm + cIdx * 1.1)
                val bassPhase = cIdx * 0.9
                var sample = sin(2.0 * PI * bassCycles * tNorm + bassPhase) * 0.18 * (0.9 + 0.1 * sin(2.0 * PI * 2.0 * tNorm))
                for (v in padCycles.indices) {
                    val cycles = padCycles[v]
                    val phaseOffset = (v + 1) * 1.35 + cIdx * 0.8
                    val f = sin(2.0 * PI * cycles * tNorm + phaseOffset)
                    val warmHarmonic = 0.18 * sin(2.0 * PI * cycles * 2.0 * tNorm + phaseOffset * 2.0)
                    val weight = when (v) {
                        0 -> 0.15
                        1 -> 0.13
                        2 -> 0.12
                        else -> 0.09
                    }
                    sample += (f + warmHarmonic) * weight * lfo
                }
                dry[i] += sample * env
            }

            // 2. Gentle plucked celesta / music-box arpeggio notes across each chord bar
            val notes = chord.arpHz
            val noteSpacing = (span / notes.size).coerceAtLeast(1)
            val noteDuration = (SAMPLE_RATE * 1.8).toInt().coerceAtMost(totalSamples)
            notes.forEachIndexed { nIdx, freqHz ->
                val noteStart = start + nIdx * noteSpacing + (noteSpacing * 0.12).toInt()
                val vel = if (nIdx % 2 == 0) 0.17 else 0.12
                for (k in 0 until noteDuration) {
                    val target = (noteStart + k) % totalSamples
                    val tSec = k.toDouble() / SAMPLE_RATE.toDouble()
                    val attack = (tSec / 0.018).coerceAtMost(1.0)
                    val decay = kotlin.math.exp(-tSec * 2.4)
                    val tone = sin(2.0 * PI * freqHz * tSec) +
                        0.28 * sin(2.0 * PI * freqHz * 2.0 * tSec) * kotlin.math.exp(-tSec * 4.0) +
                        0.08 * sin(2.0 * PI * freqHz * 3.0 * tSec) * kotlin.math.exp(-tSec * 6.5)
                    dry[target] += tone * attack * decay * vel
                }
            }
        }

        // 3. Soft modulo-wrapped echo tail for lush console-menu space with zero seam click
        val delay1 = (SAMPLE_RATE * 0.375).toInt()
        val delay2 = (SAMPLE_RATE * 0.750).toInt()
        val pcm = ShortArray(totalSamples)
        var lpState = 0.0
        val rc = 1.0 / (2.0 * PI * 2600.0)
        val dt = 1.0 / SAMPLE_RATE.toDouble()
        val alpha = dt / (rc + dt)

        // Pre-warm the low-pass filter from the end of the wrapped mix so sample 0 continues seamlessly.
        val warmup = 512.coerceAtMost(totalSamples)
        for (w in (totalSamples - warmup) until totalSamples) {
            val d1 = dry[(w - delay1 + totalSamples) % totalSamples]
            val d2 = dry[(w - delay2 + totalSamples) % totalSamples]
            val mixed = dry[w] * 0.78 + d1 * 0.24 + d2 * 0.12
            lpState += alpha * (mixed - lpState)
        }

        for (i in 0 until totalSamples) {
            val d1 = dry[(i - delay1 + totalSamples) % totalSamples]
            val d2 = dry[(i - delay2 + totalSamples) % totalSamples]
            val mixed = dry[i] * 0.78 + d1 * 0.24 + d2 * 0.12
            lpState += alpha * (mixed - lpState)
            val mastered = lpState * 0.62
            pcm[i] = (mastered.coerceIn(-0.96, 0.96) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }
}

/**
 * Lifecycle-aware opt-in ambient background music player.
 * Off by default; automatically pauses when the launcher is backgrounded or a game session starts.
 */
class AmbientBgmController(
    context: Context,
    private val defaultMusicDirProvider: () -> File? = { null }
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val supportedExtensions = setOf("mp3", "ogg", "wav", "m4a", "flac", "aac")

    @Volatile
    private var enabled: Boolean = false

    @Volatile
    private var volume: Float = 0.35f

    @Volatile
    private var folderUri: String? = null

    @Volatile
    private var isLauncherResumed: Boolean = false

    @Volatile
    private var isPlaySessionActive: Boolean = false

    @Volatile
    private var systemMuted: Boolean = false

    private var activeSourceKey: String? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playlist: List<Uri> = emptyList()
    private var trackIndex: Int = 0
    private var cachedSynthPcm: ShortArray? = null
    private var fadeJob: Job? = null

    @Synchronized
    fun updateSettings(enabled: Boolean, volume: Float, folderUri: String?) {
        val cleanFolder = folderUri?.takeIf { it.isNotBlank() }
        val folderChanged = cleanFolder != this.folderUri
        this.enabled = enabled
        this.volume = volume.coerceIn(0f, 1f)
        this.folderUri = cleanFolder
        if (folderChanged) {
            playlist = emptyList()
            trackIndex = 0
            stopInternal()
        }
        applyPlaybackState()
    }

    @Synchronized
    fun setSystemMuted(muted: Boolean) {
        if (this.systemMuted == muted) return
        this.systemMuted = muted
        val effectiveVol = if (muted) 0f else volume
        runCatching { audioTrack?.setVolume(effectiveVol) }
        runCatching { mediaPlayer?.setVolume(effectiveVol, effectiveVol) }
    }

    @Synchronized
    fun setLauncherResumed(resumed: Boolean) {
        if (this.isLauncherResumed == resumed) return
        this.isLauncherResumed = resumed
        applyPlaybackState()
    }

    @Synchronized
    fun setPlaySessionActive(active: Boolean) {
        if (this.isPlaySessionActive == active) return
        this.isPlaySessionActive = active
        applyPlaybackState()
    }

    @Synchronized
    fun fadeOutAndPause(durationMs: Long = 320L) {
        fadeJob?.cancel()
        val hasActiveAudio = audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING ||
            mediaPlayer?.isPlaying == true
        if (!hasActiveAudio) {
            pauseOrStop()
            return
        }
        val startVol = if (systemMuted) 0f else volume
        val steps = 10
        val stepDelay = (durationMs / steps).coerceAtLeast(16L)
        fadeJob = scope.launch {
            for (step in steps - 1 downTo 0) {
                val gain = startVol * (step.toFloat() / steps.toFloat())
                synchronized(this@AmbientBgmController) {
                    runCatching { audioTrack?.setVolume(gain) }
                    runCatching { mediaPlayer?.setVolume(gain, gain) }
                }
                if (step > 0) delay(stepDelay)
            }
            synchronized(this@AmbientBgmController) {
                pauseOrStop()
                val restoredVol = if (systemMuted) 0f else volume
                runCatching { audioTrack?.setVolume(restoredVol) }
                runCatching { mediaPlayer?.setVolume(restoredVol, restoredVol) }
                fadeJob = null
            }
        }
    }

    @Synchronized
    fun release() {
        fadeJob?.cancel()
        fadeJob = null
        stopInternal()
    }

    private fun shouldPlay(): Boolean =
        enabled && isLauncherResumed && !isPlaySessionActive && volume > 0.01f

    private fun effectiveVolume(): Float = if (systemMuted) 0f else volume

    private fun applyPlaybackState() {
        fadeJob?.cancel()
        fadeJob = null
        if (!shouldPlay()) {
            pauseOrStop()
            return
        }

        val currentFolder = folderUri
        if (currentFolder != null) {
            val expectedKey = "saf:$currentFolder"
            if (activeSourceKey == expectedKey && mediaPlayer != null) {
                runCatching {
                    val v = effectiveVolume()
                    mediaPlayer?.setVolume(v, v)
                    if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                }
                return
            }
            scope.launch {
                val tracks = loadAudioFiles(currentFolder)
                synchronized(this@AmbientBgmController) {
                    if (!shouldPlay() || folderUri != currentFolder) return@synchronized
                    if (tracks.isNotEmpty()) {
                        playlist = tracks
                        trackIndex = trackIndex.coerceIn(0, tracks.lastIndex)
                        startMediaPlayer(expectedKey, tracks[trackIndex])
                    } else {
                        startSynthLoop()
                    }
                }
            }
        } else {
            val defaultDir = runCatching { defaultMusicDirProvider() }.getOrNull()
            if (defaultDir != null && defaultDir.isDirectory) {
                val expectedKey = "default:${defaultDir.absolutePath}"
                if (activeSourceKey == expectedKey && mediaPlayer != null) {
                    runCatching {
                        val v = effectiveVolume()
                        mediaPlayer?.setVolume(v, v)
                        if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                    }
                    return
                }
                scope.launch {
                    val tracks = loadAudioFilesFromDir(defaultDir)
                    synchronized(this@AmbientBgmController) {
                        if (!shouldPlay() || folderUri != null) return@synchronized
                        if (tracks.isNotEmpty()) {
                            playlist = tracks
                            trackIndex = trackIndex.coerceIn(0, tracks.lastIndex)
                            startMediaPlayer(expectedKey, tracks[trackIndex])
                        } else {
                            if (activeSourceKey == SYNTH_KEY && audioTrack != null) {
                                runCatching {
                                    audioTrack?.setVolume(effectiveVolume())
                                    if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                        audioTrack?.play()
                                    }
                                }
                            } else {
                                startSynthLoop()
                            }
                        }
                    }
                }
                return
            }
            if (activeSourceKey == SYNTH_KEY && audioTrack != null) {
                runCatching {
                    audioTrack?.setVolume(effectiveVolume())
                    if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        audioTrack?.play()
                    }
                }
                return
            }
            startSynthLoop()
        }
    }

    private fun startSynthLoop() {
        stopInternal()
        val pcm = cachedSynthPcm ?: AmbientSynthLoopGenerator.generateSeamlessPadLoopPcm(24)
            .also { cachedSynthPcm = it }
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(AmbientSynthLoopGenerator.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size, -1)
            track.setVolume(effectiveVolume())
            track.play()
            audioTrack = track
            activeSourceKey = SYNTH_KEY
        }
    }

    private fun startMediaPlayer(sourceKey: String, uri: Uri) {
        stopInternal()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    setDataSource(uri.path)
                } else {
                    setDataSource(appContext, uri)
                }
                val v = effectiveVolume()
                setVolume(v, v)
                setOnCompletionListener {
                    synchronized(this@AmbientBgmController) {
                        if (!shouldPlay() || playlist.isEmpty()) return@synchronized
                        trackIndex = (trackIndex + 1) % playlist.size
                        startMediaPlayer(sourceKey, playlist[trackIndex])
                    }
                }
                setOnErrorListener { _, _, _ ->
                    synchronized(this@AmbientBgmController) {
                        stopInternal()
                    }
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            activeSourceKey = sourceKey
        }.onFailure {
            startSynthLoop()
        }
    }

    private fun pauseOrStop() {
        runCatching {
            if (audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                audioTrack?.pause()
            }
        }
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    private fun stopInternal() {
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        activeSourceKey = null
    }

    private fun loadAudioFiles(folderUriString: String): List<Uri> = runCatching {
        val treeUri = Uri.parse(folderUriString)
        val root = DocumentFile.fromTreeUri(appContext, treeUri) ?: return@runCatching emptyList()
        root.listFiles()
            .filter { file ->
                val name = file.name.orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase()
                file.isFile && ext in supportedExtensions
            }
            .sortedBy { it.name?.lowercase().orEmpty() }
            .map { it.uri }
    }.getOrDefault(emptyList())

    private fun loadAudioFilesFromDir(dir: File): List<Uri> = runCatching {
        dir.listFiles().orEmpty()
            .filter { file ->
                val ext = file.name.substringAfterLast('.', "").lowercase()
                file.isFile && ext in supportedExtensions
            }
            .sortedBy { it.name.lowercase() }
            .map { Uri.fromFile(it) }
    }.getOrDefault(emptyList())

    companion object {
        private const val SYNTH_KEY = "synth:pad"
    }
}
