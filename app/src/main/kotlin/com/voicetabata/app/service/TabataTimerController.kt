package com.voicetabata.app.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object TabataTimerController {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    internal fun updateState(newState: TimerState) {
        _state.value = newState
    }

    internal fun reset() {
        _state.value = TimerState()
    }

    fun startWorkout(context: Context, workout: TabataWorkout) {
        val intent = Intent(context, TabataTimerService::class.java).apply {
            action = TabataTimerService.ACTION_START
            putExtra(TabataTimerService.EXTRA_WORKOUT_JSON, serializeWorkout(workout))
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun pause(context: Context) {
        sendAction(context, TabataTimerService.ACTION_PAUSE)
    }

    fun resume(context: Context) {
        sendAction(context, TabataTimerService.ACTION_RESUME)
    }

    fun skipSegment(context: Context) {
        sendAction(context, TabataTimerService.ACTION_SKIP)
    }

    fun stop(context: Context) {
        sendAction(context, TabataTimerService.ACTION_STOP)
    }

    private fun sendAction(context: Context, action: String) {
        val intent = Intent(context, TabataTimerService::class.java).apply {
            this.action = action
        }
        context.startService(intent)
    }

    internal fun serializeWorkout(workout: TabataWorkout): String {
        val exArray = JSONArray()
        workout.exercises.forEach { ex ->
            exArray.put(
                JSONObject().apply {
                    put("name", ex.name)
                    put("cue", ex.cue)
                }
            )
        }
        return JSONObject().apply {
            put("id", workout.id)
            put("title", workout.title)
            put("prepSeconds", workout.prepSeconds)
            put("workSeconds", workout.workSeconds)
            put("restSeconds", workout.restSeconds)
            put("rounds", workout.rounds)
            put("exercises", exArray)
            put("sourcePrompt", workout.sourcePrompt)
            put("createdAtMillis", workout.createdAtMillis)
        }.toString()
    }

    internal fun deserializeWorkout(json: String): TabataWorkout? = runCatching {
        val obj = JSONObject(json)
        val exArray = obj.optJSONArray("exercises") ?: JSONArray()
        val exercises = buildList {
            for (i in 0 until exArray.length()) {
                val exObj = exArray.optJSONObject(i) ?: continue
                val name = exObj.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    add(TabataExercise(name, exObj.optString("cue", "").trim()))
                }
            }
        }
        TabataWorkout(
            id = obj.optString("id"),
            title = obj.optString("title", "Voice Tabata"),
            prepSeconds = obj.optInt("prepSeconds", 10),
            workSeconds = obj.optInt("workSeconds", 20),
            restSeconds = obj.optInt("restSeconds", 10),
            rounds = obj.optInt("rounds", 8),
            exercises = exercises,
            sourcePrompt = obj.optString("sourcePrompt", ""),
            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
        )
    }.getOrNull()
}
