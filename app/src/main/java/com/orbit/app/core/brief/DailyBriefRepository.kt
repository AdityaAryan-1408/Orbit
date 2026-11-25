package com.orbit.app.core.brief

import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class DailyBriefSnapshot(
    val generatedAtEpochMs: Long,
    val periodHours: Int,
    val totalNotifications: Int,
    val importantNotifications: List<CapturedNotificationEntity>,
    val notificationsByApp: Map<String, Int>,
    val upcomingReminders: List<ReminderEntity>
)

@Singleton
class DailyBriefRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val reminderDao: ReminderDao
) {
    fun observeSnapshot(periodHours: Int): Flow<DailyBriefSnapshot> {
        return combine(
            notificationDao.observeRecent(limit = 250),
            reminderDao.observeUpcomingEnabled(limit = 5)
        ) { recent, upcoming ->
            val now = System.currentTimeMillis()
            val since = now - periodHours * 3_600_000L
            val inWindow = recent.filter { it.postedAtEpochMs >= since }
            DailyBriefSnapshot(
                generatedAtEpochMs = now,
                periodHours = periodHours,
                totalNotifications = inWindow.size,
                importantNotifications = inWindow.filter { it.isImportant }.take(10),
                notificationsByApp = inWindow.groupingBy { it.appName }.eachCount(),
                upcomingReminders = upcoming
            )
        }
    }

    suspend fun buildSnapshot(periodHours: Int = 12): DailyBriefSnapshot {
        val now = System.currentTimeMillis()
        val since = now - periodHours * 3_600_000L
        val notifications = notificationDao.getSince(since)
        val important = notifications.filter { it.isImportant }.take(10)
        val byApp = notifications.groupingBy { it.appName }.eachCount()
        val upcoming = reminderDao.getUpcomingEnabled(limit = 5)

        return DailyBriefSnapshot(
            generatedAtEpochMs = now,
            periodHours = periodHours,
            totalNotifications = notifications.size,
            importantNotifications = important,
            notificationsByApp = byApp,
            upcomingReminders = upcoming
        )
    }
}
