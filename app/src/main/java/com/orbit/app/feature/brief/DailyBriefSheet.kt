package com.orbit.app.feature.brief

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.orbit.app.core.designsystem.components.OrbitBackdrop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbit.app.core.ai.OrbitAiResponse
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.brief.NewsArticle
import com.orbit.app.core.brief.NewsRegion
import com.orbit.app.core.brief.NewsTopic
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.designsystem.components.AppIconImage
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.OrbitMarkdownText
import com.orbit.app.core.designsystem.components.TonalCircleButton
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.feature.today.NewsUiState
import com.orbit.app.feature.today.WeatherUiState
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyBriefSheet(
    snapshot: DailyBriefSnapshot,
    settings: AppearanceSettings,
    weatherState: WeatherUiState,
    newsState: NewsUiState,
    aiLoading: Boolean,
    aiResponse: OrbitAiResponse?,
    onRefreshFeeds: () -> Unit,
    onWeatherEnabledChange: (Boolean) -> Unit,
    onNewsEnabledChange: (Boolean) -> Unit,
    onNewsCountChange: (Int) -> Unit,
    onToggleNewsTopic: (String) -> Unit,
    onToggleNewsRegion: (String) -> Unit,
    onGenerateAiBrief: () -> Unit,
    onCatchMeUp: () -> Unit,
    onOpenSpecialBrief: () -> Unit = {},
    onPeriodChange: (Int) -> Unit,
    onOpenInbox: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalOrbitColors.current
    val timeFormatter = remember { DateTimeFormatter.ofPattern("EEE, h:mm a") }
    val (greeting, subGreeting) = remember { timeOfDayGreeting() }
    var showBriefSettings by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onRefreshFeeds()
    }

    LaunchedEffect(Unit) {
        onRefreshFeeds()
    }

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
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Greeting Header + Brief Settings Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$greeting, ${settings.userName}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = subGreeting,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TonalCircleButton(onClick = onRefreshFeeds, size = 42.dp) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Brief",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TonalCircleButton(onClick = { showBriefSettings = true }, size = 42.dp) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Daily Brief Settings",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Weather Card
            if (settings.briefWeatherEnabled) {
                WeatherBriefCard(
                    state = weatherState,
                    onGrantLocation = {
                        locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                )
            }

            // News Carousel (small rounded-square swipeable cards)
            if (settings.briefNewsEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Top News",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Swipe • Tap to open",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }

                    when {
                        newsState.isLoading && newsState.articles.isEmpty() -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(colors.glassTint)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Loading headlines...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        newsState.articles.isNotEmpty() -> {
                            NewsCardDeck(
                                articles = newsState.articles,
                                onOpenArticle = { article ->
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                                        )
                                    }
                                }
                            )
                        }
                        newsState.error != null -> {
                            Text(
                                text = "News unavailable: ${newsState.error}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Period selector + Scheduled Digest trigger
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip(
                    selected = true,
                    onClick = onOpenSpecialBrief
                ) {
                    Text(
                        text = "Scheduled Digest",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText
                    )
                }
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    Text("AI Brief")
                }

                OutlinedButton(
                    onClick = onCatchMeUp,
                    enabled = !aiLoading,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Catch Me Up")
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
                    Text("Inbox")
                }
            }
        }
        }
    }

    if (showBriefSettings) {
        ModalBottomSheet(
            onDismissRequest = { showBriefSettings = false },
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
                    text = "Daily Brief Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weather", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Show local weather using coarse location",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.briefWeatherEnabled,
                        onCheckedChange = onWeatherEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("News Carousel", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Swipeable headlines by topic",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = settings.briefNewsEnabled,
                        onCheckedChange = onNewsEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        )
                    )
                }

                if (settings.briefNewsEnabled) {
                    Text(
                        text = "Number of News Cards: ${settings.briefNewsCount}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 8, 10).forEach { count ->
                            val selected = settings.briefNewsCount == count
                            GlassChip(selected = selected, onClick = { onNewsCountChange(count) }) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = "News Topics",
                        style = MaterialTheme.typography.titleMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewsTopic.entries.forEach { topic ->
                            val selected = topic.key in settings.briefNewsTopics
                            GlassChip(
                                selected = selected,
                                onClick = { onToggleNewsTopic(topic.key) }
                            ) {
                                Text(
                                    text = topic.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = "Countries & Regions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewsRegion.entries.forEach { region ->
                            val selected = region.key in settings.briefNewsRegions
                            GlassChip(
                                selected = selected,
                                onClick = { onToggleNewsRegion(region.key) }
                            ) {
                                Text(
                                    text = region.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentText else colors.textPrimary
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
private fun WeatherBriefCard(
    state: WeatherUiState,
    onGrantLocation: () -> Unit
) {
    val colors = LocalOrbitColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.glassTint)
            .border(1.dp, colors.glassStroke, RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            state.needsPermission -> {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Local Weather", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Text(
                        "Allow location to see current weather",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                TextButton(onClick = onGrantLocation) {
                    Text("Allow", color = colors.accentText)
                }
            }
            state.isLoading && state.summary == null -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("Checking weather...", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
            state.summary != null -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${state.summary.locationName} • ${state.summary.condition}",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "H: ${state.summary.highC}° • L: ${state.summary.lowC}°",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
                Text(
                    text = "${state.summary.temperatureC}°C",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
            }
            else -> {
                Text(
                    text = state.error ?: "Weather unavailable",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun NewsCardDeck(
    articles: List<NewsArticle>,
    onOpenArticle: (NewsArticle) -> Unit
) {
    val colors = LocalOrbitColors.current
    val scope = rememberCoroutineScope()
    var topIndex by remember(articles) { mutableIntStateOf(0) }
    val dragOffsetX = remember { Animatable(0f) }

    val count = articles.size
    val currentArticle = articles[topIndex % count]

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(254.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Render up to 2 background cards peeking below, then the active top card
            for (layer in minOf(2, count - 1) downTo 1) {
                val bgArticle = articles[(topIndex + layer) % count]
                val scale = 1f - layer * 0.045f
                val yOffset = (layer * 12).dp
                NewsSquareCard(
                    article = bgArticle,
                    isTopCard = false,
                    onClick = {},
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .height(224.dp)
                        .offset(y = yOffset)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }

            NewsSquareCard(
                article = currentArticle,
                isTopCard = true,
                onClick = { onOpenArticle(currentArticle) },
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .height(224.dp)
                    .graphicsLayer {
                        translationX = dragOffsetX.value
                        rotationZ = (dragOffsetX.value / 35f).coerceIn(-12f, 12f)
                    }
                    .pointerInput(topIndex, count) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (abs(dragOffsetX.value) > 160f && count > 1) {
                                        val target = if (dragOffsetX.value > 0f) 900f else -900f
                                        dragOffsetX.animateTo(target, tween(180))
                                        topIndex = (topIndex + 1) % count
                                        dragOffsetX.snapTo(0f)
                                    } else {
                                        dragOffsetX.animateTo(0f, tween(180))
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { dragOffsetX.animateTo(0f, tween(180)) }
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                scope.launch {
                                    dragOffsetX.snapTo(dragOffsetX.value + dragAmount)
                                }
                            }
                        )
                    }
            )
        }

        Text(
            text = "${(topIndex % count) + 1} / $count • Swipe card to cycle",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun NewsSquareCard(
    article: NewsArticle,
    isTopCard: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalOrbitColors.current
    Column(
        modifier = modifier
            .then(
                if (isTopCard) {
                    Modifier.shadow(
                        elevation = if (colors.isDark) 4.dp else 10.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = colors.glowShadow
                    )
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(28.dp))
            .background(if (isTopCard) colors.surfaceElevated else colors.surfaceSubtle)
            .border(1.dp, colors.glassStroke, RoundedCornerShape(28.dp))
            .clickable(enabled = isTopCard, onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentContainer)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = article.topicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onAccentContainer
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "Open article",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = article.brief,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = article.source,
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (article.publishedLabel.isNotBlank()) {
                Text(
                    text = article.publishedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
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
