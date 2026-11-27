package com.orbit.app.core.notifications

import android.app.Notification
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.orbit.app.core.database.CapturedNotificationEntity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OrbitNotificationListenerService : NotificationListenerService() {

    @Inject lateinit var notificationRepository: NotificationRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        serviceScope.launch {
            notificationRepository.pruneExpired()
            runCatching { activeNotifications?.toList().orEmpty() }
                .getOrDefault(emptyList())
                .forEach { captureNotification(it) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        serviceScope.launch {
            captureNotification(posted)
        }
    }

    private suspend fun captureNotification(posted: StatusBarNotification) {
        val notification = posted.notification ?: return

        // Skip ongoing background services & group summary shells
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        if (title.isBlank() && text.isBlank()) return

        val pkg = posted.packageName
        val appName = resolveAppName(pkg)
        val category = notification.category.orEmpty()
        val isImportant = category in IMPORTANT_CATEGORIES

        if (!notificationRepository.shouldCapture(pkg)) return

        notificationRepository.saveCaptured(
            CapturedNotificationEntity(
                notificationKey = posted.key,
                packageName = pkg,
                appName = appName,
                title = title.ifBlank { appName },
                text = text,
                subText = subText,
                category = category,
                postedAtEpochMs = posted.postTime,
                isImportant = isImportant
            )
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun resolveAppName(packageName: String): String = runCatching {
        val info = packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)

    companion object {
        private val IMPORTANT_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_MESSAGE,
            Notification.CATEGORY_EMAIL,
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_REMINDER,
            Notification.CATEGORY_EVENT
        )

        fun notificationListenerSettingsIntent(): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
}
