package com.voicetabata.app.model

import java.util.UUID

data class TabataExercise(
    val name: String,
    val cue: String = "",
)

data class TabataWorkout(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val prepSeconds: Int = 10,
    val workSeconds: Int = 20,
    val restSeconds: Int = 10,
    val rounds: Int = 8,
    val exercises: List<TabataExercise>,
    val sourcePrompt: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

enum class TimerPhase {
    PREP,
    WORK,
    REST,
    COMPLETED,
}

data class TimerSegment(
    val phase: TimerPhase,
    val exerciseName: String,
    val cue: String,
    val nextExerciseName: String?,
    val durationSeconds: Int,
    val roundIndex: Int,
    val totalRounds: Int,
)

data class TimerState(
    val workout: TabataWorkout? = null,
    val segments: List<TimerSegment> = emptyList(),
    val currentSegmentIndex: Int = 0,
    val secondsRemaining: Int = 0,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isFinished: Boolean = false,
    val elapsedSeconds: Int = 0,
    val totalSeconds: Int = 0,
) {
    val currentSegment: TimerSegment?
        get() = segments.getOrNull(currentSegmentIndex)

    val currentPhase: TimerPhase
        get() = when {
            isFinished -> TimerPhase.COMPLETED
            else -> currentSegment?.phase ?: TimerPhase.PREP
        }
}

fun TabataWorkout.buildTimeline(): List<TimerSegment> {
    val safeExercises = exercises.ifEmpty {
        listOf(TabataExercise("High Intensity", "Give it your all"))
    }
    val safeRounds = rounds.coerceAtLeast(1)
    val safeWork = workSeconds.coerceAtLeast(1)
    val safePrep = prepSeconds.coerceAtLeast(0)
    val safeRest = restSeconds.coerceAtLeast(0)

    val timeline = mutableListOf<TimerSegment>()
    if (safePrep > 0) {
        timeline.add(
            TimerSegment(
                phase = TimerPhase.PREP,
                exerciseName = safeExercises[0].name,
                cue = "Get ready",
                nextExerciseName = safeExercises[0].name,
                durationSeconds = safePrep,
                roundIndex = 1,
                totalRounds = safeRounds,
            )
        )
    }

    for (round in 1..safeRounds) {
        val current = safeExercises[(round - 1) % safeExercises.size]
        val next = if (round < safeRounds) safeExercises[round % safeExercises.size] else null

        timeline.add(
            TimerSegment(
                phase = TimerPhase.WORK,
                exerciseName = current.name,
                cue = current.cue.ifBlank { "Push hard!" },
                nextExerciseName = next?.name,
                durationSeconds = safeWork,
                roundIndex = round,
                totalRounds = safeRounds,
            )
        )

        if (round < safeRounds && safeRest > 0) {
            timeline.add(
                TimerSegment(
                    phase = TimerPhase.REST,
                    exerciseName = "Rest",
                    cue = "Catch your breath",
                    nextExerciseName = next?.name,
                    durationSeconds = safeRest,
                    roundIndex = round,
                    totalRounds = safeRounds,
                )
            )
        }
    }
    return timeline
}

fun TabataWorkout.totalDurationSeconds(): Int = buildTimeline().sumOf { it.durationSeconds }

fun formatDuration(totalSeconds: Int): String {
    val clamped = totalSeconds.coerceAtLeast(0)
    val minutes = clamped / 60
    val seconds = clamped % 60
    return "%02d:%02d".format(minutes, seconds)
}
