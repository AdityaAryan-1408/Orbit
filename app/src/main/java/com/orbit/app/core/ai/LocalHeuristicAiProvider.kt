package com.orbit.app.core.ai

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 100% offline deterministic assistant that summarizes local Orbit data
 * without requiring any API key or network connection.
 */
@Singleton
class LocalHeuristicAiProvider @Inject constructor() : OrbitAiProvider {

    private val timeFmt = DateTimeFormatter.ofPattern("EEE, h:mm a")

    override suspend fun answer(prompt: String, context: OrbitAiContext): OrbitAiResponse {
        val q = prompt.trim().lowercase()
        val text = when {
            q.contains("priorit") || q.contains("focus") || q.contains("do next") -> buildPriorities(context)
            q.contains("notif") || q.contains("message") || q.contains("inbox") -> buildNotificationsSummary(context)
            q.contains("habit") || q.contains("routine") -> buildHabitsSummary(context)
            q.contains("remind") || q.contains("alarm") || q.contains("schedule") -> buildRemindersSummary(context)
            else -> buildFullDaySummary(context)
        }
        return OrbitAiResponse(answer = text, source = OrbitAiSource.ON_DEVICE)
    }

    private fun buildFullDaySummary(ctx: OrbitAiContext): String = buildString {
        val doneHabits = ctx.todayHabits.count { it.isCompleted }
        appendLine("Here is your Orbit snapshot (last ${ctx.periodHours}h):")
        appendLine("• Habits: $doneHabits of ${ctx.todayHabits.size} completed today")
        appendLine("• Tasks: ${ctx.pendingTasks.size} pending")
        appendLine("• Reminders: ${ctx.upcomingReminders.size} upcoming")
        appendLine("• Notifications: ${ctx.totalNotifications} captured (${ctx.importantNotifications.size} important)")

        ctx.upcomingReminders.firstOrNull()?.let { next ->
            val t = Instant.ofEpochMilli(next.triggerAtEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
            appendLine("\nNext up: ${next.title} at $t")
        }
        ctx.pendingTasks.firstOrNull()?.let { task ->
            appendLine("Top pending task: ${task.title}")
        }
    }.trim()

    private fun buildPriorities(ctx: OrbitAiContext): String = buildString {
        appendLine("Suggested priorities right now:")
        var step = 1
        ctx.upcomingReminders.take(2).forEach { r ->
            val t = Instant.ofEpochMilli(r.triggerAtEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
            appendLine("${step++}. ${r.title} ($t)")
        }
        ctx.pendingTasks.take(3).forEach { t ->
            appendLine("${step++}. Task: ${t.title}")
        }
        val remainingHabits = ctx.todayHabits.filter { !it.isCompleted }
        if (remainingHabits.isNotEmpty()) {
            appendLine("${step}. Log habit: ${remainingHabits.first().habit.title}")
        }
        if (step == 1) {
            append("You're all caught up! Great time for a 25m Deep Work session in Focus.")
        }
    }.trim()

    private fun buildNotificationsSummary(ctx: OrbitAiContext): String = buildString {
        if (ctx.totalNotifications == 0) {
            append("No notifications captured in the last ${ctx.periodHours}h.")
            return@buildString
        }
        appendLine("${ctx.totalNotifications} notifications in the last ${ctx.periodHours}h:")
        ctx.notificationsByApp.entries.sortedByDescending { it.value }.take(5).forEach { (app, count) ->
            appendLine("• $app: $count")
        }
        if (ctx.importantNotifications.isNotEmpty()) {
            appendLine("\nImportant highlights:")
            ctx.importantNotifications.take(3).forEach { n ->
                appendLine("• [${n.appName}] ${n.title}")
            }
        }
    }.trim()

    private fun buildHabitsSummary(ctx: OrbitAiContext): String {
        if (ctx.todayHabits.isEmpty()) {
            return "No habits scheduled for today. Tap + on Today to add one."
        }
        val done = ctx.todayHabits.count { it.isCompleted }
        val remaining = ctx.todayHabits.filter { !it.isCompleted }
        return buildString {
            appendLine("$done of ${ctx.todayHabits.size} habits completed today.")
            if (remaining.isNotEmpty()) {
                appendLine("Remaining:")
                remaining.forEach {
                    appendLine("• ${it.habit.title} (${it.completedCount}/${it.habit.targetCount} ${it.habit.unitLabel})")
                }
            } else {
                append("All habits for today are complete!")
            }
        }.trim()
    }

    private fun buildRemindersSummary(ctx: OrbitAiContext): String {
        if (ctx.upcomingReminders.isEmpty()) {
            return "No active reminders or alarms scheduled."
        }
        return buildString {
            appendLine("Upcoming reminders & alarms:")
            ctx.upcomingReminders.forEach { r ->
                val t = Instant.ofEpochMilli(r.triggerAtEpochMs).atZone(ZoneId.systemDefault()).format(timeFmt)
                val kind = if (r.isAlarm) "Alarm" else "Reminder"
                appendLine("• [$kind] ${r.title} — $t")
            }
        }.trim()
    }
}
