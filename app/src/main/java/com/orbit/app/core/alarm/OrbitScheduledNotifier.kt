package com.orbit.app.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrbitScheduledNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAll() {
        scheduleDailyTask(
            action = ScheduledTasksReceiver.ACTION_MORNING_BRIEF,
            requestCode = REQ_MORNING_BRIEF,
            time = LocalTime.of(8, 0)
        )
        scheduleDailyTask(
            action = ScheduledTasksReceiver.ACTION_NIGHT_BRIEF,
            requestCode = REQ_NIGHT_BRIEF,
            time = LocalTime.of(22, 0)
        )
        scheduleDailyTask(
            action = ScheduledTasksReceiver.ACTION_WORKOUT_STREAK_CHECK,
            requestCode = REQ_WORKOUT_STREAK,
            time = LocalTime.of(20, 30)
        )
    }

    fun scheduleDailyTask(action: String, requestCode: Int, time: LocalTime) {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var target = ZonedDateTime.of(LocalDate.now(zone), time, zone)
        if (!target.isAfter(now.plusSeconds(10))) {
            target = target.plusDays(1)
        }
        val triggerMs = target.toInstant().toEpochMilli()

        val intent = Intent(context, ScheduledTasksReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    companion object {
        const val REQ_MORNING_BRIEF = 9101
        const val REQ_NIGHT_BRIEF = 9102
        const val REQ_WORKOUT_STREAK = 9103
    }
}
