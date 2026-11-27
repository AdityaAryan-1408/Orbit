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
import com.orbit.app.core.ai.OrbitAiRepository
import com.orbit.app.core.database.AppMetadataDao
import com.orbit.app.core.database.AppMetadataEntity
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class ScheduledTasksReceiver : BroadcastReceiver() {

    @Inject lateinit var orbitAiRepository: OrbitAiRepository
    @Inject lateinit var appMetadataDao: AppMetadataDao
    @Inject lateinit var workoutRepository: WorkoutRepository
    @Inject lateinit var scheduledNotifier: OrbitScheduledNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                OrbitNotificationChannels.ensureChannels(context)
                when (action) {
                    ACTION_MORNING_BRIEF -> {
                        handleDailyBrief(
                            context = context,
                            isMorning = true,
                            prompt = "Give me a crisp morning briefing: today's top priorities, upcoming reminders, pending tasks, and unread important notifications."
                        )
                        scheduledNotifier.scheduleDailyTask(
                            ACTION_MORNING_BRIEF,
                            OrbitScheduledNotifier.REQ_MORNING_BRIEF,
                            LocalTime.of(8, 0)
                        )
                    }
                    ACTION_NIGHT_BRIEF -> {
                        handleDailyBrief(
                            context = context,
                            isMorning = false,
                            prompt = "Give me a concise 10 PM evening wrap-up: what's still pending today, unread notifications from the last 24 hours, and what's coming up tomorrow morning."
                        )
                        scheduledNotifier.scheduleDailyTask(
                            ACTION_NIGHT_BRIEF,
                            OrbitScheduledNotifier.REQ_NIGHT_BRIEF,
                            LocalTime.of(22, 0)
                        )
                    }
                    ACTION_WORKOUT_STREAK_CHECK -> {
                        handleWorkoutStreakCheck(context)
                        scheduledNotifier.scheduleDailyTask(
                            ACTION_WORKOUT_STREAK_CHECK,
                            OrbitScheduledNotifier.REQ_WORKOUT_STREAK,
                            LocalTime.of(20, 30)
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleDailyBrief(context: Context, isMorning: Boolean, prompt: String) {
        val response = orbitAiRepository.ask(prompt)
        val now = System.currentTimeMillis()
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_SUMMARY, response.answer, now))
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_PROVIDER, response.source.name, now))

        if (!canPostNotifications(context)) return

        val openIntent = PendingIntent.getActivity(
            context,
            if (isMorning) 9101 else 9102,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WorkoutRepository.EXTRA_OPEN_ROUTE, WorkoutRepository.ROUTE_DAILY_BRIEF)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isMorning) "Morning Brief • 8:00 AM" else "Night Brief • 10:00 PM"
        val preview = response.answer.replace("\n", " ").take(180)
        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_DAILY_BRIEF)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(response.answer))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(if (isMorning) 9101 else 9102, notification)
    }

    private suspend fun handleWorkoutStreakCheck(context: Context) {
        val stats = workoutRepository.getCurrentStats()
        if (stats.currentStreakDays <= 0 || stats.workedOutToday) return
        if (!canPostNotifications(context)) return

        val openIntent = PendingIntent.getActivity(
            context,
            9103,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WorkoutRepository.EXTRA_OPEN_ROUTE, WorkoutRepository.ROUTE_WORKOUTS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = "You have a ${stats.currentStreakDays}-day workout streak! Log a quick walk or workout before midnight so it doesn't break."
        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_WORKOUTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Streak at Risk • ${stats.currentStreakDays} Days")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(9103, notification)
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val ACTION_MORNING_BRIEF = "com.orbit.app.ACTION_MORNING_BRIEF"
        const val ACTION_NIGHT_BRIEF = "com.orbit.app.ACTION_NIGHT_BRIEF"
        const val ACTION_WORKOUT_STREAK_CHECK = "com.orbit.app.ACTION_WORKOUT_STREAK_CHECK"

        const val KEY_BRIEF_SUMMARY = "latest_scheduled_brief_summary"
        const val KEY_BRIEF_PROVIDER = "latest_scheduled_brief_provider"
    }
}
