package com.voicetabata.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.voicetabata.app.MainActivity
import com.voicetabata.app.audio.AudioCueSettings
import com.voicetabata.app.audio.WorkoutAudioEngine
import com.voicetabata.app.data.WorkoutStorage
import com.voicetabata.app.model.TabataWorkout
import com.voicetabata.app.model.TimerPhase
import com.voicetabata.app.model.TimerSegment
import com.voicetabata.app.model.TimerState
import com.voicetabata.app.model.buildTimeline
import com.voicetabata.app.model.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TabataTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var finishCleanupJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private lateinit var storage: WorkoutStorage
    private lateinit var audioEngine: WorkoutAudioEngine
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        storage = WorkoutStorage(this)
        audioEngine = WorkoutAudioEngine(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val json = intent.getStringExtra(EXTRA_WORKOUT_JSON)
                val workout = json?.let { TabataTimerController.deserializeWorkout(it) }
                if (workout != null) {
                    startWorkout(workout)
                }
            }
            ACTION_PAUSE -> pauseWorkout()
            ACTION_RESUME -> resumeWorkout()
            ACTION_SKIP -> skipSegment()
            ACTION_STOP -> stopWorkout()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        timerJob?.cancel()
        finishCleanupJob?.cancel()
        releaseWakeLock()
        audioEngine.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun currentAudioSettings(): AudioCueSettings = AudioCueSettings(
        ttsEnabled = storage.ttsEnabled,
        beepsEnabled = storage.beepsEnabled,
        vibrationEnabled = storage.vibrationEnabled,
    )

    private fun startWorkout(workout: TabataWorkout) {
        finishCleanupJob?.cancel()
        timerJob?.cancel()

        val timeline = workout.buildTimeline()
        val totalSeconds = timeline.sumOf { it.durationSeconds }
        val firstSegment = timeline.firstOrNull() ?: return

        val initialState = TimerState(
            workout = workout,
            segments = timeline,
            currentSegmentIndex = 0,
            secondsRemaining = firstSegment.durationSeconds,
            isRunning = true,
            isPaused = false,
            isFinished = false,
            elapsedSeconds = 0,
            totalSeconds = totalSeconds,
        )

        TabataTimerController.updateState(initialState)
        startInForeground(buildNotification(initialState))
        acquireWakeLock(totalSeconds * 1000L + 5 * 60_000L)
        announceSegmentStart(firstSegment)
        launchTicker()
    }

    private fun pauseWorkout() {
        val current = TabataTimerController.state.value
        if (!current.isRunning || current.isPaused || current.isFinished) return
        timerJob?.cancel()
        releaseWakeLock()
        val paused = current.copy(isPaused = true)
        TabataTimerController.updateState(paused)
        notificationManager.notify(NOTIFICATION_ID, buildNotification(paused))
    }

    private fun resumeWorkout() {
        val current = TabataTimerController.state.value
        if (!current.isRunning || !current.isPaused || current.isFinished) return
        val remainingTotal = (current.totalSeconds - current.elapsedSeconds).coerceAtLeast(10)
        acquireWakeLock(remainingTotal * 1000L + 5 * 60_000L)
        val resumed = current.copy(isPaused = false)
        TabataTimerController.updateState(resumed)
        notificationManager.notify(NOTIFICATION_ID, buildNotification(resumed))
        launchTicker()
    }

    private fun skipSegment() {
        val current = TabataTimerController.state.value
        if (!current.isRunning || current.isFinished) return
        val currentSeg = current.currentSegment ?: return
        val nextIndex = current.currentSegmentIndex + 1

        if (nextIndex >= current.segments.size) {
            completeWorkout(current)
            return
        }

        val nextSeg = current.segments[nextIndex]
        val skippedElapsed = current.elapsedSeconds + current.secondsRemaining
        val updated = current.copy(
            currentSegmentIndex = nextIndex,
            secondsRemaining = nextSeg.durationSeconds,
            elapsedSeconds = skippedElapsed.coerceAtMost(current.totalSeconds),
        )
        TabataTimerController.updateState(updated)
        notificationManager.notify(NOTIFICATION_ID, buildNotification(updated))
        announceSegmentStart(nextSeg)
        if (!updated.isPaused) {
            timerJob?.cancel()
            launchTicker()
        }
    }

    private fun stopWorkout() {
        timerJob?.cancel()
        finishCleanupJob?.cancel()
        releaseWakeLock()
        TabataTimerController.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun launchTicker() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var nextTickAt = SystemClock.elapsedRealtime() + 1000L
            while (isActive) {
                val waitMs = (nextTickAt - SystemClock.elapsedRealtime()).coerceAtLeast(10L)
                delay(waitMs)
                nextTickAt += 1000L

                val current = TabataTimerController.state.value
                if (!current.isRunning || current.isPaused || current.isFinished) {
                    break
                }

                val currentSeg = current.currentSegment ?: break
                val newSecondsRemaining = current.secondsRemaining - 1
                val newElapsed = (current.elapsedSeconds + 1).coerceAtMost(current.totalSeconds)

                if (newSecondsRemaining > 0) {
                    val updated = current.copy(
                        secondsRemaining = newSecondsRemaining,
                        elapsedSeconds = newElapsed,
                    )
                    TabataTimerController.updateState(updated)
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(updated))

                    val settings = currentAudioSettings()
                    if (currentSeg.phase == TimerPhase.WORK &&
                        currentSeg.durationSeconds >= 16 &&
                        newSecondsRemaining == currentSeg.durationSeconds / 2
                    ) {
                        audioEngine.announceHalfway(settings)
                    } else if (newSecondsRemaining in 1..3) {
                        audioEngine.announceCountdownTick(newSecondsRemaining, settings)
                    }
                } else {
                    val nextIndex = current.currentSegmentIndex + 1
                    if (nextIndex >= current.segments.size) {
                        completeWorkout(current.copy(elapsedSeconds = newElapsed))
                        break
                    } else {
                        val nextSeg = current.segments[nextIndex]
                        val updated = current.copy(
                            currentSegmentIndex = nextIndex,
                            secondsRemaining = nextSeg.durationSeconds,
                            elapsedSeconds = newElapsed,
                        )
                        TabataTimerController.updateState(updated)
                        notificationManager.notify(NOTIFICATION_ID, buildNotification(updated))
                        announceSegmentStart(nextSeg)
                    }
                }
            }
        }
    }

    private fun announceSegmentStart(segment: TimerSegment) {
        val settings = currentAudioSettings()
        when (segment.phase) {
            TimerPhase.PREP -> audioEngine.announcePrep(segment.exerciseName, settings)
            TimerPhase.WORK -> audioEngine.announceWork(
                exercise = segment.exerciseName,
                cue = segment.cue,
                workSeconds = segment.durationSeconds,
                settings = settings,
            )
            TimerPhase.REST -> audioEngine.announceRest(segment.nextExerciseName, settings)
            TimerPhase.COMPLETED -> Unit
        }
    }

    private fun completeWorkout(state: TimerState) {
        timerJob?.cancel()
        releaseWakeLock()
        val finished = state.copy(
            secondsRemaining = 0,
            isRunning = false,
            isPaused = false,
            isFinished = true,
            elapsedSeconds = state.totalSeconds,
        )
        TabataTimerController.updateState(finished)
        notificationManager.notify(NOTIFICATION_ID, buildNotification(finished))
        audioEngine.announceComplete(currentAudioSettings())

        finishCleanupJob = serviceScope.launch {
            delay(3500L)
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active Workout Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows the active Tabata workout timer and playback controls."
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(state: TimerState): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val seg = state.currentSegment
        val title = when {
            state.isFinished -> "Workout Complete!"
            seg?.phase == TimerPhase.WORK -> "WORK • ${seg.exerciseName}"
            seg?.phase == TimerPhase.REST -> "REST • Next: ${seg.nextExerciseName ?: "Finish"}"
            seg?.phase == TimerPhase.PREP -> "GET READY • ${seg.exerciseName}"
            else -> state.workout?.title ?: "Voice Tabata"
        }

        val subtitle = when {
            state.isFinished -> "${state.workout?.title ?: "Tabata"} finished"
            state.isPaused -> "Paused • ${formatDuration(state.secondsRemaining)} left"
            seg != null -> "Round ${seg.roundIndex}/${seg.totalRounds} • ${formatDuration(state.secondsRemaining)}"
            else -> ""
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(openAppIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(!state.isFinished)
            .setSilent(true)

        if (!state.isFinished) {
            val toggleAction = if (state.isPaused) {
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_play,
                    "Resume",
                    servicePendingIntent(ACTION_RESUME, 1)
                ).build()
            } else {
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    "Pause",
                    servicePendingIntent(ACTION_PAUSE, 2)
                ).build()
            }

            val stopAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                servicePendingIntent(ACTION_STOP, 3)
            ).build()

            builder.addAction(toggleAction)
            builder.addAction(stopAction)
        }

        return builder.build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, TabataTimerService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VoiceTabata::TimerWakeLock").apply {
                setReferenceCounted(false)
            }
        }
        if (wakeLock?.isHeld == false) {
            wakeLock?.acquire(timeoutMs.coerceAtLeast(60_000L))
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    companion object {
        const val ACTION_START = "com.voicetabata.app.action.START"
        const val ACTION_PAUSE = "com.voicetabata.app.action.PAUSE"
        const val ACTION_RESUME = "com.voicetabata.app.action.RESUME"
        const val ACTION_SKIP = "com.voicetabata.app.action.SKIP"
        const val ACTION_STOP = "com.voicetabata.app.action.STOP"
        const val EXTRA_WORKOUT_JSON = "extra_workout_json"

        private const val CHANNEL_ID = "tabata_timer_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
