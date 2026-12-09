package com.voicetabata.app

import com.voicetabata.app.ai.OfflineWorkoutParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineWorkoutParserTest {

    @Test
    fun parse_explicitTimingsAndExercises() {
        val workout = OfflineWorkoutParser.parse("20 on 10 off 8 rounds: burpees, squats, pushups")
        assertEquals(20, workout.workSeconds)
        assertEquals(10, workout.restSeconds)
        assertEquals(8, workout.rounds)
        assertEquals(3, workout.exercises.size)
        assertEquals("Burpees", workout.exercises[0].name)
        assertEquals("Squats", workout.exercises[1].name)
        assertEquals("Pushups", workout.exercises[2].name)
    }

    @Test
    fun parse_durationInMinutesCalculatesRounds() {
        val workout = OfflineWorkoutParser.parse("8 minute leg tabata")
        assertEquals(20, workout.workSeconds)
        assertEquals(10, workout.restSeconds)
        // 8 * 60 / 30 = 16 rounds
        assertEquals(16, workout.rounds)
        assertEquals("Leg Burn Tabata", workout.title)
        assertTrue(workout.exercises.isNotEmpty())
    }

    @Test
    fun parse_vaguePromptUsesClassicDefaults() {
        val workout = OfflineWorkoutParser.parse("give me a quick workout")
        assertEquals(20, workout.workSeconds)
        assertEquals(10, workout.restSeconds)
        assertEquals(8, workout.rounds)
        assertTrue(workout.exercises.size >= 3)
    }
}
