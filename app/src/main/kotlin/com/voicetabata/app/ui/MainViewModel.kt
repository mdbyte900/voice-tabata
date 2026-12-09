package com.voicetabata.app.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voicetabata.app.ai.GeminiWorkoutGenerator
import com.voicetabata.app.ai.OfflineWorkoutParser
import com.voicetabata.app.data.WorkoutStorage
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.TimerState
import com.voicetabata.app.service.TabataTimerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    PREVIEW,
    TIMER,
}

data class MainUiState(
    val screen: AppScreen = AppScreen.HOME,
    val hasApiKey: Boolean = false,
    val apiKey: String = "",
    val geminiModel: String = WorkoutStorage.DEFAULT_MODEL,
    val ttsEnabled: Boolean = true,
    val beepsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val isGenerating: Boolean = false,
    val lastPrompt: String = "",
    val infoBanner: String? = null,
    val errorMessage: String? = null,
    val draftWorkout: TabataWorkout? = null,
    val isDraftSaved: Boolean = false,
    val savedWorkouts: List<TabataWorkout> = emptyList(),
    val showSettingsDialog: Boolean = false,
    val showManualInputDialog: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WorkoutStorage(application)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val timerState: StateFlow<TimerState> = TabataTimerController.state

    init {
        viewModelScope.launch {
            TabataTimerController.state.collect { timer ->
                if (timer.isRunning || timer.isFinished) {
                    _uiState.update { it.copy(screen = AppScreen.TIMER) }
                }
            }
        }
    }

    private fun loadInitialState(): MainUiState {
        val key = storage.geminiApiKey
        val saved = storage.getSavedWorkouts()
        val activeTimer = TabataTimerController.state.value
        val startScreen = if (activeTimer.isRunning || activeTimer.isFinished) {
            AppScreen.TIMER
        } else {
            AppScreen.HOME
        }
        return MainUiState(
            screen = startScreen,
            hasApiKey = key.isNotBlank(),
            apiKey = key,
            geminiModel = storage.geminiModel,
            ttsEnabled = storage.ttsEnabled,
            beepsEnabled = storage.beepsEnabled,
            vibrationEnabled = storage.vibrationEnabled,
            savedWorkouts = saved,
        )
    }

    fun submitWorkoutPrompt(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        _uiState.update {
            it.copy(
                isGenerating = true,
                lastPrompt = cleanPrompt,
                errorMessage = null,
                infoBanner = null,
                showManualInputDialog = false,
            )
        }

        val apiKey = storage.geminiApiKey
        val model = storage.geminiModel

        if (apiKey.isBlank()) {
            val offlineWorkout = OfflineWorkoutParser.parse(cleanPrompt)
            _uiState.update {
                it.copy(
                    isGenerating = false,
                    draftWorkout = offlineWorkout,
                    isDraftSaved = false,
                    screen = AppScreen.PREVIEW,
                    infoBanner = "Built in Offline Mode. Add a free Gemini API key in Settings for full AI workouts.",
                )
            }
            return
        }

        viewModelScope.launch {
            val result = GeminiWorkoutGenerator.generateWorkout(
                prompt = cleanPrompt,
                apiKey = apiKey,
                model = model,
            )
            result.fold(
                onSuccess = { workout ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            draftWorkout = workout,
                            isDraftSaved = false,
                            screen = AppScreen.PREVIEW,
                            infoBanner = null,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = error.localizedMessage ?: "Failed to generate workout with Gemini.",
                        )
                    }
                }
            )
        }
    }

    fun generateOfflineFallbackFromError() {
        val prompt = _uiState.value.lastPrompt
        if (prompt.isBlank()) return
        val offlineWorkout = OfflineWorkoutParser.parse(prompt)
        _uiState.update {
            it.copy(
                errorMessage = null,
                draftWorkout = offlineWorkout,
                isDraftSaved = false,
                screen = AppScreen.PREVIEW,
                infoBanner = "Built using Offline Smart Parser.",
            )
        }
    }

    fun openSavedWorkout(workout: TabataWorkout) {
        _uiState.update {
            it.copy(
                draftWorkout = workout,
                isDraftSaved = true,
                screen = AppScreen.PREVIEW,
                infoBanner = null,
                errorMessage = null,
            )
        }
    }

    fun toggleSaveDraft() {
        val draft = _uiState.value.draftWorkout ?: return
        val currentlySaved = _uiState.value.isDraftSaved
        if (currentlySaved) {
            storage.deleteWorkout(draft.id)
        } else {
            storage.saveWorkout(draft)
        }
        _uiState.update {
            it.copy(
                isDraftSaved = !currentlySaved,
                savedWorkouts = storage.getSavedWorkouts(),
            )
        }
    }

    fun deleteSavedWorkout(workoutId: String) {
        storage.deleteWorkout(workoutId)
        _uiState.update { state ->
            state.copy(
                savedWorkouts = storage.getSavedWorkouts(),
                isDraftSaved = if (state.draftWorkout?.id == workoutId) false else state.isDraftSaved,
            )
        }
    }

    fun startWorkout(context: Context, workout: TabataWorkout) {
        storage.saveWorkout(workout)
        _uiState.update {
            it.copy(
                draftWorkout = workout,
                isDraftSaved = true,
                savedWorkouts = storage.getSavedWorkouts(),
                screen = AppScreen.TIMER,
            )
        }
        TabataTimerController.startWorkout(context, workout)
    }

    fun pauseTimer(context: Context) {
        TabataTimerController.pause(context)
    }

    fun resumeTimer(context: Context) {
        TabataTimerController.resume(context)
    }

    fun skipTimerSegment(context: Context) {
        TabataTimerController.skipSegment(context)
    }

    fun stopTimer(context: Context) {
        TabataTimerController.stop(context)
        _uiState.update {
            it.copy(screen = if (it.draftWorkout != null) AppScreen.PREVIEW else AppScreen.HOME)
        }
    }

    fun finishAndGoHome() {
        TabataTimerController.reset()
        _uiState.update { it.copy(screen = AppScreen.HOME) }
    }

    fun repeatFinishedWorkout(context: Context) {
        val workout = timerState.value.workout ?: _uiState.value.draftWorkout ?: return
        startWorkout(context, workout)
    }

    fun backToHome() {
        _uiState.update { it.copy(screen = AppScreen.HOME, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettingsDialog = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun saveSettings(
        apiKey: String,
        model: String,
        ttsEnabled: Boolean,
        beepsEnabled: Boolean,
        vibrationEnabled: Boolean,
    ) {
        storage.geminiApiKey = apiKey
        storage.geminiModel = model
        storage.ttsEnabled = ttsEnabled
        storage.beepsEnabled = beepsEnabled
        storage.vibrationEnabled = vibrationEnabled

        val cleanKey = storage.geminiApiKey
        _uiState.update {
            it.copy(
                hasApiKey = cleanKey.isNotBlank(),
                apiKey = cleanKey,
                geminiModel = storage.geminiModel,
                ttsEnabled = ttsEnabled,
                beepsEnabled = beepsEnabled,
                vibrationEnabled = vibrationEnabled,
                showSettingsDialog = false,
            )
        }
    }

    fun openManualInput() {
        _uiState.update { it.copy(showManualInputDialog = true) }
    }

    fun closeManualInput() {
        _uiState.update { it.copy(showManualInputDialog = false) }
    }
}
