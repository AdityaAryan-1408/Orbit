package com.orbit.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class HabitCategory(val label: String) {
    HEALTH("Health"),
    FOCUS("Focus"),
    LEARNING("Learning"),
    MINDFULNESS("Mindfulness")
}

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: HabitCategory = HabitCategory.HEALTH,
    val targetCount: Int = 1,
    val unitLabel: String = "times",
    val colorArgb: Long = 0xFFFF8A71,
    val repeatDaysMask: Int = 0b1111111, // All 7 days by default
    val isArchived: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "dateEpochDay"]
)
data class HabitLogEntity(
    val habitId: Long,
    val dateEpochDay: Long,
    val completedCount: Int
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val dueDateEpochDay: Long,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
