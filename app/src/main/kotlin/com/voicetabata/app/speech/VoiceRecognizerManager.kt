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
    data class Listening(val partialText: String = "") : SpeechUiState
    data class Error(val message: String) : SpeechUiState
}

class VoiceRecognizerManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var finalCallback: ((String) -> Unit)? = null
    private var deliveredFinal = false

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

            finalCallback = onFinalResult
            deliveredFinal = false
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
                    1800L
                )
            }

            _state.value = SpeechUiState.Listening("")
            runCatching {
                speechRecognizer?.startListening(intent)
            }.onFailure { err ->
                _state.value = SpeechUiState.Error(
                    err.localizedMessage ?: "Could not start microphone listening."
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            if (_state.value is SpeechUiState.Listening) {
                _state.value = SpeechUiState.Idle
            }
        }
    }

    fun clearError() {
        if (_state.value is SpeechUiState.Error) {
            _state.value = SpeechUiState.Idle
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            finalCallback = null
        }
    }

    private fun ensureRecognizer() {
        if (speechRecognizer != null) {
            runCatching { speechRecognizer?.cancel() }
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _state.value = SpeechUiState.Listening("")
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (deliveredFinal) return
                    val message = mapError(error)
                    _state.value = SpeechUiState.Error(message)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _state.value = SpeechUiState.Idle
                    if (best.isNotEmpty() && !deliveredFinal) {
                        deliveredFinal = true
                        finalCallback?.invoke(best)
                    } else if (!deliveredFinal) {
                        _state.value = SpeechUiState.Error("Didn't catch that. Tap the mic and try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty() && _state.value is SpeechUiState.Listening) {
                        _state.value = SpeechUiState.Listening(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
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
