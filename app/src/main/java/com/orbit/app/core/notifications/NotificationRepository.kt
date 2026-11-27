package com.orbit.app.core.notifications

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.orbit.app.core.database.AppNotificationRuleEntity
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.widget.NextRemindersWidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationDao: NotificationDao,
    private val preferencesRepository: PreferencesRepository,
    private val widgetUpdater: NextRemindersWidgetUpdater
) {
    val recentNotifications: Flow<List<CapturedNotificationEntity>> =
        notificationDao.observeRecent(limit = 250)

    val activeCount: Flow<Int> = notificationDao.observeActiveCount()

    val appRules: Flow<List<AppNotificationRuleEntity>> = notificationDao.observeRules()

    fun isNotificationAccessGranted(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, OrbitNotificationListenerService::class.java)
            .flattenToString()
        return enabledListeners.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    suspend fun shouldCapture(packageName: String): Boolean {
        if (SensitiveAppFilter.isSelfPackage(packageName)) return false
        val rule = notificationDao.getRule(packageName)
        if (rule != null) return !rule.isExcluded
        val captureAll = preferencesRepository.appearanceSettings.first().captureAllNotifications
        return if (captureAll) true else !SensitiveAppFilter.isDefaultExcluded(packageName)
    }

    suspend fun saveCaptured(entity: CapturedNotificationEntity) {
        if (notificationDao.countByKeyAndTime(entity.notificationKey, entity.postedAtEpochMs) > 0) {
            return
        }
        val rule = notificationDao.getRule(entity.packageName)
        val markedImportant = when {
            rule != null -> rule.isPrioritized
            else -> entity.isImportant
        }
        notificationDao.insert(entity.copy(isImportant = markedImportant))

        if (rule == null) {
            notificationDao.upsertRule(
                AppNotificationRuleEntity(
                    packageName = entity.packageName,
                    appName = entity.appName,
                    isExcluded = false,
                    isPrioritized = entity.isImportant
                )
            )
        }
        widgetUpdater.requestUpdate()
    }

    suspend fun setAppExcluded(packageName: String, appName: String, excluded: Boolean) {
        val existing = notificationDao.getRule(packageName)
        notificationDao.upsertRule(
            AppNotificationRuleEntity(
                packageName = packageName,
                appName = appName,
                isExcluded = excluded,
                isPrioritized = if (excluded) false else (existing?.isPrioritized ?: false),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        if (excluded) {
            notificationDao.deleteByPackage(packageName)
        }
    }

    suspend fun setAppPrioritized(packageName: String, appName: String, prioritized: Boolean) {
        notificationDao.upsertRule(
            AppNotificationRuleEntity(
                packageName = packageName,
                appName = appName,
                isExcluded = false,
                isPrioritized = prioritized,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        notificationDao.setImportantByPackage(packageName, prioritized)
        widgetUpdater.requestUpdate()
    }

    suspend fun markGroupAsRead(packageName: String) {
        notificationDao.markGroupAsRead(packageName)
        widgetUpdater.requestUpdate()
    }

    suspend fun archiveNotification(id: Long) {
        notificationDao.archiveById(id)
        widgetUpdater.requestUpdate()
    }

    suspend fun clearAll() {
        notificationDao.clearAll()
        widgetUpdater.requestUpdate()
    }

    suspend fun pruneExpired(): Int {
        val retentionDays = preferencesRepository.appearanceSettings.first().notificationRetentionDays
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        return notificationDao.deleteOlderThan(cutoff)
    }
}
