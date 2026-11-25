package com.orbit.app.feature.inbox

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.database.AppNotificationRuleEntity
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.notifications.OrbitNotificationListenerService
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val appRules by viewModel.appRules.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val captureAll by viewModel.captureAllNotifications.collectAsStateWithLifecycle()

    var hasAccess by remember { mutableStateOf(viewModel.isAccessGranted()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasAccess = viewModel.isAccessGranted()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TonalCircleButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Inbox",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                }
                if (notifications.isNotEmpty()) {
                    TonalCircleButton(onClick = viewModel::clearAll) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear Inbox",
                            tint = colors.textSecondary
                        )
                    }
                }
            }
        }

        if (!hasAccess) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = colors.accentText
                            )
                            Text(
                                text = "Enable Notification Access",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Orbit stores notification history locally on your device. Banking, payment, and authenticator apps are excluded by default.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = "Sideloaded build tip: If Android 13+ grays out the toggle, open App Info → ⋮ (top right) → Allow restricted settings first.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentText
                        )
                        Button(
                            onClick = {
                                context.startActivity(
                                    OrbitNotificationListenerService.notificationListenerSettingsIntent()
                                )
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Notification Access")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search notifications or apps") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Receive All Notifications toggle with clear red warning
        item {
            GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Receive All Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Include banking, wallet, payment, and authenticator apps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = captureAll,
                            onCheckedChange = viewModel::setCaptureAllNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = colors.onAccent,
                                checkedTrackColor = colors.accent
                            )
                        )
                    }
                    Text(
                        text = "Warning: Enabling this allows Orbit to read sensitive info (OTPs, banking, wallet & private alerts). However, Orbit is 100% offline right now so no data ever leaves your device.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    InboxFilter.ALL to "All",
                    InboxFilter.IMPORTANT to "Important",
                    InboxFilter.APPS to "App Rules"
                ).forEach { (f, label) ->
                    GlassChip(
                        selected = filter == f,
                        onClick = { viewModel.setFilter(f) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (filter == f) colors.accentText else colors.textPrimary
                        )
                    }
                }
            }
        }

        if (filter == InboxFilter.APPS) {
            if (appRules.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "App rules appear here as notifications are captured.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                items(appRules, key = { it.packageName }) { rule ->
                    AppRuleCard(
                        rule = rule,
                        onToggleExcluded = { excluded ->
                            viewModel.excludeApp(rule.packageName, rule.appName, excluded)
                        },
                        onTogglePrioritized = { prioritized ->
                            viewModel.prioritizeApp(rule.packageName, rule.appName, prioritized)
                        }
                    )
                }
            }
        } else if (notifications.isEmpty()) {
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
                            text = "Inbox is clear",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (hasAccess) {
                                "New notifications will appear here."
                            } else {
                                "Grant notification access above to begin."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                NotificationCard(
                    item = item,
                    onArchive = { viewModel.archive(item.id) },
                    onExcludeApp = { viewModel.excludeApp(item.packageName, item.appName, true) }
                )
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: CapturedNotificationEntity,
    onArchive: () -> Unit,
    onExcludeApp: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeText = remember(item.postedAtEpochMs) {
        Instant.ofEpochMilli(item.postedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))
    }

    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        text = item.appName,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText
                    )
                    if (item.isImportant) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Important",
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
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
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onExcludeApp) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                    Text("Exclude app")
                }
                IconButton(onClick = onArchive) {
                    Icon(
                        imageVector = Icons.Rounded.Done,
                        contentDescription = "Archive",
                        tint = colors.secondaryMint
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRuleCard(
    rule: AppNotificationRuleEntity,
    onToggleExcluded: (Boolean) -> Unit,
    onTogglePrioritized: (Boolean) -> Unit
) {
    val colors = LocalOrbitColors.current
    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = if (rule.isExcluded) "Excluded" else if (rule.isPrioritized) "Prioritized" else "Captured",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onTogglePrioritized(!rule.isPrioritized) },
                    enabled = !rule.isExcluded
                ) {
                    Text(if (rule.isPrioritized) "Starred" else "Star")
                }
                Switch(
                    checked = !rule.isExcluded,
                    onCheckedChange = { capture -> onToggleExcluded(!capture) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    )
                )
            }
        }
    }
}
