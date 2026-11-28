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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InboxFilter {
    ALL,
    IMPORTANT
}

data class NotificationGroup(
    val packageName: String,
    val appName: String,
    val items: List<CapturedNotificationEntity>,
    val unreadCount: Int,
    val latestEpochMs: Long,
    val isPrioritized: Boolean
)

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    val searchQuery = MutableStateFlow("")
    val selectedFilter = MutableStateFlow(InboxFilter.ALL)

    init {
        viewModelScope.launch {
            notificationRepository.pruneExpired()
        }
    }

    private val _expandedPackages = MutableStateFlow<Set<String>>(emptySet())
    val expandedPackages: StateFlow<Set<String>> = _expandedPackages.asStateFlow()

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

    val groups: StateFlow<List<NotificationGroup>> = combine(
        notificationRepository.recentNotifications,
        notificationRepository.appRules,
        searchQuery,
        selectedFilter
    ) { items, rules, query, filter ->
        val ruleMap = rules.associateBy { it.packageName }
        val q = query.trim().lowercase()
        val windowCutoff = System.currentTimeMillis() - 24L * 3_600_000L

        val filtered = items.filter { item ->
            if (item.postedAtEpochMs < windowCutoff) return@filter false
            val rule = ruleMap[item.packageName]
            val effectiveImportant = if (rule != null) rule.isPrioritized else item.isImportant
            val matchesFilter = when (filter) {
                InboxFilter.ALL -> true
                InboxFilter.IMPORTANT -> effectiveImportant
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.text.lowercase().contains(q) ||
                item.appName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }

        filtered
            .groupBy { it.packageName }
            .map { (pkg, pkgItems) ->
                val sorted = pkgItems.sortedByDescending { it.postedAtEpochMs }
                val rule = ruleMap[pkg]
                NotificationGroup(
                    packageName = pkg,
                    appName = sorted.first().appName,
                    items = sorted,
                    unreadCount = sorted.count { !it.isRead },
                    latestEpochMs = sorted.first().postedAtEpochMs,
                    isPrioritized = rule?.isPrioritized ?: sorted.any { it.isImportant }
                )
            }
            .sortedWith(
                compareByDescending<NotificationGroup> { it.isPrioritized }
                    .thenByDescending { it.latestEpochMs }
            )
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

    fun toggleGroupExpanded(packageName: String) {
        _expandedPackages.update { current ->
            if (packageName in current) current - packageName else current + packageName
        }
    }

    fun markGroupAsRead(packageName: String) {
        viewModelScope.launch { notificationRepository.markGroupAsRead(packageName) }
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
