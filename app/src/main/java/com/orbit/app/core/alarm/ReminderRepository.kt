package com.orbit.app.core.alarm

import com.orbit.app.core.database.RecurrenceCalculator
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.widget.NextRemindersWidgetUpdater
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderRepository @Inject constructor(
    private val reminderDao: ReminderDao,
    private val alarmScheduler: OrbitAlarmScheduler,
    private val widgetUpdater: NextRemindersWidgetUpdater
) {
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun createReminder(
        title: String,
        notes: String = "",
        triggerAtEpochMs: Long,
        isAlarm: Boolean,
        recurrence: RecurrenceType = RecurrenceType.NONE,
        recurrenceDaysMask: Int = 0,
        snoozeMinutes: Int = 10,
        snoozeChallengeType: SnoozeChallengeType = SnoozeChallengeType.NONE,
        snoozeChallengeCount: Int = 1,
        customTuneUri: String? = null,
        tuneStartMs: Long = 0L,
        tuneEndMs: Long = 0L,
        remindDayBeforeMultiple: Boolean = false
    ): Long {
        val entity = ReminderEntity(
            title = title.trim(),
            notes = notes.trim(),
            triggerAtEpochMs = triggerAtEpochMs,
            isAlarm = isAlarm,
            recurrence = recurrence,
            recurrenceDaysMask = recurrenceDaysMask,
            isEnabled = true,
            snoozeMinutes = snoozeMinutes.coerceIn(1, 60),
            snoozeChallengeType = snoozeChallengeType,
            snoozeChallengeCount = snoozeChallengeCount.coerceIn(1, 5),
            customTuneUri = customTuneUri,
            tuneStartMs = tuneStartMs,
            tuneEndMs = tuneEndMs,
            remindDayBeforeMultiple = remindDayBeforeMultiple
        )
        val id = reminderDao.insert(entity)
        alarmScheduler.schedule(entity.copy(id = id))
        widgetUpdater.requestUpdate()
        return id
    }

    suspend fun setEnabled(reminder: ReminderEntity, enabled: Boolean) {
        val now = System.currentTimeMillis()
        val updatedTrigger = if (enabled && reminder.triggerAtEpochMs <= now) {
            RecurrenceCalculator.nextTriggerEpochMs(
                currentTriggerMs = reminder.triggerAtEpochMs,
                recurrence = reminder.recurrence,
                daysMask = reminder.recurrenceDaysMask,
                nowMs = now
            ) ?: (now + 60_000L)
        } else {
            reminder.triggerAtEpochMs
        }
        val updated = reminder.copy(isEnabled = enabled, triggerAtEpochMs = updatedTrigger)
        reminderDao.update(updated)
        if (enabled) {
            alarmScheduler.schedule(updated)
        } else {
            alarmScheduler.cancel(updated.id)
        }
        widgetUpdater.requestUpdate()
    }

    suspend fun deleteReminder(id: Long) {
        alarmScheduler.cancel(id)
        reminderDao.deleteById(id)
        widgetUpdater.requestUpdate()
    }

    suspend fun updateReminder(updated: ReminderEntity) {
        reminderDao.update(updated)
        if (updated.isEnabled) {
            alarmScheduler.schedule(updated)
        } else {
            alarmScheduler.cancel(updated.id)
        }
        widgetUpdater.requestUpdate()
    }

    suspend fun bumpReminderMinutes(reminder: ReminderEntity, addMinutes: Int) {
        val base = maxOf(System.currentTimeMillis(), reminder.triggerAtEpochMs)
        val nextTrigger = base + addMinutes * 60_000L
        updateReminder(
            reminder.copy(
                triggerAtEpochMs = nextTrigger,
                isEnabled = true
            )
        )
    }

    suspend fun rescheduleAllEnabled() {
        val now = System.currentTimeMillis()
        val enabled = reminderDao.getEnabledReminders()
        for (item in enabled) {
            if (item.triggerAtEpochMs > now) {
                alarmScheduler.schedule(item)
            } else {
                val next = RecurrenceCalculator.nextTriggerEpochMs(
                    currentTriggerMs = item.triggerAtEpochMs,
                    recurrence = item.recurrence,
                    daysMask = item.recurrenceDaysMask,
                    nowMs = now
                )
                if (next != null) {
                    val updated = item.copy(triggerAtEpochMs = next)
                    reminderDao.update(updated)
                    alarmScheduler.schedule(updated)
                } else {
                    // Missed non-recurring reminder during power-off: disable cleanly
                    reminderDao.update(item.copy(isEnabled = false))
                }
            }
        }
        widgetUpdater.requestUpdate()
    }
}
