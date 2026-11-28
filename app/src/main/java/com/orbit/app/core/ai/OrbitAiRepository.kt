package com.orbit.app.core.ai

import com.orbit.app.core.brief.DailyBriefRepository
import com.orbit.app.core.database.TaskDao
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.notifications.SensitiveContentFilter
import com.orbit.app.core.planner.PlannerRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrbitAiRepository @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val dailyBriefRepository: DailyBriefRepository,
    private val plannerRepository: PlannerRepository,
    private val taskDao: TaskDao,
    private val localProvider: LocalHeuristicAiProvider,
    private val groqProvider: GroqAiProvider
) {
    suspend fun ask(
        prompt: String,
        sinceEpochMs: Long? = null,
        periodHoursLabel: Int? = null
    ): OrbitAiResponse {
        val settings = preferencesRepository.appearanceSettings.first()
        val brief = if (sinceEpochMs != null) {
            dailyBriefRepository.buildSnapshotSince(
                sinceEpochMs = sinceEpochMs,
                periodHoursLabel = periodHoursLabel ?: 12
            )
        } else {
            dailyBriefRepository.buildSnapshot(settings.briefPeriodHours)
        }
        val pendingTasks = taskDao.getPendingTasks()
        val todayHabits = plannerRepository.observeHabitsForDate(LocalDate.now()).first()

        val context = OrbitAiContext(
            periodHours = brief.periodHours,
            totalNotifications = brief.totalNotifications,
            importantNotifications = brief.importantNotifications,
            notificationsByApp = brief.notificationsByApp,
            upcomingReminders = brief.upcomingReminders,
            pendingTasks = pendingTasks,
            todayHabits = todayHabits
        )

        if (settings.aiCloudEnabled) {
            val apiKey = preferencesRepository.getDecryptedGroqApiKey()
            if (apiKey.isNotBlank()) {
                // Strip any OTP / verification-code notifications before sending context to Groq
                val sanitizedNotifications = context.importantNotifications.filterNot {
                    SensitiveContentFilter.containsOtpOrSecret(it.title, it.text)
                }
                val cloudContext = context.copy(importantNotifications = sanitizedNotifications)
                val groqResult = groqProvider.answerWithKey(apiKey, prompt, cloudContext)
                if (groqResult.isSuccess) {
                    return groqResult.getOrThrow()
                }
                val fallback = localProvider.answer(prompt, context)
                return fallback.copy(
                    fallbackReason = groqResult.exceptionOrNull()?.message ?: "Groq unavailable"
                )
            }
        }

        return localProvider.answer(prompt, context)
    }
}
