package com.orbit.app.feature.workouts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import com.orbit.app.core.workouts.WorkoutRepository
import com.orbit.app.core.workouts.WorkoutStreakStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository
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

    fun logWorkout(
        type: WorkoutType,
        title: String,
        durationMinutes: Int,
        distanceKm: Double?,
        calories: Int?,
        notes: String,
        imagePaths: List<String>,
        date: LocalDate = LocalDate.now()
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
                date = date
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
