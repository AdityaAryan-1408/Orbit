package com.orbit.app.core.ai

import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.planner.HabitWithProgress

enum class OrbitAiSource(val badgeLabel: String) {
    ON_DEVICE("On-Device"),
    GROQ_CLOUD("Groq AI")
}

data class OrbitAiContext(
    val periodHours: Int,
    val totalNotifications: Int,
    val importantNotifications: List<CapturedNotificationEntity>,
    val notificationsByApp: Map<String, Int>,
    val upcomingReminders: List<ReminderEntity>,
    val pendingTasks: List<TaskEntity>,
    val todayHabits: List<HabitWithProgress>
)

data class OrbitAiResponse(
    val answer: String,
    val source: OrbitAiSource,
    val fallbackReason: String? = null
)

interface OrbitAiProvider {
    suspend fun answer(prompt: String, context: OrbitAiContext): OrbitAiResponse
}
