package com.voicetabata.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voicetabata.app.model.TabataExercise
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.TimerPhase
import com.voicetabata.app.model.TimerState
import com.voicetabata.app.model.buildTimeline
import com.voicetabata.app.model.formatDuration
import com.voicetabata.app.ui.theme.BorderSubtle
import com.voicetabata.app.ui.theme.DangerRed
import com.voicetabata.app.ui.theme.PhaseComplete
import com.voicetabata.app.ui.theme.PhasePrep
import com.voicetabata.app.ui.theme.PhaseRest
import com.voicetabata.app.ui.theme.PhaseWork
import com.voicetabata.app.ui.theme.SurfaceDark
import com.voicetabata.app.ui.theme.SurfaceElevated
import com.voicetabata.app.ui.theme.TextPrimary
import com.voicetabata.app.ui.theme.TextSecondary
import com.voicetabata.app.ui.theme.VoiceTabataTheme

@Composable
fun TimerScreen(
    timerState: TimerState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onRepeat: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (timerState.isFinished) {
        WorkoutCompletedView(
            timerState = timerState,
            onRepeat = onRepeat,
            onDone = onDone,
        )
        return
    }

    val segment = timerState.currentSegment
    val targetColor = when (timerState.currentPhase) {
        TimerPhase.WORK -> PhaseWork
        TimerPhase.REST -> PhaseRest
        TimerPhase.PREP -> PhasePrep
        TimerPhase.COMPLETED -> PhaseComplete
    }
    val phaseColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 350),
        label = "phaseColor",
    )

    val phaseLabel = when (timerState.currentPhase) {
        TimerPhase.WORK -> "WORK"
        TimerPhase.REST -> "REST"
        TimerPhase.PREP -> "GET READY"
        TimerPhase.COMPLETED -> "DONE"
    }

    val totalProgress = if (timerState.totalSeconds > 0) {
        (timerState.elapsedSeconds.toFloat() / timerState.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val segmentDuration = segment?.durationSeconds?.coerceAtLeast(1) ?: 1
    val segmentSweepFraction = (timerState.secondsRemaining.toFloat() / segmentDuration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Header + overall progress
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timerState.workout?.title ?: "Voice Tabata",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                )
                if (segment != null) {
                    Text(
                        text = "Round ${segment.roundIndex} / ${segment.totalRounds}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { totalProgress },
                color = phaseColor,
                trackColor = SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Elapsed ${formatDuration(timerState.elapsedSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = "Total ${formatDuration(timerState.totalSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }

        // Phase pill + exercise + countdown ring
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = phaseColor.copy(alpha = 0.18f),
                border = BorderStroke(1.5.dp, phaseColor),
            ) {
                Text(
                    text = if (timerState.isPaused) "$phaseLabel • PAUSED" else phaseLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = phaseColor,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }

            Text(
                text = segment?.exerciseName ?: "Ready",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )

            val cueText = segment?.cue
            if (!cueText.isNullOrBlank()) {
                Text(
                    text = cueText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(230.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 16.dp.toPx()
                    drawArc(
                        color = SurfaceElevated,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = phaseColor,
                        startAngle = -90f,
                        sweepAngle = 360f * segmentSweepFraction,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (timerState.secondsRemaining >= 60) {
                            formatDuration(timerState.secondsRemaining)
                        } else {
                            timerState.secondsRemaining.toString()
                        },
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary,
                    )
                    Text(
                        text = "SEC",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Next up + Bottom Controls
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val nextName = segment?.nextExerciseName
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceDark,
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "NEXT UP",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = nextName ?: "Workout Finish",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Stop
                Surface(
                    onClick = onStop,
                    shape = CircleShape,
                    color = DangerRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop workout",
                            tint = DangerRed,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                // Pause / Resume
                Surface(
                    onClick = { if (timerState.isPaused) onResume() else onPause() },
                    shape = CircleShape,
                    color = phaseColor,
                    modifier = Modifier.size(86.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (timerState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (timerState.isPaused) "Resume" else "Pause",
                            tint = Color(0xFF04140A),
                            modifier = Modifier.size(42.dp),
                        )
                    }
                }

                // Skip
                Surface(
                    onClick = onSkip,
                    shape = CircleShape,
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Skip interval",
                            tint = TextPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutCompletedView(
    timerState: TimerState,
    onRepeat: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = PhaseComplete,
            modifier = Modifier.size(92.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Workout Complete!",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${timerState.workout?.title ?: "Voice Tabata"} • ${timerState.workout?.rounds ?: 0} rounds • ${formatDuration(timerState.totalSeconds)}",
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(36.dp))
        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(
                containerColor = PhaseWork,
                contentColor = Color(0xFF04140A),
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            Text("Done", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onRepeat,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Repeat Workout", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true)
@Composable
private fun TimerScreenPreview() {
    val sampleWorkout = TabataWorkout(
        title = "Leg Burn Tabata",
        exercises = listOf(
            TabataExercise("Jump Squats", "Land soft and explode up"),
            TabataExercise("Reverse Lunges", "Keep torso tall"),
        ),
    )
    val timeline = sampleWorkout.buildTimeline()
    VoiceTabataTheme {
        TimerScreen(
            timerState = TimerState(
                workout = sampleWorkout,
                segments = timeline,
                currentSegmentIndex = 1,
                secondsRemaining = 14,
                isRunning = true,
                isPaused = false,
                isFinished = false,
                elapsedSeconds = 16,
                totalSeconds = timeline.sumOf { it.durationSeconds },
            ),
            onPause = {},
            onResume = {},
            onSkip = {},
            onStop = {},
            onRepeat = {},
            onDone = {},
        )
    }
}
