package com.voicetabata.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.formatDuration
import com.voicetabata.app.model.totalDurationSeconds
import com.voicetabata.app.ui.theme.BorderSubtle
import com.voicetabata.app.ui.theme.PhasePrep
import com.voicetabata.app.ui.theme.PhaseRest
import com.voicetabata.app.ui.theme.PhaseWork
import com.voicetabata.app.ui.theme.SurfaceDark
import com.voicetabata.app.ui.theme.TextPrimary
import com.voicetabata.app.ui.theme.TextSecondary
import com.voicetabata.app.ui.theme.VoiceTabataTheme

@Composable
fun WorkoutPreviewScreen(
    workout: TabataWorkout,
    isSaved: Boolean,
    infoBanner: String?,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onSpeakAgain: () -> Unit,
    onStartWorkout: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SurfaceDark),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                )
            }

            Text(
                text = "Workout Ready",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
            )

            IconButton(
                onClick = onToggleSave,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SurfaceDark),
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isSaved) "Saved" else "Save workout",
                    tint = if (isSaved) PhaseWork else TextPrimary,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!infoBanner.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PhasePrep.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PhasePrep.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = infoBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = PhasePrep,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            item {
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                )
                if (workout.sourcePrompt.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "\"${workout.sourcePrompt}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatChip(
                        label = "WORK",
                        value = "${workout.workSeconds}s",
                        accent = PhaseWork,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = "REST",
                        value = "${workout.restSeconds}s",
                        accent = PhaseRest,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = "ROUNDS",
                        value = "${workout.rounds}",
                        accent = PhasePrep,
                        modifier = Modifier.weight(1f),
                    )
                    StatChip(
                        label = "TOTAL",
                        value = formatDuration(workout.totalDurationSeconds()),
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Text(
                    text = "Exercises (${workout.exercises.size} rotating across ${workout.rounds} rounds)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            itemsIndexed(workout.exercises) { index, exercise ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, BorderSubtle),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(PhaseWork.copy(alpha = 0.16f)),
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PhaseWork,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exercise.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            if (exercise.cue.isNotBlank()) {
                                Text(
                                    text = exercise.cue,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom CTA Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onSpeakAgain,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(58.dp),
            ) {
                Icon(imageVector = Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Speak Again")
            }

            Button(
                onClick = onStartWorkout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PhaseWork,
                    contentColor = Color(0xFF04140A),
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
            ) {
                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "START WORKOUT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun StatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutPreviewScreenPreview() {
    VoiceTabataTheme {
        WorkoutPreviewScreen(
            workout = TabataWorkout(
                title = "Core Blaster Tabata",
                prepSeconds = 10,
                workSeconds = 20,
                restSeconds = 10,
                rounds = 8,
                exercises = listOf(
                    TabataExercise("Plank Hold", "Brace your core and keep hips level"),
                    TabataExercise("Mountain Climbers", "Drive knees fast"),
                    TabataExercise("Bicycle Crunches", "Rotate shoulders cleanly"),
                ),
                sourcePrompt = "Give me an 8-round core tabata with planks",
            ),
            isSaved = false,
            infoBanner = null,
            onBack = {},
            onToggleSave = {},
            onSpeakAgain = {},
            onStartWorkout = {},
        )
    }
}
