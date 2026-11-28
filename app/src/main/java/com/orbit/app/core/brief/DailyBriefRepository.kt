package com.orbit.app.core.brief

import android.content.Context
import com.orbit.app.core.database.AppMetadataDao
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.database.FocusDao
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.database.HabitDao
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.TaskDao
import com.orbit.app.core.database.WorkoutDao
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

data class BriefAppGroupSummary(
    val packageName: String,
    val appName: String,
    val totalCount: Int,
    val unreadCount: Int,
    val latestTitle: String,
    val latestText: String,
    val latestEpochMs: Long,
    val isImportant: Boolean,
    val items: List<CapturedNotificationEntity> = emptyList()
)

data class WhyHighlightItem(
    val id: Long,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val reason: String,
    val postedAtEpochMs: Long
)

data class DayShapeSlot(
    val timeLabel: String,
    val title: String,
    val isFreeFocusSlot: Boolean
)

data class TopPriorityItem(
    val taskId: Long,
    val title: String,
    val suggestedSlot: String
)

data class NoiseReportEntry(
    val packageName: String,
    val appName: String,
    val totalCount: Int,
    val unreadCount: Int
)

data class DailyBriefSnapshot(
    val generatedAtEpochMs: Long,
    val periodHours: Int,
    val totalNotifications: Int,
    val unreadNotifications: Int = 0,
    val importantNotifications: List<CapturedNotificationEntity>,
    val notificationsByApp: Map<String, Int>,
    val appGroupSummaries: List<BriefAppGroupSummary> = emptyList(),
    val upcomingReminders: List<ReminderEntity>,
    val pendingTasksCount: Int = 0,
    val habitsDone: Int = 0,
    val habitsTotal: Int = 0,
    val focusMinutesToday: Int = 0,
    val workoutStreakDays: Int = 0,
    val workedOutToday: Boolean = false,
    val isMorningMode: Boolean = false,
    val isNightMode: Boolean = false,
    val whyHighlights: List<WhyHighlightItem> = emptyList(),
    val dayShapeSlots: List<DayShapeSlot> = emptyList(),
    val top3Priorities: List<TopPriorityItem> = emptyList(),
    val yesterdayOneLiner: String? = null,
    val screenOffEstimate: String? = null,
    val phoneHealthWarning: String? = null,
    val noiseReport: List<NoiseReportEntry> = emptyList()
)

