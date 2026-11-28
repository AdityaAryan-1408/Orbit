package com.orbit.app.core.brief

import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.TaskDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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
    val isImportant: Boolean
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
    val pendingTasksCount: Int = 0
)

@Singleton
class DailyBriefRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val reminderDao: ReminderDao,
    private val taskDao: TaskDao
) {
    fun observeSnapshot(periodHours: Int): Flow<DailyBriefSnapshot> {
        return combine(
            notificationDao.observeRecent(limit = 250),
            notificationDao.observeRules(),
            reminderDao.observeUpcomingEnabled(limit = 5),
            taskDao.observeAllTasks()
        ) { recent, rules, upcoming, tasks ->
            val now = System.currentTimeMillis()
            val since = now - periodHours * 3_600_000L
            val ruleMap = rules.associateBy { it.packageName }
            val inWindow = recent.filter { it.postedAtEpochMs >= since }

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
                        isImportant = rule?.isPrioritized ?: sorted.any { it.isImportant }
                    )
                }
                .sortedByDescending { it.latestEpochMs }

            val important = inWindow.filter { item ->
                val rule = ruleMap[item.packageName]
                rule?.isPrioritized ?: item.isImportant
            }.take(10)

            DailyBriefSnapshot(
                generatedAtEpochMs = now,
                periodHours = periodHours,
                totalNotifications = inWindow.size,
                unreadNotifications = inWindow.count { !it.isRead },
                importantNotifications = important,
                notificationsByApp = inWindow.groupingBy { it.appName }.eachCount(),
                appGroupSummaries = appSummaries,
                upcomingReminders = upcoming,
                pendingTasksCount = tasks.count { !it.isCompleted }
            )
        }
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
        // Automatically discard notifications older than 24 hours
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
                    isImportant = sorted.any { it.isImportant }
                )
            }
            .sortedByDescending { it.latestEpochMs }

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
