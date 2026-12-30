package com.kvn92.arcds.core.debug

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Push-to-talk speech capture helper for the developer feedback journal.
 * Runs exclusively on the main thread while the user holds the in-app Talk button or L3.
 */
class DebugVoiceJournalEngine(
    context: Context,
    private val controller: DebugStyleInspectorController,
    private val onAudioDuckChanged: (Boolean) -> Unit,
    private val onRequestMicPermissionOnPrimary: () -> Unit
) {
    private val appCtx = context.applicationContext
    private val mainLooperHandler = Handler(Looper.getMainLooper())

    private var engine: SpeechRecognizer? = null
    private var holding = false
    private var appendTarget = false
    private var waitingFinalResult = false
    private var holdStartedAtMs = 0L

    private val collectedChunks = mutableListOf<String>()
    private var livePartial = ""

    private val finalizeFallback = Runnable {
        if (waitingFinalResult) {
            finishCapture(commitText = true)
        }
    }

    private val restartSegment = Runnable {
        if (holding) {
            launchRecognitionSegment()
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun onMicPermissionResult(granted: Boolean) {
        mainLooperHandler.post {
            controller.updateVoiceCaptureState { current ->
                current.copy(
                    needsMicPermissionBannerOnSecondary = false,
                    statusMessage = if (granted) {
                        "Mic ready — hold Talk or L3 to record a note."
                    } else {
                        "Mic permission denied — tap Type Note to write manually."
                    }
                )
            }
        }
    }

    fun onHoldStart(isAppend: Boolean, initiatedFromSecondary: Boolean) {
        mainLooperHandler.post {
            if (holding) return@post

            if (!hasMicPermission()) {
                controller.updateVoiceCaptureState {
                    it.copy(
                        isRecording = false,
                        needsMicPermissionBannerOnSecondary = initiatedFromSecondary,
                        statusMessage = if (initiatedFromSecondary) {
                            "Approve Microphone prompt on Screen 1"
                        } else {
                            "Requesting Microphone permission..."
                        }
                    )
                }
                onRequestMicPermissionOnPrimary()
                return@post
            }

            val available = runCatching { SpeechRecognizer.isRecognitionAvailable(appCtx) }.getOrDefault(false)
            if (!available) {
                controller.updateVoiceCaptureState {
                    it.copy(
                        isRecording = false,
                        isSpeechAvailable = false,
                        showOfflineHint = true,
                        statusMessage = "Speech recognition service unavailable — use Type Note."
                    )
                }
                return@post
            }

            holding = true
            appendTarget = isAppend
            waitingFinalResult = false
            holdStartedAtMs = SystemClock.elapsedRealtime()
            collectedChunks.clear()
            livePartial = ""
            mainLooperHandler.removeCallbacks(finalizeFallback)
            mainLooperHandler.removeCallbacks(restartSegment)

            onAudioDuckChanged(true)
            controller.updateVoiceCaptureState {
                it.copy(
                    isRecording = true,
                    isAppendMode = isAppend,
                    partialTranscript = "",
                    stitchedTranscript = "",
                    rmsLevel = 0f,
                    needsMicPermissionBannerOnSecondary = false,
                    isSpeechAvailable = true,
                    showOfflineHint = false,
                    statusMessage = if (isAppend) "Listening (appending to last note)..." else "Listening..."
                )
            }
            launchRecognitionSegment()
        }
    }

    fun onHoldEnd() {
        mainLooperHandler.post {
            if (!holding) return@post
            holding = false
            mainLooperHandler.removeCallbacks(restartSegment)

            val heldDurationMs = SystemClock.elapsedRealtime() - holdStartedAtMs
            if (heldDurationMs < MIN_HOLD_DURATION_MS) {
                abortRecognizer()
                finishCapture(
                    commitText = false,
                    statusOverride = "Hold Talk longer (${MIN_HOLD_DURATION_MS}ms+) to record a note."
                )
                return@post
            }

            waitingFinalResult = true
            controller.updateVoiceCaptureState {
                it.copy(statusMessage = "Finishing transcription...")
            }
            runCatching { engine?.stopListening() }
            mainLooperHandler.removeCallbacks(finalizeFallback)
            mainLooperHandler.postDelayed(finalizeFallback, FINALIZE_TIMEOUT_MS)
        }
    }

    fun release() {
        mainLooperHandler.post {
            holding = false
            waitingFinalResult = false
            mainLooperHandler.removeCallbacks(finalizeFallback)
            mainLooperHandler.removeCallbacks(restartSegment)
            abortRecognizer()
            onAudioDuckChanged(false)
        }
    }

    private fun launchRecognitionSegment() {
        abortRecognizer()
        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(appCtx) }.getOrNull()
        if (recognizer == null) {
            holding = false
            finishCapture(
                commitText = true,
                showOffline = true,
                statusOverride = "Could not start recognizer — use Type Note."
            )
            return
        }
        engine = recognizer
        recognizer.setRecognitionListener(SegmentCallback())

        val req = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        }
        runCatching {
            recognizer.startListening(req)
        }.onFailure {
            holding = false
            finishCapture(
                commitText = true,
                showOffline = true,
                statusOverride = "Speech start failed — tap Type Note instead."
            )
        }
    }

    private fun abortRecognizer() {
        val current = engine ?: return
        engine = null
        runCatching { current.cancel() }
        runCatching { current.destroy() }
    }

    private fun finishCapture(
        commitText: Boolean,
        showOffline: Boolean = false,
        statusOverride: String? = null
    ) {
        waitingFinalResult = false
        mainLooperHandler.removeCallbacks(finalizeFallback)
        mainLooperHandler.removeCallbacks(restartSegment)
        abortRecognizer()
        onAudioDuckChanged(false)

        val stitched = buildFinalTranscript()
        collectedChunks.clear()
        livePartial = ""

        if (commitText && stitched.isNotBlank()) {
            controller.commitVoiceTranscript(
                rawTranscript = stitched,
                isAppend = appendTarget,
                source = DebugVoiceEntrySource.VOICE
            )
        }

        controller.updateVoiceCaptureState { state ->
            state.copy(
                isRecording = false,
                isAppendMode = false,
                partialTranscript = "",
                stitchedTranscript = "",
                rmsLevel = 0f,
                showOfflineHint = showOffline || state.showOfflineHint,
                statusMessage = statusOverride ?: if (commitText && stitched.isBlank()) {
                    "No speech detected — try again or tap Type Note."
                } else {
                    null
                }
            )
        }
    }

    private fun buildFinalTranscript(): String {
        val parts = ArrayList<String>(collectedChunks.size + 1)
        collectedChunks.forEach { chunk ->
            val trimmed = chunk.trim()
            if (trimmed.isNotEmpty()) parts.add(trimmed)
        }
        val tail = livePartial.trim()
        if (tail.isNotEmpty() && (parts.isEmpty() || !parts.last().equals(tail, ignoreCase = true))) {
            parts.add(tail)
        }
        return parts.joinToString(" ").trim()
    }

    private fun pushLiveState() {
        val stitched = collectedChunks.joinToString(" ").trim()
        val partial = livePartial.trim()
        controller.updateVoiceCaptureState {
            it.copy(
                stitchedTranscript = stitched,
                partialTranscript = partial
            )
        }
    }

    private inner class SegmentCallback : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            controller.updateVoiceCaptureState { it.copy(rmsLevel = normalized) }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                livePartial = text
                pushLiveState()
            }
        }

        override fun onResults(results: Bundle?) {
            val recognized = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (recognized.isNotEmpty()) {
                collectedChunks.add(recognized)
                livePartial = ""
                pushLiveState()
            }
            if (holding) {
                mainLooperHandler.removeCallbacks(restartSegment)
                mainLooperHandler.postDelayed(restartSegment, STITCH_RESTART_DELAY_MS)
            } else {
                finishCapture(commitText = true)
            }
        }

        override fun onError(error: Int) {
            val isSilenceTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            if (holding && isSilenceTimeout) {
                if (livePartial.isNotBlank()) {
                    collectedChunks.add(livePartial.trim())
                    livePartial = ""
                    pushLiveState()
                }
                mainLooperHandler.removeCallbacks(restartSegment)
                mainLooperHandler.postDelayed(restartSegment, STITCH_RESTART_DELAY_MS)
                return
            }

            if (waitingFinalResult && isSilenceTimeout) {
                finishCapture(commitText = true)
                return
            }

            val isOfflineIssue = error == SpeechRecognizer.ERROR_NETWORK ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                error == SpeechRecognizer.ERROR_SERVER ||
                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_CLIENT

            holding = false
            val msg = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone permission required — approve prompt on Screen 1."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Offline speech unavailable — install Google offline voice pack or tap Type Note."
                else ->
                    "Voice capture stopped (code $error) — tap Type Note to continue."
            }
            finishCapture(
                commitText = true,
                showOffline = isOfflineIssue,
                statusOverride = msg
            )
        }
    }

    companion object {
        private const val MIN_HOLD_DURATION_MS = 300L
        private const val STITCH_RESTART_DELAY_MS = 140L
        private const val FINALIZE_TIMEOUT_MS = 850L
    }
}
