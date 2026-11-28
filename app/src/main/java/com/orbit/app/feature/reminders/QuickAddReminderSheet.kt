package com.orbit.app.feature.reminders

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.orbit.app.core.ai.ParsedQuickAdd
import com.orbit.app.core.ai.QuickAddKind
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    onParseNaturalLanguage: (suspend (String) -> ParsedQuickAdd)? = null,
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
        snoozeMinutes: Int,
        snoozeChallengeType: SnoozeChallengeType,
        snoozeChallengeCount: Int,
        customTuneUri: String?,
        tuneStartMs: Long,
        tuneEndMs: Long,
        remindDayBeforeMultiple: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val scope = rememberCoroutineScope()
    var aiPrompt by remember { mutableStateOf("") }
    var aiParsing by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(QuickAddTab.HABIT) }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    // Habit state
    var habitCategory by remember { mutableStateOf(HabitCategory.HEALTH) }
    var habitTarget by remember { mutableIntStateOf(1) }
    var habitUnit by remember { mutableStateOf("session") }
    var habitColorArgb by remember { mutableLongStateOf(OrbitAccents.Coral.seedColorArgb) }
    var habitDaysMask by remember { mutableIntStateOf(0b1111111) }

    // Reminder state (supports multiple times per day, e.g. Medicine 2x/day)
    var reminderDate by remember { mutableStateOf(LocalDate.now()) }
    var reminderTimes by remember { mutableStateOf(listOf(LocalTime.of(9, 0))) }
    var reminderRecurrence by remember { mutableStateOf(RecurrenceType.NONE) }
    var reminderDaysMask by remember { mutableIntStateOf(0) }
    var remindDayBeforeMultiple by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showReminderTimePicker by remember { mutableStateOf(false) }

    // Alarm state (supports multiple times like 6:50, 6:55, 7:00 + custom tune & crop + snooze duration + challenge count)
    var alarmTimes by remember { mutableStateOf(listOf(LocalTime.of(7, 0))) }
    var showAlarmTimePicker by remember { mutableStateOf(false) }
    var alarmRecurrence by remember { mutableStateOf(RecurrenceType.DAILY) }
    var alarmDaysMask by remember { mutableIntStateOf(0b1111111) }
    var snoozeMinutes by remember { mutableIntStateOf(10) }
    var challengeType by remember { mutableStateOf(SnoozeChallengeType.MATH) }
    var challengeCount by remember { mutableIntStateOf(1) }

    // Custom tune & crop state
    var customTuneUri by remember { mutableStateOf<String?>(null) }
    var tuneDurationMs by remember { mutableLongStateOf(0L) }
    var tuneRange by remember { mutableStateOf(0f..1f) }
    var previewPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPreviewing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                previewPlayer?.stop()
                previewPlayer?.release()
            }
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            // Copy into app-private tunes/ folder so playback works reliably after reboot & in background service
            val localUri = copyTuneToAppStorage(context, uri) ?: uri
            customTuneUri = localUri.toString()
            val duration = readAudioDurationMs(context, localUri)
            tuneDurationMs = duration
            tuneRange = 0f..duration.coerceAtLeast(1000L).toFloat()
        }
    }

    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }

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

            if (onParseNaturalLanguage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = aiPrompt,
                        onValueChange = { aiPrompt = it },
                        placeholder = { Text("AI Fill: e.g. Medicine 9am & 9pm daily") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    GlassChip(
                        selected = true,
                        onClick = {
                            if (aiPrompt.isNotBlank() && !aiParsing) {
                                scope.launch {
                                    aiParsing = true
                                    val parsed = onParseNaturalLanguage(aiPrompt)
                                    title = parsed.title
                                    activeTab = when (parsed.kind) {
                                        QuickAddKind.HABIT -> QuickAddTab.HABIT
                                        QuickAddKind.TASK -> QuickAddTab.TASK
                                        QuickAddKind.REMINDER -> QuickAddTab.REMINDER
                                        QuickAddKind.ALARM -> QuickAddTab.ALARM
                                    }
                                    when (parsed.kind) {
                                        QuickAddKind.REMINDER -> {
                                            reminderDate = parsed.date
                                            reminderTimes = parsed.times
                                            reminderRecurrence = parsed.recurrence
                                        }
                                        QuickAddKind.ALARM -> {
                                            alarmTimes = parsed.times
                                            alarmRecurrence = parsed.recurrence
                                        }
                                        else -> Unit
                                    }
                                    aiParsing = false
                                }
                            }
                        }
                    ) {
                        if (aiParsing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Fill", tint = colors.accentText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { newTitle ->
                    title = newTitle
                    val lower = newTitle.lowercase()
                    if (activeTab == QuickAddTab.REMINDER &&
                        (lower.contains("birthday") || lower.contains("anniversary"))
                    ) {
                        reminderRecurrence = RecurrenceType.YEARLY
                        remindDayBeforeMultiple = true
                    }
                },
                label = { Text("Title") },
                placeholder = {
                    Text(
                        when (activeTab) {
                            QuickAddTab.HABIT -> "e.g. Morning Hydration, 15m Reading"
                            QuickAddTab.TASK -> "e.g. Review weekly goals"
                            QuickAddTab.REMINDER -> "e.g. Mom's Birthday, Doctor visit"
                            QuickAddTab.ALARM -> "e.g. Wake up for breakfast"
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
                                    GlassChip(selected = habitTarget == count, onClick = { habitTarget = count }) {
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

                QuickAddTab.REMINDER -> {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Date & Times (${reminderTimes.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassChip(selected = true, onClick = { showDatePicker = true }) {
                            Text(reminderDate.format(dateFmt), style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                        }
                        reminderTimes.forEach { t ->
                            GlassChip(
                                selected = true,
                                onClick = {
                                    if (reminderTimes.size > 1) {
                                        reminderTimes = reminderTimes - t
                                    }
                                }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(t.format(timeFmt), style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                                    if (reminderTimes.size > 1) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp), tint = colors.accentText)
                                    }
                                }
                            }
                        }
                        GlassChip(selected = false, onClick = { showReminderTimePicker = true }) {
                            Text("+ Add Time", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassChip(
                            selected = false,
                            onClick = {
                                reminderTimes = listOf(LocalTime.of(9, 0), LocalTime.of(21, 0))
                                reminderRecurrence = RecurrenceType.DAILY
                            }
                        ) {
                            Text("2x Daily (9 AM, 9 PM)", style = MaterialTheme.typography.labelMedium)
                        }
                        GlassChip(
                            selected = false,
                            onClick = {
                                reminderTimes = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(21, 0))
                                reminderRecurrence = RecurrenceType.DAILY
                            }
                        ) {
                            Text("3x Daily", style = MaterialTheme.typography.labelMedium)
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
                            RecurrenceType.YEARLY to "Yearly",
                            RecurrenceType.CUSTOM_DAYS to "Custom"
                        ).forEach { (type, label) ->
                            GlassChip(selected = reminderRecurrence == type, onClick = { reminderRecurrence = type }) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (reminderRecurrence == type) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    if (reminderRecurrence == RecurrenceType.CUSTOM_DAYS) {
                        WeekdaySelectorRow(
                            daysMask = reminderDaysMask,
                            onToggle = { day -> reminderDaysMask = RecurrenceCalculator.toggleDay(reminderDaysMask, day) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Day-before nudges",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Send multiple reminders the day before (9 AM, 1 PM, 6 PM, 9 PM)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = remindDayBeforeMultiple,
                            onCheckedChange = { remindDayBeforeMultiple = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent
                            )
                        )
                    }
                }

                QuickAddTab.ALARM -> {
                    // Multiple alarm times (e.g. 6:50, 6:55, 7:00)
                    Text(
                        text = "Alarm Times (${alarmTimes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        alarmTimes.forEach { t ->
                            GlassChip(
                                selected = true,
                                onClick = {
                                    if (alarmTimes.size > 1) {
                                        alarmTimes = alarmTimes - t
                                    }
                                }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(t.format(timeFmt), style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                                    if (alarmTimes.size > 1) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp), tint = colors.accentText)
                                    }
                                }
                            }
                        }
                        GlassChip(selected = false, onClick = { showAlarmTimePicker = true }) {
                            Text("+ Add Time", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Repeat
                    Text("Repeat", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            RecurrenceType.NONE to "Once",
                            RecurrenceType.DAILY to "Daily",
                            RecurrenceType.CUSTOM_DAYS to "Custom"
                        ).forEach { (type, label) ->
                            GlassChip(selected = alarmRecurrence == type, onClick = { alarmRecurrence = type }) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (alarmRecurrence == type) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }
                    if (alarmRecurrence == RecurrenceType.CUSTOM_DAYS) {
                        WeekdaySelectorRow(
                            daysMask = alarmDaysMask,
                            onToggle = { day -> alarmDaysMask = RecurrenceCalculator.toggleDay(alarmDaysMask, day) }
                        )
                    }

                    // Custom Tune + In-App Cropper
                    Text("Alarm Tune", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (customTuneUri == null) " Choose Custom Tune" else " Change Tune",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (customTuneUri != null) {
                            OutlinedButton(
                                onClick = {
                                    if (isPreviewing) {
                                        runCatching { previewPlayer?.stop(); previewPlayer?.release() }
                                        previewPlayer = null
                                        isPreviewing = false
                                    } else {
                                        val p = MediaPlayer()
                                        runCatching {
                                            p.setAudioAttributes(
                                                AudioAttributes.Builder()
                                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                                    .build()
                                            )
                                            val uri = Uri.parse(customTuneUri)
                                            if (uri.scheme == "file" && uri.path != null) {
                                                FileInputStream(File(uri.path!!)).use { fis ->
                                                    p.setDataSource(fis.fd)
                                                }
                                            } else {
                                                p.setDataSource(context, uri)
                                            }
                                            p.setOnPreparedListener { mp ->
                                                val startMs = tuneRange.start.toInt().coerceAtLeast(0)
                                                if (startMs < mp.duration) mp.seekTo(startMs)
                                                mp.start()
                                            }
                                            p.setOnCompletionListener {
                                                isPreviewing = false
                                            }
                                            p.prepareAsync()
                                            previewPlayer = p
                                            isPreviewing = true
                                        }.onFailure { runCatching { p.release() } }
                                    }
                                },
                                shape = CircleShape
                            ) {
                                Icon(
                                    imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Preview"
                                )
                            }
                        }
                    }

                    if (customTuneUri != null && tuneDurationMs > 1000L) {
                        val startSec = (tuneRange.start / 1000f).toInt()
                        val endSec = (tuneRange.endInclusive / 1000f).toInt()
                        Text(
                            text = "Crop Tune: ${formatSec(startSec)} → ${formatSec(endSec)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText
                        )
                        RangeSlider(
                            value = tuneRange,
                            onValueChange = { tuneRange = it },
                            valueRange = 0f..tuneDurationMs.toFloat()
                        )
                    }

                    // Custom Snooze Duration
                    Text("Snooze Duration: ${snoozeMinutes}m", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30).forEach { mins ->
                            GlassChip(selected = snoozeMinutes == mins, onClick = { snoozeMinutes = mins }) {
                                Text(
                                    text = "${mins}m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (snoozeMinutes == mins) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    // Smart Snooze Challenge + Question Count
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

                    if (challengeType != SnoozeChallengeType.NONE) {
                        Text("Questions to Snooze: $challengeCount", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..5).forEach { count ->
                                GlassChip(selected = challengeCount == count, onClick = { challengeCount = count }) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (challengeCount == count) colors.accentText else colors.textPrimary
                                    )
                                }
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
                            QuickAddTab.REMINDER -> {
                                val nowZdt = ZonedDateTime.now()
                                reminderTimes.forEach { t ->
                                    var zdt = ZonedDateTime.of(reminderDate, t, ZoneId.systemDefault())
                                    if (!zdt.isAfter(nowZdt)) {
                                        zdt = zdt.plusDays(1)
                                    }
                                    onCreateReminder(
                                        title,
                                        notes,
                                        zdt.toInstant().toEpochMilli(),
                                        false,
                                        reminderRecurrence,
                                        reminderDaysMask,
                                        10,
                                        SnoozeChallengeType.NONE,
                                        1,
                                        null,
                                        0L,
                                        0L,
                                        remindDayBeforeMultiple
                                    )
                                }
                            }
                            QuickAddTab.ALARM -> {
                                val today = LocalDate.now()
                                val nowZdt = ZonedDateTime.now()
                                alarmTimes.forEach { t ->
                                    var zdt = ZonedDateTime.of(today, t, ZoneId.systemDefault())
                                    if (!zdt.isAfter(nowZdt)) {
                                        zdt = zdt.plusDays(1)
                                    }
                                    onCreateReminder(
                                        title,
                                        notes,
                                        zdt.toInstant().toEpochMilli(),
                                        true,
                                        alarmRecurrence,
                                        alarmDaysMask,
                                        snoozeMinutes,
                                        challengeType,
                                        challengeCount,
                                        customTuneUri,
                                        tuneRange.start.toLong(),
                                        tuneRange.endInclusive.toLong(),
                                        false
                                    )
                                }
                            }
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
                Text(
                    when {
                        activeTab == QuickAddTab.REMINDER && reminderTimes.size > 1 ->
                            "Save ${reminderTimes.size} Reminders"
                        activeTab == QuickAddTab.ALARM && alarmTimes.size > 1 ->
                            "Save ${alarmTimes.size} Alarms"
                        else -> "Save ${activeTab.label}"
                    }
                )
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = reminderDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { ms ->
                            reminderDate = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showReminderTimePicker) {
        val last = reminderTimes.lastOrNull() ?: LocalTime.of(9, 0)
        val pickerState = rememberTimePickerState(initialHour = last.hour, initialMinute = last.minute)
        AlertDialog(
            onDismissRequest = { showReminderTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val newTime = LocalTime.of(pickerState.hour, pickerState.minute)
                    if (newTime !in reminderTimes) {
                        reminderTimes = (reminderTimes + newTime).sorted()
                    }
                    showReminderTimePicker = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showReminderTimePicker = false }) { Text("Cancel") } },
            text = { TimePicker(state = pickerState) }
        )
    }

    if (showAlarmTimePicker) {
        val last = alarmTimes.lastOrNull() ?: LocalTime.of(7, 0)
        val pickerState = rememberTimePickerState(initialHour = last.hour, initialMinute = last.minute)
        AlertDialog(
            onDismissRequest = { showAlarmTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val picked = LocalTime.of(pickerState.hour, pickerState.minute)
                    if (picked !in alarmTimes) {
                        alarmTimes = (alarmTimes + picked).sorted()
                    }
                    showAlarmTimePicker = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAlarmTimePicker = false }) { Text("Cancel") } },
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

private fun copyTuneToAppStorage(context: android.content.Context, sourceUri: Uri): Uri? {
    return runCatching {
        val tunesDir = File(context.filesDir, "tunes").apply { mkdirs() }
        val ext = resolveAudioExtension(context, sourceUri)
        val destFile = File(tunesDir, "tune_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        Uri.fromFile(destFile)
    }.getOrNull()
}

private fun resolveAudioExtension(context: android.content.Context, uri: Uri): String {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    val fromName = name?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotBlank() && it.length <= 5 }
    if (fromName != null) return fromName
    val mime = context.contentResolver.getType(uri)
    return MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase() ?: "mp3"
}

private fun readAudioDurationMs(context: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return runCatching {
        if (uri.scheme == "file" && uri.path != null) {
            FileInputStream(File(uri.path!!)).use { fis ->
                retriever.setDataSource(fis.fd)
            }
        } else {
            retriever.setDataSource(context, uri)
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 30_000L
    }.getOrDefault(30_000L).also {
        runCatching { retriever.release() }
    }
}

private fun formatSec(totalSec: Int): String {
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}
