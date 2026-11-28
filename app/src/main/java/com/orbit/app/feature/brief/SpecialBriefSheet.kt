package com.orbit.app.feature.brief

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbit.app.core.ai.OrbitAiSource
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.designsystem.components.AppIconImage
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.OrbitBackdrop
import com.orbit.app.core.designsystem.components.OrbitMarkdownText
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class SpecialBriefGroup(
    val packageName: String,
    val appName: String,
    val items: List<CapturedNotificationEntity>,
    val unreadCount: Int,
    val isImportant: Boolean
)

data class SpecialBriefUiState(
    val windowLabel: String = "Scheduled Digest",
    val sinceEpochMs: Long = 0L,
    val totalCount: Int = 0,
    val unreadCount: Int = 0,
    val aiSummary: String = "",
    val aiSource: OrbitAiSource = OrbitAiSource.ON_DEVICE,
    val groups: List<SpecialBriefGroup> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpecialBriefSheet(
    state: SpecialBriefUiState,
    onMarkAllSeen: () -> Unit,
    onOpenInbox: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a") }
    var expandedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceBase,
        contentColor = colors.textPrimary
    ) {
        OrbitBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = state.windowLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentText
                            )
                        }
                        Text(
                            text = "Scheduled Digest",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${state.totalCount} notifications • ${state.unreadCount} unread",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                // AI Summary Card
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Summary • ${state.aiSource.badgeLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.accentText
                            )
                        }
                        if (state.aiSummary.isNotBlank()) {
                            OrbitMarkdownText(markdown = state.aiSummary)
                        } else {
                            Text(
                                text = "No scheduled digest has run for this window yet. Notifications captured in this window are listed below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onMarkAllSeen,
                        enabled = state.unreadCount > 0,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("  Mark All Seen", color = colors.textPrimary)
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
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Text("Open Inbox")
                    }
                }

                // Source Notification Groups
                Text(
                    text = "Captured in This Window",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                if (state.groups.isEmpty()) {
                    GlassCard {
                        Text(
                            text = "All quiet during this window — no notifications captured.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    state.groups.forEach { group ->
                        val isExpanded = group.packageName in expandedPackages
                        GlassCard(
                            onClick = {
                                expandedPackages = if (isExpanded) {
                                    expandedPackages - group.packageName
                                } else {
                                    expandedPackages + group.packageName
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIconImage(
                                        packageName = group.packageName,
                                        appName = group.appName,
                                        size = 34.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${group.items.size} total • ${group.unreadCount} unread",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (group.isImportant) colors.accentText else colors.textSecondary
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        group.items.forEach { item ->
                                            val timeStr = Instant.ofEpochMilli(item.postedAtEpochMs)
                                                .atZone(ZoneId.systemDefault())
                                                .format(timeFmt)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(colors.surfaceSubtle.copy(alpha = 0.6f))
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = colors.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Text(
                                                        text = timeStr,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.textSecondary
                                                    )
                                                }
                                                if (item.text.isNotBlank()) {
                                                    Text(
                                                        text = item.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.textSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
