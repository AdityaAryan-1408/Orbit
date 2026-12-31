package com.orbit.app.feature.workouts

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.RoutePoint
import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.workouts.LiveTrackingDraft
import com.orbit.app.core.workouts.WorkoutRepository
import com.orbit.app.core.workouts.WorkoutStreakStats
import com.orbit.app.core.workouts.WorkoutTrackingService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class LiveWorkoutState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val type: WorkoutType = WorkoutType.WALKING,
    val elapsedSeconds: Int = 0,
    val distanceKm: Double = 0.0,
    val estimatedCalories: Int = 0,
    val routePoints: List<RoutePoint> = emptyList(),
    val finishedDraft: LiveTrackingDraft? = null
)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workoutRepository: WorkoutRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val workouts: StateFlow<List<WorkoutEntity>> = workoutRepository.workouts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val stats: StateFlow<WorkoutStreakStats> = workoutRepository.stats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutStreakStats()
    )

    val userWeightKg: StateFlow<Float> = preferencesRepository.appearanceSettings
        .map { it.userWeightKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 70f)

    val userHeightCm: StateFlow<Float> = preferencesRepository.appearanceSettings
        .map { it.userHeightCm }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 170f)

    val liveState: StateFlow<LiveWorkoutState> = workoutRepository.liveTrackingState
        .map { s ->
            LiveWorkoutState(
                isActive = s.isActive,
                isPaused = s.isPaused,
                type = s.type,
                elapsedSeconds = s.elapsedSeconds,
                distanceKm = s.distanceKm,
                estimatedCalories = s.estimatedCalories,
                routePoints = s.routePoints,
                finishedDraft = s.finishedDraft
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LiveWorkoutState()
        )

    fun startLiveWorkout(type: WorkoutType) {
        WorkoutTrackingService.start(context, type)
    }

    fun toggleLivePause() {
        val current = workoutRepository.liveTrackingState.value
        if (!current.isActive) return
        val action = if (current.isPaused) {
            WorkoutTrackingService.ACTION_RESUME
        } else {
            WorkoutTrackingService.ACTION_PAUSE
        }
        WorkoutTrackingService.sendAction(context, action)
    }

    fun finishLiveWorkout() {
        val current = workoutRepository.liveTrackingState.value
        if (!current.isActive) return
        WorkoutTrackingService.sendAction(context, WorkoutTrackingService.ACTION_FINISH)
    }

    fun consumeFinishedDraft() {
        workoutRepository.consumeFinishedDraft()
    }

    fun saveBodyProfile(weightKg: Float, heightCm: Float) {
        viewModelScope.launch {
            preferencesRepository.setUserWeightKg(weightKg)
            preferencesRepository.setUserHeightCm(heightCm)
        }
    }

    fun logWorkout(
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        distanceKm: Double?,
        calories: Int?,
        notes: String,
        imagePaths: List<String>,
        date: LocalDate = LocalDate.now(),
        routePointsJson: String = "",
        avgPaceMinPerKm: Double? = null
    ) {
        viewModelScope.launch {
            workoutRepository.logWorkout(
                type = type,
                title = title,
                durationMinutes = durationMinutes,
                distanceKm = distanceKm,
                calories = calories,
                notes = notes,
                imagePaths = imagePaths,
                date = date,
                routePointsJson = routePointsJson,
                avgPaceMinPerKm = avgPaceMinPerKm
            )
        }
    }

    fun deleteWorkout(workout: WorkoutEntity) {
        viewModelScope.launch {
            workoutRepository.deleteWorkout(workout)
        }
    }

    suspend fun importImage(uri: Uri): String? = workoutRepository.importImage(uri)
}
