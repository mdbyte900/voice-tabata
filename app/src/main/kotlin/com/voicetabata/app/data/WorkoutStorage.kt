package com.voicetabata.app.data

import android.content.Context
import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import org.json.JSONArray
import org.json.JSONObject

class WorkoutStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var geminiApiKey: String
        get() = prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_API_KEY, value.trim()).apply()

    var geminiModel: String
        get() = prefs.getString(KEY_MODEL, DEFAULT_MODEL)?.ifBlank { DEFAULT_MODEL } ?: DEFAULT_MODEL
        set(value) = prefs.edit().putString(KEY_MODEL, value.trim().ifBlank { DEFAULT_MODEL }).apply()

    var ttsEnabled: Boolean
        get() = prefs.getBoolean(KEY_TTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_TTS_ENABLED, value).apply()

    var beepsEnabled: Boolean
        get() = prefs.getBoolean(KEY_BEEPS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_BEEPS_ENABLED, value).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, value).apply()

    fun getSavedWorkouts(): List<TabataWorkout> {
        val raw = prefs.getString(KEY_SAVED_WORKOUTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(fromJson(obj))
                }
            }.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    fun saveWorkout(workout: TabataWorkout) {
        val existing = getSavedWorkouts().filterNot { it.id == workout.id }
        val updated = (listOf(workout) + existing).take(MAX_SAVED_WORKOUTS)
        val array = JSONArray()
        updated.forEach { array.put(toJson(it)) }
        prefs.edit().putString(KEY_SAVED_WORKOUTS, array.toString()).apply()
    }

    fun deleteWorkout(workoutId: String) {
        val updated = getSavedWorkouts().filterNot { it.id == workoutId }
        val array = JSONArray()
        updated.forEach { array.put(toJson(it)) }
        prefs.edit().putString(KEY_SAVED_WORKOUTS, array.toString()).apply()
    }

    private fun toJson(workout: TabataWorkout): JSONObject {
        val exercisesArray = JSONArray()
        workout.exercises.forEach { ex ->
            exercisesArray.put(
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
            put("exercises", exercisesArray)
            put("sourcePrompt", workout.sourcePrompt)
            put("createdAtMillis", workout.createdAtMillis)
        }
    }

    private fun fromJson(obj: JSONObject): TabataWorkout {
        val exArray = obj.optJSONArray("exercises") ?: JSONArray()
        val exercises = buildList {
            for (i in 0 until exArray.length()) {
                val exObj = exArray.optJSONObject(i) ?: continue
                val name = exObj.optString("name", "").trim()
                if (name.isNotEmpty()) {
                    add(TabataExercise(name = name, cue = exObj.optString("cue", "").trim()))
                }
            }
        }
        return TabataWorkout(
            id = obj.optString("id"),
            title = obj.optString("title", "Tabata Workout"),
            prepSeconds = obj.optInt("prepSeconds", 10),
            workSeconds = obj.optInt("workSeconds", 20),
            restSeconds = obj.optInt("restSeconds", 10),
            rounds = obj.optInt("rounds", 8),
            exercises = exercises,
            sourcePrompt = obj.optString("sourcePrompt", ""),
            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
        )
    }

    companion object {
        private const val PREFS_NAME = "voice_tabata_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_MODEL = "gemini_model"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_BEEPS_ENABLED = "beeps_enabled"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_SAVED_WORKOUTS = "saved_workouts"
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        private const val MAX_SAVED_WORKOUTS = 30
    }
}
