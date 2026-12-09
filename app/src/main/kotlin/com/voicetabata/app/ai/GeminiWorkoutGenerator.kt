package com.voicetabata.app.ai

import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object GeminiWorkoutGenerator {

    private const val SYSTEM_PROMPT = """
You are an expert Tabata & HIIT coach creating concise, safe, practical workouts from a user's spoken request.
Rules:
1. Default to classic Tabata timing (10s prepSeconds, 20s workSeconds, 10s restSeconds, 8 rounds) unless the user asks for different timing or total duration.
2. If the user asks for a specific duration (e.g., "8 minute tabata"), pick rounds so total workout time matches closely (e.g., 16 rounds of 20s work / 10s rest = 8 minutes).
3. Keep exercise names short and clear (1 to 4 words) so text-to-speech announces them cleanly mid-workout.
4. Keep each exercise cue to 3 to 7 encouraging/form words (e.g., "Keep core tight and hips level").
5. Provide 2 to 8 distinct exercises that rotate cleanly across the rounds, or exactly the exercises the user named.
"""

    suspend fun generateWorkout(
        prompt: String,
        apiKey: String,
        model: String = "gemini-2.5-flash",
    ): Result<TabataWorkout> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifBlank { "gemini-2.5-flash" }

        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Spoken workout prompt is empty."))
        }
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Gemini API key is missing."))
        }

        var connection: HttpURLConnection? = null
        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", cleanKey)
            }

            val requestBody = buildRequestJson(cleanPrompt)
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            } ?: ""

            if (status !in 200..299) {
                val apiMsg = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                val message = apiMsg ?: "Gemini request failed with HTTP $status."
                return@withContext Result.failure(IllegalStateException(message))
            }

            val root = JSONObject(responseText)
            val candidates = root.optJSONArray("candidates")
                ?: return@withContext Result.failure(IllegalStateException("Gemini returned no workout candidates."))
            val firstCandidate = candidates.optJSONObject(0)
                ?: return@withContext Result.failure(IllegalStateException("Gemini returned an empty response."))
            val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
                ?: return@withContext Result.failure(IllegalStateException("Gemini returned no workout content."))

            val generatedText = buildString {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text", "") ?: "")
                }
            }.trim()

            if (generatedText.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Gemini returned an empty workout."))
            }

            Result.success(parseWorkoutJson(generatedText, cleanPrompt))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    internal fun buildRequestJson(userPrompt: String): JSONObject {
        val schema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("title", JSONObject().apply {
                        put("type", "STRING")
                        put("description", "Short catchy workout title")
                    })
                    put("prepSeconds", JSONObject().apply {
                        put("type", "INTEGER")
                        put("description", "Countdown before round 1 starts, typically 10")
                    })
                    put("workSeconds", JSONObject().apply {
                        put("type", "INTEGER")
                        put("description", "Work interval duration in seconds, classic Tabata is 20")
                    })
                    put("restSeconds", JSONObject().apply {
                        put("type", "INTEGER")
                        put("description", "Rest interval duration in seconds, classic Tabata is 10")
                    })
                    put("rounds", JSONObject().apply {
                        put("type", "INTEGER")
                        put("description", "Total number of work rounds, classic Tabata is 8")
                    })
                    put("exercises", JSONObject().apply {
                        put("type", "ARRAY")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put("name", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "Exercise name, 1 to 4 words")
                                        })
                                        put("cue", JSONObject().apply {
                                            put("type", "STRING")
                                            put("description", "Short spoken form cue, 3 to 7 words")
                                        })
                                    }
                                )
                                put("required", JSONArray().put("name").put("cue"))
                            }
                        )
                    })
                }
            )
            put(
                "required",
                JSONArray()
                    .put("title")
                    .put("prepSeconds")
                    .put("workSeconds")
                    .put("restSeconds")
                    .put("rounds")
                    .put("exercises")
            )
        }

        return JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().apply {
                    put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT.trim()))
                    )
                }
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("responseSchema", schema)
                    put("temperature", 0.4)
                }
            )
        }
    }

    fun parseWorkoutJson(jsonText: String, sourcePrompt: String): TabataWorkout {
        val sanitized = jsonText.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val obj = JSONObject(sanitized)
        val title = obj.optString("title", "").trim().ifBlank { "Voice Tabata" }
        val prepSeconds = obj.optInt("prepSeconds", 10).coerceIn(0, 30)
        val workSeconds = obj.optInt("workSeconds", 20).coerceIn(5, 300)
        val restSeconds = obj.optInt("restSeconds", 10).coerceIn(0, 180)
        val rounds = obj.optInt("rounds", 8).coerceIn(1, 60)

        val exArray = obj.optJSONArray("exercises") ?: JSONArray()
        val parsedExercises = buildList {
            for (i in 0 until exArray.length()) {
                val item = exArray.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                val cue = item.optString("cue", "").trim()
                if (name.isNotEmpty()) {
                    add(TabataExercise(name = name, cue = cue.ifBlank { "Strong steady pace" }))
                }
            }
        }.ifEmpty {
            listOf(
                TabataExercise("Jumping Jacks", "Light on your feet"),
                TabataExercise("Bodyweight Squats", "Chest up, drive through heels"),
                TabataExercise("Push-Ups", "Keep core tight"),
                TabataExercise("Mountain Climbers", "Drive knees fast"),
            )
        }

        return TabataWorkout(
            title = title,
            prepSeconds = prepSeconds,
            workSeconds = workSeconds,
            restSeconds = restSeconds,
            rounds = rounds,
            exercises = parsedExercises,
            sourcePrompt = sourcePrompt,
        )
    }
}
