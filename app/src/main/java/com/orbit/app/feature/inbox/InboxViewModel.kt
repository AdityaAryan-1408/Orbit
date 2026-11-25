package com.orbit.app.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.core.database.AppNotificationRuleEntity
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.notifications.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InboxFilter {
    ALL,
    IMPORTANT,
    APPS
}

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val searchQuery = MutableStateFlow("")
    val selectedFilter = MutableStateFlow(InboxFilter.ALL)

    val captureAllNotifications: StateFlow<Boolean> =
        preferencesRepository.appearanceSettings
            .map { it.captureAllNotifications }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false
            )

    val appRules: StateFlow<List<AppNotificationRuleEntity>> =
        notificationRepository.appRules.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val notifications: StateFlow<List<CapturedNotificationEntity>> = combine(
        notificationRepository.recentNotifications,
        searchQuery,
        selectedFilter
    ) { items, query, filter ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                InboxFilter.ALL -> true
                InboxFilter.IMPORTANT -> item.isImportant
                InboxFilter.APPS -> true
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.text.lowercase().contains(q) ||
                item.appName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun isAccessGranted(): Boolean = notificationRepository.isNotificationAccessGranted()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setFilter(filter: InboxFilter) {
        selectedFilter.value = filter
    }

    fun archive(id: Long) {
        viewModelScope.launch { notificationRepository.archiveNotification(id) }
    }

    fun excludeApp(packageName: String, appName: String, excluded: Boolean) {
        viewModelScope.launch {
            notificationRepository.setAppExcluded(packageName, appName, excluded)
        }
    }

    fun prioritizeApp(packageName: String, appName: String, prioritized: Boolean) {
        viewModelScope.launch {
            notificationRepository.setAppPrioritized(packageName, appName, prioritized)
        }
    }

    fun clearAll() {
        viewModelScope.launch { notificationRepository.clearAll() }
    }

    fun setCaptureAllNotifications(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCaptureAllNotifications(enabled) }
    }
}
