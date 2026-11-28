package com.orbit.app.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.orbit.app.MainActivity
import com.orbit.app.core.brief.DailyBriefRepository
import com.orbit.app.core.brief.DailyBriefSnapshot
import com.orbit.app.core.database.WorkoutDao
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.ThemeMode
import com.orbit.app.core.designsystem.theme.OrbitColors
import com.orbit.app.core.designsystem.theme.buildOrbitColors
import com.orbit.app.core.workouts.WorkoutRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DailyBriefWidgetEntryPoint {
    fun dailyBriefRepository(): DailyBriefRepository
    fun workoutDao(): WorkoutDao
}

class RefreshBriefWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        DailyBriefWidget().updateAll(context)
    }
}

class DailyBriefWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyBriefWidget()
}

class DailyBriefWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetEntryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val briefEntryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            DailyBriefWidgetEntryPoint::class.java
        )

        val prefsRepo = widgetEntryPoint.preferencesRepository()
        val briefRepo = briefEntryPoint.dailyBriefRepository()
        val workoutDao = briefEntryPoint.workoutDao()

        val initialSettings = runCatching { prefsRepo.appearanceSettings.first() }
            .getOrDefault(AppearanceSettings())
        val initialBrief = runCatching { briefRepo.buildSnapshot(initialSettings.briefPeriodHours) }
            .getOrDefault(
                DailyBriefSnapshot(
                    generatedAtEpochMs = System.currentTimeMillis(),
                    periodHours = initialSettings.briefPeriodHours,
                    totalNotifications = 0,
                    importantNotifications = emptyList(),
                    notificationsByApp = emptyMap(),
                    upcomingReminders = emptyList()
                )
            )
        val initialStreak = runCatching {
            WorkoutRepository.computeStats(workoutDao.getAll()).currentStreakDays
        }.getOrDefault(0)

        provideContent {
            val settings by prefsRepo.appearanceSettings.collectAsState(initial = initialSettings)
            val snapshot by briefRepo.observeSnapshot(settings.briefPeriodHours)
                .collectAsState(initial = initialBrief)
            val workouts by workoutDao.observeAll().collectAsState(initial = emptyList())
            val workoutStreak = if (workouts.isEmpty()) initialStreak else {
                WorkoutRepository.computeStats(workouts).currentStreakDays
            }

            val systemDark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val colors = buildOrbitColors(
                seed = Color(settings.effectiveSeedArgb),
                isDark = isDark
            )

            DailyBriefWidgetContent(
                snapshot = snapshot,
                workoutStreakDays = workoutStreak,
                colors = colors
            )
        }
    }
}

@Composable
private fun DailyBriefWidgetContent(
    snapshot: DailyBriefSnapshot,
    workoutStreakDays: Int,
    colors: OrbitColors
) {
    val cardBg = if (colors.isDark) Color(0xE615171E) else Color(0xEBFFFBF7)
    val tileBg = if (colors.isDark) Color(0xFF1F222C) else Color(0xFFF4EFEA)
    val nextReminder = snapshot.upcomingReminders.firstOrNull()
    val timeText = nextReminder?.let {
        Instant.ofEpochMilli(it.triggerAtEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))
    }
    val openBriefAction = actionStartActivity<MainActivity>(
        actionParametersOf(
            ActionParameters.Key<String>(WorkoutRepository.EXTRA_OPEN_ROUTE) to WorkoutRepository.ROUTE_DAILY_BRIEF
        )
    )

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ColorProvider(cardBg))
            .clickable(openBriefAction)
            .padding(14.dp)
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Orbit • Daily Brief",
                    style = TextStyle(
                        color = ColorProvider(colors.textPrimary),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                if (workoutStreakDays > 0) {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(999.dp)
                            .background(ColorProvider(colors.secondaryMintContainer))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${workoutStreakDays}d streak",
                            style = TextStyle(
                                color = ColorProvider(colors.secondaryMint),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(colors.accentContainer))
                        .clickable(actionRunCallback<RefreshBriefWidgetAction>())
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${snapshot.periodHours}h ↻",
                        style = TextStyle(
                            color = ColorProvider(colors.onAccentContainer),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(14.dp)
                        .background(ColorProvider(tileBg))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "${snapshot.totalNotifications}",
                            style = TextStyle(
                                color = ColorProvider(colors.textPrimary),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Notifications",
                            style = TextStyle(
                                color = ColorProvider(colors.textSecondary),
                                fontSize = 11.sp
                            )
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(14.dp)
                        .background(ColorProvider(tileBg))
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "${snapshot.importantNotifications.size}",
                            style = TextStyle(
                                color = ColorProvider(colors.accentText),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Important",
                            style = TextStyle(
                                color = ColorProvider(colors.textSecondary),
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .cornerRadius(14.dp)
                    .background(ColorProvider(tileBg))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (nextReminder != null) "Next: ${nextReminder.title}" else "No upcoming reminders",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(colors.textPrimary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (timeText != null) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = timeText,
                        style = TextStyle(
                            color = ColorProvider(colors.accentText),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}
