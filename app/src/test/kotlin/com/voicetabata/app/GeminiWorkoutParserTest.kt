package com.voicetabata.app

import com.voicetabata.app.ai.GeminiWorkoutGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiWorkoutParserTest {

    @Test
    fun parseWorkoutJson_parsesValidStructuredPayload() {
        val json = """
            {
              "title": "Core Torch Tabata",
              "prepSeconds": 10,
              "workSeconds": 20,
              "restSeconds": 10,
              "rounds": 8,
              "exercises": [
                { "name": "Plank Hold", "cue": "Keep hips level and core tight" },
                { "name": "Mountain Climbers", "cue": "Drive knees fast" }
              ]
            }
        """.trimIndent()

        val workout = GeminiWorkoutGenerator.parseWorkoutJson(json, "core tabata")
        assertEquals("Core Torch Tabata", workout.title)
        assertEquals(10, workout.prepSeconds)
        assertEquals(20, workout.workSeconds)
        assertEquals(10, workout.restSeconds)
        assertEquals(8, workout.rounds)
        assertEquals(2, workout.exercises.size)
        assertEquals("Plank Hold", workout.exercises[0].name)
        assertEquals("core tabata", workout.sourcePrompt)
    }

    @Test
    fun parseWorkoutJson_clampsOutOfRangeValuesAndHandlesEmptyExercises() {
        val json = """
            ```json
            {
              "title": "   ",
              "prepSeconds": 999,
              "workSeconds": 1,
              "restSeconds": -5,
              "rounds": 120,
              "exercises": []
            }
            ```
        """.trimIndent()

        val workout = GeminiWorkoutGenerator.parseWorkoutJson(json, "extreme")
        assertEquals("Voice Tabata", workout.title)
        assertEquals(30, workout.prepSeconds)
        assertEquals(5, workout.workSeconds)
        assertEquals(0, workout.restSeconds)
        assertEquals(60, workout.rounds)
        assertTrue(workout.exercises.isNotEmpty())
    }
}
