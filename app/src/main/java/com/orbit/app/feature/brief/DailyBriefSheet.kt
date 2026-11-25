package com.orbit.app.feature.brief

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyBriefSheet(
    snapshot: DailyBriefSnapshot,
    onPeriodChange: (Int) -> Unit,
    onOpenInbox: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Daily Brief",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )

            // Briefing period selector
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

            // Summary metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "Captured",
                    value = "${snapshot.totalNotifications}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Important",
                    value = "${snapshot.importantNotifications.size}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Upcoming",
                    value = "${snapshot.upcomingReminders.size}",
                    modifier = Modifier.weight(1f)
                )
            }

            // Important Notifications (traceable links back to Inbox)
            if (snapshot.importantNotifications.isNotEmpty()) {
                Text(
                    text = "Highlights",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.importantNotifications.forEach { item ->
                        val timeText = Instant.ofEpochMilli(item.postedAtEpochMs)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFormatter)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceSubtle)
                                .clickable {
                                    onDismiss()
                                    onOpenInbox()
                                }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentText
                                )
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.text.isNotBlank()) {
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // By App Breakdown
            if (snapshot.notificationsByApp.isNotEmpty()) {
                Text(
                    text = "By App",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    snapshot.notificationsByApp.entries
                        .sortedByDescending { it.value }
                        .forEach { (app, count) ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentContainer)
                                    .clickable {
                                        onDismiss()
                                        onOpenInbox()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$app ($count)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onAccentContainer
                                )
                            }
                        }
                }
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Inspect Full Inbox")
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceSubtle)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
    }
}
