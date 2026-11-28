package com.orbit.app.feature.workouts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.WorkoutEntity
import com.orbit.app.core.database.WorkoutType
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.workouts.WorkoutControlCommand
import com.orbit.app.core.workouts.WorkoutLiveUpdateManager
import com.orbit.app.core.workouts.WorkoutRepository
import com.orbit.app.core.workouts.WorkoutStreakStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class LiveWorkoutState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val type: WorkoutType = WorkoutType.WALKING,
    val elapsedSeconds: Int = 0,
    val finishedDraftMinutes: Int? = null,
    val finishedDraftType: WorkoutType? = null
)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val workoutLiveUpdateManager: WorkoutLiveUpdateManager,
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

    private val _liveState = MutableStateFlow(LiveWorkoutState())
    val liveState: StateFlow<LiveWorkoutState> = _liveState.asStateFlow()

    private var liveTickerJob: Job? = null

    init {
        viewModelScope.launch {
            workoutRepository.controlCommands.collect { cmd ->
                when (cmd) {
                    WorkoutControlCommand.PAUSE -> if (_liveState.value.isActive && !_liveState.value.isPaused) toggleLivePause()
                    WorkoutControlCommand.RESUME -> if (_liveState.value.isActive && _liveState.value.isPaused) toggleLivePause()
                    WorkoutControlCommand.FINISH -> if (_liveState.value.isActive) finishLiveWorkout()
                }
            }
        }
    }

    fun startLiveWorkout(type: WorkoutType) {
        liveTickerJob?.cancel()
        _liveState.value = LiveWorkoutState(
            isActive = true,
            isPaused = false,
            type = type,
            elapsedSeconds = 0
        )
        viewModelScope.launch {
            val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
            workoutLiveUpdateManager.showOrUpdate(type, 0, isPaused = false, accentColorArgb = accent)
        }
        startLiveTicker()
    }

    fun toggleLivePause() {
        val current = _liveState.value
        if (!current.isActive) return
        val nextPaused = !current.isPaused
        _liveState.update { it.copy(isPaused = nextPaused) }
        if (nextPaused) {
            liveTickerJob?.cancel()
        } else {
            startLiveTicker()
        }
        viewModelScope.launch {
            val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
            workoutLiveUpdateManager.showOrUpdate(
                type = current.type,
                elapsedSeconds = current.elapsedSeconds,
                isPaused = nextPaused,
                accentColorArgb = accent
            )
        }
    }

    fun finishLiveWorkout() {
        val current = _liveState.value
        if (!current.isActive) return
        liveTickerJob?.cancel()
        workoutLiveUpdateManager.cancel()
        val mins = ((current.elapsedSeconds + 30) / 60).coerceAtLeast(1)
        _liveState.value = LiveWorkoutState(
            isActive = false,
            finishedDraftMinutes = mins,
            finishedDraftType = current.type
        )
    }

    fun consumeFinishedDraft() {
        _liveState.update { it.copy(finishedDraftMinutes = null, finishedDraftType = null) }
    }

    private fun startLiveTicker() {
        liveTickerJob?.cancel()
        liveTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val curr = _liveState.value
                if (!curr.isActive || curr.isPaused) break
                val next = curr.elapsedSeconds + 1
                _liveState.update { it.copy(elapsedSeconds = next) }
                if (next % 10 == 0) {
                    val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
                    workoutLiveUpdateManager.showOrUpdate(curr.type, next, isPaused = false, accentColorArgb = accent)
                }
            }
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

    override fun onCleared() {
        liveTickerJob?.cancel()
        super.onCleared()
    }
}
