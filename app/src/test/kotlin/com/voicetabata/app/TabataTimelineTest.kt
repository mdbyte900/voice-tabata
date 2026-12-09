package com.voicetabata.app

import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.TimerPhase
import com.voicetabata.app.model.buildTimeline
import com.voicetabata.app.model.totalDurationSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabataTimelineTest {

    @Test
    fun classicEightRoundTimeline_hasPrepWorkRestWithoutTrailingRest() {
        val workout = TabataWorkout(
            title = "Classic Tabata",
            prepSeconds = 10,
            workSeconds = 20,
            restSeconds = 10,
            rounds = 8,
            exercises = listOf(
                TabataExercise("Burpees", "Explode up"),
                TabataExercise("Squats", "Chest tall"),
            ),
        )

        val timeline = workout.buildTimeline()

        // 1 prep + 8 work + 7 rest = 16 segments
        assertEquals(16, timeline.size)
        assertEquals(TimerPhase.PREP, timeline.first().phase)
        assertEquals(TimerPhase.WORK, timeline.last().phase)
        assertNull(timeline.last().nextExerciseName)

        // 10 + 8*20 + 7*10 = 240 seconds (4:00)
        assertEquals(240, workout.totalDurationSeconds())

        // Exercise rotation check
        val workSegments = timeline.filter { it.phase == TimerPhase.WORK }
        assertEquals(8, workSegments.size)
        assertEquals("Burpees", workSegments[0].exerciseName)
        assertEquals("Squats", workSegments[1].exerciseName)
        assertEquals("Burpees", workSegments[2].exerciseName)
        assertEquals("Squats", workSegments[7].exerciseName)
    }

    @Test
    fun zeroPrepAndZeroRest_producesOnlyWorkSegments() {
        val workout = TabataWorkout(
            title = "Nonstop",
            prepSeconds = 0,
            workSeconds = 30,
            restSeconds = 0,
            rounds = 3,
            exercises = listOf(TabataExercise("Plank")),
        )

        val timeline = workout.buildTimeline()
        assertEquals(3, timeline.size)
        assertEquals(90, workout.totalDurationSeconds())
        timeline.forEach { assertEquals(TimerPhase.WORK, it.phase) }
    }

    @Test
    fun emptyExercises_fallsBackSafely() {
        val workout = TabataWorkout(
            title = "Fallback",
            prepSeconds = 5,
            workSeconds = 20,
            restSeconds = 10,
            rounds = 2,
            exercises = emptyList(),
        )

        val timeline = workout.buildTimeline()
        assertEquals(4, timeline.size) // prep + work1 + rest1 + work2
        assertEquals("High Intensity", timeline[1].exerciseName)
    }
}
