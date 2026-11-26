package com.orbit.app.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.planner.ActivitySummary
import com.orbit.app.core.planner.ActivityTimeframe
import com.orbit.app.core.planner.PlannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActivityViewModel @Inject constructor(
    plannerRepository: PlannerRepository
) : ViewModel() {

    private val _timeframe = MutableStateFlow(ActivityTimeframe.WEEK)
    val timeframe: StateFlow<ActivityTimeframe> = _timeframe.asStateFlow()

    val summary: StateFlow<ActivitySummary> = _timeframe
        .flatMapLatest { tf -> plannerRepository.observeActivitySummary(tf) }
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

    fun setTimeframe(tf: ActivityTimeframe) {
        _timeframe.value = tf
    }
}
