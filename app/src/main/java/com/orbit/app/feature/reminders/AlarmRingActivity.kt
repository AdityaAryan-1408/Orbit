package com.orbit.app.feature.reminders

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.alarm.AlarmReceiver
import com.orbit.app.core.alarm.AlarmRingingService
import com.orbit.app.core.database.SnoozeChallengeType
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

    private var onVolumeKeyPressed: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val reminderId = intent.getLongExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Orbit Alarm"
        val snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
        val challengeType = intent.getStringExtra(EXTRA_CHALLENGE_TYPE)?.let {
            runCatching { SnoozeChallengeType.valueOf(it) }.getOrNull()
        } ?: SnoozeChallengeType.NONE
        val challengeCount = intent.getIntExtra(EXTRA_CHALLENGE_COUNT, 1).coerceIn(1, 5)
        val startInChallenge = intent.getBooleanExtra(EXTRA_START_IN_CHALLENGE, false)
        val timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a"))

        setContent {
            val settings by preferencesRepository.appearanceSettings.collectAsStateWithLifecycle(
                initialValue = AppearanceSettings()
            )
            var showingChallenge by remember {
                mutableStateOf(startInChallenge && challengeType != SnoozeChallengeType.NONE)
            }
            var questionIndex by remember { mutableIntStateOf(0) }
            var challenge by remember(challengeType, questionIndex) {
                mutableStateOf(SnoozeChallengeGenerator.generate(challengeType))
            }
            var answerInput by remember { mutableStateOf("") }
            var wrongAttempt by remember { mutableStateOf(false) }

            onVolumeKeyPressed = {
                if (challengeType != SnoozeChallengeType.NONE) {
                    showingChallenge = true
                }
            }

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

                                val activeChallenge = challenge
                                if (showingChallenge && activeChallenge != null) {
                                    if (challengeCount > 1) {
                                        Text(
                                            text = "Question ${questionIndex + 1} of $challengeCount",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Text(
                                        text = activeChallenge.prompt,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.accentText
                                    )
                                    if (activeChallenge.memorySequence != null) {
                                        Text(
                                            text = activeChallenge.memorySequence.toCharArray().joinToString(" • "),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = colors.textPrimary
                                        )
                                    }
                                    OutlinedTextField(
                                        value = answerInput,
                                        onValueChange = {
                                            answerInput = it
                                            wrongAttempt = false
                                        },
                                        label = { Text("Answer") },
                                        singleLine = true,
                                        isError = wrongAttempt,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (wrongAttempt) {
                                        Text(
                                            text = "Not quite — try again",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (SnoozeChallengeGenerator.verify(activeChallenge, answerInput)) {
                                                if (questionIndex + 1 < challengeCount) {
                                                    questionIndex++
                                                    answerInput = ""
                                                    wrongAttempt = false
                                                } else {
                                                    dispatchSnooze(reminderId)
                                                }
                                            } else {
                                                wrongAttempt = true
                                            }
                                        },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.onAccent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                    ) {
                                        Text(
                                            if (questionIndex + 1 < challengeCount) {
                                                "Next Question"
                                            } else {
                                                "Verify & Snooze ${snoozeMinutes}m"
                                            }
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (activeChallenge != null) {
                                                    showingChallenge = true
                                                } else {
                                                    dispatchSnooze(reminderId)
                                                }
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
                                                AlarmRingingService.stop(this@AlarmRingActivity)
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
    }

    /**
     * Prevent hardware volume keys from silencing or snoozing the alarm;
     * instead open the Smart Snooze Challenge if configured.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    onVolumeKeyPressed?.invoke()
                }
                true
            }
            else -> super.dispatchKeyEvent(event)
        }
    }

    private fun dispatchSnooze(reminderId: Long) {
        AlarmRingingService.stop(this)
        sendBroadcast(
            Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SNOOZE
                putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
                putExtra(AlarmReceiver.EXTRA_CHALLENGE_SOLVED, true)
            }
        )
        finish()
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_CHALLENGE_TYPE = "extra_challenge_type"
        const val EXTRA_CHALLENGE_COUNT = "extra_challenge_count"
        const val EXTRA_START_IN_CHALLENGE = "extra_start_in_challenge"
    }
}
