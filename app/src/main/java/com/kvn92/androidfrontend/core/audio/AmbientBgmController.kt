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
 * Pure Kotlin generator producing a click-free looping ambient console pad
 * using exact integer cycle counts per harmonic over `durationSeconds`.
 */
object AmbientSynthLoopGenerator {
    const val SAMPLE_RATE = 16_000

    fun generateSeamlessPadLoopPcm(durationSeconds: Int = 8): ShortArray {
        val safeDuration = durationSeconds.coerceIn(2, 16)
        val totalSamples = SAMPLE_RATE * safeDuration
        val pcm = ShortArray(totalSamples)

        // Exact integer cycle counts ensure phase wraps cleanly to 0 at sample `totalSamples`.
        val harmonics = listOf(
            Triple(110.0, 0.28, 1),   // A2 warm root
            Triple(165.0, 0.18, 2),   // E3 fifth
            Triple(220.0, 0.14, 1),   // A3 octave
            Triple(247.5, 0.08, 3),   // B3 gentle ninth shimmer
            Triple(330.0, 0.06, 2)    // E4 airy halo
        )

        val invSamples = 1.0 / totalSamples.toDouble()
        for (i in 0 until totalSamples) {
            val tNorm = i * invSamples
            var sample = 0.0
            for ((freqHz, baseAmp, lfoCycles) in harmonics) {
                val cycles = kotlin.math.round(freqHz * safeDuration)
                val carrier = sin(2.0 * PI * cycles * tNorm)
                val lfo = 0.72 + 0.28 * sin(2.0 * PI * lfoCycles * tNorm)
                sample += carrier * baseAmp * lfo
            }
            val gentleMaster = sample * 0.48
            pcm[i] = (gentleMaster.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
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
        val startVol = volume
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
                runCatching { audioTrack?.setVolume(volume) }
                runCatching { mediaPlayer?.setVolume(volume, volume) }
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
                    mediaPlayer?.setVolume(volume, volume)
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
                        mediaPlayer?.setVolume(volume, volume)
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
                                    audioTrack?.setVolume(volume)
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
                    audioTrack?.setVolume(volume)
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
        val pcm = cachedSynthPcm ?: AmbientSynthLoopGenerator.generateSeamlessPadLoopPcm(8)
            .also { cachedSynthPcm = it }
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
            track.setVolume(volume)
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
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    setDataSource(uri.path)
                } else {
                    setDataSource(appContext, uri)
                }
                setVolume(volume, volume)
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
