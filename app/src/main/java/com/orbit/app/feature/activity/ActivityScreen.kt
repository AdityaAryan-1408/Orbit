package com.orbit.app.feature.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orbit.app.core.ai.OrbitAiResponse
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.OrbitMarkdownText
import com.orbit.app.core.designsystem.components.ProgressRing
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.planner.ActivitySummary
import com.orbit.app.core.planner.ActivityTimeframe
import java.time.LocalDate

@Composable
fun ActivityScreen(
    summary: ActivitySummary,
    timeframe: ActivityTimeframe,
    onTimeframeChange: (ActivityTimeframe) -> Unit,
    heatmapLevels: List<Pair<LocalDate, Int>> = emptyList(),
    weeklyReview: OrbitAiResponse? = null,
    reviewLoading: Boolean = false,
    onGenerateWeeklyReview: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    val focusHoursText = if (summary.totalFocusMinutes >= 60) {
        "${summary.totalFocusMinutes / 60}h ${summary.totalFocusMinutes % 60}m"
    } else {
        "${summary.totalFocusMinutes}m"
    }
    val totalFocusSessions = summary.completedFocusSessions + summary.abandonedFocusSessions
    val focusSuccessRate = if (totalFocusSessions == 0) {
        0f
    } else {
        summary.completedFocusSessions.toFloat() / totalFocusSessions
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Activity",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
            }
        }

        // Timeframe Switcher (Week | Month | All Time)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityTimeframe.entries.forEach { tf ->
                    val selected = timeframe == tf
                    GlassChip(selected = selected, onClick = { onTimeframeChange(tf) }) {
                        Text(
                            text = tf.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }
        }

        // Hero Momentum Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Momentum",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.secondaryMintContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (summary.currentStreakDays > 0) "On a roll" else "Start today",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryMint
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "Streak",
                            value = "${summary.currentStreakDays}d",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Habits",
                            value = "${summary.weeklyCompletionPercent}%",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Focused",
                            value = focusHoursText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Focus Performance & Tag Breakdown
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Focus Record",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${summary.completedFocusSessions} completed • ${summary.abandonedFocusSessions} ended early",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        ProgressRing(
                            progress = focusSuccessRate,
                            size = 52.dp,
                            ringColor = colors.secondaryMint,
                            label = "${(focusSuccessRate * 100).toInt()}%"
                        )
                    }

                    if (summary.focusMinutesByTag.isNotEmpty()) {
                        val maxTagMin = summary.focusMinutesByTag.maxOf { it.second }.coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            summary.focusMinutesByTag.forEach { (tag, mins) ->
                                val fraction = mins.toFloat() / maxTagMin
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${mins}m",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.accentText
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.ringTrack)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction.coerceIn(0.06f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(colors.accent)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Complete a Focus session to see time breakdown by tag.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Weekly Habit Completion Bar Chart
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Weekly Habits",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${summary.completedHabitUnitsThisWeek}/${summary.totalHabitUnitsThisWeek} done",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentText
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        summary.dailyBarFractions.forEach { (dayLabel, fraction) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(104.dp)
                                        .clip(CircleShape)
                                        .background(colors.ringTrack),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (fraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(fraction.coerceIn(0.08f, 1f))
                                                .clip(CircleShape)
                                                .background(colors.accent)
                                        )
                                    }
                                }
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tasks & Reminders Snapshot
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Tasks & Schedule",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "Tasks Done",
                            value = "${summary.completedTasksCount}",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Pending",
                            value = "${summary.pendingTasksCount}",
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Alarms/Rem",
                            value = "${summary.activeRemindersCount}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Habit Category Breakdown
        if (summary.categoryBreakdowns.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Category Breakdown",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        summary.categoryBreakdowns.forEach { (category, fraction) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "${(fraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accentText
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.ringTrack)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(colors.secondaryMint)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 12-Week Activity Heatmap
        if (heatmapLevels.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "12-Week Activity Heatmap",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Focus + Workouts",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        val weeks = heatmapLevels.chunked(7)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weeks.forEach { week ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    week.forEach { (_, level) ->
                                        val cellColor = when (level) {
                                            0 -> colors.glassTint
                                            1 -> colors.accent.copy(alpha = 0.35f)
                                            2 -> colors.accent.copy(alpha = 0.68f)
                                            else -> colors.accent
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(cellColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weekly AI Review & Insights
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Weekly AI Review",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Personalized insights across habits, focus, and workouts",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    if (weeklyReview != null) {
                        OrbitMarkdownText(markdown = weeklyReview.answer)
                    }

                    OutlinedButton(
                        onClick = onGenerateWeeklyReview,
                        enabled = !reviewLoading,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (reviewLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Text(if (reviewLoading) "  Generating review..." else "  Generate Weekly Review")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary
        )
    }
}
