package com.orbit.app.core.planner

import com.orbit.app.core.database.HabitCategory
import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.HabitLogEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PlannerRepositoryTest {

    @Test
    fun computesStreakAndWeeklyCompletion() {
        val wednesday = LocalDate.of(2026, 11, 25) // Wednesday
        val habit = HabitEntity(
            id = 1L,
            title = "Hydration",
            category = HabitCategory.HEALTH,
            targetCount = 4,
            repeatDaysMask = 0b1111111
        )
        val logs = listOf(
            HabitLogEntity(1L, wednesday.minusDays(2).toEpochDay(), 4), // Mon done
            HabitLogEntity(1L, wednesday.minusDays(1).toEpochDay(), 4), // Tue done
            HabitLogEntity(1L, wednesday.toEpochDay(), 4)               // Wed done
        )

        val summary = PlannerRepository.computeActivitySummary(listOf(habit), logs, wednesday)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(100, summary.weeklyCompletionPercent)
        assertEquals(3, summary.completedHabitUnitsThisWeek)
        assertEquals(3, summary.totalHabitUnitsThisWeek)
    }
}
