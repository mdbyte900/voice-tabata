package com.voicetabata.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.speech.SpeechUiState
import com.voicetabata.app.speech.VoiceRecognizerManager
import com.voicetabata.app.ui.AppScreen
import com.voicetabata.app.ui.HomeScreen
import com.voicetabata.app.ui.MainViewModel
import com.voicetabata.app.ui.SettingsDialog
import com.voicetabata.app.ui.TimerScreen
import com.voicetabata.app.ui.WorkoutPreviewScreen
import com.voicetabata.app.ui.theme.VoiceTabataTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var voiceRecognizer: VoiceRecognizerManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voiceRecognizer = VoiceRecognizerManager(this)
        enableEdgeToEdge()

        setContent {
            VoiceTabataTheme {
                val context = LocalContext.current
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val timerState by viewModel.timerState.collectAsStateWithLifecycle()
                val speechState by voiceRecognizer.state.collectAsStateWithLifecycle()

                var pendingStartWorkout by remember { mutableStateOf<TabataWorkout?>(null) }

                val audioPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        voiceRecognizer.startListening { spokenText ->
                            viewModel.submitWorkoutPrompt(spokenText)
                        }
                    } else {
                        Toast.makeText(
                            context,
                            "Microphone permission is needed for voice workouts.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ ->
                    val workout = pendingStartWorkout
                    pendingStartWorkout = null
                    if (workout != null) {
                        viewModel.startWorkout(context, workout)
                    }
                }

                fun triggerSpeechCapture() {
                    if (speechState is SpeechUiState.Listening) {
                        voiceRecognizer.stopRecordingAndSubmit()
                        return
                    }
                    val hasAudioPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasAudioPerm) {
                        voiceRecognizer.startListening { spokenText ->
                            viewModel.submitWorkoutPrompt(spokenText)
                        }
                    } else {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                fun triggerStartWorkout(workout: TabataWorkout) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPerm) {
                            pendingStartWorkout = workout
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            return
                        }
                    }
                    viewModel.startWorkout(context, workout)
                }

                LaunchedEffect(uiState.screen) {
                    if (uiState.screen != AppScreen.HOME && speechState is SpeechUiState.Listening) {
                        voiceRecognizer.cancelRecording()
                    }
                }

                when (uiState.screen) {
                    AppScreen.HOME -> {
                        HomeScreen(
                            uiState = uiState,
                            speechState = speechState,
                            onMicClick = { triggerSpeechCapture() },
                            onStopRecording = { voiceRecognizer.stopRecordingAndSubmit() },
                            onCancelRecording = { voiceRecognizer.cancelRecording() },
                            onOpenSettings = { viewModel.openSettings() },
                            onOpenManualInput = { viewModel.openManualInput() },
                            onCloseManualInput = { viewModel.closeManualInput() },
                            onSubmitManualPrompt = { viewModel.submitWorkoutPrompt(it) },
                            onUseOfflineFallback = { viewModel.generateOfflineFallbackFromError() },
                            onDismissError = {
                                viewModel.clearError()
                                voiceRecognizer.clearError()
                            },
                            onOpenSavedWorkout = { viewModel.openSavedWorkout(it) },
                            onDeleteSavedWorkout = { viewModel.deleteSavedWorkout(it) },
                        )
                    }

                    AppScreen.PREVIEW -> {
                        val draft = uiState.draftWorkout
                        if (draft != null) {
                            WorkoutPreviewScreen(
                                workout = draft,
                                isSaved = uiState.isDraftSaved,
                                infoBanner = uiState.infoBanner,
                                onBack = { viewModel.backToHome() },
                                onToggleSave = { viewModel.toggleSaveDraft() },
                                onSpeakAgain = {
                                    viewModel.backToHome()
                                    triggerSpeechCapture()
                                },
                                onStartWorkout = { triggerStartWorkout(draft) },
                            )
                        } else {
                            viewModel.backToHome()
                        }
                    }

                    AppScreen.TIMER -> {
                        TimerScreen(
                            timerState = timerState,
                            onPause = { viewModel.pauseTimer(context) },
                            onResume = { viewModel.resumeTimer(context) },
                            onSkip = { viewModel.skipTimerSegment(context) },
                            onStop = { viewModel.stopTimer(context) },
                            onRepeat = { viewModel.repeatFinishedWorkout(context) },
                            onDone = { viewModel.finishAndGoHome() },
                        )
                    }
                }

                if (uiState.showSettingsDialog) {
                    SettingsDialog(
                        initialApiKey = uiState.apiKey,
                        initialModel = uiState.geminiModel,
                        initialTtsEnabled = uiState.ttsEnabled,
                        initialBeepsEnabled = uiState.beepsEnabled,
                        initialVibrationEnabled = uiState.vibrationEnabled,
                        onDismiss = { viewModel.closeSettings() },
                        onSave = { key, model, tts, beeps, vib ->
                            viewModel.saveSettings(key, model, tts, beeps, vib)
                        },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        voiceRecognizer.destroy()
        super.onDestroy()
    }
}
