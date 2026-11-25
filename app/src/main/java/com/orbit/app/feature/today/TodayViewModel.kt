package com.orbit.app.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.alarm.ReminderRepository
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.notifications.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
    notificationRepository: NotificationRepository
) : ViewModel() {

    val reminders: StateFlow<List<ReminderEntity>> = reminderRepository.reminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val inboxCount: StateFlow<Int> = notificationRepository.activeCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0
    )

    fun createReminder(
        title: String,
        notes: String,
        triggerAtEpochMs: Long,
        isAlarm: Boolean,
        recurrence: RecurrenceType,
        recurrenceDaysMask: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            reminderRepository.createReminder(
                title = title,
                notes = notes,
                triggerAtEpochMs = triggerAtEpochMs,
                isAlarm = isAlarm,
                recurrence = recurrence,
                recurrenceDaysMask = recurrenceDaysMask
            )
        }
    }

    fun toggleReminder(reminder: ReminderEntity, enabled: Boolean) {
        viewModelScope.launch {
            reminderRepository.setEnabled(reminder, enabled)
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            reminderRepository.deleteReminder(id)
        }
    }
}
