package com.orbit.app.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.ai.NaturalLanguageQuickAdd
import com.orbit.app.core.ai.OrbitAiRepository
import com.orbit.app.core.ai.OrbitAiResponse
import com.orbit.app.core.ai.OrbitAiSource
import com.orbit.app.core.ai.ParsedQuickAdd
import com.orbit.app.core.alarm.ReminderRepository
import com.orbit.app.core.alarm.ScheduledTasksReceiver
import com.orbit.app.core.brief.DailyBriefRepository
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.brief.NewsArticle
import com.orbit.app.core.brief.NewsService
import com.orbit.app.core.brief.WeatherService
import com.orbit.app.core.brief.WeatherSummary
import com.orbit.app.core.database.AppMetadataDao
import com.orbit.app.core.database.HabitCategory
import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.notifications.NotificationRepository
import com.orbit.app.core.planner.HabitWithProgress
import com.orbit.app.core.planner.PlannerRepository
import com.orbit.app.feature.brief.SpecialBriefGroup
import com.orbit.app.feature.brief.SpecialBriefUiState
import com.orbit.app.widget.NextRemindersWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class WeatherUiState(
    val isLoading: Boolean = false,
    val summary: WeatherSummary? = null,
    val needsPermission: Boolean = false,
    val error: String? = null
)

