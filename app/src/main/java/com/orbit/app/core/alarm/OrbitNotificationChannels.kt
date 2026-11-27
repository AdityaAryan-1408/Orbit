package com.orbit.app.core.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager

object OrbitNotificationChannels {
    const val CHANNEL_REMINDERS = "orbit_reminders"
    const val CHANNEL_ALARMS = "orbit_alarms"
    const val CHANNEL_DAILY_BRIEF = "orbit_daily_brief"
    const val CHANNEL_WORKOUTS = "orbit_workouts"
    const val CHANNEL_FOCUS_LIVE = "orbit_focus_live"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            "Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled reminders and timely nudges"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 220, 120, 220)
        }

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARMS,
            "Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Time-critical alarms with snooze and dismiss actions"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            setSound(alarmSound, alarmAudio)
        }

        val dailyBriefChannel = NotificationChannel(
            CHANNEL_DAILY_BRIEF,
            "Daily Brief",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Morning (8 AM) and Evening (10 PM) AI daily brief summaries"
        }

        val workoutsChannel = NotificationChannel(
            CHANNEL_WORKOUTS,
            "Workouts & Streaks",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Workout streak milestones and streak-at-risk reminders"
        }

        val focusLiveChannel = NotificationChannel(
            CHANNEL_FOCUS_LIVE,
            "Focus Live Timer",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Live countdown for active Focus sessions"
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(dailyBriefChannel)
        manager.createNotificationChannel(workoutsChannel)
        manager.createNotificationChannel(focusLiveChannel)
    }
}
