package com.orbit.app.core.backup

import com.orbit.app.core.alarm.OrbitAlarmScheduler
import com.orbit.app.core.database.HabitCategory
import com.orbit.app.core.database.HabitDao
import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.core.database.TaskDao
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.GlassTierPreference
import com.orbit.app.core.datastore.OrbitAccents
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.datastore.ThemeMode
import com.orbit.app.widget.NextRemindersWidgetUpdater
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class OrbitBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtEpochMs: Long,
    val settings: BackupSettings,
    val reminders: List<BackupReminder>,
    val habits: List<BackupHabit> = emptyList(),
    val tasks: List<BackupTask> = emptyList()
)

@Serializable
data class BackupSettings(
    val themeMode: ThemeMode,
    val accentId: String,
    val customAccentArgb: Long? = null,
    val useDynamicColor: Boolean,
    val glassTierPreference: GlassTierPreference,
    val reduceTransparency: Boolean
)

@Serializable
data class BackupReminder(
    val title: String,
    val notes: String,
    val triggerAtEpochMs: Long,
    val isAlarm: Boolean,
    val recurrence: RecurrenceType,
    val recurrenceDaysMask: Int,
    val isEnabled: Boolean,
    val snoozeMinutes: Int,
    val snoozeChallengeType: SnoozeChallengeType = SnoozeChallengeType.NONE
)

@Serializable
data class BackupHabit(
    val title: String,
    val category: HabitCategory,
    val targetCount: Int,
    val unitLabel: String,
    val colorArgb: Long,
    val repeatDaysMask: Int
)

@Serializable
data class BackupTask(
    val title: String,
    val notes: String,
    val dueDateEpochDay: Long,
    val isCompleted: Boolean
)

/**
 * Exports and imports non-notification data (reminders, habits, tasks, and appearance settings).
 * Notification history and rules are explicitly excluded per PRD Section 2.2.
 */
@Singleton
class OrbitBackupManager @Inject constructor(
    private val reminderDao: ReminderDao,
    private val habitDao: HabitDao,
    private val taskDao: TaskDao,
    private val preferencesRepository: PreferencesRepository,
    private val alarmScheduler: OrbitAlarmScheduler,
    private val widgetUpdater: NextRemindersWidgetUpdater
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportJson(): String {
        val settings = preferencesRepository.appearanceSettings.first()
        val reminders = reminderDao.getEnabledReminders()
        val habits = habitDao.getActiveHabits()
        val tasks = taskDao.getPendingTasks()

        val payload = OrbitBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            settings = settings.toBackup(),
            reminders = reminders.map {
                BackupReminder(
                    title = it.title,
                    notes = it.notes,
                    triggerAtEpochMs = it.triggerAtEpochMs,
                    isAlarm = it.isAlarm,
                    recurrence = it.recurrence,
                    recurrenceDaysMask = it.recurrenceDaysMask,
                    isEnabled = it.isEnabled,
                    snoozeMinutes = it.snoozeMinutes,
                    snoozeChallengeType = it.snoozeChallengeType
                )
            },
            habits = habits.map {
                BackupHabit(
                    title = it.title,
                    category = it.category,
                    targetCount = it.targetCount,
                    unitLabel = it.unitLabel,
                    colorArgb = it.colorArgb,
                    repeatDaysMask = it.repeatDaysMask
                )
            },
            tasks = tasks.map {
                BackupTask(
                    title = it.title,
                    notes = it.notes,
                    dueDateEpochDay = it.dueDateEpochDay,
                    isCompleted = it.isCompleted
                )
            }
        )
        return json.encodeToString(payload)
    }

    suspend fun importJson(rawJson: String): Int {
        val payload = json.decodeFromString<OrbitBackupPayload>(rawJson)
        preferencesRepository.setThemeMode(payload.settings.themeMode)
        if (payload.settings.customAccentArgb != null) {
            preferencesRepository.setCustomAccent(payload.settings.customAccentArgb)
        } else {
            preferencesRepository.setAccentPreset(OrbitAccents.byId(payload.settings.accentId))
        }
        preferencesRepository.setUseDynamicColor(payload.settings.useDynamicColor)
        preferencesRepository.setGlassTierPreference(payload.settings.glassTierPreference)
        preferencesRepository.setReduceTransparency(payload.settings.reduceTransparency)

        var importedCount = 0
        val now = System.currentTimeMillis()
        for (item in payload.reminders) {
            val entity = ReminderEntity(
                title = item.title,
                notes = item.notes,
                triggerAtEpochMs = item.triggerAtEpochMs,
                isAlarm = item.isAlarm,
                recurrence = item.recurrence,
                recurrenceDaysMask = item.recurrenceDaysMask,
                isEnabled = item.isEnabled && item.triggerAtEpochMs > now,
                snoozeMinutes = item.snoozeMinutes,
                snoozeChallengeType = item.snoozeChallengeType
            )
            val id = reminderDao.insert(entity)
            if (entity.isEnabled) {
                alarmScheduler.schedule(entity.copy(id = id))
            }
            importedCount++
        }
        for (h in payload.habits) {
            habitDao.insertHabit(
                HabitEntity(
                    title = h.title,
                    category = h.category,
                    targetCount = h.targetCount,
                    unitLabel = h.unitLabel,
                    colorArgb = h.colorArgb,
                    repeatDaysMask = h.repeatDaysMask
                )
            )
            importedCount++
        }
        for (t in payload.tasks) {
            taskDao.insertTask(
                TaskEntity(
                    title = t.title,
                    notes = t.notes,
                    dueDateEpochDay = t.dueDateEpochDay,
                    isCompleted = t.isCompleted
                )
            )
            importedCount++
        }
        widgetUpdater.requestUpdate()
        return importedCount
    }

    private fun AppearanceSettings.toBackup() = BackupSettings(
        themeMode = themeMode,
        accentId = accentId,
        customAccentArgb = customAccentArgb,
        useDynamicColor = useDynamicColor,
        glassTierPreference = glassTierPreference,
        reduceTransparency = reduceTransparency
    )
}
