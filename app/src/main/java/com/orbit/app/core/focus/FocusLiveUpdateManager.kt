package com.orbit.app.core.focus

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.alarm.OrbitNotificationChannels
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusLiveUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val alarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @Volatile
    private var dismissedForCurrentSession: Boolean = false

    fun resetDismissedFlag() {
        dismissedForCurrentSession = false
    }

    fun markDismissedByUser() {
        dismissedForCurrentSession = true
    }

    fun canPostPromotedNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= 36) {
            runCatching { notificationManager.canPostPromotedNotifications() }.getOrDefault(false)
        } else {
            false
        }
    }

    fun showOrUpdate(
        label: String,
        remainingSeconds: Int,
        plannedSeconds: Int,
        isPaused: Boolean,
        accentColorArgb: Long
    ) {
        if (dismissedForCurrentSession) return
        if (!hasPostNotificationPermission()) return

        OrbitNotificationChannels.ensureChannels(context)

        val now = System.currentTimeMillis()
        val safeRemaining = remainingSeconds.coerceAtLeast(0)
        val safePlanned = plannedSeconds.coerceAtLeast(1)
        val elapsed = (safePlanned - safeRemaining).coerceIn(0, safePlanned)
        val endEpochMs = now + safeRemaining * 1000L

        val openIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_FOCUS,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WorkoutRepository.EXTRA_OPEN_ROUTE, ROUTE_FOCUS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val deleteIntent = PendingIntent.getBroadcast(
            context,
            REQ_DISMISS,
            Intent(context, FocusLiveUpdateReceiver::class.java).apply {
                action = FocusLiveUpdateReceiver.ACTION_DISMISSED
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val primaryActionIntent = PendingIntent.getBroadcast(
            context,
            REQ_TOGGLE,
            Intent(context, FocusLiveUpdateReceiver::class.java).apply {
                action = if (isPaused) {
                    FocusLiveUpdateReceiver.ACTION_RESUME
                } else {
                    FocusLiveUpdateReceiver.ACTION_PAUSE
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            REQ_STOP,
            Intent(context, FocusLiveUpdateReceiver::class.java).apply {
                action = FocusLiveUpdateReceiver.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val primaryActionLabel = if (isPaused) "Resume" else "Pause"
        val title = if (isPaused) "$label • Paused" else label
        val bodyText = if (isPaused) {
            "${formatMmSs(safeRemaining)} remaining"
        } else {
            val totalMins = (safePlanned / 60).coerceAtLeast(1)
            val pct = ((elapsed * 100f) / safePlanned).toInt().coerceIn(0, 100)
            "${totalMins}m focus session • $pct%"
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            buildApi36LiveUpdate(
                title = title,
                bodyText = bodyText,
                remainingSeconds = safeRemaining,
                plannedSeconds = safePlanned,
                elapsedSeconds = elapsed,
                endEpochMs = endEpochMs,
                isPaused = isPaused,
                accentColorArgb = accentColorArgb,
                openIntent = openIntent,
                deleteIntent = deleteIntent,
                primaryActionLabel = primaryActionLabel,
                primaryActionIntent = primaryActionIntent,
                stopIntent = stopIntent
            )
        } else {
            NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_FOCUS_LIVE)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(bodyText)
                .setColor(accentColorArgb.toInt())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setContentIntent(openIntent)
                .setDeleteIntent(deleteIntent)
                .setProgress(safePlanned, elapsed, false)
                .apply {
                    if (!isPaused) {
                        setWhen(endEpochMs)
                        setShowWhen(true)
                        setUsesChronometer(true)
                        setChronometerCountDown(true)
                    } else {
                        setShowWhen(false)
                        setUsesChronometer(false)
                    }
                }
                .addAction(0, primaryActionLabel, primaryActionIntent)
                .addAction(0, "Stop", stopIntent)
                .build()
        }

        notificationManager.notify(LIVE_NOTIFICATION_ID, notification)
    }

    @SuppressLint("NewApi")
    private fun buildApi36LiveUpdate(
        title: String,
        bodyText: String,
        remainingSeconds: Int,
        plannedSeconds: Int,
        elapsedSeconds: Int,
        endEpochMs: Long,
        isPaused: Boolean,
        accentColorArgb: Long,
        openIntent: PendingIntent,
        deleteIntent: PendingIntent,
        primaryActionLabel: String,
        primaryActionIntent: PendingIntent,
        stopIntent: PendingIntent
    ): Notification {
        val shortChipText = if (isPaused) {
            "Paused"
        } else {
            val mins = ((remainingSeconds + 59) / 60).coerceAtLeast(1)
            "${mins}m"
        }

        val primaryAction = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_launcher_foreground),
            primaryActionLabel,
            primaryActionIntent
        ).build()

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_launcher_foreground),
            "Stop",
            stopIntent
        ).build()

        val safeTotal = plannedSeconds.coerceAtLeast(1)
        val safeElapsed = elapsedSeconds.coerceIn(0, safeTotal)
        val remaining = (safeTotal - safeElapsed).coerceAtLeast(0)
        val trackColor = 0x5594A3B8

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(safeElapsed.coerceAtLeast(1))
            .apply {
                if (safeElapsed > 0) {
                    addProgressSegment(
                        Notification.ProgressStyle.Segment(safeElapsed)
                            .setColor(accentColorArgb.toInt())
                    )
                }
                if (remaining > 0) {
                    addProgressSegment(
                        Notification.ProgressStyle.Segment(remaining)
                            .setColor(trackColor)
                    )
                }
            }
            .setProgressTrackerIcon(
                Icon.createWithResource(context, R.drawable.ic_orbit_planet)
            )

        val builder = Notification.Builder(context, OrbitNotificationChannels.CHANNEL_FOCUS_LIVE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setSubText("Focus")
            .setContentTitle(title)
            .setContentText(bodyText)
            .setColor(accentColorArgb.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .setDeleteIntent(deleteIntent)
            .addExtras(android.os.Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setShortCriticalText(shortChipText)
            .setStyle(progressStyle)
            .addAction(primaryAction)
            .addAction(stopAction)

        if (!isPaused) {
            builder.setWhen(endEpochMs)
            builder.setShowWhen(true)
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(true)
        } else {
            builder.setShowWhen(false)
            builder.setUsesChronometer(false)
        }

        return builder.build()
    }

    fun cancel() {
        notificationManager.cancel(LIVE_NOTIFICATION_ID)
    }

    fun scheduleEndAlarm(remainingSeconds: Int, label: String) {
        val triggerMs = System.currentTimeMillis() + remainingSeconds.coerceAtLeast(1) * 1000L
        val pi = buildEndAlarmIntent(label)
        if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    fun cancelEndAlarm() {
        alarmManager.cancel(buildEndAlarmIntent(""))
    }

    private fun buildEndAlarmIntent(label: String): PendingIntent {
        val intent = Intent(context, FocusLiveUpdateReceiver::class.java).apply {
            action = FocusLiveUpdateReceiver.ACTION_FOCUS_COMPLETE
            putExtra(FocusLiveUpdateReceiver.EXTRA_LABEL, label)
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_COMPLETE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun hasPostNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun formatMmSs(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return "%02d:%02d".format(mins, secs)
    }

    companion object {
        const val LIVE_NOTIFICATION_ID = 7701
        const val ROUTE_FOCUS = "focus"

        private const val REQ_OPEN_FOCUS = 7701
        private const val REQ_TOGGLE = 7702
        private const val REQ_STOP = 7703
        private const val REQ_DISMISS = 7704
        private const val REQ_COMPLETE = 7705
    }
}
