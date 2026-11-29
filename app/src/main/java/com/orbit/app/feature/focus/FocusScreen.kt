package com.orbit.app.feature.focus

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.designsystem.components.AppIconImage
import com.orbit.app.core.designsystem.components.DialTimer
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.feature.today.CalendarMonthSheet
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val colors = LocalOrbitColors.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val distractingPackages by viewModel.distractingPackages.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val sessionsByDate by viewModel.sessionsByDate.collectAsStateWithLifecycle()
    val pendingTasks by viewModel.pendingTasks.collectAsStateWithLifecycle()

    var hasUsageAccess by remember { mutableStateOf(viewModel.hasUsageAccess()) }
    var showCustomTimeDialog by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showCalendarModal by remember { mutableStateOf(false) }
    var showDistractionSheet by remember { mutableStateOf(false) }
    var inspectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var isAmbientMode by remember { mutableStateOf(false) }
    var showBreakdownSheet by remember { mutableStateOf(false) }
    var editingNoteSession by remember { mutableStateOf<FocusSessionEntity?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasUsageAccess = viewModel.hasUsageAccess()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.onAppForegrounded()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        if (powerManager.isInteractive) {
            viewModel.onAppBackgrounded()
        }
    }

    val weekDays = remember {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        (0..6).map { monday.plusDays(it.toLong()) }
    }

    val timeWindowText = remember(uiState.remainingSeconds) {
        val now = LocalTime.now()
        val end = now.plusSeconds(uiState.remainingSeconds.toLong())
        val fmt = DateTimeFormatter.ofPattern("h:mm a")
        "${now.format(fmt)} → ${end.format(fmt)}"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
                if (!uiState.isRunning) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassChip(
                            selected = false,
                            onClick = { showBreakdownSheet = true }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DonutLarge,
                                    contentDescription = "Focus breakdown",
                                    tint = colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Total",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                            }
                        }
                        GlassChip(
                            selected = false,
                            onClick = { showDistractionSheet = true }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (hasUsageAccess) colors.secondaryMint else colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (hasUsageAccess) {
                                        "Distractions (${distractingPackages.size})"
                                    } else {
                                        "Distraction check"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (hasUsageAccess) colors.secondaryMint else colors.accentText
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.lastDistractionApp != null) {
            item {
                GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Distraction alert: ${uiState.lastDistractionApp} was opened during your Focus session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.accentText
                    )
                }
            }
        }

        if (uiState.awayAbandonBanner) {
            item {
                GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(
                        text = "Your previous focus session ended because you stayed away from Orbit for over 5 minutes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Custom & Default Tag Selector (hidden while timer is running for distraction-free focus)
        if (!uiState.isRunning) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tags.forEach { label ->
                        val selected = uiState.selectedLabel == label
                        GlassChip(
                            selected = selected,
                            onClick = { viewModel.selectLabel(label) }
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
                                )
                                if (!uiState.isSessionActive && tags.size > 1) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete tag $label",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { viewModel.removeCustomTag(label) }
                                    )
                                }
                            }
                        }
                    }
                    if (!uiState.isSessionActive) {
                        GlassChip(selected = false, onClick = { showAddTagDialog = true }) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add custom tag",
                                    tint = colors.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tag",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dial Timer centerpiece (tap to set custom minutes when idle)
        item {
            Box(
                modifier = Modifier.clickable(enabled = !uiState.isSessionActive) {
                    showCustomTimeDialog = true
                }
            ) {
                DialTimer(
                    remainingSeconds = uiState.remainingSeconds,
                    totalSeconds = uiState.plannedSeconds,
                    label = uiState.selectedLabel
                )
            }
        }

        if (!uiState.isSessionActive && pendingTasks.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Link Task (auto-completes when done)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pendingTasks.take(8).forEach { task ->
                            val linked = uiState.linkedTaskId == task.id
                            GlassChip(
                                selected = linked,
                                onClick = { viewModel.selectLinkedTask(task.id) }
                            ) {
                                Text(
                                    text = if (linked) "✓ ${task.title}" else task.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (linked) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // -5 / time window (tap for Custom Time) / +5 row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassChip(
                    selected = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.adjustMinutes(-5)
                    }
                ) {
                    Text("-5", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassTint)
                        .clickable(enabled = !uiState.isSessionActive) {
                            showCustomTimeDialog = true
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (uiState.isSessionActive) timeWindowText else "$timeWindowText • Custom",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                }
                GlassChip(
                    selected = false,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.adjustMinutes(+5)
                    }
                ) {
                    Text("+5", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                }
            }
        }

        // Mute / Play-Pause / Stop controls
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TonalCircleButton(onClick = viewModel::toggleMute, size = 56.dp) {
                    Icon(
                        imageVector = if (uiState.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Mute toggle",
                        tint = colors.textPrimary
                    )
                }

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.togglePlayPause()
                    },
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    color = colors.accent,
                    contentColor = colors.onAccent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isRunning) "Pause" else "Start",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                TonalCircleButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.requestStop()
                    },
                    size = 56.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop session",
                        tint = if (uiState.isSessionActive) colors.accentText else colors.textSecondary
                    )
                }
            }
        }

        if (uiState.isSessionActive) {
            item {
                GlassChip(
                    selected = false,
                    onClick = { isAmbientMode = true }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightlightRound,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Ambient Mode", style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                    }
                }
            }
        }

        // Weekly Strip + Monthly Calendar Modal trigger (hidden while timer is running)
        if (!uiState.isRunning) {
            item {
                GlassCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Focus Log • Tap a day",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                        IconButton(
                            onClick = { showCalendarModal = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Open Focus Calendar",
                                tint = colors.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val today = LocalDate.now()
                        weekDays.forEach { day ->
                            val daySessions = sessionsByDate[day].orEmpty()
                            val hasCompleted = daySessions.any { it.status == FocusSessionStatus.COMPLETED }
                            val hasAbandoned = daySessions.any { it.status == FocusSessionStatus.ABANDONED }
                            val isToday = day == today

                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isToday) colors.accentContainer else Color.Transparent)
                                    .clickable(role = Role.Button) { inspectedDate = day }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = day.dayOfWeek.name.take(3).lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday) colors.accentText else colors.textSecondary
                                )
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                if (hasCompleted || hasAbandoned) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (hasCompleted) colors.secondaryMint else colors.accent
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Session History (hidden while timer is running)
        if (!uiState.isRunning && history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Sessions",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    val completedMins = history
                        .filter { it.status == FocusSessionStatus.COMPLETED }
                        .sumOf { it.elapsedSeconds } / 60
                    Text(
                        text = "${completedMins}m focused",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText
                    )
                }
            }

            items(history, key = { it.id }) { session ->
                FocusHistoryRow(
                    session = session,
                    onEditNote = { editingNoteSession = session },
                    onDelete = { viewModel.deleteHistorySession(session.id) }
                )
            }
        }
    }

    if (uiState.showAbandonConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAbandonConfirm,
            title = { Text("End Focus Session?") },
            text = {
                Text("Stopping now will mark this session as abandoned instead of completed.")
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmAbandon) {
                    Text("End Session", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissAbandonConfirm) {
                    Text("Keep Focusing")
                }
            }
        )
    }

    if (showCustomTimeDialog) {
        var minsInput by remember { mutableStateOf((uiState.plannedSeconds / 60).toString()) }
        AlertDialog(
            onDismissRequest = { showCustomTimeDialog = false },
            title = { Text("Custom Focus Duration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 25, 45, 60).forEach { preset ->
                            GlassChip(
                                selected = minsInput == preset.toString(),
                                onClick = { minsInput = preset.toString() }
                            ) {
                                Text("${preset}m", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = minsInput,
                        onValueChange = { minsInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minutes (1 – 180)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = minsInput.toIntOrNull()
                        if (parsed != null && parsed in 1..180) {
                            viewModel.setCustomDurationMinutes(parsed)
                        }
                        showCustomTimeDialog = false
                    }
                ) { Text("Set") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTimeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddTagDialog) {
        var tagInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            title = { Text("New Focus Tag") },
            text = {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Tag name") },
                    placeholder = { Text("e.g. Coding, Exam Prep") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tagInput.isNotBlank()) {
                            viewModel.addCustomTag(tagInput)
                        }
                        showAddTagDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCalendarModal) {
        CalendarMonthSheet(
            selectedDate = inspectedDate ?: LocalDate.now(),
            activeDates = sessionsByDate.keys,
            dismissOnSelect = false,
            onSelectDate = { date -> inspectedDate = date },
            onDismiss = { showCalendarModal = false }
        )
    }

    if (showDistractionSheet) {
        val installedApps = remember { viewModel.loadInstalledApps() }
        ModalBottomSheet(
            onDismissRequest = { showDistractionSheet = false },
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Distraction Check",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                if (!hasUsageAccess) {
                    Text(
                        text = "Grant Usage Access so Orbit can warn you if you open distracting apps during a Focus session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Button(
                        onClick = { context.startActivity(viewModel.usageAccessIntent()) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Usage Access Settings")
                    }
                } else {
                    Text(
                        text = "Select apps to watch during Focus sessions:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(installedApps, key = { it.first }) { (pkg, appName) ->
                            val watched = pkg in distractingPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceSubtle)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconImage(packageName = pkg, appName = appName, size = 34.dp)
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = watched,
                                    onCheckedChange = { viewModel.toggleDistractingPackage(pkg) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.onAccent,
                                        checkedTrackColor = colors.accent
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetDate = inspectedDate
    if (targetDate != null) {
        val daySessions = sessionsByDate[targetDate].orEmpty()
        val totalFocusedMin = daySessions.sumOf { it.elapsedSeconds } / 60
        val completedCount = daySessions.count { it.status == FocusSessionStatus.COMPLETED }
        val abandonedCount = daySessions.count { it.status == FocusSessionStatus.ABANDONED }
        val dateLabel = targetDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))

        AlertDialog(
            onDismissRequest = { inspectedDate = null },
            title = { Text(dateLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (daySessions.isEmpty()) {
                        Text(
                            text = "No focus sessions recorded on this day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        Text(
                            text = "${totalFocusedMin}m total • $completedCount full • $abandonedCount left early",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.accentText
                        )
                        daySessions.forEach { s ->
                            val elapsedMin = (s.elapsedSeconds / 60).coerceAtLeast(1)
                            val plannedMin = (s.plannedDurationSeconds / 60).coerceAtLeast(1)
                            val statusDesc = if (s.status == FocusSessionStatus.COMPLETED) {
                                "Full duration completed"
                            } else {
                                "Left app / ended early"
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceSubtle)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(s.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${elapsedMin}m / ${plannedMin}m",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentText
                                    )
                                }
                                Text(
                                    text = statusDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (s.status == FocusSessionStatus.COMPLETED) {
                                        colors.secondaryMint
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedDate = null }) { Text("Close") }
            }
        )
    }

    if (isAmbientMode && uiState.isSessionActive) {
        FocusAmbientOverlay(
            remainingSeconds = uiState.remainingSeconds,
            label = uiState.selectedLabel,
            isRunning = uiState.isRunning,
            onTogglePlayPause = viewModel::togglePlayPause,
            onExitAmbient = { isAmbientMode = false }
        )
    }

    if (showBreakdownSheet) {
        FocusBreakdownSheet(
            sessions = history,
            onDismiss = { showBreakdownSheet = false }
        )
    }

    val completedForNote = uiState.justCompletedSession
    if (completedForNote != null) {
        var noteInput by remember(completedForNote.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = viewModel::dismissCompletedNotePrompt,
            title = { Text("Focus Complete!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Finished ${completedForNote.plannedDurationSeconds / 60}m of ${completedForNote.label}. Add a quick session note?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!uiState.focusReturnSummary.isNullOrBlank()) {
                        Text(
                            text = uiState.focusReturnSummary!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.accentText
                        )
                    }
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Session note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveCompletedSessionNote(noteInput) }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCompletedNotePrompt) {
                    Text("Skip")
                }
            }
        )
    }

    val sessionToEdit = editingNoteSession
    if (sessionToEdit != null) {
        var noteText by remember(sessionToEdit.id) { mutableStateOf(sessionToEdit.notes) }
        AlertDialog(
            onDismissRequest = { editingNoteSession = null },
            title = { Text("Session Note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("What did you work on?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateHistorySessionNotes(sessionToEdit, noteText)
                    editingNoteSession = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteSession = null }) { Text("Cancel") }
            }
        )
    }
}

private enum class FocusBreakdownRange(val label: String) {
    WEEK("This Week"),
    MONTH("This Month"),
    ALL("All Time")
}

private data class FocusTagSlice(
    val tag: String,
    val totalSeconds: Int,
    val color: Color,
    val startAngle: Float,
    val sweepAngle: Float,
    val sessions: List<FocusSessionEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusBreakdownSheet(
    sessions: List<FocusSessionEntity>,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    var range by remember { mutableStateOf(FocusBreakdownRange.ALL) }
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }

    val filteredSessions = remember(sessions, range) {
        val cutoff = when (range) {
            FocusBreakdownRange.WEEK -> today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
            FocusBreakdownRange.MONTH -> today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
            FocusBreakdownRange.ALL -> 0L
        }
        sessions.filter { it.startedAtEpochMs >= cutoff && it.elapsedSeconds > 0 }
    }

    val palette = remember {
        listOf(
            Color(0xFFFF7A59), // Coral
            Color(0xFF3DDAB4), // Mint
            Color(0xFF6B9EFF), // Sky
            Color(0xFFA78BFA), // Lavender
            Color(0xFFF5B041), // Amber
            Color(0xFFF472B6), // Rose
            Color(0xFF2DD4BF), // Teal
            Color(0xFF818CF8)  // Indigo
        )
    }

    val totalSeconds = remember(filteredSessions) {
        filteredSessions.sumOf { it.elapsedSeconds }
    }

    val slices = remember(filteredSessions, totalSeconds) {
        if (totalSeconds <= 0) {
            emptyList()
        } else {
            val grouped = filteredSessions.groupBy { it.label }
                .entries
                .sortedByDescending { entry -> entry.value.sumOf { it.elapsedSeconds } }
            var currentAngle = -90f
            grouped.mapIndexed { idx, (tag, tagSessions) ->
                val sec = tagSessions.sumOf { it.elapsedSeconds }
                val sweep = (sec.toFloat() / totalSeconds.toFloat()) * 360f
                val slice = FocusTagSlice(
                    tag = tag,
                    totalSeconds = sec,
                    color = palette[idx % palette.size],
                    startAngle = currentAngle,
                    sweepAngle = sweep,
                    sessions = tagSessions.sortedByDescending { it.startedAtEpochMs }
                )
                currentAngle += sweep
                slice
            }
        }
    }

    var selectedTag by remember(slices) { mutableStateOf(slices.firstOrNull()?.tag) }
    val selectedSlice = slices.firstOrNull { it.tag == selectedTag } ?: slices.firstOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
        contentColor = colors.textPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Focus Breakdown",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FocusBreakdownRange.entries.forEach { r ->
                        val selected = range == r
                        GlassChip(selected = selected, onClick = { range = r }) {
                            Text(
                                text = r.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.accentText else colors.textPrimary
                            )
                        }
                    }
                }
            }

            if (slices.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No focus sessions recorded for this period yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                item {
                    val totalHours = totalSeconds / 3600
                    val totalMins = (totalSeconds % 3600) / 60
                    val totalText = if (totalHours > 0) "${totalHours}h ${totalMins}m" else "${totalMins}m"

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(210.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(slices) {
                                        detectTapGestures { offset ->
                                            val cx = size.width / 2f
                                            val cy = size.height / 2f
                                            val dx = offset.x - cx
                                            val dy = offset.y - cy
                                            val dist = hypot(dx, dy)
                                            val outerR = minOf(size.width, size.height) / 2f
                                            val innerR = outerR - 42.dp.toPx()
                                            if (dist in innerR..outerR) {
                                                var deg = (atan2(dy, dx) * (180.0 / PI)).toFloat()
                                                // Normalize relative to -90 start
                                                deg = ((deg + 90f) % 360f + 360f) % 360f
                                                val hit = slices.firstOrNull { s ->
                                                    val sStart = ((s.startAngle + 90f) % 360f + 360f) % 360f
                                                    deg >= sStart && deg <= sStart + s.sweepAngle
                                                }
                                                if (hit != null) selectedTag = hit.tag
                                            }
                                        }
                                    }
                            ) {
                                val strokePx = 28.dp.toPx()
                                val inset = strokePx / 2f + 8.dp.toPx()
                                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                                val topLeft = Offset(inset, inset)
                                slices.forEach { slice ->
                                    val isSel = slice.tag == selectedSlice?.tag
                                    drawArc(
                                        color = slice.color,
                                        startAngle = slice.startAngle,
                                        sweepAngle = (slice.sweepAngle - 1.5f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(
                                            width = if (isSel) strokePx + 6.dp.toPx() else strokePx,
                                            cap = StrokeCap.Butt
                                        )
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = totalText,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Total Focus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        // Color Legend (tap to inspect tag sessions)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            slices.forEach { slice ->
                                val isSel = slice.tag == selectedSlice?.tag
                                val h = slice.totalSeconds / 3600
                                val m = (slice.totalSeconds % 3600) / 60
                                val durLabel = if (h > 0) "${h}h ${m}m" else "${m}m"
                                GlassChip(selected = isSel, onClick = { selectedTag = slice.tag }) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(slice.color)
                                        )
                                        Text(
                                            text = "${slice.tag} • $durLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSel) colors.accentText else colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedSlice != null) {
                    item {
                        Text(
                            text = "${selectedSlice.tag} Sessions (${selectedSlice.sessions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                    }
                    items(selectedSlice.sessions, key = { it.id }) { s ->
                        val startZdt = Instant.ofEpochMilli(s.startedAtEpochMs).atZone(zone)
                        val endZdt = Instant.ofEpochMilli(s.endedAtEpochMs ?: (s.startedAtEpochMs + s.elapsedSeconds * 1000L)).atZone(zone)
                        val dateFmt = DateTimeFormatter.ofPattern("MMM d")
                        val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
                        val mins = (s.elapsedSeconds / 60).coerceAtLeast(1)
                        val statusLabel = if (s.status == FocusSessionStatus.COMPLETED) "Completed" else "Ended early"

                        GlassCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${startZdt.format(dateFmt)} • ${startZdt.format(timeFmt)} → ${endZdt.format(timeFmt)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (s.status == FocusSessionStatus.COMPLETED) colors.secondaryMint else MaterialTheme.colorScheme.error
                                    )
                                    if (s.notes.isNotBlank()) {
                                        Text(
                                            text = s.notes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = "${mins}m",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = selectedSlice.color
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusAmbientOverlay(
    remainingSeconds: Int,
    label: String,
    isRunning: Boolean,
    onTogglePlayPause: () -> Unit,
    onExitAmbient: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val view = LocalView.current
    DisposableEffect(view, isRunning) {
        view.keepScreenOn = isRunning
        onDispose { view.keepScreenOn = false }
    }
    var showControls by remember { mutableStateOf(false) }
    val pulse by rememberInfiniteTransition(label = "ambientPulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeText = "%02d:%02d".format(mins, secs)

    Dialog(
        onDismissRequest = onExitAmbient,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050608))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showControls = !showControls },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size((220 * pulse).dp)
                        .clip(CircleShape)
                        .border(2.dp, colors.accent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 56.sp,
                                fontWeight = FontWeight.Light
                            ),
                            color = Color.White
                        )
                        Text(
                            text = if (isRunning) label else "$label • Paused",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentText
                        )
                    }
                }

                AnimatedVisibility(visible = showControls) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        GlassChip(selected = true, onClick = onTogglePlayPause) {
                            Text(
                                text = if (isRunning) "Pause" else "Resume",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentText
                            )
                        }
                        GlassChip(selected = false, onClick = onExitAmbient) {
                            Text(
                                text = "Exit Ambient",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusHistoryRow(
    session: FocusSessionEntity,
    onEditNote: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeText = remember(session.startedAtEpochMs) {
        Instant.ofEpochMilli(session.startedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, h:mm a"))
    }
    val mins = (session.elapsedSeconds / 60).coerceAtLeast(1)
    val statusLabel = when (session.status) {
        FocusSessionStatus.RUNNING -> "Active"
        FocusSessionStatus.PAUSED -> "Paused"
        FocusSessionStatus.COMPLETED -> "Completed"
        FocusSessionStatus.ABANDONED -> "Ended early"
    }
    val isPositive = session.status == FocusSessionStatus.COMPLETED ||
        session.status == FocusSessionStatus.RUNNING

    GlassCard(
        onClick = onEditNote,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "$timeText • ${mins}m",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                if (session.notes.isNotBlank()) {
                    Text(
                        text = session.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentText
                    )
                } else {
                    Text(
                        text = "Tap to add note",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary.copy(alpha = 0.7f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isPositive) colors.secondaryMintContainer else colors.accentContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPositive) colors.secondaryMint else colors.accentText
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete session",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
