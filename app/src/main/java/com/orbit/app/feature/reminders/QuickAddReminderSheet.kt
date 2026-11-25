package com.orbit.app.feature.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbit.app.core.database.HabitCategory
import com.orbit.app.core.database.RecurrenceCalculator
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.core.datastore.OrbitAccents
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private enum class QuickAddTab(val label: String) {
    HABIT("Habit"),
    TASK("Task"),
    REMINDER("Reminder"),
    ALARM("Alarm")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddReminderSheet(
    onDismiss: () -> Unit,
    onCreateHabit: (
        title: String,
        category: HabitCategory,
        targetCount: Int,
        unitLabel: String,
        colorArgb: Long,
        repeatDaysMask: Int
    ) -> Unit,
    onCreateTask: (title: String, notes: String) -> Unit,
    onCreateReminder: (
        title: String,
        notes: String,
        triggerAtEpochMs: Long,
        isAlarm: Boolean,
        recurrence: RecurrenceType,
        recurrenceDaysMask: Int,
        snoozeChallengeType: SnoozeChallengeType
    ) -> Unit
) {
    val colors = LocalOrbitColors.current
    var activeTab by remember { mutableStateOf(QuickAddTab.HABIT) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Habit state
    var habitCategory by remember { mutableStateOf(HabitCategory.HEALTH) }
    var habitTarget by remember { mutableIntStateOf(1) }
    var habitUnit by remember { mutableStateOf("session") }
    var habitColorArgb by remember { mutableLongStateOf(OrbitAccents.Coral.seedColorArgb) }
    var habitDaysMask by remember { mutableIntStateOf(0b1111111) }

    // Reminder/Alarm state
    var recurrence by remember { mutableStateOf(RecurrenceType.NONE) }
    var daysMask by remember { mutableIntStateOf(0) }
    var triggerAtMs by remember { mutableLongStateOf(System.currentTimeMillis() + 5 * 60_000L) }
    var challengeType by remember { mutableStateOf(SnoozeChallengeType.NONE) }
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "New ${activeTab.label}",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickAddTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    GlassChip(selected = selected, onClick = { activeTab = tab }) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = {
                    Text(
                        when (activeTab) {
                            QuickAddTab.HABIT -> "e.g. Morning Hydration, 15m Reading"
                            QuickAddTab.TASK -> "e.g. Review weekly goals"
                            QuickAddTab.REMINDER, QuickAddTab.ALARM -> "e.g. Take vitamins, Morning standup"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            when (activeTab) {
                QuickAddTab.HABIT -> {
                    Text("Category", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HabitCategory.entries.forEach { cat ->
                            val selected = habitCategory == cat
                            GlassChip(selected = selected, onClick = { habitCategory = cat }) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Goal: $habitTarget", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 4, 8).forEach { count ->
                                    GlassChip(
                                        selected = habitTarget == count,
                                        onClick = { habitTarget = count }
                                    ) {
                                        Text("$count", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = habitUnit,
                            onValueChange = { habitUnit = it },
                            label = { Text("Unit") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    Text("Color", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OrbitAccents.presets.forEach { swatch ->
                            val selected = habitColorArgb == swatch.seedColorArgb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(swatch.seedColorArgb))
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, colors.textPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable(role = Role.RadioButton) { habitColorArgb = swatch.seedColorArgb }
                            )
                        }
                    }

                    Text("Repeat Days", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    WeekdaySelectorRow(
                        daysMask = habitDaysMask,
                        onToggle = { day -> habitDaysMask = RecurrenceCalculator.toggleDay(habitDaysMask, day) }
                    )
                }

                QuickAddTab.TASK -> {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                QuickAddTab.REMINDER, QuickAddTab.ALARM -> {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "When: $formattedTime",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassChip(selected = false, onClick = { triggerAtMs = System.currentTimeMillis() + 60_000L }) {
                            Text("+1 min", style = MaterialTheme.typography.labelLarge)
                        }
                        GlassChip(selected = false, onClick = { triggerAtMs = System.currentTimeMillis() + 15 * 60_000L }) {
                            Text("+15 min", style = MaterialTheme.typography.labelLarge)
                        }
                        GlassChip(selected = false, onClick = { triggerAtMs = System.currentTimeMillis() + 60 * 60_000L }) {
                            Text("+1 hour", style = MaterialTheme.typography.labelLarge)
                        }
                        GlassChip(selected = true, onClick = { showTimePicker = true }) {
                            Text("Pick Time", style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                        }
                    }

                    Text("Repeat", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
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
                            GlassChip(selected = recurrence == type, onClick = { recurrence = type }) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (recurrence == type) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    if (recurrence == RecurrenceType.CUSTOM_DAYS) {
                        WeekdaySelectorRow(
                            daysMask = daysMask,
                            onToggle = { day -> daysMask = RecurrenceCalculator.toggleDay(daysMask, day) }
                        )
                    }

                    Text("Smart Snooze Challenge", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SnoozeChallengeType.entries.forEach { type ->
                            val selected = challengeType == type
                            GlassChip(selected = selected, onClick = { challengeType = type }) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        when (activeTab) {
                            QuickAddTab.HABIT -> onCreateHabit(
                                title,
                                habitCategory,
                                habitTarget,
                                habitUnit,
                                habitColorArgb,
                                habitDaysMask
                            )
                            QuickAddTab.TASK -> onCreateTask(title, notes)
                            QuickAddTab.REMINDER -> onCreateReminder(
                                title,
                                notes,
                                triggerAtMs,
                                false,
                                recurrence,
                                daysMask,
                                challengeType
                            )
                            QuickAddTab.ALARM -> onCreateReminder(
                                title,
                                notes,
                                triggerAtMs,
                                true,
                                recurrence,
                                daysMask,
                                challengeType
                            )
                        }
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
                Text("Save ${activeTab.label}")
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

@Composable
private fun WeekdaySelectorRow(
    daysMask: Int,
    onToggle: (DayOfWeek) -> Unit
) {
    val colors = LocalOrbitColors.current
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
                    .clickable(role = Role.Checkbox) { onToggle(day) },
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
