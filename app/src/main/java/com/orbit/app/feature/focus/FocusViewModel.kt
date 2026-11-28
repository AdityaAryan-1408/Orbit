package com.orbit.app.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.focus.FocusControlCommand
import com.orbit.app.core.focus.FocusLiveUpdateManager
import com.orbit.app.core.focus.FocusRepository
import com.orbit.app.core.planner.PlannerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class FocusUiState(
    val selectedLabel: String = "Deep Work",
    val plannedSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val activeSession: FocusSessionEntity? = null,
    val showAbandonConfirm: Boolean = false,
    val awayAbandonBanner: Boolean = false,
    val lastDistractionApp: String? = null,
    val linkedTaskId: Long? = null,
    val justCompletedSession: FocusSessionEntity? = null,
    val focusReturnSummary: String? = null
) {
    val isSessionActive: Boolean
        get() = activeSession != null && (isRunning || isPaused)
}

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val preferencesRepository: PreferencesRepository,
    private val liveUpdateManager: FocusLiveUpdateManager,
    plannerRepository: PlannerRepository
) : ViewModel() {

    val pendingTasks: StateFlow<List<TaskEntity>> = plannerRepository.tasks
        .map { list -> list.filter { !it.isCompleted } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    val tags: StateFlow<List<String>> = preferencesRepository.appearanceSettings
        .map { it.customFocusTags.toList().sorted() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = listOf("Deep Work", "Reading", "Study", "Writing")
        )

    val distractingPackages: StateFlow<Set<String>> = preferencesRepository.appearanceSettings
        .map { it.distractingPackages }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    val history: StateFlow<List<FocusSessionEntity>> = focusRepository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val sessionsByDate: StateFlow<Map<LocalDate, List<FocusSessionEntity>>> = history
        .map { list ->
            val zone = ZoneId.systemDefault()
            list.groupBy { session ->
                Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).toLocalDate()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    private var tickerJob: Job? = null
    private var awayGraceJob: Job? = null
    private var leftAppAtEpochMs: Long? = null

    init {
        restoreActiveSession()
        observeNotificationCommands()
    }

    private fun observeNotificationCommands() {
        viewModelScope.launch {
            focusRepository.controlCommands.collect { cmd ->
                when (cmd) {
                    FocusControlCommand.PAUSE -> {
                        tickerJob?.cancel()
                        val active = focusRepository.getActiveSession()
                        _uiState.update {
                            it.copy(
                                isRunning = false,
                                isPaused = true,
                                activeSession = active ?: it.activeSession
                            )
                        }
                    }
                    FocusControlCommand.RESUME -> {
                        val active = focusRepository.getActiveSession()
                        if (active != null) {
                            val remaining = (active.plannedDurationSeconds - active.elapsedSeconds).coerceAtLeast(1)
                            _uiState.update {
                                it.copy(
                                    isRunning = true,
                                    isPaused = false,
                                    remainingSeconds = remaining,
                                    activeSession = active
                                )
                            }
                            startTicker()
                        }
                    }
                    FocusControlCommand.STOP, FocusControlCommand.COMPLETE -> {
                        tickerJob?.cancel()
                        awayGraceJob?.cancel()
                        leftAppAtEpochMs = null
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
            }
        }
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
                        val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
                        liveUpdateManager.scheduleEndAlarm(remaining, active.label)
                        liveUpdateManager.showOrUpdate(
                            label = active.label,
                            remainingSeconds = remaining,
                            plannedSeconds = active.plannedDurationSeconds,
                            isPaused = false,
                            accentColorArgb = accent
                        )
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

    fun addCustomTag(tag: String) {
        val trimmed = tag.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            preferencesRepository.addCustomFocusTag(trimmed)
            if (!_uiState.value.isSessionActive) {
                _uiState.update { it.copy(selectedLabel = trimmed) }
            }
        }
    }

    fun removeCustomTag(tag: String) {
        viewModelScope.launch {
            preferencesRepository.removeCustomFocusTag(tag)
            if (_uiState.value.selectedLabel == tag) {
                val fallback = tags.value.firstOrNull { it != tag } ?: "Deep Work"
                _uiState.update { it.copy(selectedLabel = fallback) }
            }
        }
    }

    fun toggleDistractingPackage(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.toggleDistractingPackage(packageName)
        }
    }

    fun loadInstalledApps(): List<Pair<String, String>> =
        focusRepository.getInstalledLauncherApps()

    fun setCustomDurationMinutes(minutes: Int) {
        val clampedSec = (minutes.coerceIn(1, 180)) * 60
        if (_uiState.value.isSessionActive) return
        _uiState.update {
            it.copy(plannedSeconds = clampedSec, remainingSeconds = clampedSec, awayAbandonBanner = false)
        }
    }

    fun adjustMinutes(deltaMinutes: Int) {
        val state = _uiState.value
        val deltaSeconds = deltaMinutes * 60
        val newPlanned = (state.plannedSeconds + deltaSeconds).coerceIn(60, 180 * 60)
        val newRemaining = if (state.isSessionActive) {
            (state.remainingSeconds + deltaSeconds).coerceIn(60, 180 * 60)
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
        _uiState.update { it.copy(awayAbandonBanner = false) }
        if (state.isRunning) {
            pauseSession()
        } else if (state.isPaused && state.activeSession != null) {
            resumeSession(state.activeSession)
        } else {
            startNewSession()
        }
    }

    fun selectLinkedTask(taskId: Long?) {
        if (_uiState.value.isSessionActive) return
        _uiState.update { it.copy(linkedTaskId = if (it.linkedTaskId == taskId) null else taskId) }
    }

    fun saveCompletedSessionNote(notes: String) {
        val completed = _uiState.value.justCompletedSession
        _uiState.update { it.copy(justCompletedSession = null) }
        if (completed != null && notes.isNotBlank()) {
            viewModelScope.launch {
                focusRepository.updateSession(completed.copy(notes = notes.trim()))
            }
        }
    }

    fun dismissCompletedNotePrompt() {
        _uiState.update { it.copy(justCompletedSession = null) }
    }

    fun updateHistorySessionNotes(session: FocusSessionEntity, notes: String) {
        viewModelScope.launch {
            focusRepository.updateSession(session.copy(notes = notes.trim()))
        }
    }

    private fun startNewSession() {
        val state = _uiState.value
        viewModelScope.launch {
            val session = focusRepository.startSession(
                label = state.selectedLabel,
                plannedDurationSeconds = state.plannedSeconds,
                linkedTaskId = state.linkedTaskId
            )
            val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
            _uiState.update {
                it.copy(
                    isRunning = true,
                    isPaused = false,
                    remainingSeconds = state.plannedSeconds,
                    activeSession = session
                )
            }
            liveUpdateManager.resetDismissedFlag()
            liveUpdateManager.scheduleEndAlarm(state.plannedSeconds, state.selectedLabel)
            liveUpdateManager.showOrUpdate(
                label = state.selectedLabel,
                remainingSeconds = state.plannedSeconds,
                plannedSeconds = state.plannedSeconds,
                isPaused = false,
                accentColorArgb = accent
            )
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
            val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
            liveUpdateManager.cancelEndAlarm()
            liveUpdateManager.showOrUpdate(
                label = state.selectedLabel,
                remainingSeconds = state.remainingSeconds,
                plannedSeconds = state.plannedSeconds,
                isPaused = true,
                accentColorArgb = accent
            )
        }
    }

    private fun resumeSession(active: FocusSessionEntity) {
        viewModelScope.launch {
            val state = _uiState.value
            val elapsed = (state.plannedSeconds - state.remainingSeconds).coerceAtLeast(0)
            val adjustedStart = System.currentTimeMillis() - elapsed * 1000L
            val updated = active.copy(status = FocusSessionStatus.RUNNING, startedAtEpochMs = adjustedStart)
            focusRepository.updateSession(updated)
            _uiState.update { it.copy(isRunning = true, isPaused = false, activeSession = updated) }
            val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
            liveUpdateManager.resetDismissedFlag()
            liveUpdateManager.scheduleEndAlarm(state.remainingSeconds, state.selectedLabel)
            liveUpdateManager.showOrUpdate(
                label = state.selectedLabel,
                remainingSeconds = state.remainingSeconds,
                plannedSeconds = state.plannedSeconds,
                isPaused = false,
                accentColorArgb = accent
            )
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
                    val elapsed = (current.plannedSeconds - nextRemaining).coerceAtLeast(0)
                    if (elapsed % 5 == 0) {
                        val accent = preferencesRepository.appearanceSettings.first().effectiveSeedArgb
                        liveUpdateManager.showOrUpdate(
                            label = current.selectedLabel,
                            remainingSeconds = nextRemaining,
                            plannedSeconds = current.plannedSeconds,
                            isPaused = false,
                            accentColorArgb = accent
                        )
                    }
                }
            }
        }
    }

    private suspend fun completeSession() {
        awayGraceJob?.cancel()
        leftAppAtEpochMs = null
        focusRepository.cancelAwayWarningNotification()

        val state = _uiState.value
        val active = state.activeSession
        val now = System.currentTimeMillis()
        val returnSummary = active?.let {
            focusRepository.buildFocusReturnSummary(it.startedAtEpochMs, now)
        }
        val completedEntity = active?.copy(
            elapsedSeconds = state.plannedSeconds,
            status = FocusSessionStatus.COMPLETED,
            endedAtEpochMs = now
        )
        if (completedEntity != null) {
            focusRepository.updateSession(completedEntity)
            focusRepository.completeLinkedTask(completedEntity.linkedTaskId)
        }
        if (!state.isMuted) {
            focusRepository.playCompletionChime()
        }
        focusRepository.postSessionCompletedNotification(
            label = state.selectedLabel,
            minutes = (state.plannedSeconds / 60).coerceAtLeast(1)
        )
        _uiState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                remainingSeconds = it.plannedSeconds,
                activeSession = null,
                linkedTaskId = null,
                justCompletedSession = completedEntity,
                focusReturnSummary = returnSummary
            )
        }
    }

    fun onAppBackgrounded() {
        val state = _uiState.value
        if (!state.isRunning) return
        val leftAt = System.currentTimeMillis()
        leftAppAtEpochMs = leftAt
        focusRepository.postAwayWarningNotification(state.selectedLabel)

        awayGraceJob?.cancel()
        awayGraceJob = viewModelScope.launch {
            // Poll every 5s while away to catch distracting apps AND enforce the 5-min grace limit
            while (true) {
                delay(5_000L)
                val now = System.currentTimeMillis()
                if (now - leftAt >= AWAY_GRACE_MS) {
                    abandonDueToAway()
                    break
                }
                val distracting = preferencesRepository.appearanceSettings.first().distractingPackages
                val appName = focusRepository.findRecentDistractingApp(leftAt, distracting)
                if (appName != null && _uiState.value.lastDistractionApp != appName) {
                    _uiState.update { it.copy(lastDistractionApp = appName) }
                    focusRepository.postDistractionDetectedNotification(appName)
                }
            }
        }
    }

    fun onAppForegrounded() {
        awayGraceJob?.cancel()
        awayGraceJob = null
        focusRepository.cancelAwayWarningNotification()

        val leftAt = leftAppAtEpochMs ?: return
        leftAppAtEpochMs = null
        val awayDuration = System.currentTimeMillis() - leftAt
        if (_uiState.value.isRunning && awayDuration >= AWAY_GRACE_MS) {
            viewModelScope.launch { abandonDueToAway() }
        } else if (_uiState.value.isRunning) {
            viewModelScope.launch {
                val distracting = preferencesRepository.appearanceSettings.first().distractingPackages
                val appName = focusRepository.findRecentDistractingApp(leftAt, distracting)
                if (appName != null) {
                    _uiState.update { it.copy(lastDistractionApp = appName) }
                }
            }
        }
    }

    private suspend fun abandonDueToAway() {
        tickerJob?.cancel()
        val state = _uiState.value
        val active = state.activeSession ?: return
        val elapsed = (state.plannedSeconds - state.remainingSeconds).coerceAtLeast(0)
        focusRepository.updateSession(
            active.copy(
                elapsedSeconds = elapsed,
                status = FocusSessionStatus.ABANDONED,
                endedAtEpochMs = System.currentTimeMillis()
            )
        )
        focusRepository.postSessionEndedAwayNotification(state.selectedLabel)
        _uiState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                remainingSeconds = it.plannedSeconds,
                activeSession = null,
                awayAbandonBanner = true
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
        awayGraceJob?.cancel()
        leftAppAtEpochMs = null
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
        awayGraceJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val AWAY_GRACE_MS = 5 * 60_000L
    }
}
