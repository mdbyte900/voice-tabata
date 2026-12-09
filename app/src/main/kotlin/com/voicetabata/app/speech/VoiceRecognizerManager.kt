package com.voicetabata.app.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SpeechUiState {
    data object Idle : SpeechUiState
    data class Listening(val transcript: String = "") : SpeechUiState
    data class Error(val message: String) : SpeechUiState
}

internal class TranscriptAccumulator {
    private val committedSegments = mutableListOf<String>()
    private var currentPartial: String = ""

    fun onPartial(text: String) {
        currentPartial = text.trim()
    }

    fun commitSegment(text: String) {
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            if (committedSegments.lastOrNull() != clean) {
                committedSegments.add(clean)
            }
            currentPartial = ""
        } else if (currentPartial.isNotEmpty()) {
            if (committedSegments.lastOrNull() != currentPartial) {
                committedSegments.add(currentPartial)
            }
            currentPartial = ""
        }
    }

    fun flushPartial() {
        commitSegment("")
    }

    fun currentTranscript(): String {
        val parts = if (currentPartial.isNotEmpty() && committedSegments.lastOrNull() != currentPartial) {
            committedSegments + currentPartial
        } else {
            committedSegments
        }
        return parts.joinToString(" ")
    }

    fun reset() {
        committedSegments.clear()
        currentPartial = ""
    }
}

class VoiceRecognizerManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var finalCallback: ((String) -> Unit)? = null

    private var isRecordingSessionActive = false
    private var isFinishing = false
    private var restartRunnable: Runnable? = null
    private var finalizeFallbackRunnable: Runnable? = null
    private val accumulator = TranscriptAccumulator()

    private val _state = MutableStateFlow<SpeechUiState>(SpeechUiState.Idle)
    val state: StateFlow<SpeechUiState> = _state.asStateFlow()

    fun startListening(onFinalResult: (String) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.value = SpeechUiState.Error(
                    "Speech recognition is not available on this device. You can type your workout below."
                )
                return@post
            }

            cancelPendingRunnables()
            accumulator.reset()
            finalCallback = onFinalResult
            isRecordingSessionActive = true
            isFinishing = false
            _state.value = SpeechUiState.Listening("")
            startRecognitionPass(recreate = false)
        }
    }

    fun stopRecordingAndSubmit() {
        mainHandler.post {
            if (!isRecordingSessionActive || isFinishing) return@post
            isFinishing = true
            restartRunnable?.let { mainHandler.removeCallbacks(it) }
            restartRunnable = null

            runCatching { speechRecognizer?.stopListening() }

            val fallback = Runnable { completeSession() }
            finalizeFallbackRunnable = fallback
            mainHandler.postDelayed(fallback, 650L)
        }
    }

    fun cancelRecording() {
        mainHandler.post {
            cancelPendingRunnables()
            accumulator.reset()
            isRecordingSessionActive = false
            isFinishing = false
            runCatching { speechRecognizer?.cancel() }
            _state.value = SpeechUiState.Idle
        }
    }

    fun clearError() {
        if (_state.value is SpeechUiState.Error) {
            _state.value = SpeechUiState.Idle
        }
    }

    fun destroy() {
        mainHandler.post {
            cancelPendingRunnables()
            isRecordingSessionActive = false
            isFinishing = false
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            finalCallback = null
        }
    }

    private fun startRecognitionPass(recreate: Boolean) {
        if (!isRecordingSessionActive || isFinishing) return

        if (recreate) {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }

        ensureRecognizer()

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                10_000L
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                10_000L
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                60_000L
            )
        }

        runCatching {
            speechRecognizer?.startListening(intent)
        }.onFailure { err ->
            if (err is SecurityException) {
                cancelPendingRunnables()
                isRecordingSessionActive = false
                isFinishing = false
                _state.value = SpeechUiState.Error("Microphone permission is required.")
            } else {
                scheduleRestart(recreate = true, delayMs = 350L)
            }
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) return
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (isRecordingSessionActive) {
                        _state.value = SpeechUiState.Listening(accumulator.currentTranscript())
                    }
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (!isRecordingSessionActive) return
                    if (isFinishing) {
                        completeSession()
                        return
                    }
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_CLIENT -> {
                            accumulator.flushPartial()
                            _state.value = SpeechUiState.Listening(accumulator.currentTranscript())
                            val shouldRecreate =
                                error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                                    error == SpeechRecognizer.ERROR_CLIENT
                            scheduleRestart(
                                recreate = shouldRecreate,
                                delayMs = if (shouldRecreate) 450L else 250L
                            )
                        }
                        else -> {
                            cancelPendingRunnables()
                            isRecordingSessionActive = false
                            isFinishing = false
                            _state.value = SpeechUiState.Error(mapError(error))
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (!isRecordingSessionActive) return
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    accumulator.commitSegment(best)

                    if (isFinishing) {
                        completeSession()
                    } else {
                        _state.value = SpeechUiState.Listening(accumulator.currentTranscript())
                        scheduleRestart(recreate = false, delayMs = 150L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (!isRecordingSessionActive) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        accumulator.onPartial(partial)
                        _state.value = SpeechUiState.Listening(accumulator.currentTranscript())
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }

    private fun scheduleRestart(recreate: Boolean, delayMs: Long) {
        if (!isRecordingSessionActive || isFinishing) return
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            restartRunnable = null
            startRecognitionPass(recreate = recreate)
        }
        restartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun completeSession() {
        cancelPendingRunnables()
        accumulator.flushPartial()
        val fullText = accumulator.currentTranscript().trim()
        isRecordingSessionActive = false
        isFinishing = false
        accumulator.reset()
        runCatching { speechRecognizer?.cancel() }

        if (fullText.isNotEmpty()) {
            _state.value = SpeechUiState.Idle
            finalCallback?.invoke(fullText)
        } else {
            _state.value = SpeechUiState.Error("Didn't catch anything. Tap the mic and try again.")
        }
    }

    private fun cancelPendingRunnables() {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
        finalizeFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        finalizeFallbackRunnable = null
    }

    private fun mapError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Tap the mic and try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a network connection on this device."
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check if another app is using the mic."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Try again in a moment."
        else -> "Could not recognize speech (code $error). Try again or type it."
    }
}
