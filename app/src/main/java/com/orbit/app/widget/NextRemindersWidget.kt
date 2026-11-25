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
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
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
import com.orbit.app.core.database.ReminderDao
import com.orbit.app.core.database.ReminderEntity
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.datastore.PreferencesRepository
import com.orbit.app.core.datastore.ThemeMode
import com.orbit.app.core.designsystem.theme.OrbitColors
import com.orbit.app.core.designsystem.theme.buildOrbitColors
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun reminderDao(): ReminderDao
    fun preferencesRepository(): PreferencesRepository
}

@Singleton
class NextRemindersWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun requestUpdate() {
        runCatching {
            NextRemindersWidget().updateAll(context)
            DailyBriefWidget().updateAll(context)
        }
    }
}

class NextRemindersWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextRemindersWidget()
}

class NextRemindersWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        )
        val prefsRepo = entryPoint.preferencesRepository()
        val reminderDao = entryPoint.reminderDao()

        val initialSettings = runCatching { prefsRepo.appearanceSettings.first() }
            .getOrDefault(AppearanceSettings())
        val initialReminders = runCatching { reminderDao.getUpcomingEnabled(limit = 3) }
            .getOrDefault(emptyList())

        provideContent {
            val settings by prefsRepo.appearanceSettings.collectAsState(initial = initialSettings)
            val upcoming by reminderDao.observeUpcomingEnabled(limit = 3)
                .collectAsState(initial = initialReminders)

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

            NextRemindersContent(reminders = upcoming, colors = colors)
        }
    }
}

@Composable
private fun NextRemindersContent(
    reminders: List<ReminderEntity>,
    colors: OrbitColors
) {
    val cardBg = if (colors.isDark) {
        Color(0xE615171E)
    } else {
        Color(0xEBFFFBF7)
    }
    val rowBg = if (colors.isDark) {
        Color(0xFF1F222C)
    } else {
        Color(0xFFF4EFEA)
    }
    val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(ColorProvider(cardBg))
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp)
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Orbit • Next Up",
                    style = TextStyle(
                        color = ColorProvider(colors.textPrimary),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(colors.accent))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${reminders.size}",
                        style = TextStyle(
                            color = ColorProvider(colors.onAccent),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            if (reminders.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(16.dp)
                        .background(ColorProvider(rowBg))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No upcoming reminders",
                        style = TextStyle(
                            color = ColorProvider(colors.textSecondary),
                            fontSize = 13.sp
                        )
                    )
                }
            } else {
                reminders.forEachIndexed { index, item ->
                    val timeText = Instant.ofEpochMilli(item.triggerAtEpochMs)
                        .atZone(ZoneId.systemDefault())
                        .format(timeFormatter)

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .cornerRadius(14.dp)
                            .background(ColorProvider(rowBg))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (item.isAlarm) "⏰" else "🔔",
                            style = TextStyle(fontSize = 12.sp)
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = item.title,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(colors.textPrimary),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = timeText,
                            style = TextStyle(
                                color = ColorProvider(colors.accentText),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    if (index < reminders.lastIndex) {
                        Spacer(modifier = GlanceModifier.height(6.dp))
                    }
                }
            }
        }
    }
}
