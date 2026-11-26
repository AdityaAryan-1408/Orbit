package com.orbit.app.core.planner

import com.orbit.app.core.database.FocusDao
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.database.HabitCategory
import com.orbit.app.core.database.HabitDao
import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.HabitLogEntity
import com.orbit.app.core.database.RecurrenceCalculator
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.TaskDao
import com.orbit.app.core.database.TaskEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class ActivityTimeframe(val label: String) {
    WEEK("Week"),
    MONTH("Month"),
    ALL("All Time")
}

data class HabitWithProgress(
    val habit: HabitEntity,
    val completedCount: Int
) {
    val progress: Float
        get() = if (habit.targetCount <= 0) 1f else (completedCount.toFloat() / habit.targetCount).coerceIn(0f, 1f)
    val isCompleted: Boolean
        get() = completedCount >= habit.targetCount
}

data class ActivitySummary(
    val currentStreakDays: Int,
    val weeklyCompletionPercent: Int,
    val completedHabitUnitsThisWeek: Int,
    val totalHabitUnitsThisWeek: Int,
    val dailyBarFractions: List<Pair<String, Float>>,
    val categoryBreakdowns: List<Pair<HabitCategory, Float>>,
    val totalFocusMinutes: Int = 0,
    val completedFocusSessions: Int = 0,
    val abandonedFocusSessions: Int = 0,
    val focusMinutesByTag: List<Pair<String, Int>> = emptyList(),
    val completedTasksCount: Int = 0,
    val pendingTasksCount: Int = 0,
    val activeRemindersCount: Int = 0
)

