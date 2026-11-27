package com.orbit.app.core.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.datastore.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FocusLiveUpdateReceiver : BroadcastReceiver() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var liveUpdateManager: FocusLiveUpdateManager
    @Inject lateinit var preferencesRepository: PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == ACTION_DISMISSED) {
            liveUpdateManager.markDismissedByUser()
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val active = focusRepository.getActiveSession()
                val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb

                when (action) {
                    ACTION_PAUSE -> {
                        if (active != null && active.status == FocusSessionStatus.RUNNING) {
                            val elapsed = ((System.currentTimeMillis() - active.startedAtEpochMs) / 1000L)
                                .toInt()
                                .coerceIn(active.elapsedSeconds, active.plannedDurationSeconds)
                            val remaining = (active.plannedDurationSeconds - elapsed).coerceAtLeast(1)
                            focusRepository.updateSession(
                                active.copy(elapsedSeconds = elapsed, status = FocusSessionStatus.PAUSED)
                            )
                            liveUpdateManager.cancelEndAlarm()
                            liveUpdateManager.showOrUpdate(
                                label = active.label,
                                remainingSeconds = remaining,
                                plannedSeconds = active.plannedDurationSeconds,
                                isPaused = true,
                                accentColorArgb = accent
                            )
                            focusRepository.emitControlCommand(FocusControlCommand.PAUSE)
                        }
                    }
                    ACTION_RESUME -> {
                        if (active != null && active.status == FocusSessionStatus.PAUSED) {
                            val remaining = (active.plannedDurationSeconds - active.elapsedSeconds).coerceAtLeast(1)
                            val adjustedStart = System.currentTimeMillis() - active.elapsedSeconds * 1000L
                            focusRepository.updateSession(
                                active.copy(status = FocusSessionStatus.RUNNING, startedAtEpochMs = adjustedStart)
                            )
                            liveUpdateManager.scheduleEndAlarm(remaining, active.label)
                            liveUpdateManager.showOrUpdate(
                                label = active.label,
                                remainingSeconds = remaining,
                                plannedSeconds = active.plannedDurationSeconds,
                                isPaused = false,
                                accentColorArgb = accent
                            )
                            focusRepository.emitControlCommand(FocusControlCommand.RESUME)
                        }
                    }
                    ACTION_STOP -> {
                        if (active != null) {
                            val elapsed = if (active.status == FocusSessionStatus.RUNNING) {
                                ((System.currentTimeMillis() - active.startedAtEpochMs) / 1000L)
                                    .toInt()
                                    .coerceIn(active.elapsedSeconds, active.plannedDurationSeconds)
                            } else {
                                active.elapsedSeconds
                            }
                            focusRepository.updateSession(
                                active.copy(
                                    elapsedSeconds = elapsed,
                                    status = FocusSessionStatus.ABANDONED,
                                    endedAtEpochMs = System.currentTimeMillis()
                                )
                            )
                        }
                        liveUpdateManager.cancelEndAlarm()
                        liveUpdateManager.cancel()
                        focusRepository.emitControlCommand(FocusControlCommand.STOP)
                    }
                    ACTION_FOCUS_COMPLETE -> {
                        liveUpdateManager.cancel()
                        if (active != null && active.status == FocusSessionStatus.RUNNING) {
                            focusRepository.updateSession(
                                active.copy(
                                    elapsedSeconds = active.plannedDurationSeconds,
                                    status = FocusSessionStatus.COMPLETED,
                                    endedAtEpochMs = System.currentTimeMillis()
                                )
                            )
                            focusRepository.playCompletionChime()
                            focusRepository.postSessionCompletedNotification(
                                label = active.label,
                                minutes = (active.plannedDurationSeconds / 60).coerceAtLeast(1)
                            )
                            focusRepository.emitControlCommand(FocusControlCommand.COMPLETE)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.orbit.app.focus.ACTION_PAUSE"
        const val ACTION_RESUME = "com.orbit.app.focus.ACTION_RESUME"
        const val ACTION_STOP = "com.orbit.app.focus.ACTION_STOP"
        const val ACTION_DISMISSED = "com.orbit.app.focus.ACTION_DISMISSED"
        const val ACTION_FOCUS_COMPLETE = "com.orbit.app.focus.ACTION_FOCUS_COMPLETE"
        const val EXTRA_LABEL = "focus_label"
    }
}
