package com.orbit.app.feature.brief

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbit.app.core.ai.OrbitAiResponse
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.designsystem.components.AppIconImage
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.OrbitMarkdownText
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun timeOfDayGreeting(hour: Int = LocalTime.now().hour): Pair<String, String> = when (hour) {
    in 5..11 -> "Good morning" to "Hope you're off to a calm start."
    in 12..16 -> "Good afternoon" to "Hope you're having a great afternoon!"
    in 17..21 -> "Good evening" to "Here's your evening check-in."
    else -> "Good night" to "Winding down? Here's what's left."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyBriefSheet(
    snapshot: DailyBriefSnapshot,
    aiLoading: Boolean,
    aiResponse: OrbitAiResponse?,
    onGenerateAiBrief: () -> Unit,
    onPeriodChange: (Int) -> Unit,
    onOpenInbox: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("EEE, h:mm a") }
    val (greeting, subGreeting) = remember { timeOfDayGreeting() }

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Greeting Header (Samsung Now Brief style)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.displayLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = subGreeting,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )
            }

            // Period selector
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(6, 12, 24, 48).forEach { hours ->
                    val selected = snapshot.periodHours == hours
                    GlassChip(
                        selected = selected,
                        onClick = { onPeriodChange(hours) }
                    ) {
                        Text(
                            text = "Last ${hours}h",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }

            Text(
                text = "Check out your daily insights.",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textSecondary
            )

            // Insight Card 1: Schedule & Upcoming Reminders
            if (snapshot.upcomingReminders.isNotEmpty()) {
                val first = snapshot.upcomingReminders.first()
                val firstTime = Instant.ofEpochMilli(first.triggerAtEpochMs)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFormatter)

                NowBriefInsightCard(
                    rankLabel = "Schedule • ${snapshot.upcomingReminders.size} upcoming",
                    summaryText = "Your next ${if (first.isAlarm) "alarm" else "reminder"} is \"${first.title}\" at $firstTime.",
                    categoryTag = "Schedule & Tasks",
                    timingTag = "${snapshot.pendingTasksCount} tasks pending",
                    isAiGenerated = false,
                    onClick = onDismiss
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = first.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = firstTime,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Insight Card 2: Priority / Grouped App Activity
            if (snapshot.appGroupSummaries.isNotEmpty()) {
                val topGroup = snapshot.appGroupSummaries.firstOrNull { it.isImportant }
                    ?: snapshot.appGroupSummaries.first()
                val othersCount = (snapshot.appGroupSummaries.size - 1).coerceAtLeast(0)
                val summarySentence = buildString {
                    append("${topGroup.appName} has ${topGroup.totalCount} ")
                    append(if (topGroup.totalCount == 1) "notification" else "notifications")
                    if (topGroup.unreadCount > 0) append(" (${topGroup.unreadCount} unread)")
                    if (othersCount > 0) append(", plus updates from $othersCount other apps.")
                    else append(".")
                }

                NowBriefInsightCard(
                    rankLabel = if (topGroup.isImportant) "Priority • Messages" else "Inbox Digest",
                    summaryText = summarySentence,
                    categoryTag = topGroup.appName,
                    timingTag = "${snapshot.unreadNotifications} unread",
                    isAiGenerated = false,
                    onClick = {
                        onDismiss()
                        onOpenInbox()
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIconImage(
                            packageName = topGroup.packageName,
                            appName = topGroup.appName,
                            size = 36.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topGroup.latestTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (topGroup.latestText.isNotBlank()) {
                                Text(
                                    text = topGroup.latestText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                NowBriefInsightCard(
                    rankLabel = "Inbox Digest",
                    summaryText = "All quiet for the last ${snapshot.periodHours}h — no new notifications captured.",
                    categoryTag = "Notifications",
                    timingTag = "Clear",
                    isAiGenerated = false,
                    onClick = {
                        onDismiss()
                        onOpenInbox()
                    }
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = colors.secondaryMint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tap to open Notification Inbox",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            // Optional AI-generated Insight Card
            if (aiResponse != null) {
                NowBriefInsightCard(
                    rankLabel = "Orbit AI • ${aiResponse.source.badgeLabel}",
                    summaryText = "Personalized summary for your current schedule and inbox.",
                    categoryTag = "AI Brief",
                    timingTag = "Last ${snapshot.periodHours}h",
                    isAiGenerated = true,
                    onClick = {}
                ) {
                    OrbitMarkdownText(markdown = aiResponse.answer)
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onGenerateAiBrief,
                    enabled = !aiLoading,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    if (aiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("AI Insight")
                }

                Button(
                    onClick = {
                        onDismiss()
                        onOpenInbox()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Open Inbox")
                }
            }
        }
    }
}

@Composable
private fun NowBriefInsightCard(
    rankLabel: String,
    summaryText: String,
    categoryTag: String,
    timingTag: String,
    isAiGenerated: Boolean,
    onClick: () -> Unit,
    nestedContent: @Composable () -> Unit
) {
    val colors = LocalOrbitColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.glassTint)
            .border(1.dp, colors.glassStroke, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(1.dp, colors.textPrimary.copy(alpha = 0.28f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = rankLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
            }
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Text(
            text = summaryText,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.surfaceSubtle)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = categoryTag,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = timingTag,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onAccentContainer
                )
            }
        }

        // Nested elevated detail card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (colors.isDark) 0.dp else 4.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = colors.glowShadow
                )
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .padding(14.dp)
        ) {
            nestedContent()
        }

        if (isAiGenerated) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "AI-generated",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
