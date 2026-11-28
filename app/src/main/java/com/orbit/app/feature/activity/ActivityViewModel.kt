package com.orbit.app.feature.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.ai.OrbitAiRepository
import com.orbit.app.core.ai.OrbitAiResponse
import com.orbit.app.core.database.FocusDao
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.database.WorkoutDao
import com.orbit.app.core.planner.ActivitySummary
import com.orbit.app.core.planner.ActivityTimeframe
import com.orbit.app.core.planner.PlannerRepository
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActivityViewModel @Inject constructor(
    plannerRepository: PlannerRepository,
    private val orbitAiRepository: OrbitAiRepository,
    private val workoutRepository: WorkoutRepository,
    workoutDao: WorkoutDao,
    focusDao: FocusDao
) : ViewModel() {

    private val _timeframe = MutableStateFlow(ActivityTimeframe.WEEK)
    val timeframe: StateFlow<ActivityTimeframe> = _timeframe.asStateFlow()

    private val _weeklyReview = MutableStateFlow<OrbitAiResponse?>(null)
    val weeklyReview: StateFlow<OrbitAiResponse?> = _weeklyReview.asStateFlow()

    private val _reviewLoading = MutableStateFlow(false)
    val reviewLoading: StateFlow<Boolean> = _reviewLoading.asStateFlow()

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

    val heatmapLevels: StateFlow<List<Pair<LocalDate, Int>>> = combine(
        workoutDao.observeAll(),
        focusDao.observeHistory()
    ) { workouts, sessions ->
        val zone = ZoneId.systemDefault()
        val workoutDays = workouts.groupingBy { LocalDate.ofEpochDay(it.dateEpochDay) }.eachCount()
        val focusDays = sessions
            .filter { it.status == FocusSessionStatus.COMPLETED }
            .groupingBy { Instant.ofEpochMilli(it.startedAtEpochMs).atZone(zone).toLocalDate() }
            .eachCount()

        val today = LocalDate.now()
        (83 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val score = (workoutDays[d] ?: 0) + (focusDays[d] ?: 0)
            d to score.coerceIn(0, 3)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun setTimeframe(tf: ActivityTimeframe) {
        _timeframe.value = tf
    }

    fun generateWeeklyReview() {
        viewModelScope.launch {
            _reviewLoading.value = true
            val s = summary.value
            val wStats = workoutRepository.getCurrentStats()
            val prompt = buildString {
                append("Give me a concise Weekly AI Review & Insights based on my Orbit stats: ")
                append("Habit completion ${s.weeklyCompletionPercent}% (${s.completedHabitUnitsThisWeek}/${s.totalHabitUnitsThisWeek}), ")
                append("Habit streak ${s.currentStreakDays} days, ")
                append("Focus ${s.totalFocusMinutes} min (${s.completedFocusSessions} completed, ${s.abandonedFocusSessions} ended early), ")
                append("Workouts ${wStats.totalWorkouts} total with ${wStats.currentStreakDays}-day streak (${wStats.totalMinutes} min), ")
                append("Tasks ${s.completedTasksCount} completed, ${s.pendingTasksCount} pending. ")
                append("Highlight what went well and 2 concrete improvements for next week.")
            }
            _weeklyReview.value = orbitAiRepository.ask(prompt)
            _reviewLoading.value = false
        }
    }
}
