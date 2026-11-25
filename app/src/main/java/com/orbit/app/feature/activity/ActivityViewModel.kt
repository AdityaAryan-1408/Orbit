package com.orbit.app.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.planner.ActivitySummary
import com.orbit.app.core.planner.PlannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class ActivityViewModel @Inject constructor(
    plannerRepository: PlannerRepository
) : ViewModel() {

    val summary: StateFlow<ActivitySummary> = plannerRepository.observeActivitySummary()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ActivitySummary(
                currentStreakDays = 0,
                weeklyCompletionPercent = 0,
                completedHabitUnitsThisWeek = 0,
                totalHabitUnitsThisWeek = 0,
                dailyBarFractions = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map { it to 0f },
                categoryBreakdowns = emptyList()
            )
        )
}
