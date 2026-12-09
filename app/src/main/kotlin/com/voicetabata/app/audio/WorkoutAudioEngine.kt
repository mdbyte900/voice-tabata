package com.voicetabata.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

data class AudioCueSettings(
    val ttsEnabled: Boolean = true,
    val beepsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
)

class WorkoutAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val speechAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val toneAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(speechAttributes)
        .setAcceptsDelayedFocusGain(false)
        .setOnAudioFocusChangeListener { }
        .build()

    @Volatile
    private var ttsReady = false

    @Volatile
    private var pendingUtterance: String? = null
    private var focusReleaseJob: Job? = null

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                tts?.setSpeechRate(1.06f)
                tts?.setAudioAttributes(speechAttributes)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        scheduleFocusRelease(150L)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        scheduleFocusRelease(150L)
                    }
                })
                ttsReady = true
                val pending = pendingUtterance
                pendingUtterance = null
                if (!pending.isNullOrBlank()) {
                    speakText(pending)
                }
            }
        }
    }

    fun announcePrep(firstExercise: String, settings: AudioCueSettings) {
        if (settings.beepsEnabled) {
            playToneSequence(listOf(ToneStep(660.0, 140)))
        }
        if (settings.ttsEnabled) {
            speakText("Get ready! First up: $firstExercise")
        }
    }

    fun announceWork(
        exercise: String,
        cue: String,
        workSeconds: Int,
        settings: AudioCueSettings,
    ) {
        if (settings.beepsEnabled) {
            playToneSequence(listOf(ToneStep(1320.0, 300)))
        }
        if (settings.vibrationEnabled) {
            vibratePulse(160L)
        }
        if (settings.ttsEnabled) {
            val phrase = if (workSeconds >= 15 && cue.isNotBlank()) {
                "Work! $exercise. $cue"
            } else {
                "Work! $exercise"
            }
            speakText(phrase)
        }
    }

    fun announceHalfway(settings: AudioCueSettings) {
        if (settings.beepsEnabled) {
            playToneSequence(
                listOf(
                    ToneStep(1046.5, 80),
                    ToneStep(0.0, 45),
                    ToneStep(1046.5, 80),
                )
            )
        }
        if (settings.ttsEnabled) {
            speakText("Halfway there!")
        }
    }

    fun announceRest(nextExercise: String?, settings: AudioCueSettings) {
        if (settings.beepsEnabled) {
            playToneSequence(
                listOf(
                    ToneStep(660.0, 120),
                    ToneStep(440.0, 140),
                )
            )
        }
        if (settings.vibrationEnabled) {
            vibratePulse(110L)
        }
        if (settings.ttsEnabled) {
            val phrase = if (!nextExercise.isNullOrBlank()) {
                "Rest! Next up: $nextExercise"
            } else {
                "Rest!"
            }
            speakText(phrase)
        }
    }

    fun announceCountdownTick(secondsLeft: Int, settings: AudioCueSettings) {
        if (settings.beepsEnabled) {
            playToneSequence(listOf(ToneStep(880.0, 110)), duckAudio = true)
        }
    }

    fun announceComplete(settings: AudioCueSettings) {
        if (settings.beepsEnabled) {
            playToneSequence(
                listOf(
                    ToneStep(523.25, 110),
                    ToneStep(659.25, 110),
                    ToneStep(783.99, 110),
                    ToneStep(1046.50, 260),
                )
            )
        }
        if (settings.vibrationEnabled) {
            vibratePulse(300L)
        }
        if (settings.ttsEnabled) {
            speakText("Workout complete! Great job!")
        }
    }

    fun release() {
        focusReleaseJob?.cancel()
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ttsReady = false
        scope.cancel()
    }

    private fun speakText(text: String) {
        if (!ttsReady) {
            pendingUtterance = text
            return
        }
        requestTransientDuckFocus(fallbackReleaseMs = 4500L)
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    private fun requestTransientDuckFocus(fallbackReleaseMs: Long) {
        focusReleaseJob?.cancel()
        runCatching { audioManager.requestAudioFocus(focusRequest) }
        scheduleFocusRelease(fallbackReleaseMs)
    }

    private fun scheduleFocusRelease(delayMs: Long) {
        focusReleaseJob?.cancel()
        focusReleaseJob = scope.launch {
            delay(delayMs)
            runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
        }
    }

    private data class ToneStep(val frequencyHz: Double, val durationMs: Int)

    private fun playToneSequence(steps: List<ToneStep>, duckAudio: Boolean = true) {
        scope.launch {
            if (duckAudio) {
                val totalMs = steps.sumOf { it.durationMs }.toLong() + 180L
                requestTransientDuckFocus(totalMs)
            }
            val pcm = synthesizePcm(steps)
            if (pcm.isEmpty()) return@launch

            val bufferBytes = pcm.size * 2
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(toneAttributes)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / SAMPLE_RATE
                delay(durationMs + 40L)
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    private fun synthesizePcm(steps: List<ToneStep>): ShortArray {
        val totalSamples = steps.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
        if (totalSamples <= 0) return ShortArray(0)
        val buffer = ShortArray(totalSamples)
        var offset = 0
        val fadeSamples = (SAMPLE_RATE * 5) / 1000 // 5ms envelope to prevent clicks

        for (step in steps) {
            val count = (SAMPLE_RATE * step.durationMs) / 1000
            if (step.frequencyHz <= 0.0) {
                offset += count
                continue
            }
            for (i in 0 until count) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i >= count - fadeSamples -> (count - 1 - i).toDouble() / fadeSamples
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                val angle = 2.0 * PI * step.frequencyHz * i / SAMPLE_RATE
                val sample = (sin(angle) * env * TONE_AMPLITUDE * Short.MAX_VALUE).toInt()
                buffer[offset + i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            offset += count
        }
        return buffer
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse(durationMs: Long) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(
                        min(durationMs, 400L),
                        VibrationEffect.DEFAULT_AMPLITUDE
                    )
                )
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        private const val TONE_AMPLITUDE = 0.45
    }
}
