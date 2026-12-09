package com.voicetabata.app.ai

import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import kotlin.math.roundToInt

object OfflineWorkoutParser {

    private val knownExercises = linkedMapOf(
        "burpee" to TabataExercise("Burpees", "Explode up on every rep"),
        "squat" to TabataExercise("Squats", "Sit back and drive through heels"),
        "pushup" to TabataExercise("Push-Ups", "Keep your body in a straight line"),
        "push-up" to TabataExercise("Push-Ups", "Keep your body in a straight line"),
        "push up" to TabataExercise("Push-Ups", "Keep your body in a straight line"),
        "plank" to TabataExercise("Plank Hold", "Brace your core and glutes"),
        "lunge" to TabataExercise("Lunges", "Keep front knee steady"),
        "jumping jack" to TabataExercise("Jumping Jacks", "Stay light on your toes"),
        "mountain climber" to TabataExercise("Mountain Climbers", "Drive knees fast, hips low"),
        "high knee" to TabataExercise("High Knees", "Pump arms and lift knees"),
        "crunch" to TabataExercise("Crunches", "Exhale as you lift"),
        "sit up" to TabataExercise("Sit-Ups", "Controlled up and down"),
        "situp" to TabataExercise("Sit-Ups", "Controlled up and down"),
        "jump squat" to TabataExercise("Jump Squats", "Land softly and spring up"),
        "bicycle" to TabataExercise("Bicycle Crunches", "Rotate shoulders, not just elbows"),
        "flutter kick" to TabataExercise("Flutter Kicks", "Keep lower back pressed down"),
        "Russian twist" to TabataExercise("Russian Twists", "Control the rotation"),
        "russian twist" to TabataExercise("Russian Twists", "Control the rotation"),
        "kettlebell" to TabataExercise("Kettlebell Swings", "Snap hips, keep back flat"),
        "sprint" to TabataExercise("Sprints", "All-out effort"),
    )

    fun parse(prompt: String): TabataWorkout {
        val clean = prompt.trim()
        val lower = clean.lowercase()

        var workSeconds = 20
        var restSeconds = 10

        val slashMatch = Regex("""\b(\d{1,3})\s*/\s*(\d{1,3})\b""").find(lower)
        val onOffMatch = Regex("""\b(\d{1,3})\s*(?:s|sec|secs|seconds?)?\s*(?:on|work)\b.*?\b(\d{1,3})\s*(?:s|sec|secs|seconds?)?\s*(?:off|rest)\b""").find(lower)
        val workOnlyMatch = Regex("""\b(\d{1,3})\s*(?:s|sec|secs|seconds?)?\s*(?:on|work)\b""").find(lower)
        val restOnlyMatch = Regex("""\b(\d{1,3})\s*(?:s|sec|secs|seconds?)?\s*(?:off|rest)\b""").find(lower)

        when {
            onOffMatch != null -> {
                workSeconds = onOffMatch.groupValues[1].toInt().coerceIn(5, 300)
                restSeconds = onOffMatch.groupValues[2].toInt().coerceIn(0, 180)
            }
            slashMatch != null -> {
                workSeconds = slashMatch.groupValues[1].toInt().coerceIn(5, 300)
                restSeconds = slashMatch.groupValues[2].toInt().coerceIn(0, 180)
            }
            else -> {
                workOnlyMatch?.let { workSeconds = it.groupValues[1].toInt().coerceIn(5, 300) }
                restOnlyMatch?.let { restSeconds = it.groupValues[1].toInt().coerceIn(0, 180) }
            }
        }

        val roundsMatch = Regex("""\b(\d{1,2})\s*(?:rounds?|sets?|intervals?)\b""").find(lower)
        val minutesMatch = Regex("""\b(\d{1,2})\s*(?:min|mins|minutes?)\b""").find(lower)

        val rounds = when {
            roundsMatch != null -> roundsMatch.groupValues[1].toInt().coerceIn(1, 60)
            minutesMatch != null -> {
                val targetSecs = minutesMatch.groupValues[1].toInt() * 60
                val cycle = (workSeconds + restSeconds).coerceAtLeast(1)
                (targetSecs.toDouble() / cycle).roundToInt().coerceIn(1, 60)
            }
            else -> 8
        }

        val exercises = extractExercises(clean, lower)
        val title = buildTitle(lower, exercises)

        return TabataWorkout(
            title = title,
            prepSeconds = 10,
            workSeconds = workSeconds,
            restSeconds = restSeconds,
            rounds = rounds,
            exercises = exercises,
            sourcePrompt = clean,
        )
    }

