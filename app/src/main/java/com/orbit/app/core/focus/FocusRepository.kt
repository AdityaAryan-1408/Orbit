package com.orbit.app.core.focus

import android.Manifest
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.PendingIntent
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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val focusDao: FocusDao
) {
    val history: Flow<List<FocusSessionEntity>> = focusDao.observeHistory()

    suspend fun getActiveSession(): FocusSessionEntity? = focusDao.getActiveSession()

    suspend fun startSession(label: String, plannedDurationSeconds: Int): FocusSessionEntity {
        val now = System.currentTimeMillis()
        val entity = FocusSessionEntity(
            label = label,
            plannedDurationSeconds = plannedDurationSeconds,
            elapsedSeconds = 0,
            status = FocusSessionStatus.RUNNING,
            startedAtEpochMs = now
        )
        val id = focusDao.insert(entity)
        return entity.copy(id = id)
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
    }
}