@Singleton
class DailyBriefRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationDao: NotificationDao,
    private val reminderDao: ReminderDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val focusDao: FocusDao,
    private val workoutDao: WorkoutDao,
    private val appMetadataDao: AppMetadataDao
) {
    fun observeSnapshot(periodHours: Int): Flow<DailyBriefSnapshot> {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        return combine(
            notificationDao.observeRecent(limit = 250),
            notificationDao.observeRules(),
            reminderDao.observeUpcomingEnabled(limit = 8),
            taskDao.observeAllTasks(),
            habitDao.observeActiveHabits()
        ) { recent, rules, upcoming, tasks, habits ->
            val now = System.currentTimeMillis()
            val since = now - periodHours * 3_600_000L
            val ruleMap = rules.associateBy { it.packageName }
            val inWindow = recent.filter { it.postedAtEpochMs >= since }
            val zone = ZoneId.systemDefault()
            val nowTime = LocalTime.now(zone)

            val appSummaries = inWindow
                .groupBy { it.packageName }
                .map { (pkg, list) ->
                    val sorted = list.sortedByDescending { it.postedAtEpochMs }
                    val latest = sorted.first()
                    val rule = ruleMap[pkg]
                    BriefAppGroupSummary(
                        packageName = pkg,
                        appName = latest.appName,
                        totalCount = sorted.size,
                        unreadCount = sorted.count { !it.isRead },
                        latestTitle = latest.title,
                        latestText = latest.text,
                        latestEpochMs = latest.postedAtEpochMs,
                        isImportant = rule?.isPrioritized ?: sorted.any { it.isImportant },
                        items = sorted
                    )
                }
                .sortedWith(
                    compareByDescending<BriefAppGroupSummary> { it.isImportant }
                        .thenByDescending { it.latestEpochMs }
                )

            val important = inWindow.filter { item ->
                val rule = ruleMap[item.packageName]
                rule?.isPrioritized ?: item.isImportant
            }.take(10)

            // Extra intelligence signals (suspend queries safe inside combine transform!)
            val todayEpoch = today.toEpochDay()
            val yesterdayEpoch = yesterday.toEpochDay()
            val todayLogs = habitDao.getLogsForDate(todayEpoch).associateBy { it.habitId }
            val habitsDone = habits.count { h -> (todayLogs[h.id]?.completedCount ?: 0) >= h.targetCount }

            val yLogs = habitDao.getLogsForDate(yesterdayEpoch).associateBy { it.habitId }
            val yHabitsDone = habits.count { h -> (yLogs[h.id]?.completedCount ?: 0) >= h.targetCount }

            val allFocus = focusDao.getAllSessions()
            val todayFocusMin = allFocus.filter {
                it.status == FocusSessionStatus.COMPLETED &&
                    Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate() == today
            }.sumOf { it.elapsedSeconds } / 60

            val yFocusMin = allFocus.filter {
                it.status == FocusSessionStatus.COMPLETED &&
                    Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate() == yesterday
            }.sumOf { it.elapsedSeconds } / 60

            val avgFocusMin = if (allFocus.isEmpty()) 0 else {
                val days = allFocus.map { Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate() }.distinct().size.coerceAtLeast(1)
                (allFocus.filter { it.status == FocusSessionStatus.COMPLETED }.sumOf { it.elapsedSeconds } / 60) / days
            }

            val yesterdayLine = buildYesterdayLine(
                yHabitsDone = yHabitsDone,
                habitsTotal = habits.size,
                yFocusMin = yFocusMin,
                avgFocusMin = avgFocusMin
            )

            val wStats = WorkoutRepository.computeStats(workoutDao.getAll(), today)

            // Why Is This Here?
            val whyList = buildWhyHighlights(inWindow, ruleMap)

            // Day Shape + Top 3 for Today
            val dayShape = buildDayShape(upcoming, today, zone)
            val freeSlots = dayShape.filter { it.isFreeFocusSlot }.map { it.timeLabel }
            val pendingTasks = tasks.filter { !it.isCompleted }
                .sortedBy { it.dueDateEpochDay }
            val top3 = pendingTasks.take(3).mapIndexed { index, task ->
                TopPriorityItem(
                    taskId = task.id,
                    title = task.title,
                    suggestedSlot = freeSlots.getOrElse(index) { "Flexible today" }
                )
            }

            // Noise Report (apps with >= 5 notifications in window)
            val noise = appSummaries
                .filter { it.totalCount >= 5 }
                .sortedByDescending { it.totalCount }
                .take(4)
                .map { NoiseReportEntry(it.packageName, it.appName, it.totalCount, it.unreadCount) }

            DailyBriefSnapshot(
                generatedAtEpochMs = now,
                periodHours = periodHours,
                totalNotifications = inWindow.size,
                unreadNotifications = inWindow.count { !it.isRead },
                importantNotifications = important,
                notificationsByApp = inWindow.groupingBy { it.appName }.eachCount(),
                appGroupSummaries = appSummaries,
                upcomingReminders = upcoming,
                pendingTasksCount = pendingTasks.size,
                habitsDone = habitsDone,
                habitsTotal = habits.size,
                focusMinutesToday = todayFocusMin,
                workoutStreakDays = wStats.currentStreakDays,
                workedOutToday = wStats.workedOutToday,
                isMorningMode = nowTime.hour < 12,
                isNightMode = nowTime.hour >= 20,
                whyHighlights = whyList,
                dayShapeSlots = dayShape,
                top3Priorities = top3,
                yesterdayOneLiner = yesterdayLine,
                screenOffEstimate = ScreenOffTracker.getOvernightEstimate(context),
                phoneHealthWarning = PhoneHealthChecker.getWarningIfNeeded(),
                noiseReport = noise
            )
        }
    }

    private suspend fun buildWhyHighlights(
        items: List<CapturedNotificationEntity>,
        ruleMap: Map<String, com.orbit.app.core.database.AppNotificationRuleEntity>
    ): List<WhyHighlightItem> {
        val scored = items.mapNotNull { item ->
            val bias = appMetadataDao.get("brief_bias_${item.packageName}")?.value?.toIntOrNull() ?: 0
            val rule = ruleMap[item.packageName]
            val lower = "${item.title} ${item.text}".lowercase()
            var score = bias * 3
            val reasons = mutableListOf<String>()

            if (rule?.isPrioritized == true) {
                score += 5
                reasons += "Priority app"
            } else if (item.isImportant) {
                score += 3
                reasons += "Direct message / alert"
            }
            if (listOf("due", "deadline", "today", "tomorrow", "meeting", "flight", "otp", "urgent", "bill").any { it in lower }) {
                score += 3
                reasons += "Mentions timing or action"
            }
            if (bias > 0) reasons += "Boosted by your feedback"
            if (score <= 0) return@mapNotNull null

            score to WhyHighlightItem(
                id = item.id,
                packageName = item.packageName,
                appName = item.appName,
                title = item.title,
                text = item.text,
                reason = reasons.firstOrNull() ?: "Relevant update",
                postedAtEpochMs = item.postedAtEpochMs
            )
        }
        return scored.sortedByDescending { it.first }
            .distinctBy { "${it.second.packageName}:${it.second.title}" }
            .take(5)
            .map { it.second }
    }

    private fun buildDayShape(
        upcoming: List<ReminderEntity>,
        today: LocalDate,
        zone: ZoneId
    ): List<DayShapeSlot> {
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
        val todayReminders = upcoming.filter {
            Instant.ofEpochMilli(it.triggerAtEpochMs).atZone(zone).toLocalDate() == today
        }.sortedBy { it.triggerAtEpochMs }

        val slots = mutableListOf<DayShapeSlot>()
        todayReminders.take(5).forEach { r ->
            val zdt = Instant.ofEpochMilli(r.triggerAtEpochMs).atZone(zone)
            slots += DayShapeSlot(
                timeLabel = zdt.format(timeFmt),
                title = r.title,
                isFreeFocusSlot = false
            )
        }

        val now = LocalTime.now(zone)
        val candidateHours = listOf(10, 14, 17, 20).filter { it > now.hour }
        val occupiedHours = todayReminders.map {
            Instant.ofEpochMilli(it.triggerAtEpochMs).atZone(zone).hour
        }.toSet()
        for (h in candidateHours) {
            if (h !in occupiedHours && slots.size < 6) {
                slots += DayShapeSlot(
                    timeLabel = LocalTime.of(h, 0).format(timeFmt),
                    title = "45m Focus slot",
                    isFreeFocusSlot = true
                )
            }
        }
        return slots
    }

    private fun buildYesterdayLine(
        yHabitsDone: Int,
        habitsTotal: Int,
        yFocusMin: Int,
        avgFocusMin: Int
    ): String? {
        if (habitsTotal == 0 && yFocusMin == 0) return null
        val focusCompare = when {
            yFocusMin == 0 -> "0m focused"
            avgFocusMin > 0 && yFocusMin >= avgFocusMin -> "${yFocusMin}m focused (above your ${avgFocusMin}m avg)"
            avgFocusMin > 0 -> "${yFocusMin}m focused (avg ${avgFocusMin}m)"
            else -> "${yFocusMin}m focused"
        }
        return "Yesterday: $yHabitsDone/$habitsTotal habits • $focusCompare."
    }

    suspend fun buildSnapshot(periodHours: Int = 24): DailyBriefSnapshot {
        val now = System.currentTimeMillis()
        val since = now - periodHours * 3_600_000L
        return buildSnapshotSince(sinceEpochMs = since, periodHoursLabel = periodHours)
    }

    suspend fun buildSnapshotSince(
        sinceEpochMs: Long,
        periodHoursLabel: Int
    ): DailyBriefSnapshot {
        val now = System.currentTimeMillis()
        notificationDao.deleteOlderThan(now - 24L * 3_600_000L)
        val notifications = notificationDao.getSince(sinceEpochMs)
        val important = notifications.filter { it.isImportant }.take(10)
        val byApp = notifications.groupingBy { it.appName }.eachCount()
        val upcoming = reminderDao.getUpcomingEnabled(limit = 5)
        val pendingTasks = taskDao.getPendingTasks()

        val appSummaries = notifications
            .groupBy { it.packageName }
            .map { (pkg, list) ->
                val sorted = list.sortedByDescending { it.postedAtEpochMs }
                val latest = sorted.first()
                BriefAppGroupSummary(
                    packageName = pkg,
                    appName = latest.appName,
                    totalCount = sorted.size,
                    unreadCount = sorted.count { !it.isRead },
                    latestTitle = latest.title,
                    latestText = latest.text,
                    latestEpochMs = latest.postedAtEpochMs,
                    isImportant = sorted.any { it.isImportant },
                    items = sorted
                )
            }
            .sortedWith(
                compareByDescending<BriefAppGroupSummary> { it.isImportant }
                    .thenByDescending { it.latestEpochMs }
            )

        return DailyBriefSnapshot(
            generatedAtEpochMs = now,
            periodHours = periodHoursLabel,
            totalNotifications = notifications.size,
            unreadNotifications = notifications.count { !it.isRead },
            importantNotifications = important,
            notificationsByApp = byApp,
            appGroupSummaries = appSummaries,
            upcomingReminders = upcoming,
            pendingTasksCount = pendingTasks.size
        )
    }
}