    private fun extractExercises(original: String, lower: String): List<TabataExercise> {
        val afterDelimiter = Regex("""(?:[:]|with|of|exercises?)\s+(.+)$""", RegexOption.IGNORE_CASE)
            .find(original)
            ?.groupValues
            ?.getOrNull(1)

        if (!afterDelimiter.isNullOrBlank()) {
            val parts = afterDelimiter
                .split(Regex("""\s*(?:,|and|then|\+)\s*""", RegexOption.IGNORE_CASE))
                .map { it.trim().trimEnd('.', '!', '?') }
                .filter { it.length in 2..36 }
                .filterNot { it.matches(Regex("""^\d+\s*(rounds?|sets?|minutes?|mins?|sec|seconds?)$""", RegexOption.IGNORE_CASE)) }
                .distinctBy { it.lowercase() }

            if (parts.isNotEmpty()) {
                return parts.map { raw ->
                    val matchedCue = knownExercises.entries
                        .firstOrNull { raw.lowercase().contains(it.key) }
                        ?.value
                        ?.cue ?: "Push hard with good form"
                    val formattedName = raw.split(Regex("""\s+"""))
                        .joinToString(" ") { word ->
                            word.replaceFirstChar { ch -> ch.uppercase() }
                        }
                    TabataExercise(name = formattedName, cue = matchedCue)
                }
            }
        }

        val matchedKnown = knownExercises.entries
            .filter { lower.contains(it.key) }
            .map { it.value }
            .distinctBy { it.name }
        if (matchedKnown.isNotEmpty()) return matchedKnown

        return when {
            lower.contains("leg") || lower.contains("lower") -> listOf(
                TabataExercise("Bodyweight Squats", "Sit deep and drive up"),
                TabataExercise("Reverse Lunges", "Keep torso tall"),
                TabataExercise("Jump Squats", "Land soft on midfoot"),
                TabataExercise("Glute Bridges", "Squeeze at the top"),
            )
            lower.contains("core") || lower.contains("abs") -> listOf(
                TabataExercise("Plank Hold", "Brace your core tight"),
                TabataExercise("Mountain Climbers", "Keep hips level"),
                TabataExercise("Bicycle Crunches", "Steady controlled twists"),
                TabataExercise("Flutter Kicks", "Keep lower back flat"),
            )
            lower.contains("upper") || lower.contains("arm") || lower.contains("chest") -> listOf(
                TabataExercise("Push-Ups", "Elbows at 45 degrees"),
                TabataExercise("Shoulder Taps", "Resist hip sway"),
                TabataExercise("Tricep Dips", "Lower with control"),
                TabataExercise("Plank Up-Downs", "Keep core braced"),
            )
            else -> listOf(
                TabataExercise("Jumping Jacks", "Light on your toes"),
                TabataExercise("Bodyweight Squats", "Drive through your heels"),
                TabataExercise("Push-Ups", "Keep core tight"),
                TabataExercise("Mountain Climbers", "Fast knees, steady hands"),
            )
        }
    }

    private fun buildTitle(lower: String, exercises: List<TabataExercise>): String = when {
        lower.contains("leg") -> "Leg Burn Tabata"
        lower.contains("core") || lower.contains("abs") -> "Core Blaster Tabata"
        lower.contains("upper") || lower.contains("arm") -> "Upper Body Tabata"
        lower.contains("cardio") || lower.contains("fat") -> "Cardio HIIT Tabata"
        exercises.size == 1 -> "${exercises.first().name} Tabata"
        else -> "Custom Voice Tabata"
    }
}