@Singleton
class PlannerRepository @Inject constructor(
    private val habitDao: HabitDao,
    private val taskDao: TaskDao,
    private val focusDao: FocusDao,
    private val reminderDao: ReminderDao
) {
    val tasks: Flow<List<TaskEntity>> = taskDao.observeAllTasks()

    fun observeHabitsForDate(date: LocalDate): Flow<List<HabitWithProgress>> {
        val epochDay = date.toEpochDay()
        return combine(
            habitDao.observeActiveHabits(),
            habitDao.observeLogsForDay(epochDay)
        ) { habits, logs ->
            val logMap = logs.associateBy { it.habitId }
            habits
                .filter { RecurrenceCalculator.isDaySelected(date.dayOfWeek, it.repeatDaysMask) }
                .map { habit ->
                    HabitWithProgress(
                        habit = habit,
                        completedCount = logMap[habit.id]?.completedCount ?: 0
                    )
                }
        }
    }

    fun observeActivitySummary(
        timeframe: ActivityTimeframe = ActivityTimeframe.WEEK,
        today: LocalDate = LocalDate.now()
    ): Flow<ActivitySummary> {
        val weekStart = today.with(DayOfWeek.MONDAY)
        val weekEnd = weekStart.plusDays(6)
        val lookbackStart = when (timeframe) {
            ActivityTimeframe.WEEK -> today.minusDays(29)
            ActivityTimeframe.MONTH -> today.minusDays(29)
            ActivityTimeframe.ALL -> today.minusDays(365)
        }

        return combine(
            habitDao.observeActiveHabits(),
            habitDao.observeLogsBetween(lookbackStart.toEpochDay(), weekEnd.toEpochDay()),
            focusDao.observeHistory(),
            taskDao.observeAllTasks(),
            reminderDao.observeAll()
        ) { habits, logs, focusHistory, allTasks, allReminders ->
            val base = computeActivitySummary(habits, logs, today)
            val cutoffMs = when (timeframe) {
                ActivityTimeframe.WEEK -> weekStart.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ActivityTimeframe.MONTH -> today.minusDays(30).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ActivityTimeframe.ALL -> 0L
            }

            val scopedFocus = focusHistory.filter { it.startedAtEpochMs >= cutoffMs }
            val completedFocus = scopedFocus.count { it.status == FocusSessionStatus.COMPLETED }
            val abandonedFocus = scopedFocus.count { it.status == FocusSessionStatus.ABANDONED }
            val totalFocusMin = scopedFocus
                .filter { it.status == FocusSessionStatus.COMPLETED || it.status == FocusSessionStatus.ABANDONED }
                .sumOf { it.elapsedSeconds } / 60

            val byTag = scopedFocus
                .filter { it.elapsedSeconds >= 60 }
                .groupBy { it.label }
                .mapValues { (_, list) -> list.sumOf { it.elapsedSeconds } / 60 }
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value }

            base.copy(
                totalFocusMinutes = totalFocusMin,
                completedFocusSessions = completedFocus,
                abandonedFocusSessions = abandonedFocus,
                focusMinutesByTag = byTag,
                completedTasksCount = allTasks.count { it.isCompleted },
                pendingTasksCount = allTasks.count { !it.isCompleted },
                activeRemindersCount = allReminders.count { it.isEnabled }
            )
        }
    }

    suspend fun createHabit(
        title: String,
        category: HabitCategory,
        targetCount: Int,
        unitLabel: String,
        colorArgb: Long,
        repeatDaysMask: Int
    ): Long {
        return habitDao.insertHabit(
            HabitEntity(
                title = title.trim(),
                category = category,
                targetCount = targetCount.coerceAtLeast(1),
                unitLabel = unitLabel.trim().ifBlank { "times" },
                colorArgb = colorArgb,
                repeatDaysMask = if (repeatDaysMask == 0) 0b1111111 else repeatDaysMask
            )
        )
    }

    suspend fun incrementHabit(habit: HabitEntity, date: LocalDate) {
        val epochDay = date.toEpochDay()
        val existing = habitDao.getLog(habit.id, epochDay)?.completedCount ?: 0
        val next = if (existing >= habit.targetCount) 0 else existing + 1
        habitDao.upsertLog(HabitLogEntity(habit.id, epochDay, next))
    }

    suspend fun archiveHabit(habitId: Long) {
        habitDao.archiveHabit(habitId)
    }

    suspend fun createTask(title: String, notes: String = "", dueDate: LocalDate = LocalDate.now()): Long {
        return taskDao.insertTask(
            TaskEntity(
                title = title.trim(),
                notes = notes.trim(),
                dueDateEpochDay = dueDate.toEpochDay()
            )
        )
    }

    suspend fun toggleTask(task: TaskEntity) {
        val nextCompleted = !task.isCompleted
        taskDao.updateTask(
            task.copy(
                isCompleted = nextCompleted,
                completedAtEpochMs = if (nextCompleted) System.currentTimeMillis() else null
            )
        )
    }

    suspend fun deleteTask(taskId: Long) {
        taskDao.deleteTask(taskId)
    }

    companion object {
        fun computeActivitySummary(
            habits: List<HabitEntity>,
            logs: List<HabitLogEntity>,
            today: LocalDate
        ): ActivitySummary {
            if (habits.isEmpty()) {
                val emptyDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map { it to 0f }
                return ActivitySummary(0, 0, 0, 0, emptyDays, emptyList())
            }

            val logMap = logs.associateBy { it.habitId to it.dateEpochDay }
            val weekStart = today.with(DayOfWeek.MONDAY)

            var weekCompleted = 0
            var weekScheduled = 0
            val bars = mutableListOf<Pair<String, Float>>()

            for (offset in 0..6) {
                val day = weekStart.plusDays(offset.toLong())
                val dayHabits = habits.filter { RecurrenceCalculator.isDaySelected(day.dayOfWeek, it.repeatDaysMask) }
                val scheduledCount = dayHabits.size
                val doneCount = dayHabits.count { habit ->
                    (logMap[habit.id to day.toEpochDay()]?.completedCount ?: 0) >= habit.targetCount
                }
                if (!day.isAfter(today)) {
                    weekScheduled += scheduledCount
                    weekCompleted += doneCount
                }
                val fraction = if (scheduledCount == 0) 0f else doneCount.toFloat() / scheduledCount
                bars.add(day.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() } to fraction)
            }

            // Streak: consecutive days up to today (or yesterday if today not yet finished) with >= 1 completed habit
            var streak = 0
            var cursor = today
            for (i in 0 until 30) {
                val dayHabits = habits.filter { RecurrenceCalculator.isDaySelected(cursor.dayOfWeek, it.repeatDaysMask) }
                val anyDone = dayHabits.any { h ->
                    (logMap[h.id to cursor.toEpochDay()]?.completedCount ?: 0) >= h.targetCount
                }
                if (anyDone) {
                    streak++
                    cursor = cursor.minusDays(1)
                } else if (i == 0) {
                    cursor = cursor.minusDays(1)
                } else {
                    break
                }
            }

            val categoryBreakdowns = HabitCategory.entries.mapNotNull { cat ->
                val catHabits = habits.filter { it.category == cat }
                if (catHabits.isEmpty()) return@mapNotNull null
                var catDone = 0
                var catTotal = 0
                for (offset in 0..6) {
                    val day = weekStart.plusDays(offset.toLong())
                    if (day.isAfter(today)) continue
                    val scheduled = catHabits.filter { RecurrenceCalculator.isDaySelected(day.dayOfWeek, it.repeatDaysMask) }
                    catTotal += scheduled.size
                    catDone += scheduled.count { h ->
                        (logMap[h.id to day.toEpochDay()]?.completedCount ?: 0) >= h.targetCount
                    }
                }
                val pct = if (catTotal == 0) 0f else catDone.toFloat() / catTotal
                cat to pct
            }

            val weeklyPct = if (weekScheduled == 0) 0 else ((weekCompleted * 100f) / weekScheduled).toInt()
            return ActivitySummary(
                currentStreakDays = streak,
                weeklyCompletionPercent = weeklyPct,
                completedHabitUnitsThisWeek = weekCompleted,
                totalHabitUnitsThisWeek = weekScheduled,
                dailyBarFractions = bars,
                categoryBreakdowns = categoryBreakdowns
            )
        }
    }
}
