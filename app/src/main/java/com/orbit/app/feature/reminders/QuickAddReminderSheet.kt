package com.orbit.app.feature.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbit.app.core.database.RecurrenceCalculator
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddReminderSheet(
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        notes: String,
        triggerAtEpochMs: Long,
        isAlarm: Boolean,
        recurrence: RecurrenceType,
        recurrenceDaysMask: Int
    ) -> Unit
) {
    val colors = LocalOrbitColors.current
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isAlarm by remember { mutableStateOf(false) }
    var recurrence by remember { mutableStateOf(RecurrenceType.NONE) }
    var daysMask by remember { mutableIntStateOf(0) }
    var triggerAtMs by remember { mutableLongStateOf(System.currentTimeMillis() + 5 * 60_000L) }
    var showTimePicker by remember { mutableStateOf(false) }

    val formattedTime = remember(triggerAtMs) {
        Instant.ofEpochMilli(triggerAtMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, h:mm a"))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "New ${if (isAlarm) "Alarm" else "Reminder"}",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            // Type toggle: Reminder vs Alarm
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(selected = !isAlarm, onClick = { isAlarm = false }) {
                    Text(
                        text = "Reminder",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (!isAlarm) colors.accentText else colors.textPrimary
                    )
                }
                GlassChip(selected = isAlarm, onClick = { isAlarm = true }) {
                    Text(
                        text = "Alarm",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAlarm) colors.accentText else colors.textPrimary
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = { Text("e.g. Take vitamins, Morning standup") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Time selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "When: $formattedTime",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip(
                        selected = false,
                        onClick = { triggerAtMs = System.currentTimeMillis() + 60_000L }
                    ) {
                        Text("+1 min", style = MaterialTheme.typography.labelLarge)
                    }
                    GlassChip(
                        selected = false,
                        onClick = { triggerAtMs = System.currentTimeMillis() + 15 * 60_000L }
                    ) {
                        Text("+15 min", style = MaterialTheme.typography.labelLarge)
                    }
                    GlassChip(
                        selected = false,
                        onClick = { triggerAtMs = System.currentTimeMillis() + 60 * 60_000L }
                    ) {
                        Text("+1 hour", style = MaterialTheme.typography.labelLarge)
                    }
                    GlassChip(
                        selected = true,
                        onClick = { showTimePicker = true }
                    ) {
                        Text(
                            text = "Pick Time",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentText
                        )
                    }
                }
            }

            // Recurrence
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        RecurrenceType.NONE to "Once",
                        RecurrenceType.DAILY to "Daily",
                        RecurrenceType.WEEKLY to "Weekly",
                        RecurrenceType.CUSTOM_DAYS to "Custom"
                    ).forEach { (type, label) ->
                        GlassChip(
                            selected = recurrence == type,
                            onClick = { recurrence = type }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (recurrence == type) colors.accentText else colors.textPrimary
                            )
                        }
                    }
                }

                if (recurrence == RecurrenceType.CUSTOM_DAYS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = RecurrenceCalculator.isDaySelected(day, daysMask)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accent else colors.surfaceSubtle)
                                    .clickable(role = Role.Checkbox) {
                                        daysMask = RecurrenceCalculator.toggleDay(daysMask, day)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.name.take(1),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.onAccent else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onCreate(title, notes, triggerAtMs, isAlarm, recurrence, daysMask)
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Schedule ${if (isAlarm) "Alarm" else "Reminder"}")
            }
        }
    }

    if (showTimePicker) {
        val currentZdt = Instant.ofEpochMilli(triggerAtMs).atZone(ZoneId.systemDefault())
        val pickerState = rememberTimePickerState(
            initialHour = currentZdt.hour,
            initialMinute = currentZdt.minute
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val today = LocalDate.now()
                        val chosenTime = LocalTime.of(pickerState.hour, pickerState.minute)
                        var zdt = ZonedDateTime.of(today, chosenTime, ZoneId.systemDefault())
                        if (!zdt.isAfter(ZonedDateTime.now())) {
                            zdt = zdt.plusDays(1)
                        }
                        triggerAtMs = zdt.toInstant().toEpochMilli()
                        showTimePicker = false
                    }
                ) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            text = { TimePicker(state = pickerState) }
        )
    }
}