data class NewsUiState(
    val isLoading: Boolean = false,
    val articles: List<NewsArticle> = emptyList(),
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val plannerRepository: PlannerRepository,
    private val notificationRepository: NotificationRepository,
    dailyBriefRepository: DailyBriefRepository,
    private val preferencesRepository: PreferencesRepository,
    private val widgetUpdater: NextRemindersWidgetUpdater,
    private val aiRepository: OrbitAiRepository,
    private val naturalLanguageQuickAdd: NaturalLanguageQuickAdd,
    private val weatherService: WeatherService,
    private val newsService: NewsService,
    private val appMetadataDao: AppMetadataDao,
    private val notificationDao: NotificationDao
) : ViewModel() {

    private val _weatherState = MutableStateFlow(WeatherUiState())
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _newsState = MutableStateFlow(NewsUiState())
    val newsState: StateFlow<NewsUiState> = _newsState.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiResponse = MutableStateFlow<OrbitAiResponse?>(null)
    val aiResponse: StateFlow<OrbitAiResponse?> = _aiResponse.asStateFlow()

    private val _specialBriefState = MutableStateFlow(SpecialBriefUiState())
    val specialBriefState: StateFlow<SpecialBriefUiState> = _specialBriefState.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val habits: StateFlow<List<HabitWithProgress>> = _selectedDate
        .flatMapLatest { date -> plannerRepository.observeHabitsForDate(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val tasks: StateFlow<List<TaskEntity>> = plannerRepository.tasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val reminders: StateFlow<List<ReminderEntity>> = reminderRepository.reminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val activeDates: StateFlow<Set<LocalDate>> = combine(reminders, tasks) { rList, tList ->
        val zone = ZoneId.systemDefault()
        val rDates = rList.filter { it.isEnabled }.map {
            Instant.ofEpochMilli(it.triggerAtEpochMs).atZone(zone).toLocalDate()
        }
        val tDates = tList.map { LocalDate.ofEpochDay(it.dueDateEpochDay) }
        (rDates + tDates).toSet()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptySet()
    )

    val inboxCount: StateFlow<Int> = notificationRepository.activeCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0
    )

    val dailyBrief: StateFlow<DailyBriefSnapshot> = preferencesRepository.appearanceSettings
        .map { it.briefPeriodHours }
        .distinctUntilChanged()
        .flatMapLatest { hours -> dailyBriefRepository.observeSnapshot(hours) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DailyBriefSnapshot(
                generatedAtEpochMs = 0L,
                periodHours = 24,
                totalNotifications = 0,
                importantNotifications = emptyList(),
                notificationsByApp = emptyMap(),
                upcomingReminders = emptyList()
            )
        )

    init {
        loadSavedBriefSummary()
        refreshBriefFeeds(forceRefresh = false)
        viewModelScope.launch {
            while (true) {
                delay(15L * 60_000L)
                refreshBriefFeeds(forceRefresh = true)
            }
        }
    }

    fun loadSavedBriefSummary() {
        viewModelScope.launch {
            if (_aiResponse.value != null) return@launch
            val saved = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_SUMMARY) ?: return@launch
            val sourceName = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_PROVIDER)?.value
            val source = runCatching {
                sourceName?.let { OrbitAiSource.valueOf(it) }
            }.getOrNull() ?: OrbitAiSource.ON_DEVICE
            if (saved.value.isNotBlank()) {
                _aiResponse.value = OrbitAiResponse(
                    answer = saved.value,
                    source = source
                )
            }
        }
    }

    fun loadSpecialBrief() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val nowTime = java.time.LocalTime.now(zone)
            val defaultSince = if (nowTime.hour >= 8) {
                java.time.ZonedDateTime.of(LocalDate.now(zone), java.time.LocalTime.of(8, 0), zone)
                    .toInstant().toEpochMilli()
            } else {
                java.time.ZonedDateTime.of(LocalDate.now(zone).minusDays(1), java.time.LocalTime.of(22, 0), zone)
                    .toInstant().toEpochMilli()
            }
            val defaultLabel = if (nowTime.hour >= 8) "Daytime • Since 8 AM" else "Overnight • Since 10 PM"

            val summary = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_SUMMARY)?.value.orEmpty()
            val sourceName = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_PROVIDER)?.value
            val source = runCatching { sourceName?.let { OrbitAiSource.valueOf(it) } }.getOrNull()
                ?: OrbitAiSource.ON_DEVICE
            val windowLabel = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_WINDOW_LABEL)?.value
                ?: defaultLabel
            val sinceMs = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_SINCE_MS)?.value?.toLongOrNull()
                ?: defaultSince
            val untilMs = appMetadataDao.get(ScheduledTasksReceiver.KEY_BRIEF_UNTIL_MS)?.value?.toLongOrNull()
                ?: now

            val items = notificationDao.getBetween(sinceMs, maxOf(untilMs, now))
            val groups = items.groupBy { it.packageName }.map { (pkg, list) ->
                val sorted = list.sortedByDescending { it.postedAtEpochMs }
                SpecialBriefGroup(
                    packageName = pkg,
                    appName = sorted.first().appName,
                    items = sorted,
                    unreadCount = sorted.count { !it.isRead },
                    isImportant = sorted.any { it.isImportant }
                )
            }.sortedWith(
                compareByDescending<SpecialBriefGroup> { it.isImportant }
                    .thenByDescending { it.items.first().postedAtEpochMs }
            )

            _specialBriefState.value = SpecialBriefUiState(
                windowLabel = windowLabel,
                sinceEpochMs = sinceMs,
                totalCount = items.size,
                unreadCount = items.count { !it.isRead },
                aiSummary = summary,
                aiSource = source,
                groups = groups
            )
        }
    }

    fun markSpecialBriefSeen() {
        val sinceMs = _specialBriefState.value.sinceEpochMs
        if (sinceMs <= 0L) return
        viewModelScope.launch {
            notificationDao.markAllReadSince(sinceMs)
            loadSpecialBrief()
        }
    }

    fun giveBriefFeedback(packageName: String, positive: Boolean) {
        viewModelScope.launch {
            val key = "brief_bias_$packageName"
            val current = appMetadataDao.get(key)?.value?.toIntOrNull() ?: 0
            val updated = (current + if (positive) 1 else -1).coerceIn(-5, 5)
            appMetadataDao.upsert(
                com.orbit.app.core.database.AppMetadataEntity(
                    key = key,
                    value = updated.toString(),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun muteNoisyApp(packageName: String, appName: String) {
        viewModelScope.launch {
            notificationRepository.setAppExcluded(packageName, appName, true)
        }
    }

    fun markAppGroupRead(packageName: String) {
        viewModelScope.launch {
            notificationRepository.markGroupAsRead(packageName)
        }
    }

    fun completeTopPriorityTask(taskId: Long) {
        viewModelScope.launch {
            val task = tasks.value.firstOrNull { it.id == taskId } ?: return@launch
            if (!task.isCompleted) {
                plannerRepository.toggleTask(task)
            }
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun incrementHabit(habit: HabitEntity) {
        viewModelScope.launch {
            plannerRepository.incrementHabit(habit, _selectedDate.value)
        }
    }

    fun archiveHabit(habitId: Long) {
        viewModelScope.launch {
            plannerRepository.archiveHabit(habitId)
        }
    }

    fun createHabit(
        title: String,
        category: HabitCategory,
        targetCount: Int,
        unitLabel: String,
        colorArgb: Long,
        repeatDaysMask: Int
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            plannerRepository.createHabit(
                title = title,
                category = category,
                targetCount = targetCount,
                unitLabel = unitLabel,
                colorArgb = colorArgb,
                repeatDaysMask = repeatDaysMask
            )
        }
    }

    fun createTask(title: String, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            plannerRepository.createTask(title = title, notes = notes, dueDate = _selectedDate.value)
        }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch { plannerRepository.toggleTask(task) }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch { plannerRepository.deleteTask(taskId) }
    }

    fun setBriefPeriodHours(hours: Int) {
        viewModelScope.launch {
            preferencesRepository.setBriefPeriodHours(hours)
            widgetUpdater.requestUpdate()
        }
    }

    fun createReminder(
        title: String,
        notes: String,
        triggerAtEpochMs: Long,
        isAlarm: Boolean,
        recurrence: RecurrenceType,
        recurrenceDaysMask: Int,
        snoozeMinutes: Int = 10,
        snoozeChallengeType: SnoozeChallengeType = SnoozeChallengeType.NONE,
        snoozeChallengeCount: Int = 1,
        customTuneUri: String? = null,
        tuneStartMs: Long = 0L,
        tuneEndMs: Long = 0L,
        remindDayBeforeMultiple: Boolean = false
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            reminderRepository.createReminder(
                title = title,
                notes = notes,
                triggerAtEpochMs = triggerAtEpochMs,
                isAlarm = isAlarm,
                recurrence = recurrence,
                recurrenceDaysMask = recurrenceDaysMask,
                snoozeMinutes = snoozeMinutes,
                snoozeChallengeType = snoozeChallengeType,
                snoozeChallengeCount = snoozeChallengeCount,
                customTuneUri = customTuneUri,
                tuneStartMs = tuneStartMs,
                tuneEndMs = tuneEndMs,
                remindDayBeforeMultiple = remindDayBeforeMultiple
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

    fun updateReminder(updated: ReminderEntity) {
        viewModelScope.launch {
            reminderRepository.updateReminder(updated)
        }
    }

    fun bumpReminderMinutes(reminder: ReminderEntity, addMinutes: Int) {
        viewModelScope.launch {
            reminderRepository.bumpReminderMinutes(reminder, addMinutes)
        }
    }

    suspend fun parseQuickAdd(input: String): ParsedQuickAdd =
        naturalLanguageQuickAdd.parse(input)

    fun askOrbit(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiLoading.value = true
            _aiResponse.value = aiRepository.ask(prompt)
            _aiLoading.value = false
        }
    }

    fun catchMeUpUnread() {
        askOrbit(
            "Catch me up on my unread notifications from the last 24 hours. " +
                "Group by app or priority and list only the messages that need attention or a reply in 4-6 crisp bullet points."
        )
    }

    fun refreshBriefFeeds(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val settings = preferencesRepository.appearanceSettings.first()
            launch {
                if (settings.briefWeatherEnabled) {
                    if (!weatherService.hasLocationPermission()) {
                        _weatherState.value = WeatherUiState(needsPermission = true)
                    } else {
                        _weatherState.value = _weatherState.value.copy(isLoading = true, needsPermission = false, error = null)
                        weatherService.fetchCurrentWeather()
                            .onSuccess { w -> _weatherState.value = WeatherUiState(summary = w) }
                            .onFailure { e -> _weatherState.value = WeatherUiState(error = e.message) }
                    }
                } else {
                    _weatherState.value = WeatherUiState()
                }
            }

            launch {
                if (settings.briefNewsEnabled) {
                    _newsState.value = _newsState.value.copy(isLoading = true, error = null)
                    newsService.fetchNews(
                        topicKeys = settings.briefNewsTopics,
                        regionKeys = settings.briefNewsRegions,
                        maxCount = settings.briefNewsCount,
                        forceRefresh = forceRefresh
                    )
                        .onSuccess { list -> _newsState.value = NewsUiState(articles = list) }
                        .onFailure { e -> _newsState.value = NewsUiState(error = e.message) }
                } else {
                    _newsState.value = NewsUiState()
                }
            }
        }
    }

    fun setBriefWeatherEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBriefWeatherEnabled(enabled)
            refreshBriefFeeds()
        }
    }

    fun setBriefNewsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBriefNewsEnabled(enabled)
            refreshBriefFeeds()
        }
    }

    fun setBriefNewsCount(count: Int) {
        viewModelScope.launch {
            preferencesRepository.setBriefNewsCount(count)
            refreshBriefFeeds()
        }
    }

    fun toggleBriefNewsTopic(topicKey: String) {
        viewModelScope.launch {
            val current = preferencesRepository.appearanceSettings.first().briefNewsTopics
            val updated = if (topicKey in current && current.size > 1) {
                current - topicKey
            } else {
                current + topicKey
            }
            preferencesRepository.setBriefNewsTopics(updated)
            refreshBriefFeeds()
        }
    }

    fun toggleBriefNewsRegion(regionKey: String) {
        viewModelScope.launch {
            val current = preferencesRepository.appearanceSettings.first().briefNewsRegions
            val updated = if (regionKey in current && current.size > 1) {
                current - regionKey
            } else {
                current + regionKey
            }
            preferencesRepository.setBriefNewsRegions(updated)
            refreshBriefFeeds()
        }
    }
}
