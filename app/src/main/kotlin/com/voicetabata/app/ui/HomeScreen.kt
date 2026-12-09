package com.voicetabata.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.formatDuration
import com.voicetabata.app.model.totalDurationSeconds
import com.voicetabata.app.speech.SpeechUiState
import com.voicetabata.app.ui.theme.BorderSubtle
import com.voicetabata.app.ui.theme.DangerRed
import com.voicetabata.app.ui.theme.PhasePrep
import com.voicetabata.app.ui.theme.PhaseWork
import com.voicetabata.app.ui.theme.SurfaceDark
import com.voicetabata.app.ui.theme.SurfaceElevated
import com.voicetabata.app.ui.theme.TextPrimary
import com.voicetabata.app.ui.theme.TextSecondary
import com.voicetabata.app.ui.theme.VoiceTabataTheme

@Composable
fun HomeScreen(
    uiState: MainUiState,
    speechState: SpeechUiState,
    onMicClick: () -> Unit,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenManualInput: () -> Unit,
    onCloseManualInput: () -> Unit,
    onSubmitManualPrompt: (String) -> Unit,
    onUseOfflineFallback: () -> Unit,
    onDismissError: () -> Unit,
    onOpenSavedWorkout: (TabataWorkout) -> Unit,
    onDeleteSavedWorkout: (String) -> Unit,
) {
    val isListening = speechState is SpeechUiState.Listening

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Voice Tabata",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (uiState.hasApiKey) {
                        PhaseWork.copy(alpha = 0.16f)
                    } else {
                        PhasePrep.copy(alpha = 0.16f)
                    },
                    modifier = Modifier.clickable { onOpenSettings() },
                ) {
                    Text(
                        text = if (uiState.hasApiKey) "Gemini AI Ready" else "Offline Mode • Tap to add API key",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.hasApiKey) PhaseWork else PhasePrep,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SurfaceDark),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = TextPrimary,
                )
            }
        }

        // Main Scrollable Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                VoiceMicHero(
                    isListening = isListening,
                    isGenerating = uiState.isGenerating,
                    transcript = (speechState as? SpeechUiState.Listening)?.transcript.orEmpty(),
                    lastPrompt = uiState.lastPrompt,
                    onMicClick = onMicClick,
                    onStopRecording = onStopRecording,
                    onCancelRecording = onCancelRecording,
                )
            }

            // Speech or Gemini errors
            val activeError = uiState.errorMessage ?: (speechState as? SpeechUiState.Error)?.message
            if (!activeError.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DangerRed.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = activeError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (uiState.errorMessage != null && uiState.lastPrompt.isNotBlank()) {
                                    OutlinedButton(onClick = onUseOfflineFallback) {
                                        Text("Use Offline Parser")
                                    }
                                }
                                TextButton(onClick = onDismissError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }

            // Prompt suggestions + fallback type button
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Try saying:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    PromptExampleChip(
                        text = "\"Give me an 8-minute core Tabata with planks\"",
                        onClick = { onSubmitManualPrompt("Give me an 8-minute core Tabata with planks") },
                    )
                    PromptExampleChip(
                        text = "\"20 on 10 off, 8 rounds: burpees, squats, push-ups\"",
                        onClick = { onSubmitManualPrompt("20 on 10 off, 8 rounds: burpees, squats, push-ups") },
                    )
                    TextButton(onClick = onOpenManualInput) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Type workout instead")
                    }
                }
            }

            // Saved Workouts
            if (uiState.savedWorkouts.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Recent & Saved Workouts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${uiState.savedWorkouts.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                }

                items(uiState.savedWorkouts, key = { it.id }) { workout ->
                    SavedWorkoutCard(
                        workout = workout,
                        onOpen = { onOpenSavedWorkout(workout) },
                        onDelete = { onDeleteSavedWorkout(workout.id) },
                    )
                }
            }
        }
    }

    if (uiState.showManualInputDialog) {
        ManualWorkoutDialog(
            initialText = uiState.lastPrompt,
            onDismiss = onCloseManualInput,
            onSubmit = onSubmitManualPrompt,
        )
    }
}

@Composable
private fun VoiceMicHero(
    isListening: Boolean,
    isGenerating: Boolean,
    transcript: String,
    lastPrompt: String,
    onMicClick: () -> Unit,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(196.dp),
        ) {
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size(176.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(PhaseWork.copy(alpha = 0.22f))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .clip(CircleShape)
                        .background(PhaseWork.copy(alpha = 0.08f))
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isListening) PhaseWork else SurfaceElevated,
                border = BorderStroke(
                    width = 2.dp,
                    color = if (isListening) PhaseWork else PhaseWork.copy(alpha = 0.65f),
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(148.dp)
                    .clip(CircleShape)
                    .clickable(
                        enabled = !isGenerating,
                        onClick = if (isListening) onStopRecording else onMicClick,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = PhaseWork,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(48.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Tap to speak workout",
                            tint = if (isListening) Color(0xFF04140A) else PhaseWork,
                            modifier = Modifier.size(60.dp),
                        )
                    }
                }
            }
        }

        when {
            isGenerating -> {
                Text(
                    text = "Building your Tabata...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PhaseWork,
                )
                if (lastPrompt.isNotBlank()) {
                    Text(
                        text = "\"$lastPrompt\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            isListening -> {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = DangerRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "Recording continuously...",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = DangerRed,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = transcript.ifBlank { "Speak your workout... pause anytime, I'll keep listening until you tap Stop Recording." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (transcript.isBlank()) TextSecondary else TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                    )
                }

                Button(
                    onClick = onStopRecording,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerRed,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Stop Recording",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                TextButton(onClick = onCancelRecording) {
                    Text("Cancel", color = TextSecondary)
                }
            }
            else -> {
                Text(
                    text = "Tap & Say Your Workout",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )
                Text(
                    text = "No typing needed. Just speak timing, duration, or exercises.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PromptExampleChip(
    text: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SavedWorkoutCard(
    workout: TabataWorkout,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, BorderSubtle),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(PhaseWork.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = PhaseWork,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${workout.rounds} rounds • ${workout.workSeconds}s/${workout.restSeconds}s • ${formatDuration(workout.totalDurationSeconds())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete saved workout",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ManualWorkoutDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Describe Your Workout", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("e.g. 20 on 10 off, 8 rounds: squats, burpees") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PhaseWork),
            ) {
                Text("Create Workout", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    VoiceTabataTheme {
        HomeScreen(
            uiState = MainUiState(
                hasApiKey = true,
                savedWorkouts = listOf(
                    TabataWorkout(
                        title = "Morning Full Body Tabata",
                        exercises = listOf(
                            TabataExercise("Burpees", "Explode up"),
                            TabataExercise("Squats", "Chest tall"),
                        ),
                    )
                ),
            ),
            speechState = SpeechUiState.Idle,
            onMicClick = {},
            onStopRecording = {},
            onCancelRecording = {},
            onOpenSettings = {},
            onOpenManualInput = {},
            onCloseManualInput = {},
            onSubmitManualPrompt = {},
            onUseOfflineFallback = {},
            onDismissError = {},
            onOpenSavedWorkout = {},
            onDeleteSavedWorkout = {},
        )
    }
}
