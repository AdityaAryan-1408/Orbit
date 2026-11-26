package com.orbit.app.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.orbit.app.MainActivity
import com.orbit.app.core.database.ReminderEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrbitAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean = alarmManager.canScheduleExactAlarms()

    fun schedule(reminder: ReminderEntity) {
        if (!reminder.isEnabled) {
            cancel(reminder.id)
            return
        }
        scheduleAt(reminder.id, reminder.triggerAtEpochMs, reminder.isAlarm)
        scheduleDayBeforeNudges(reminder)
    }

    private fun scheduleDayBeforeNudges(reminder: ReminderEntity) {
        cancelDayBeforeNudges(reminder.id)
        if (!reminder.remindDayBeforeMultiple || reminder.isAlarm) return

        val now = System.currentTimeMillis()
        val triggerDate = Instant.ofEpochMilli(reminder.triggerAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val dayBefore = triggerDate.minusDays(1)
        val nudgeHours = listOf(9, 13, 18, 21)

        nudgeHours.forEachIndexed { idx, hour ->
            val nudgeTime = ZonedDateTime.of(dayBefore, LocalTime.of(hour, 0), ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            if (nudgeTime > now) {
                val pi = buildNudgePendingIntent(reminder.id, idx)
                if (canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nudgeTime, pi)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nudgeTime, pi)
                }
            }
        }
    }

    private fun cancelDayBeforeNudges(reminderId: Long) {
        for (idx in 0 until 4) {
            alarmManager.cancel(buildNudgePendingIntent(reminderId, idx))
        }
    }

    fun scheduleSnooze(reminderId: Long, isAlarm: Boolean, snoozeAtEpochMs: Long) {
        scheduleAt(reminderId, snoozeAtEpochMs, isAlarm)
    }

    private fun scheduleAt(reminderId: Long, triggerAtEpochMs: Long, isAlarm: Boolean) {
        val operation = buildTriggerPendingIntent(reminderId)

        if (isAlarm) {
            val showIntent = PendingIntent.getActivity(
                context,
                reminderId.toInt(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtEpochMs, showIntent),
                operation
            )
        } else if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMs,
                operation
            )
        } else {
            // Graceful fallback when SCHEDULE_EXACT_ALARM is denied/revoked
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMs,
                operation
            )
        }
    }

    fun cancel(reminderId: Long) {
        alarmManager.cancel(buildTriggerPendingIntent(reminderId))
        cancelDayBeforeNudges(reminderId)
    }

    private fun buildTriggerPendingIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNudgePendingIntent(reminderId: Long, nudgeIndex: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmReceiver.EXTRA_IS_DAY_BEFORE_NUDGE, true)
            putExtra(AlarmReceiver.EXTRA_NUDGE_INDEX, nudgeIndex)
        }
        return PendingIntent.getBroadcast(
            context,
            (reminderId * 100 + 10 + nudgeIndex).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
