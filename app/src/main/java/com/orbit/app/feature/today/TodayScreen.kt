package com.orbit.app.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.database.RecurrenceType
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.feature.reminders.ReliabilityChecker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    reminders: List<ReminderEntity>,
    inboxCount: Int,
    dailyBrief: DailyBriefSnapshot,
    onToggleReminder: (ReminderEntity, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenReliabilityCheck: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenDailyBrief: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    var reliabilityStatus by remember { mutableStateOf(ReliabilityChecker.check(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reliabilityStatus = ReliabilityChecker.check(context)
    }

    val todayFormatted = remember {
        java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    }

    LazyColumn(
        modifier = modifier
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Orbit",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Greeting
        item {
            Column {
                Text(
                    text = todayFormatted,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = "Today's Orbit",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
            }
        }

        // Reliability Check Banner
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
                            .background(
                                if (reliabilityStatus.allOptimal) {
                                    colors.secondaryMintContainer
                                } else {
                                    colors.accentContainer
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (reliabilityStatus.allOptimal) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.NotificationsNone
                            },
                            contentDescription = null,
                            tint = if (reliabilityStatus.allOptimal) {
                                colors.secondaryMint
                            } else {
                                colors.accentText
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (reliabilityStatus.allOptimal) {
                                "Alarms & Notifications Ready"
                            } else {
                                "Reliability Check Needed"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (reliabilityStatus.allOptimal) {
                                "Exact alarms, notifications & battery OK"
                            } else {
                                "Tap to grant permissions for dependable delivery"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Daily Brief Card
        item {
            GlassCard(
                onClick = onOpenDailyBrief,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Brief",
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
                        text = "${dailyBrief.totalNotifications} notifications • ${dailyBrief.importantNotifications.size} important • ${dailyBrief.upcomingReminders.size} upcoming",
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
                    onToggle = { enabled -> onToggleReminder(reminder, enabled) },
                    onDelete = { onDeleteReminder(reminder.id) }
                )
            }
        }
    }
}

@Composable
private fun ReminderItemCard(
    reminder: ReminderEntity,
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
        RecurrenceType.CUSTOM_DAYS -> "Custom"
    }

    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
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
                    text = "$timeText • $recurrenceLabel",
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
    }
}
