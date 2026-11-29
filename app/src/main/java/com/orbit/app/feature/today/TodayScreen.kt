package com.orbit.app.feature.today

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.database.HabitEntity
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.database.SnoozeChallengeType
import com.orbit.app.core.database.TaskEntity
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.ProgressRing
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.planner.HabitWithProgress
import com.orbit.app.feature.brief.timeOfDayGreeting
import com.orbit.app.feature.reminders.ReliabilityChecker
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    userName: String,
    selectedDate: LocalDate,
    habits: List<HabitWithProgress>,
    tasks: List<TaskEntity>,
    reminders: List<ReminderEntity>,
    inboxCount: Int,
    dailyBrief: DailyBriefSnapshot,
    onSelectDate: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
    onIncrementHabit: (HabitEntity) -> Unit,
    onArchiveHabit: (Long) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onToggleReminder: (ReminderEntity, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onUpdateReminder: (ReminderEntity) -> Unit = {},
    onBumpReminderMinutes: (ReminderEntity, Int) -> Unit = { _, _ -> },
    onOpenReliabilityCheck: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenDailyBrief: () -> Unit,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var reliabilityStatus by remember { mutableStateOf(ReliabilityChecker.check(context)) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reliabilityStatus = ReliabilityChecker.check(context)
    }

    val weekDays = remember {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY)
        (0..6).map { monday.plusDays(it.toLong()) }
    }

    val selectedFormatted = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedOrbitEmblem()
                    Text(
                        text = "Orbit",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalCircleButton(onClick = onOpenAssistant) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Orbit Assistant",
                            tint = colors.accentText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    TonalCircleButton(onClick = onOpenInbox) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = "Notification Inbox",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            if (inboxCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                )
                            }
                        }
                    }
                    TonalCircleButton(onClick = onOpenReliabilityCheck) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Reliability Check",
                            tint = if (reliabilityStatus.allOptimal) colors.secondaryMint else colors.accentText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Greeting + Weekday Date Strip
        item {
            val (greeting, _) = remember { timeOfDayGreeting() }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = selectedFormatted,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "$greeting, $userName",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                }

                GlassCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        weekDays.forEach { day ->
                            val isSelected = day == selectedDate
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) colors.accent else Color.Transparent)
                                    .clickable(role = Role.Tab) { onSelectDate(day) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = day.dayOfWeek.name.take(3).lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) colors.onAccent else colors.textSecondary
                                )
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) colors.onAccent else colors.textPrimary
                                )
                            }
                        }
                        IconButton(onClick = onOpenCalendar) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Open monthly calendar",
                                tint = colors.accentText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Reliability Check Banner (only emphasized if action needed)
        if (!reliabilityStatus.allOptimal) {
            item {
                GlassCard(
                    onClick = onOpenReliabilityCheck,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reliability Check Needed",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Tap to grant permissions for dependable alarms",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Today's Habits Card
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Habits",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentContainer)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                val doneCount = habits.count { it.isCompleted }
                                Text(
                                    text = "$doneCount of ${habits.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onAccentContainer
                                )
                            }
                        }
                        Text(
                            text = "Tap to log",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }

                    if (habits.isEmpty()) {
                        Text(
                            text = "No habits scheduled for this day — tap + to create one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        habits.forEach { item ->
                            val habitColor = Color(item.habit.colorArgb)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surfaceSubtle.copy(alpha = 0.7f))
                                    .clickable { onIncrementHabit(item.habit) }
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(habitColor)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.habit.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (item.isCompleted) {
                                            "Completed"
                                        } else {
                                            "${item.completedCount} of ${item.habit.targetCount} ${item.habit.unitLabel}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                ProgressRing(
                                    progress = item.progress,
                                    ringColor = habitColor,
                                    label = if (item.isCompleted) "✓" else "${(item.progress * 100).toInt()}%"
                                )
                                IconButton(onClick = { onArchiveHabit(item.habit.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete habit",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tasks Section
        if (tasks.isNotEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Tasks",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        tasks.forEach { task ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleTask(task)
                                            scope.launch {
                                                val res = snackbarHostState.showSnackbar(
                                                    message = if (!task.isCompleted) "Completed \"${task.title}\"" else "Reopened \"${task.title}\"",
                                                    actionLabel = "Undo",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) {
                                                    onToggleTask(task.copy(isCompleted = !task.isCompleted))
                                                }
                                            }
                                            false
                                        }
                                        SwipeToDismissBoxValue.EndToStart -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDeleteTask(task.id)
                                            true
                                        }
                                        SwipeToDismissBoxValue.Settled -> false
                                    }
                                }
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {
                                    val isCompleteSwipe = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isCompleteSwipe) colors.secondaryMintContainer
                                                else MaterialTheme.colorScheme.errorContainer
                                            )
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = if (isCompleteSwipe) Alignment.CenterStart else Alignment.CenterEnd
                                    ) {
                                        Icon(
                                            imageVector = if (isCompleteSwipe) Icons.Rounded.Check else Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = if (isCompleteSwipe) colors.secondaryMint else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceSubtle.copy(alpha = 0.65f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleTask(task)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (task.isCompleted) colors.secondaryMint else Color.Transparent
                                        )
                                        .border(
                                            1.5.dp,
                                            if (task.isCompleted) colors.secondaryMint else colors.textSecondary,
                                            RoundedCornerShape(8.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (task.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            textDecoration = if (task.isCompleted) {
                                                TextDecoration.LineThrough
                                            } else {
                                                TextDecoration.None
                                            }
                                        ),
                                        color = if (task.isCompleted) colors.textSecondary else colors.textPrimary
                                    )
                                    if (task.notes.isNotBlank()) {
                                        Text(
                                            text = task.notes,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                IconButton(onClick = { onDeleteTask(task.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete task",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }
        }

        // Daily Brief Card (Now Brief preview)
        item {
            val (briefGreeting, _) = remember { timeOfDayGreeting() }
            val previewSummary = when {
                dailyBrief.unreadNotifications > 0 && dailyBrief.upcomingReminders.isNotEmpty() ->
                    "${dailyBrief.unreadNotifications} unread notifications and ${dailyBrief.upcomingReminders.size} upcoming reminders."
                dailyBrief.unreadNotifications > 0 ->
                    "${dailyBrief.unreadNotifications} unread notifications from ${dailyBrief.appGroupSummaries.size} apps."
                dailyBrief.upcomingReminders.isNotEmpty() ->
                    "Next up: ${dailyBrief.upcomingReminders.first().title}."
                else -> "All caught up for the last ${dailyBrief.periodHours}h. Tap for insights."
            }
            GlassCard(
                onClick = onOpenDailyBrief,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Brief • $briefGreeting",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentContainer)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Last ${dailyBrief.periodHours}h",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onAccentContainer
                            )
                        }
                    }
                    Text(
                        text = previewSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Reminders & Alarms Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reminders & Alarms",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${reminders.count { it.isEnabled }} active",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onAccentContainer
                    )
                }
            }
        }

        if (reminders.isEmpty()) {
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No reminders scheduled yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Tap + below to schedule a reminder or alarm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            items(reminders, key = { it.id }) { reminder ->
                ReminderItemCard(
                    reminder = reminder,
                    onEdit = { editingReminder = reminder },
                    onBumpMinutes = { mins ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBumpReminderMinutes(reminder, mins)
                    },
                    onToggle = { enabled -> onToggleReminder(reminder, enabled) },
                    onDelete = { onDeleteReminder(reminder.id) }
                )
            }
        }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 104.dp, start = 16.dp, end = 16.dp)
    )
    }

    val reminderToEdit = editingReminder
    if (reminderToEdit != null) {
        EditReminderSheet(
            reminder = reminderToEdit,
            onDismiss = { editingReminder = null },
            onSave = { updated ->
                onUpdateReminder(updated)
                editingReminder = null
            }
        )
    }
}

