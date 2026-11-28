package com.orbit.app.core.workouts

import android.Manifest
import android.annotation.SuppressLint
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
import com.orbit.app.core.database.WorkoutType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorkoutLiveUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun showOrUpdate(
        type: WorkoutType,
        elapsedSeconds: Int,
        isPaused: Boolean,
        accentColorArgb: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        OrbitNotificationChannels.ensureChannels(context)
        val startBaseMs = System.currentTimeMillis() - elapsedSeconds * 1000L

        val openIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WorkoutRepository.EXTRA_OPEN_ROUTE, WorkoutRepository.ROUTE_WORKOUTS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getBroadcast(
            context,
            REQ_TOGGLE,
            Intent(context, WorkoutLiveUpdateReceiver::class.java).apply {
                action = if (isPaused) WorkoutLiveUpdateReceiver.ACTION_RESUME else WorkoutLiveUpdateReceiver.ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val finishIntent = PendingIntent.getBroadcast(
            context,
            REQ_FINISH,
            Intent(context, WorkoutLiveUpdateReceiver::class.java).apply {
                action = WorkoutLiveUpdateReceiver.ACTION_FINISH
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleLabel = if (isPaused) "Resume" else "Pause"
        val title = if (isPaused) "${type.label} • Paused" else type.label
        val body = if (isPaused) {
            "${formatMmSs(elapsedSeconds)} elapsed"
        } else {
            "Live workout in progress"
        }

        val notification = if (Build.VERSION.SDK_INT >= 36) {
            buildApi36Notification(
                title = title,
                body = body,
                type = type,
                elapsedSeconds = elapsedSeconds,
                startBaseMs = startBaseMs,
                isPaused = isPaused,
                accentColorArgb = accentColorArgb,
                openIntent = openIntent,
                toggleLabel = toggleLabel,
                toggleIntent = toggleIntent,
                finishIntent = finishIntent
            )
        } else {
            NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_WORKOUTS)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setColor(accentColorArgb.toInt())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setContentIntent(openIntent)
                .apply {
                    if (!isPaused) {
                        setWhen(startBaseMs)
                        setShowWhen(true)
                        setUsesChronometer(true)
                    } else {
                        setShowWhen(false)
                        setUsesChronometer(false)
                    }
                }
                .addAction(0, toggleLabel, toggleIntent)
                .addAction(0, "Finish", finishIntent)
                .build()
        }

        notificationManager.notify(LIVE_NOTIFICATION_ID, notification)
    }

    @SuppressLint("NewApi")
    private fun buildApi36Notification(
        title: String,
        body: String,
        type: WorkoutType,
        elapsedSeconds: Int,
        startBaseMs: Long,
        isPaused: Boolean,
        accentColorArgb: Long,
        openIntent: PendingIntent,
        toggleLabel: String,
        toggleIntent: PendingIntent,
        finishIntent: PendingIntent
    ): Notification {
        val mins = (elapsedSeconds / 60).coerceAtLeast(0)
        val chipText = if (isPaused) "Paused" else "${type.label.take(4)} ${mins}m"

        val toggleAction = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_launcher_foreground),
            toggleLabel,
            toggleIntent
        ).build()

        val finishAction = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_launcher_foreground),
            "Finish",
            finishIntent
        ).build()

        val goalSeconds = 30 * 60
        val clamped = elapsedSeconds.coerceIn(1, goalSeconds)
        val remaining = (goalSeconds - clamped).coerceAtLeast(0)
        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(clamped)
            .apply {
                addProgressSegment(
                    Notification.ProgressStyle.Segment(clamped).setColor(accentColorArgb.toInt())
                )
                if (remaining > 0) {
                    addProgressSegment(
                        Notification.ProgressStyle.Segment(remaining).setColor(0x5594A3B8)
                    )
                }
            }
            .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_orbit_planet))

        val builder = Notification.Builder(context, OrbitNotificationChannels.CHANNEL_WORKOUTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setSubText("Workout")
            .setContentTitle(title)
            .setContentText(body)
            .setColor(accentColorArgb.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addExtras(android.os.Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setShortCriticalText(chipText)
            .setStyle(progressStyle)
            .addAction(toggleAction)
            .addAction(finishAction)

        if (!isPaused) {
            builder.setWhen(startBaseMs)
            builder.setShowWhen(true)
            builder.setUsesChronometer(true)
        } else {
            builder.setShowWhen(false)
            builder.setUsesChronometer(false)
        }

        return builder.build()
    }

    fun cancel() {
        notificationManager.cancel(LIVE_NOTIFICATION_ID)
    }

    private fun formatMmSs(totalSeconds: Int): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%02d:%02d".format(m, s)
    }

    companion object {
        const val LIVE_NOTIFICATION_ID = 7702
        private const val REQ_OPEN = 7721
        private const val REQ_TOGGLE = 7722
        private const val REQ_FINISH = 7723
    }
}
