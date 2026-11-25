package com.orbit.app.feature.reminders

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.alarm.AlarmReceiver
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.OrbitBackdrop
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.designsystem.theme.OrbitTabularTimerStyle
import com.orbit.app.core.designsystem.theme.OrbitTheme
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@AndroidEntryPoint
class AlarmRingActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: PreferencesRepository

    private var ringtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val reminderId = intent.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Orbit Alarm"
        val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
        val timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(this, alarmUri)?.apply { play() }

        setContent {
            val settings by preferencesRepository.appearanceSettings.collectAsStateWithLifecycle(
                initialValue = AppearanceSettings()
            )
            OrbitTheme(settings = settings) {
                val colors = LocalOrbitColors.current
                OrbitBackdrop {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = timeText,
                                    style = OrbitTabularTimerStyle,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            stopRingtone()
                                            sendBroadcast(
                                                Intent(this@AlarmRingActivity, AlarmReceiver::class.java).apply {
                                                    action = AlarmReceiver.ACTION_SNOOZE
                                                    putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
                                                }
                                            )
                                            finish()
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                    ) {
                                        Text("Snooze ${snoozeMinutes}m")
                                    }
                                    Button(
                                        onClick = {
                                            stopRingtone()
                                            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                                            nm.cancel(reminderId.toInt())
                                            finish()
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                    ) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun stopRingtone() {
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    override fun onDestroy() {
        stopRingtone()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    }
}
