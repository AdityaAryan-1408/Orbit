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
import com.orbit.app.core.brief.DailyBriefRepository
import com.orbit.app.core.database.AppMetadataDao
import com.orbit.app.core.database.AppMetadataEntity
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

@AndroidEntryPoint
class ScheduledTasksReceiver : BroadcastReceiver() {

    @Inject lateinit var orbitAiRepository: OrbitAiRepository
    @Inject lateinit var dailyBriefRepository: DailyBriefRepository
    @Inject lateinit var notificationDao: NotificationDao
    @Inject lateinit var preferencesRepository: PreferencesRepository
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
                        val zone = ZoneId.systemDefault()
                        val sinceTenPm = ZonedDateTime.of(
                            LocalDate.now(zone).minusDays(1),
                            LocalTime.of(22, 0),
                            zone
                        ).toInstant().toEpochMilli()
                        handleDailyBrief(
                            context = context,
                            isMorning = true,
                            sinceEpochMs = sinceTenPm,
                            periodHoursLabel = 10,
                            windowLabel = "Overnight • 10 PM – 8 AM",
                            prompt = "Give me a crisp 8 AM morning briefing summarizing notifications received overnight since 10 PM last night, plus today's priorities and upcoming reminders."
                        )
                        scheduledNotifier.scheduleDailyTask(
                            ACTION_MORNING_BRIEF,
                            OrbitScheduledNotifier.REQ_MORNING_BRIEF,
                            LocalTime.of(8, 0)
                        )
                    }
                    ACTION_NIGHT_BRIEF -> {
                        val zone = ZoneId.systemDefault()
                        val sinceEightAm = ZonedDateTime.of(
                            LocalDate.now(zone),
                            LocalTime.of(8, 0),
                            zone
                        ).toInstant().toEpochMilli()
                        handleDailyBrief(
                            context = context,
                            isMorning = false,
                            sinceEpochMs = sinceEightAm,
                            periodHoursLabel = 14,
                            windowLabel = "Daytime • 8 AM – 10 PM",
                            prompt = "Give me a concise 10 PM evening wrap-up summarizing notifications received today since 8 AM, plus pending tasks and tomorrow morning's upcoming reminders."
                        )
                        scheduledNotifier.scheduleDailyTask(
                            ACTION_NIGHT_BRIEF,
                            OrbitScheduledNotifier.REQ_NIGHT_BRIEF,
                            LocalTime.of(22, 0)
                        )
                    }
                    ACTION_MARK_ALL_SEEN -> {
                        val sinceMs = intent.getLongExtra(EXTRA_SINCE_MS, 0L)
                        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 9101)
                        if (sinceMs > 0L) {
                            notificationDao.markAllReadSince(sinceMs)
                        }
                        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        manager.cancel(notifId)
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

    private suspend fun handleDailyBrief(
        context: Context,
        isMorning: Boolean,
        sinceEpochMs: Long,
        periodHoursLabel: Int,
        windowLabel: String,
        prompt: String
    ) {
        val now = System.currentTimeMillis()
        val snapshot = dailyBriefRepository.buildSnapshotSince(sinceEpochMs, periodHoursLabel)
        val response = orbitAiRepository.ask(
            prompt = prompt,
            sinceEpochMs = sinceEpochMs,
            periodHoursLabel = periodHoursLabel
        )
        val accentColor = preferencesRepository.appearanceSettings.first().effectiveSeedArgb.toInt()

        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_SUMMARY, response.answer, now))
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_PROVIDER, response.source.name, now))
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_WINDOW_LABEL, windowLabel, now))
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_SINCE_MS, sinceEpochMs.toString(), now))
        appMetadataDao.upsert(AppMetadataEntity(KEY_BRIEF_UNTIL_MS, now.toString(), now))

        if (!canPostNotifications(context)) return

        val notifId = if (isMorning) 9101 else 9102
        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(WorkoutRepository.EXTRA_OPEN_ROUTE, ROUTE_SPECIAL_BRIEF)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markSeenIntent = PendingIntent.getBroadcast(
            context,
            notifId + 100,
            Intent(context, ScheduledTasksReceiver::class.java).apply {
                action = ACTION_MARK_ALL_SEEN
                putExtra(EXTRA_SINCE_MS, sinceEpochMs)
                putExtra(EXTRA_NOTIF_ID, notifId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isMorning) "Morning Brief • 10 PM – 8 AM" else "Night Brief • 8 AM – 10 PM"
        val collapsedLine = if (snapshot.totalNotifications == 0) {
            "All quiet • ${snapshot.pendingTasksCount} tasks pending"
        } else {
            "${snapshot.totalNotifications} notifications • ${snapshot.unreadNotifications} unread"
        }

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .setSummaryText(stripMarkdown(response.answer).replace("\n", " ").take(90))

        if (snapshot.appGroupSummaries.isEmpty()) {
            inboxStyle.addLine("No new notifications in this window.")
        } else {
            snapshot.appGroupSummaries.take(5).forEach { g ->
                val snippet = g.latestTitle.take(36)
                inboxStyle.addLine("${g.appName} (${g.totalCount}) — $snippet")
            }
        }

        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_DAILY_BRIEF)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(collapsedLine)
            .setColor(accentColor)
            .setStyle(inboxStyle)
            .setSortKey("0")
            .setContentIntent(openIntent)
            .addAction(0, "Open Brief", openIntent)
            .addAction(0, "Mark All Seen", markSeenIntent)
            .setAutoCancel(true)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notifId, notification)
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

    private fun stripMarkdown(raw: String): String {
        return raw
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("__(.*?)__"), "$1")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("(?m)^\\s*[-*]\\s+"), "• ")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    companion object {
        const val ACTION_MORNING_BRIEF = "com.orbit.app.ACTION_MORNING_BRIEF"
        const val ACTION_NIGHT_BRIEF = "com.orbit.app.ACTION_NIGHT_BRIEF"
        const val ACTION_MARK_ALL_SEEN = "com.orbit.app.ACTION_MARK_ALL_SEEN"
        const val ACTION_WORKOUT_STREAK_CHECK = "com.orbit.app.ACTION_WORKOUT_STREAK_CHECK"

        const val EXTRA_SINCE_MS = "brief_since_ms"
        const val EXTRA_NOTIF_ID = "brief_notif_id"
        const val ROUTE_SPECIAL_BRIEF = "special_brief"

        const val KEY_BRIEF_SUMMARY = "latest_scheduled_brief_summary"
        const val KEY_BRIEF_PROVIDER = "latest_scheduled_brief_provider"
        const val KEY_BRIEF_WINDOW_LABEL = "latest_scheduled_brief_window"
        const val KEY_BRIEF_SINCE_MS = "latest_scheduled_brief_since_ms"
        const val KEY_BRIEF_UNTIL_MS = "latest_scheduled_brief_until_ms"
    }
}
