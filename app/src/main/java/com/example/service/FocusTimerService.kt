package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.RegainApplication
import com.example.data.db.FocusSessionEntity
import com.example.data.prefs.PersistedTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private val soundPlayer = AmbientSoundPlayer()

    private val repository by lazy { (application as RegainApplication).regainRepository }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_RESTORE
        when (action) {
            ACTION_START -> {
                val mode = intent?.getStringExtra(EXTRA_MODE) ?: "POMODORO"
                val tag = intent?.getStringExtra(EXTRA_TAG) ?: "Study"
                val totalSeconds = intent?.getIntExtra(EXTRA_TOTAL_SECONDS, 25 * 60) ?: (25 * 60)
                val strictMode = intent?.getBooleanExtra(EXTRA_STRICT_MODE, false) ?: false
                val soundscape = intent?.getStringExtra(EXTRA_SOUNDSCAPE) ?: "OFF"
                startNewTimer(mode, tag, totalSeconds, strictMode, soundscape)
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_STOP -> stopTimer(saveStopwatch = intent?.getBooleanExtra(EXTRA_SAVE_STOPWATCH, true) ?: true)
            ACTION_CHANGE_SOUNDSCAPE -> {
                val soundscape = intent?.getStringExtra(EXTRA_SOUNDSCAPE) ?: "OFF"
                updateSoundscape(soundscape)
            }
            ACTION_RESTORE -> restoreIfRunning()
        }
        return START_STICKY
    }

    private fun startNewTimer(
        mode: String,
        tag: String,
        totalSeconds: Int,
        strictMode: Boolean,
        soundscape: String
    ) {
        serviceScope.launch {
            val now = System.currentTimeMillis()
            val state = PersistedTimerState(
                isActive = true,
                isPaused = false,
                mode = mode,
                tag = tag,
                phase = "FOCUS",
                pomodoroRound = 1,
                totalSeconds = totalSeconds,
                remainingSeconds = if (mode == "STOPWATCH") 0 else totalSeconds,
                elapsedSeconds = 0,
                endEpochMillis = if (mode == "STOPWATCH") 0L else now + totalSeconds * 1000L,
                strictMode = strictMode,
                soundscape = soundscape
            )
            repository.saveTimerState(state)
            beginForegroundAndTick(state)
        }
    }

    private fun pauseTimer() {
        serviceScope.launch {
            val current = repository.getTimerStateOnce()
            if (!current.isActive || current.strictMode) return@launch
            val updated = current.copy(isPaused = true, endEpochMillis = 0L)
            repository.saveTimerState(updated)
            tickJob?.cancel()
            soundPlayer.stop()
            updateNotification(updated)
        }
    }

    private fun resumeTimer() {
        serviceScope.launch {
            val current = repository.getTimerStateOnce()
            if (!current.isActive || !current.isPaused) return@launch
            val now = System.currentTimeMillis()
            val updated = current.copy(
                isPaused = false,
                endEpochMillis = if (current.mode == "STOPWATCH") 0L else now + current.remainingSeconds * 1000L
            )
            repository.saveTimerState(updated)
            beginForegroundAndTick(updated)
        }
    }

    private fun stopTimer(saveStopwatch: Boolean) {
        serviceScope.launch {
            val current = repository.getTimerStateOnce()
            if (current.isActive && current.strictMode && current.mode != "STOPWATCH" && current.remainingSeconds > 0) {
                return@launch
            }
            if (current.isActive && current.mode == "STOPWATCH" && saveStopwatch && current.elapsedSeconds >= 10) {
                repository.insertSession(
                    FocusSessionEntity(
                        mode = current.mode,
                        tag = current.tag,
                        durationSeconds = current.elapsedSeconds,
                        strictMode = current.strictMode
                    )
                )
            }
            resetToIdle(current)
        }
    }

    private fun updateSoundscape(soundscape: String) {
        serviceScope.launch {
            val current = repository.getTimerStateOnce()
            val updated = current.copy(soundscape = soundscape)
            repository.saveTimerState(updated)
            if (updated.isActive && !updated.isPaused) {
                soundPlayer.start(serviceScope, SoundscapeType.fromKey(soundscape))
            } else {
                soundPlayer.stop()
            }
        }
    }

    private fun restoreIfRunning() {
        serviceScope.launch {
            val current = repository.getTimerStateOnce()
            if (!current.isActive) {
                stopSelf()
                return@launch
            }
            if (current.isPaused) {
                startForeground(NOTIFICATION_ID, buildNotification(current))
                return@launch
            }
            if (current.mode != "STOPWATCH" && current.endEpochMillis > 0L) {
                val now = System.currentTimeMillis()
                val rem = ((current.endEpochMillis - now) / 1000L).toInt()
                if (rem <= 0) {
                    handleCountdownFinished(current)
                    return@launch
                }
                val synced = current.copy(remainingSeconds = rem)
                repository.saveTimerState(synced)
                beginForegroundAndTick(synced)
            } else {
                beginForegroundAndTick(current)
            }
        }
    }

    private fun beginForegroundAndTick(initial: PersistedTimerState) {
        startForeground(NOTIFICATION_ID, buildNotification(initial))
        soundPlayer.start(serviceScope, SoundscapeType.fromKey(initial.soundscape))
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            var state = initial
            while (isActive && state.isActive && !state.isPaused) {
                delay(1000L)
                state = repository.getTimerStateOnce()
                if (!state.isActive || state.isPaused) break

                if (state.mode == "STOPWATCH") {
                    val nextElapsed = state.elapsedSeconds + 1
                    state = state.copy(elapsedSeconds = nextElapsed)
                    repository.saveTimerState(state)
                    updateNotification(state)
                } else {
                    val nextRemaining = if (state.endEpochMillis > 0L) {
                        ((state.endEpochMillis - System.currentTimeMillis() + 500L) / 1000L).toInt().coerceAtLeast(0)
                    } else {
                        (state.remainingSeconds - 1).coerceAtLeast(0)
                    }
                    state = state.copy(remainingSeconds = nextRemaining)
                    repository.saveTimerState(state)
                    if (nextRemaining <= 0) {
                        handleCountdownFinished(state)
                        break
                    } else {
                        updateNotification(state)
                    }
                }
            }
        }
    }

    private suspend fun handleCountdownFinished(finished: PersistedTimerState) {
        if (finished.phase == "FOCUS") {
            repository.insertSession(
                FocusSessionEntity(
                    mode = finished.mode,
                    tag = finished.tag,
                    durationSeconds = finished.totalSeconds,
                    strictMode = finished.strictMode
                )
            )
            if (finished.mode == "POMODORO") {
                val isLongBreak = finished.pomodoroRound % 4 == 0
                val breakSeconds = if (isLongBreak) 15 * 60 else 5 * 60
                val nextPhase = if (isLongBreak) "LONG_BREAK" else "SHORT_BREAK"
                val breakState = finished.copy(
                    phase = nextPhase,
                    totalSeconds = breakSeconds,
                    remainingSeconds = breakSeconds,
                    endEpochMillis = System.currentTimeMillis() + breakSeconds * 1000L,
                    strictMode = false
                )
                repository.saveTimerState(breakState)
                notifyPhaseCompletion("Focus round complete!", "Time for a ${breakSeconds / 60} min break.")
                beginForegroundAndTick(breakState)
                return
            }
        } else if (finished.mode == "POMODORO") {
            // Break finished -> notify & reset ready for next round
            notifyPhaseCompletion("Break complete!", "Ready for your next focus round.")
        } else {
            notifyPhaseCompletion("Focus session complete!", "Great work staying focused on ${finished.tag}.")
        }
        resetToIdle(finished)
    }

    private suspend fun resetToIdle(previous: PersistedTimerState) {
        tickJob?.cancel()
        soundPlayer.stop()
        val defaultSecs = if (previous.mode == "POMODORO") 25 * 60 else previous.totalSeconds.coerceAtLeast(60)
        repository.saveTimerState(
            PersistedTimerState(
                isActive = false,
                isPaused = false,
                mode = previous.mode,
                tag = previous.tag,
                phase = "FOCUS",
                pomodoroRound = 1,
                totalSeconds = defaultSecs,
                remainingSeconds = defaultSecs,
                elapsedSeconds = 0,
                endEpochMillis = 0L,
                strictMode = false,
                soundscape = previous.soundscape
            )
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val timerChannel = NotificationChannel(
                CHANNEL_TIMER,
                "Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing focus timer status"
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Focus Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Focus completion and break alerts"
            }
            nm.createNotificationChannel(timerChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun buildNotification(state: PersistedTimerState): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = if (state.mode == "STOPWATCH") {
            formatTime(state.elapsedSeconds)
        } else {
            formatTime(state.remainingSeconds)
        }

        val phaseLabel = when (state.phase) {
            "SHORT_BREAK" -> "Short Break"
            "LONG_BREAK" -> "Long Break"
            else -> state.tag
        }

        val statusSuffix = when {
            state.isPaused -> " (Paused)"
            state.strictMode -> " • Strict Mode"
            else -> ""
        }

        return NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Regain Focus • $phaseLabel")
            .setContentText("$timeText$statusSuffix")
            .setOngoing(!state.isPaused)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    private fun updateNotification(state: PersistedTimerState) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun notifyPhaseCompletion(title: String, message: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        tickJob?.cancel()
        soundPlayer.stop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_TIMER = "regain_focus_timer"
        private const val CHANNEL_ALERTS = "regain_focus_alerts"
        private const val NOTIFICATION_ID = 1001
        private const val ALERT_NOTIFICATION_ID = 1002

        const val ACTION_START = "com.example.regain.ACTION_START"
        const val ACTION_PAUSE = "com.example.regain.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.regain.ACTION_RESUME"
        const val ACTION_STOP = "com.example.regain.ACTION_STOP"
        const val ACTION_CHANGE_SOUNDSCAPE = "com.example.regain.ACTION_CHANGE_SOUNDSCAPE"
        const val ACTION_RESTORE = "com.example.regain.ACTION_RESTORE"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TAG = "extra_tag"
        const val EXTRA_TOTAL_SECONDS = "extra_total_seconds"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
        const val EXTRA_SOUNDSCAPE = "extra_soundscape"
        const val EXTRA_SAVE_STOPWATCH = "extra_save_stopwatch"

        fun formatTime(totalSeconds: Int): String {
            val mins = totalSeconds / 60
            val secs = totalSeconds % 60
            return "%02d:%02d".format(mins, secs)
        }

        fun startTimer(
            context: Context,
            mode: String,
            tag: String,
            totalSeconds: Int,
            strictMode: Boolean,
            soundscape: String
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_TAG, tag)
                putExtra(EXTRA_TOTAL_SECONDS, totalSeconds)
                putExtra(EXTRA_STRICT_MODE, strictMode)
                putExtra(EXTRA_SOUNDSCAPE, soundscape)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String, soundscape: String? = null) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                this.action = action
                if (soundscape != null) putExtra(EXTRA_SOUNDSCAPE, soundscape)
            }
            context.startService(intent)
        }
    }
}
