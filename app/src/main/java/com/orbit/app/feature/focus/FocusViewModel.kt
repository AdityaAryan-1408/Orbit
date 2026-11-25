package com.orbit.app.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.focus.FocusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusUiState(
    val selectedLabel: String = "Deep Work",
    val plannedSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val activeSession: FocusSessionEntity? = null,
    val showAbandonConfirm: Boolean = false
) {
    val isSessionActive: Boolean
        get() = activeSession != null && (isRunning || isPaused)
}

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    val history: StateFlow<List<FocusSessionEntity>> = focusRepository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private var tickerJob: Job? = null

    init {
        restoreActiveSession()
    }

    private fun restoreActiveSession() {
        viewModelScope.launch {
            val active = focusRepository.getActiveSession() ?: return@launch
            when (active.status) {
                FocusSessionStatus.RUNNING -> {
                    val elapsedSinceStart = ((System.currentTimeMillis() - active.startedAtEpochMs) / 1000L)
                        .toInt()
                        .coerceAtLeast(active.elapsedSeconds)
                    val remaining = (active.plannedDurationSeconds - elapsedSinceStart).coerceAtLeast(0)
                    if (remaining == 0) {
                        focusRepository.updateSession(
                            active.copy(
                                elapsedSeconds = active.plannedDurationSeconds,
                                status = FocusSessionStatus.COMPLETED,
                                endedAtEpochMs = System.currentTimeMillis()
                            )
                        )
                    } else {
                        _uiState.update {
                            it.copy(
                                selectedLabel = active.label,
                                plannedSeconds = active.plannedDurationSeconds,
                                remainingSeconds = remaining,
                                isRunning = true,
                                isPaused = false,
                                activeSession = active
                            )
                        }
                        startTicker()
                    }
                }
                FocusSessionStatus.PAUSED -> {
                    val remaining = (active.plannedDurationSeconds - active.elapsedSeconds).coerceAtLeast(1)
                    _uiState.update {
                        it.copy(
                            selectedLabel = active.label,
                            plannedSeconds = active.plannedDurationSeconds,
                            remainingSeconds = remaining,
                            isRunning = false,
                            isPaused = true,
                            activeSession = active
                        )
                    }
                }
                else -> Unit
            }
        }
    }

    fun selectLabel(label: String) {
        if (_uiState.value.isSessionActive) return
        _uiState.update { it.copy(selectedLabel = label) }
    }

    fun adjustMinutes(deltaMinutes: Int) {
        val state = _uiState.value
        val deltaSeconds = deltaMinutes * 60
        val newPlanned = (state.plannedSeconds + deltaSeconds).coerceIn(5 * 60, 120 * 60)
        val newRemaining = if (state.isSessionActive) {
            (state.remainingSeconds + deltaSeconds).coerceIn(60, 120 * 60)
        } else {
            newPlanned
        }
        _uiState.update { it.copy(plannedSeconds = newPlanned, remainingSeconds = newRemaining) }
        val active = state.activeSession
        if (active != null) {
            viewModelScope.launch {
                val updated = active.copy(plannedDurationSeconds = newPlanned)
                focusRepository.updateSession(updated)
                _uiState.update { it.copy(activeSession = updated) }
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isRunning) {
            pauseSession()
        } else if (state.isPaused && state.activeSession != null) {
            resumeSession(state.activeSession)
        } else {
            startNewSession()
        }
    }

    private fun startNewSession() {
        val state = _uiState.value
        viewModelScope.launch {
            val session = focusRepository.startSession(state.selectedLabel, state.plannedSeconds)
            _uiState.update {
                it.copy(
                    isRunning = true,
                    isPaused = false,
                    remainingSeconds = state.plannedSeconds,
                    activeSession = session
                )
            }
            startTicker()
        }
    }

    private fun pauseSession() {
        tickerJob?.cancel()
        val state = _uiState.value
        val active = state.activeSession ?: return
        val elapsed = (state.plannedSeconds - state.remainingSeconds).coerceAtLeast(0)
        viewModelScope.launch {
            val updated = active.copy(elapsedSeconds = elapsed, status = FocusSessionStatus.PAUSED)
            focusRepository.updateSession(updated)
            _uiState.update { it.copy(isRunning = false, isPaused = true, activeSession = updated) }
        }
    }

    private fun resumeSession(active: FocusSessionEntity) {
        viewModelScope.launch {
            val updated = active.copy(status = FocusSessionStatus.RUNNING)
            focusRepository.updateSession(updated)
            _uiState.update { it.copy(isRunning = true, isPaused = false, activeSession = updated) }
            startTicker()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value
                if (!current.isRunning) break
                val nextRemaining = current.remainingSeconds - 1
                if (nextRemaining <= 0) {
                    completeSession()
                    break
                } else {
                    _uiState.update { it.copy(remainingSeconds = nextRemaining) }
                }
            }
        }
    }

    private suspend fun completeSession() {
        val state = _uiState.value
        val active = state.activeSession
        if (active != null) {
            focusRepository.updateSession(
                active.copy(
                    elapsedSeconds = state.plannedSeconds,
                    status = FocusSessionStatus.COMPLETED,
                    endedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        _uiState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                remainingSeconds = it.plannedSeconds,
                activeSession = null
            )
        }
    }

    fun requestStop() {
        if (_uiState.value.isSessionActive) {
            _uiState.update { it.copy(showAbandonConfirm = true) }
        }
    }

    fun dismissAbandonConfirm() {
        _uiState.update { it.copy(showAbandonConfirm = false) }
    }

    fun confirmAbandon() {
        tickerJob?.cancel()
        val state = _uiState.value
        val active = state.activeSession
        val elapsed = (state.plannedSeconds - state.remainingSeconds).coerceAtLeast(0)
        viewModelScope.launch {
            if (active != null) {
                focusRepository.updateSession(
                    active.copy(
                        elapsedSeconds = elapsed,
                        status = FocusSessionStatus.ABANDONED,
                        endedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            _uiState.update {
                it.copy(
                    isRunning = false,
                    isPaused = false,
                    remainingSeconds = it.plannedSeconds,
                    activeSession = null,
                    showAbandonConfirm = false
                )
            }
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun deleteHistorySession(id: Long) {
        viewModelScope.launch { focusRepository.deleteSession(id) }
    }

    fun hasUsageAccess(): Boolean = focusRepository.hasUsageAccessPermission()

    fun usageAccessIntent() = focusRepository.usageAccessSettingsIntent()

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }
}
