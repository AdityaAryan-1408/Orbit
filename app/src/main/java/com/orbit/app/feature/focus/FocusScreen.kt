package com.orbit.app.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.database.FocusSessionEntity
import com.orbit.app.core.database.FocusSessionStatus
import com.orbit.app.core.designsystem.components.DialTimer
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    var hasUsageAccess by remember { mutableStateOf(viewModel.hasUsageAccess()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasUsageAccess = viewModel.hasUsageAccess()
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
        verticalArrangement = Arrangement.spacedBy(18.dp),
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
                if (!hasUsageAccess) {
                    GlassChip(
                        selected = false,
                        onClick = { context.startActivity(viewModel.usageAccessIntent()) }
                    ) {
                        Text(
                            text = "Distraction check",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText
                        )
                    }
                }
            }
        }

        // Session label selector
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Deep Work", "Writing", "Study", "Reading").forEach { label ->
                    val selected = uiState.selectedLabel == label
                    GlassChip(
                        selected = selected,
                        onClick = { viewModel.selectLabel(label) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }
        }

        // Dial Timer centerpiece
        item {
            DialTimer(
                remainingSeconds = uiState.remainingSeconds,
                totalSeconds = uiState.plannedSeconds,
                label = uiState.selectedLabel
            )
        }

        // -5 / time window / +5 row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassChip(selected = false, onClick = { viewModel.adjustMinutes(-5) }) {
                    Text("-5", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassTint)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = timeWindowText,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                }
                GlassChip(selected = false, onClick = { viewModel.adjustMinutes(+5) }) {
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
                    onClick = viewModel::togglePlayPause,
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
                    onClick = viewModel::requestStop,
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

        // Session History
        if (history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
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
}

@Composable
private fun FocusHistoryRow(
    session: FocusSessionEntity,
    onDelete: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeText = remember(session.startedAtEpochMs) {
        Instant.ofEpochMilli(session.startedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE, h:mm a"))
    }
    val mins = (session.elapsedSeconds / 60).coerceAtLeast(1)
    val isCompleted = session.status == FocusSessionStatus.COMPLETED

    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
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
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isCompleted) colors.secondaryMintContainer else colors.accentContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = session.status.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isCompleted) colors.secondaryMint else colors.accentText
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
