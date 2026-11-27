package com.orbit.app.core.workouts

import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkoutRepositoryTest {

    @Test
    fun computeStats_countsActiveStreakIncludingYesterday() {
        val today = LocalDate.of(2026, 11, 27)
        val workouts = listOf(
            WorkoutEntity(id = 1, type = WorkoutType.WALKING, title = "Walk", durationMinutes = 30, distanceKm = 2.5, dateEpochDay = today.minusDays(1).toEpochDay()),
            WorkoutEntity(id = 2, type = WorkoutType.JOGGING, title = "Jog", durationMinutes = 25, distanceKm = 3.0, dateEpochDay = today.minusDays(2).toEpochDay()),
            WorkoutEntity(id = 3, type = WorkoutType.GYM, title = "Gym", durationMinutes = 45, dateEpochDay = today.minusDays(4).toEpochDay())
        )

        val stats = WorkoutRepository.computeStats(workouts, today = today)

        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        assertFalse(stats.workedOutToday)
        assertEquals(3, stats.totalWorkouts)
        assertEquals(100, stats.totalMinutes)
        assertEquals(5.5, stats.totalDistanceKm, 0.01)
    }

    @Test
    fun computeStats_countsTodayAndTracksLongestStreak() {
        val today = LocalDate.of(2026, 11, 27)
        val workouts = listOf(
            WorkoutEntity(id = 1, type = WorkoutType.WALKING, title = "Walk", durationMinutes = 30, dateEpochDay = today.toEpochDay()),
            WorkoutEntity(id = 2, type = WorkoutType.WALKING, title = "Walk", durationMinutes = 20, dateEpochDay = today.minusDays(1).toEpochDay()),
            WorkoutEntity(id = 3, type = WorkoutType.JOGGING, title = "Jog", durationMinutes = 40, dateEpochDay = today.minusDays(2).toEpochDay())
        )

        val stats = WorkoutRepository.computeStats(workouts, today = today)

        assertEquals(3, stats.currentStreakDays)
        assertEquals(3, stats.longestStreakDays)
        assertTrue(stats.workedOutToday)
    }
}
