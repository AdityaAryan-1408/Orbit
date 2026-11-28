package com.orbit.app.core.focus

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.Process
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.orbit.app.MainActivity
import com.orbit.app.R
import com.orbit.app.core.alarm.OrbitNotificationChannels
import com.orbit.app.core.database.FocusDao
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.database.NotificationDao
import com.orbit.app.core.database.TaskDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class FocusControlCommand {
    PAUSE,
    RESUME,
    STOP,
    COMPLETE
}

@Singleton
class FocusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusDao: FocusDao,
    private val taskDao: TaskDao,
    private val notificationDao: NotificationDao
) {
    private val _controlCommands = MutableSharedFlow<FocusControlCommand>(extraBufferCapacity = 8)
    val controlCommands: SharedFlow<FocusControlCommand> = _controlCommands.asSharedFlow()

    fun emitControlCommand(command: FocusControlCommand) {
        _controlCommands.tryEmit(command)
    }

    val history: Flow<List<FocusSessionEntity>> = focusDao.observeHistory()

    suspend fun getActiveSession(): FocusSessionEntity? = focusDao.getActiveSession()

    suspend fun startSession(
        label: String,
        plannedDurationSeconds: Int,
        linkedTaskId: Long? = null,
        notes: String = ""
    ): FocusSessionEntity {
        val now = System.currentTimeMillis()
        val entity = FocusSessionEntity(
            label = label,
            plannedDurationSeconds = plannedDurationSeconds,
            elapsedSeconds = 0,
            status = FocusSessionStatus.RUNNING,
            startedAtEpochMs = now,
            notes = notes.trim(),
            linkedTaskId = linkedTaskId
        )
        val id = focusDao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun completeLinkedTask(taskId: Long?) {
        if (taskId == null) return
        val pending = taskDao.getPendingTasks().firstOrNull { it.id == taskId } ?: return
        taskDao.updateTask(
            pending.copy(
                isCompleted = true,
                completedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveSessionNotes(sessionId: Long, notes: String) {
        val trimmed = notes.trim()
        if (trimmed.isEmpty()) return
        val existing = focusDao.getActiveSession()?.takeIf { it.id == sessionId }
        if (existing != null) {
            focusDao.update(existing.copy(notes = trimmed))
        }
    }

    suspend fun buildFocusReturnSummary(startedAtEpochMs: Long, endedAtEpochMs: Long): String? {
        val items = notificationDao.getBetween(startedAtEpochMs, endedAtEpochMs)
        if (items.isEmpty()) return "While you focused: all quiet, no new notifications."
        val byApp = items.groupingBy { it.appName }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(3)
            .joinToString(", ") { "${it.value} from ${it.key}" }
        val extra = if (items.groupingBy { it.appName }.eachCount().size > 3) ", and more" else ""
        return "While you focused: $byApp$extra."
    }

    suspend fun updateSession(session: FocusSessionEntity) {
        focusDao.update(session)
    }

    suspend fun deleteSession(id: Long) {
        focusDao.deleteById(id)
    }

    fun playCompletionChime() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.play()
        }
        runCatching {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250), -1)
            )
        }
    }

    fun postAwayWarningNotification(label: String) {
        postFocusNotification(
            id = AWAY_NOTIFICATION_ID,
            title = "Focus session active ($label)",
            text = "Staying away for more than 5 minutes will end your session."
        )
    }

    fun postSessionEndedAwayNotification(label: String) {
        postFocusNotification(
            id = AWAY_NOTIFICATION_ID,
            title = "Focus session ended ($label)",
            text = "You stayed away for over 5 minutes, so this session was marked abandoned."
        )
    }

    fun postSessionCompletedNotification(label: String, minutes: Int) {
        postFocusNotification(
            id = COMPLETE_NOTIFICATION_ID,
            title = "Focus complete!",
            text = "Finished ${minutes}m of $label."
        )
    }

    fun postDistractionDetectedNotification(appName: String) {
        postFocusNotification(
            id = DISTRACTION_NOTIFICATION_ID,
            title = "Distraction detected",
            text = "You opened $appName during your Focus session — come back to Orbit!"
        )
    }

    fun getInstalledLauncherApps(): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        return resolved
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                pkg to label
            }
            .filter { (pkg, _) -> !pkg.startsWith("com.orbit.app") }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    /**
     * Checks UsageEvents since [sinceEpochMs] for any distracting package moving to foreground.
     * Uses Usage Access only (never Accessibility Service).
     */
    fun findRecentDistractingApp(
        sinceEpochMs: Long,
        distractingPackages: Set<String>
    ): String? {
        if (distractingPackages.isEmpty() || !hasUsageAccessPermission()) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(sinceEpochMs, now) }.getOrNull() ?: return null
        val event = UsageEvents.Event()
        var lastDistractingPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                event.packageName in distractingPackages
            ) {
                lastDistractingPkg = event.packageName
            }
        }
        return lastDistractingPkg?.let { pkg ->
            runCatching {
                val appInfo = context.packageManager.getApplicationInfo(
                    pkg,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
                context.packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)
        }
    }

    fun cancelAwayWarningNotification() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(AWAY_NOTIFICATION_ID)
    }

    private fun postFocusNotification(id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        OrbitNotificationChannels.ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, OrbitNotificationChannels.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notification)
    }

    @Suppress("DEPRECATION")
    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun usageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    private companion object {
        const val AWAY_NOTIFICATION_ID = 7101
        const val COMPLETE_NOTIFICATION_ID = 7102
        const val DISTRACTION_NOTIFICATION_ID = 7103
    }
}
