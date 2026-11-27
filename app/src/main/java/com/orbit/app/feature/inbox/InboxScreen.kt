package com.orbit.app.feature.inbox

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.core.database.AppNotificationRuleEntity
import com.orbit.app.core.database.CapturedNotificationEntity
import com.orbit.app.core.designsystem.components.AppIconImage
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.core.notifications.OrbitNotificationListenerService
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val expandedPackages by viewModel.expandedPackages.collectAsStateWithLifecycle()
    val appRules by viewModel.appRules.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val captureAll by viewModel.captureAllNotifications.collectAsStateWithLifecycle()

    var hasAccess by remember { mutableStateOf(viewModel.isAccessGranted()) }
    var showInboxSettings by remember { mutableStateOf(false) }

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
                    Column {
                        Text(
                            text = "Inbox",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Last 24 hours",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalCircleButton(onClick = { showInboxSettings = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Inbox Settings",
                            tint = colors.textPrimary
                        )
                    }
                    if (groups.isNotEmpty()) {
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

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    InboxFilter.ALL to "All",
                    InboxFilter.IMPORTANT to "Important"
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

        if (groups.isEmpty()) {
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
                                "New notifications will appear grouped by app."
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
            items(groups, key = { it.packageName }) { group ->
                NotificationGroupCard(
                    group = group,
                    expanded = group.packageName in expandedPackages,
                    onToggleExpand = { viewModel.toggleGroupExpanded(group.packageName) },
                    onMarkGroupAsRead = { viewModel.markGroupAsRead(group.packageName) }
                )
            }
        }
    }

    if (showInboxSettings) {
        ModalBottomSheet(
            onDismissRequest = { showInboxSettings = false },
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
                    text = "Inbox Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )

                // Receive All Notifications toggle with clear red warning
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surfaceSubtle)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Include All Notifications",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Capture banking, wallet, payment & authenticator apps",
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

                Text(
                    text = "App Rules (Star = Important, Switch = Capture)",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                if (appRules.isEmpty()) {
                    Text(
                        text = "App rules appear here as notifications are captured.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    appRules.forEach { rule ->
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
            }
        }
    }
}

@Composable
private fun NotificationGroupCard(
    group: NotificationGroup,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onMarkGroupAsRead: () -> Unit
) {
    val colors = LocalOrbitColors.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a") }
    val latestTime = remember(group.latestEpochMs) {
        Instant.ofEpochMilli(group.latestEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    val summaryLabel = if (group.unreadCount > 0) {
        "${group.unreadCount} new • ${group.items.size} total"
    } else {
        "${group.items.size} messages • All read"
    }

    GlassCard(
        onClick = onToggleExpand,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    packageName = group.packageName,
                    appName = group.appName,
                    size = 42.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.appName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (group.isPrioritized) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Important app",
                                tint = colors.accent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = "$summaryLabel • $latestTime",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (group.unreadCount > 0) colors.accentText else colors.textSecondary
                    )
                }

                if (group.unreadCount > 0) {
                    IconButton(onClick = onMarkGroupAsRead) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Mark group as read",
                            tint = colors.secondaryMint
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = colors.textSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.items.forEach { item ->
                        GroupedNotificationRow(item = item, timeFormatter = timeFormatter)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedNotificationRow(
    item: CapturedNotificationEntity,
    timeFormatter: DateTimeFormatter
) {
    val colors = LocalOrbitColors.current
    val timeText = remember(item.postedAtEpochMs) {
        Instant.ofEpochMilli(item.postedAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceSubtle.copy(alpha = if (item.isRead) 0.50f else 0.90f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (!item.isRead) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        if (item.text.isNotBlank()) {
            Text(
                text = item.text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceSubtle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(
            packageName = rule.packageName,
            appName = rule.appName,
            size = 36.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.appName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    rule.isExcluded -> "Excluded"
                    rule.isPrioritized -> "Important"
                    else -> "Standard"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (rule.isPrioritized) colors.accentText else colors.textSecondary
            )
        }
        IconButton(
            onClick = { onTogglePrioritized(!rule.isPrioritized) },
            enabled = !rule.isExcluded
        ) {
            Icon(
                imageVector = if (rule.isPrioritized) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = if (rule.isPrioritized) "Mark as standard" else "Mark as important",
                tint = if (rule.isPrioritized) colors.accent else colors.textSecondary
            )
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
