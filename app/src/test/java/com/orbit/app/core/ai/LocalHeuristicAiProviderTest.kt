package com.orbit.app.core.ai

import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.planner.HabitWithProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalHeuristicAiProviderTest {

    private val provider = LocalHeuristicAiProvider()

    @Test
    fun producesOfflineSummaryAndPrioritiesWithoutApiKey() = runBlocking {
        val ctx = OrbitAiContext(
            periodHours = 12,
            totalNotifications = 3,
            importantNotifications = emptyList(),
            notificationsByApp = mapOf("Messages" to 3),
            upcomingReminders = emptyList(),
            pendingTasks = listOf(TaskEntity(id = 1L, title = "Pay rent", dueDateEpochDay = 1L)),
            todayHabits = listOf(
                HabitWithProgress(
                    habit = HabitEntity(id = 1L, title = "Hydration", targetCount = 4, unitLabel = "glasses"),
                    completedCount = 2
                )
            )
        )

        val summary = provider.answer("Summarize my day", ctx)
        assertEquals(OrbitAiSource.ON_DEVICE, summary.source)
        assertTrue(summary.answer.contains("Pay rent"))
        assertTrue(summary.answer.contains("0 of 1 completed"))

        val priorities = provider.answer("What should I prioritize?", ctx)
        assertEquals(OrbitAiSource.ON_DEVICE, priorities.source)
        assertTrue(priorities.answer.contains("Pay rent"))
    }
}
