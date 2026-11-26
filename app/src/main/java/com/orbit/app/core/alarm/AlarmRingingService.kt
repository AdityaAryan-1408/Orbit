package com.orbit.app.core.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import java.io.File
import java.io.FileInputStream
import com.orbit.app.R
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.feature.reminders.AlarmRingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that continuously loops the user's selected/cropped alarm tune
 * and vibration until dismissed or snoozed after solving the Smart Snooze Challenge.
 */
class AlarmRingingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaPlayer: MediaPlayer? = null
    private var loopMonitorJob: Job? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        OrbitNotificationChannels.ensureChannels(this)
        val reminderId = intent?.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1L) ?: -1L
        val title = intent?.getStringExtra(AlarmRingActivity.EXTRA_TITLE) ?: "Orbit Alarm"
        val snoozeMinutes = intent?.getIntExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, 10) ?: 10
        val challengeType = intent?.getStringExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE)
            ?: SnoozeChallengeType.NONE.name
        val challengeCount = intent?.getIntExtra(AlarmRingActivity.EXTRA_CHALLENGE_COUNT, 1) ?: 1
        val customTuneUri = intent?.getStringExtra(EXTRA_TUNE_URI)
        val tuneStartMs = intent?.getLongExtra(EXTRA_TUNE_START_MS, 0L) ?: 0L
        val tuneEndMs = intent?.getLongExtra(EXTRA_TUNE_END_MS, 0L) ?: 0L

        val ringIntent = Intent(this, AlarmRingActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmRingActivity.EXTRA_TITLE, title)
            putExtra(AlarmRingActivity.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmRingActivity.EXTRA_CHALLENGE_TYPE, challengeType)
            putExtra(AlarmRingActivity.EXTRA_CHALLENGE_COUNT, challengeCount)
        }
        val fsiIntent = PendingIntent.getActivity(
            this,
            reminderId.toInt().coerceAtLeast(1),
            ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, OrbitNotificationChannels.CHANNEL_ALARMS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("Alarm ringing — tap to open")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setFullScreenIntent(fsiIntent, true)
            .setContentIntent(fsiIntent)
            .build()

        startForeground(NOTIFICATION_ID, notification)
        startAudio(customTuneUri, tuneStartMs, tuneEndMs)
        startVibration()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val opts = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                startActivity(ringIntent, opts.toBundle())
            } else {
                startActivity(ringIntent)
            }
        }

        return START_NOT_STICKY
    }

    private fun startAudio(customTuneUri: String?, startMs: Long, endMs: Long) {
        stopAudio()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(audioAttributes)
            .build()
        audioFocusRequest = focusReq
        audioManager.requestAudioFocus(focusReq)

        val customUri = customTuneUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val startedCustom = if (customUri != null) {
            startPlayerWithUri(customUri, audioAttributes, startMs, endMs)
        } else {
            false
        }
        if (!startedCustom && defaultUri != null) {
            startPlayerWithUri(defaultUri, audioAttributes, 0L, 0L)
        }
    }

    private fun startPlayerWithUri(
        uri: Uri,
        audioAttributes: AudioAttributes,
        startMs: Long,
        endMs: Long
    ): Boolean {
        val player = MediaPlayer()
        return runCatching {
            player.setAudioAttributes(audioAttributes)
            if (uri.scheme == "file" && uri.path != null) {
                FileInputStream(File(uri.path!!)).use { fis ->
                    player.setDataSource(fis.fd)
                }
            } else {
                player.setDataSource(this, uri)
            }
            player.isLooping = endMs <= startMs
            player.prepare()
            val duration = player.duration.toLong().coerceAtLeast(0L)
            if (startMs > 0L && startMs < duration) {
                player.seekTo(startMs.toInt())
            }
            player.start()
            mediaPlayer = player

            if (endMs > startMs && duration > 0L) {
                val safeEnd = endMs.coerceAtMost(duration).toInt()
                val safeStart = startMs.coerceIn(0L, safeEnd.toLong()).toInt()
                loopMonitorJob = serviceScope.launch {
                    while (isActive) {
                        delay(200L)
                        val p = mediaPlayer ?: break
                        if (p.isPlaying && p.currentPosition >= safeEnd) {
                            p.seekTo(safeStart)
                        }
                    }
                }
            }
            true
        }.getOrElse {
            runCatching { player.release() }
            false
        }
    }

    private fun startVibration() {
        runCatching {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            val pattern = longArrayOf(0, 500, 300, 500, 300)
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAudio() {
        loopMonitorJob?.cancel()
        loopMonitorJob = null
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        audioFocusRequest?.let { req ->
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun stopAlarmAndSelf() {
        stopAudio()
        runCatching {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.cancel()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopAudio()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.orbit.app.action.START_ALARM_SERVICE"
        const val ACTION_STOP = "com.orbit.app.action.STOP_ALARM_SERVICE"
        const val EXTRA_TUNE_URI = "extra_tune_uri"
        const val EXTRA_TUNE_START_MS = "extra_tune_start_ms"
        const val EXTRA_TUNE_END_MS = "extra_tune_end_ms"
        private const val NOTIFICATION_ID = 9001

        fun stop(context: Context) {
            context.startService(
                Intent(context, AlarmRingingService::class.java).apply { action = ACTION_STOP }
            )
        }
    }
}
