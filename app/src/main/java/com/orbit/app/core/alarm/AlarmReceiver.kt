package com.orbit.app.core.alarm

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.database.RecurrenceCalculator
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.feature.reminders.AlarmRingActivity
import com.orbit.app.widget.NextRemindersWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderDao: ReminderDao
    @Inject lateinit var alarmScheduler: OrbitAlarmScheduler
    @Inject lateinit var widgetUpdater: NextRemindersWidgetUpdater

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_TRIGGER -> {
                        val isNudge = intent.getBooleanExtra(EXTRA_IS_DAY_BEFORE_NUDGE, false)
                        val nudgeIndex = intent.getIntExtra(EXTRA_NUDGE_INDEX, 0)
                        handleTrigger(context, reminderId, isNudge, nudgeIndex)
                    }
                    ACTION_SNOOZE -> {
                        val solved = intent.getBooleanExtra(EXTRA_CHALLENGE_SOLVED, false)
                        handleSnooze(context, reminderId, solved)
                    }
                    ACTION_DISMISS -> handleDismiss(context, reminderId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleTrigger(
        context: Context,
        reminderId: Long,
        isDayBeforeNudge: Boolean,
        nudgeIndex: Int
    ) {
        val reminder = reminderDao.getById(reminderId) ?: return
        if (!reminder.isEnabled) return

        OrbitNotificationChannels.ensureChannels(context)

        if (isDayBeforeNudge) {
            postDayBeforeNudgeNotification(context, reminder, nudgeIndex)
            return
        }

        if (reminder.isAlarm) {
            // Start continuous-ringing foreground service with custom/cropped tune
            val serviceIntent = Intent(context, AlarmRingingService::class.java).apply {
                action = AlarmRingingService.ACTION_START
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(AlarmRingActivity.EXTRA_TITLE, reminder.title)
                putExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
                putExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE, reminder.snoozeChallengeType.name)
                putExtra(AlarmRingActivity.EXTRA_CHALLENGE_COUNT, reminder.snoozeChallengeCount)
                putExtra(AlarmRingingService.EXTRA_TUNE_URI, reminder.customTuneUri)
                putExtra(AlarmRingingService.EXTRA_TUNE_START_MS, reminder.tuneStartMs)
                putExtra(AlarmRingingService.EXTRA_TUNE_END_MS, reminder.tuneEndMs)
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            postNotification(context, reminder)
        }

        val now = System.currentTimeMillis()
        val nextTrigger = RecurrenceCalculator.nextTriggerEpochMs(
            currentTriggerMs = reminder.triggerAtEpochMs,
            recurrence = reminder.recurrence,
            daysMask = reminder.recurrenceDaysMask,
            nowMs = now
        )

        val updated = if (nextTrigger != null) {
            reminder.copy(triggerAtEpochMs = nextTrigger, lastFiredAtEpochMs = now)
        } else {
            reminder.copy(isEnabled = false, lastFiredAtEpochMs = now)
        }
        reminderDao.update(updated)
        if (nextTrigger != null) {
            alarmScheduler.schedule(updated)
        }
        widgetUpdater.requestUpdate()
    }

    private suspend fun handleSnooze(context: Context, reminderId: Long, challengeSolved: Boolean) {
        val reminder = reminderDao.getById(reminderId) ?: return
        if (reminder.snoozeChallengeType != SnoozeChallengeType.NONE && !challengeSolved) {
            val challengeIntent = Intent(context, AlarmRingActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(AlarmRingActivity.EXTRA_TITLE, reminder.title)
                putExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
                putExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE, reminder.snoozeChallengeType.name)
                putExtra(AlarmRingActivity.EXTRA_START_IN_CHALLENGE, true)
            }
            context.startActivity(challengeIntent)
            return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(reminderId.toInt())

        val snoozeAt = System.currentTimeMillis() + reminder.snoozeMinutes * 60_000L
        val updated = reminder.copy(isEnabled = true, triggerAtEpochMs = snoozeAt)
        reminderDao.update(updated)
        alarmScheduler.scheduleSnooze(reminderId, reminder.isAlarm, snoozeAt)
        widgetUpdater.requestUpdate()
    }

    private fun handleDismiss(context: Context, reminderId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(reminderId.toInt())
    }

    private fun postNotification(context: Context, reminder: ReminderEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (reminder.isAlarm) {
            OrbitNotificationChannels.CHANNEL_ALARMS
        } else {
            OrbitNotificationChannels.CHANNEL_REMINDERS
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = if (reminder.snoozeChallengeType != SnoozeChallengeType.NONE) {
            PendingIntent.getActivity(
                context,
                (reminder.id * 10 + 1).toInt(),
                Intent(context, AlarmRingActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_REMINDER_ID, reminder.id)
                    putExtra(AlarmRingActivity.EXTRA_TITLE, reminder.title)
                    putExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
                    putExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE, reminder.snoozeChallengeType.name)
                    putExtra(AlarmRingActivity.EXTRA_START_IN_CHALLENGE, true)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getBroadcast(
                context,
                (reminder.id * 10 + 1).toInt(),
                Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_SNOOZE
                    putExtra(EXTRA_REMINDER_ID, reminder.id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            (reminder.id * 10 + 2).toInt(),
            Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_DISMISS
                putExtra(EXTRA_REMINDER_ID, reminder.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(reminder.title)
            .setContentText(
                reminder.notes.ifBlank {
                    if (reminder.isAlarm) "Orbit Alarm" else "Orbit Reminder"
                }
            )
            .setCategory(
                if (reminder.isAlarm) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_REMINDER
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Snooze ${reminder.snoozeMinutes}m", snoozeIntent)
            .addAction(0, "Dismiss", dismissIntent)

        // Full-screen intent for alarms when permitted; graceful heads-up fallback otherwise
        if (reminder.isAlarm) {
            val canFsi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                manager.canUseFullScreenIntent()
            } else {
                true
            }
            if (canFsi) {
                val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_REMINDER_ID, reminder.id)
                    putExtra(AlarmRingActivity.EXTRA_TITLE, reminder.title)
                    putExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, reminder.snoozeMinutes)
                    putExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE, reminder.snoozeChallengeType.name)
                }
                val fsiPendingIntent = PendingIntent.getActivity(
                    context,
                    (reminder.id * 10 + 3).toInt(),
                    ringIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.setFullScreenIntent(fsiPendingIntent, true)
            }
        }

        manager.notify(reminder.id.toInt(), builder.build())
    }

    private fun postDayBeforeNudgeNotification(
        context: Context,
        reminder: ReminderEntity,
        nudgeIndex: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openAppIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Tomorrow: ${reminder.title}")
            .setContentText(reminder.notes.ifBlank { "Upcoming reminder scheduled for tomorrow" })
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        manager.notify((reminder.id * 100 + 20 + nudgeIndex).toInt(), notification)
    }

    companion object {
        const val ACTION_TRIGGER = "com.orbit.app.action.TRIGGER_REMINDER"
        const val ACTION_SNOOZE = "com.orbit.app.action.SNOOZE_REMINDER"
        const val ACTION_DISMISS = "com.orbit.app.action.DISMISS_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_CHALLENGE_SOLVED = "extra_challenge_solved"
        const val EXTRA_IS_DAY_BEFORE_NUDGE = "extra_is_day_before_nudge"
        const val EXTRA_NUDGE_INDEX = "extra_nudge_index"
    }
}