@Composable
private fun AnimatedOrbitEmblem(modifier: Modifier = Modifier) {
    val colors = LocalOrbitColors.current
    val transition = rememberInfiniteTransition(label = "orbitEmblem")
    val angle1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "p1"
    )
    val angle2 by transition.animateFloat(
        initialValue = 120f,
        targetValue = 480f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart),
        label = "p2"
    )
    val angle3 by transition.animateFloat(
        initialValue = 240f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "p3"
    )

    Canvas(modifier = modifier.size(30.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width * 0.44f
        val ry = size.height * 0.21f

        val orbits = listOf(
            Triple(-24f, angle1, colors.accent),
            Triple(28f, angle2, colors.secondaryMint),
            Triple(74f, angle3, colors.textPrimary.copy(alpha = 0.85f))
        )

        // Core planet dot
        drawCircle(color = colors.accent, radius = 3.2.dp.toPx(), center = Offset(cx, cy))

        orbits.forEach { (tilt, deg, dotColor) ->
            rotate(degrees = tilt, pivot = Offset(cx, cy)) {
                drawOval(
                    color = dotColor.copy(alpha = 0.24f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
                val rad = Math.toRadians(deg.toDouble())
                val px = cx + (rx * cos(rad)).toFloat()
                val py = cy + (ry * sin(rad)).toFloat()
                val depthScale = 0.78f + 0.32f * ((sin(rad).toFloat() + 1f) / 2f)
                drawCircle(
                    color = dotColor,
                    radius = 2.1.dp.toPx() * depthScale,
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
private fun ReminderItemCard(
    reminder: ReminderEntity,
    onEdit: () -> Unit,
    onBumpMinutes: (Int) -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeText = remember(reminder.triggerAtEpochMs) {
        Instant.ofEpochMilli(reminder.triggerAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, h:mm a"))
    }
    val recurrenceLabel = when (reminder.recurrence) {
        RecurrenceType.NONE -> "Once"
        RecurrenceType.DAILY -> "Daily"
        RecurrenceType.WEEKLY -> "Weekly"
        RecurrenceType.YEARLY -> "Yearly"
        RecurrenceType.CUSTOM_DAYS -> "Custom"
    }
    val challengeSuffix = if (reminder.snoozeChallengeType != SnoozeChallengeType.NONE) {
        " • ${reminder.snoozeChallengeType.label}"
    } else {
        ""
    }

    GlassCard(
        onClick = onEdit,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (reminder.isAlarm) colors.accentContainer else colors.secondaryMintContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (reminder.isAlarm) Icons.Rounded.Alarm else Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (reminder.isAlarm) colors.accentText else colors.secondaryMint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$timeText • $recurrenceLabel$challengeSuffix",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Switch(
                    checked = reminder.isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    )
                )

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete reminder",
                        tint = colors.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5 to "+5m", 10 to "+10m", 30 to "+30m", 60 to "+1h").forEach { (mins, label) ->
                    GlassChip(
                        selected = false,
                        onClick = { onBumpMinutes(mins) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditReminderSheet(
    reminder: ReminderEntity,
    onDismiss: () -> Unit,
    onSave: (ReminderEntity) -> Unit
) {
    val colors = LocalOrbitColors.current
    val zone = remember { ZoneId.systemDefault() }
    val initialZdt = remember(reminder.id, reminder.triggerAtEpochMs) {
        Instant.ofEpochMilli(reminder.triggerAtEpochMs).atZone(zone)
    }

    var title by remember(reminder.id) { mutableStateOf(reminder.title) }
    var notes by remember(reminder.id) { mutableStateOf(reminder.notes) }
    var date by remember(reminder.id) { mutableStateOf(initialZdt.toLocalDate()) }
    var time by remember(reminder.id) { mutableStateOf(initialZdt.toLocalTime().withSecond(0).withNano(0)) }
    var recurrence by remember(reminder.id) { mutableStateOf(reminder.recurrence) }
    var isEnabled by remember(reminder.id) { mutableStateOf(reminder.isEnabled) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d") }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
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
                text = if (reminder.isAlarm) "Edit Alarm" else "Edit Reminder",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Label") },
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

            Text("Quick Snooze / Reschedule", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5 to "+5m", 10 to "+10m", 15 to "+15m", 30 to "+30m", 60 to "+1h").forEach { (mins, label) ->
                    GlassChip(
                        selected = false,
                        onClick = {
                            val currentMs = java.time.ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
                            val base = maxOf(System.currentTimeMillis(), currentMs)
                            val bumped = Instant.ofEpochMilli(base + mins * 60_000L).atZone(zone)
                            date = bumped.toLocalDate()
                            time = bumped.toLocalTime().withSecond(0).withNano(0)
                            isEnabled = true
                        }
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                    }
                }
            }

            Text("Date & Time", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(selected = true, onClick = { showDatePicker = true }) {
                    Text(date.format(dateFmt), style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                }
                GlassChip(selected = true, onClick = { showTimePicker = true }) {
                    Text(time.format(timeFmt), style = MaterialTheme.typography.labelLarge, color = colors.accentText)
                }
            }

            Text("Repeat", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    RecurrenceType.NONE to "Once",
                    RecurrenceType.DAILY to "Daily",
                    RecurrenceType.WEEKLY to "Weekly",
                    RecurrenceType.YEARLY to "Yearly"
                ).forEach { (r, label) ->
                    GlassChip(selected = recurrence == r, onClick = { recurrence = r }) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (recurrence == r) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Enabled", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Switch(
                    checked = isEnabled,
                    onCheckedChange = { isEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    )
                )
            }

            Button(
                onClick = {
                    val triggerMs = java.time.ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
                    onSave(
                        reminder.copy(
                            title = title.trim().ifBlank { reminder.title },
                            notes = notes.trim(),
                            triggerAtEpochMs = triggerMs,
                            recurrence = recurrence,
                            isEnabled = isEnabled
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save Changes")
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { ms ->
                        date = Instant.ofEpochMilli(ms).atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    time = java.time.LocalTime.of(pickerState.hour, pickerState.minute)
                    showTimePicker = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } },
            text = { TimePicker(state = pickerState) }
        )
    }
}
