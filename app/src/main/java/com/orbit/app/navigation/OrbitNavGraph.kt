package com.orbit.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.orbit.app.core.alarm.ScheduledTasksReceiver
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.designsystem.components.FloatingPillNav
import com.orbit.app.core.designsystem.components.GlassCard
import com.orbit.app.core.designsystem.components.OrbitBackdrop
import com.orbit.app.core.designsystem.components.OrbitNavItem
import com.orbit.app.core.designsystem.theme.LocalHazeState
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.feature.activity.ActivityScreen
import com.orbit.app.feature.activity.ActivityViewModel
import com.orbit.app.feature.ai.AskOrbitSheet
import com.orbit.app.feature.brief.DailyBriefSheet
import com.orbit.app.feature.brief.SpecialBriefSheet
import com.orbit.app.feature.focus.FocusScreen
import com.orbit.app.feature.focus.FocusViewModel
import com.orbit.app.feature.inbox.InboxScreen
import com.orbit.app.feature.inbox.InboxViewModel
import com.orbit.app.feature.reminders.QuickAddReminderSheet
import com.orbit.app.feature.reminders.ReliabilityCheckSheet
import com.orbit.app.feature.settings.SettingsScreen
import com.orbit.app.feature.settings.SettingsViewModel
import com.orbit.app.core.focus.FocusLiveUpdateManager
import com.orbit.app.core.workouts.WorkoutRepository
import com.orbit.app.feature.today.CalendarMonthSheet
import com.orbit.app.feature.today.TodayScreen
import com.orbit.app.feature.today.TodayViewModel
import com.orbit.app.feature.workouts.WorkoutsScreen
import com.orbit.app.feature.workouts.WorkoutsViewModel
import dev.chrisbanes.haze.hazeSource
import kotlinx.serialization.Serializable

sealed interface OrbitRoute {
    @Serializable data object Today : OrbitRoute
    @Serializable data object Focus : OrbitRoute
    @Serializable data object Workouts : OrbitRoute
    @Serializable data object Activity : OrbitRoute
    @Serializable data object Settings : OrbitRoute
    @Serializable data object Inbox : OrbitRoute
}

private fun NavDestination?.tabIndex(): Int = when {
    this?.hasRoute<OrbitRoute.Today>() == true -> 0
    this?.hasRoute<OrbitRoute.Focus>() == true -> 1
    this?.hasRoute<OrbitRoute.Workouts>() == true -> 2
    this?.hasRoute<OrbitRoute.Activity>() == true -> 3
    this?.hasRoute<OrbitRoute.Settings>() == true -> 4
    this?.hasRoute<OrbitRoute.Inbox>() == true -> 5
    else -> 0
}

@Composable
fun OrbitRootScaffold(
    settings: AppearanceSettings,
    settingsViewModel: SettingsViewModel,
    pendingRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val hazeState = LocalHazeState.current

    val todayViewModel: TodayViewModel = hiltViewModel()
    val focusViewModel: FocusViewModel = hiltViewModel()
    val workoutsViewModel: WorkoutsViewModel = hiltViewModel()
    val focusUiState by focusViewModel.uiState.collectAsStateWithLifecycle()
    val liveWorkoutState by workoutsViewModel.liveState.collectAsStateWithLifecycle()
    val selectedDate by todayViewModel.selectedDate.collectAsStateWithLifecycle()
    val habits by todayViewModel.habits.collectAsStateWithLifecycle()
    val tasks by todayViewModel.tasks.collectAsStateWithLifecycle()
    val reminders by todayViewModel.reminders.collectAsStateWithLifecycle()
    val activeDates by todayViewModel.activeDates.collectAsStateWithLifecycle()
    val inboxCount by todayViewModel.inboxCount.collectAsStateWithLifecycle()
    val dailyBrief by todayViewModel.dailyBrief.collectAsStateWithLifecycle()
    val weatherState by todayViewModel.weatherState.collectAsStateWithLifecycle()
    val newsState by todayViewModel.newsState.collectAsStateWithLifecycle()
    val aiLoading by todayViewModel.aiLoading.collectAsStateWithLifecycle()
    val aiResponse by todayViewModel.aiResponse.collectAsStateWithLifecycle()
    val specialBriefState by todayViewModel.specialBriefState.collectAsStateWithLifecycle()
    val backupMessage by settingsViewModel.backupMessage.collectAsStateWithLifecycle()
    val groqTestMessage by settingsViewModel.groqTestMessage.collectAsStateWithLifecycle()

    var showQuickAdd by remember { mutableStateOf(false) }
    var showReliabilityCheck by remember { mutableStateOf(false) }
    var showDailyBrief by remember { mutableStateOf(false) }
    var showSpecialBrief by remember { mutableStateOf(false) }
    var showAssistant by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }

    val navItems = remember {
        listOf<OrbitNavItem<OrbitRoute>>(
            OrbitNavItem(OrbitRoute.Today, "Today", Icons.Rounded.Home),
            OrbitNavItem(OrbitRoute.Focus, "Focus", Icons.Rounded.Timer),
            OrbitNavItem(OrbitRoute.Workouts, "Workouts", Icons.Rounded.DirectionsRun),
            OrbitNavItem(OrbitRoute.Activity, "Activity", Icons.Rounded.BarChart),
            OrbitNavItem(OrbitRoute.Settings, "Settings", Icons.Rounded.Settings)
        )
    }

    val currentTab: OrbitRoute = when {
        currentDestination?.hasRoute<OrbitRoute.Focus>() == true -> OrbitRoute.Focus
        currentDestination?.hasRoute<OrbitRoute.Workouts>() == true -> OrbitRoute.Workouts
        currentDestination?.hasRoute<OrbitRoute.Activity>() == true -> OrbitRoute.Activity
        currentDestination?.hasRoute<OrbitRoute.Settings>() == true -> OrbitRoute.Settings
        else -> OrbitRoute.Today
    }

    LaunchedEffect(pendingRoute) {
        when (pendingRoute) {
            WorkoutRepository.ROUTE_DAILY_BRIEF -> {
                todayViewModel.loadSavedBriefSummary()
                showDailyBrief = true
                onConsumePendingRoute()
            }
            ScheduledTasksReceiver.ROUTE_SPECIAL_BRIEF -> {
                todayViewModel.loadSpecialBrief()
                showSpecialBrief = true
                onConsumePendingRoute()
            }
            WorkoutRepository.ROUTE_WORKOUTS -> {
                navController.navigate(OrbitRoute.Workouts) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                onConsumePendingRoute()
            }
            FocusLiveUpdateManager.ROUTE_FOCUS -> {
                navController.navigate(OrbitRoute.Focus) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                onConsumePendingRoute()
            }
        }
    }

    OrbitBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = OrbitRoute.Today,
                enterTransition = {
                    val forward = targetState.destination.tabIndex() >= initialState.destination.tabIndex()
                    slideIntoContainer(
                        towards = if (forward) {
                            AnimatedContentTransitionScope.SlideDirection.Left
                        } else {
                            AnimatedContentTransitionScope.SlideDirection.Right
                        },
                        animationSpec = tween(260)
                    )
                },
                exitTransition = {
                    val forward = targetState.destination.tabIndex() >= initialState.destination.tabIndex()
                    slideOutOfContainer(
                        towards = if (forward) {
                            AnimatedContentTransitionScope.SlideDirection.Left
                        } else {
                            AnimatedContentTransitionScope.SlideDirection.Right
                        },
                        animationSpec = tween(260)
                    )
                },
                popEnterTransition = {
                    slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(260)
                    )
                },
                popExitTransition = {
                    slideOutOfContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(260)
                    )
                },
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
            ) {
                composable<OrbitRoute.Today> {
                    TodayScreen(
                        userName = settings.userName,
                        selectedDate = selectedDate,
                        habits = habits,
                        tasks = tasks,
                        reminders = reminders,
                        inboxCount = inboxCount,
                        dailyBrief = dailyBrief,
                        onSelectDate = todayViewModel::selectDate,
                        onOpenCalendar = { showCalendar = true },
                        onIncrementHabit = todayViewModel::incrementHabit,
                        onArchiveHabit = todayViewModel::archiveHabit,
                        onToggleTask = todayViewModel::toggleTask,
                        onDeleteTask = todayViewModel::deleteTask,
                        onToggleReminder = todayViewModel::toggleReminder,
                        onDeleteReminder = todayViewModel::deleteReminder,
                        onUpdateReminder = todayViewModel::updateReminder,
                        onBumpReminderMinutes = todayViewModel::bumpReminderMinutes,
                        onOpenReliabilityCheck = { showReliabilityCheck = true },
                        onOpenInbox = { navController.navigate(OrbitRoute.Inbox) },
                        onOpenDailyBrief = { showDailyBrief = true },
                        onOpenAssistant = { showAssistant = true }
                    )
                }
                composable<OrbitRoute.Focus> {
                    FocusScreen(viewModel = focusViewModel)
                }
                composable<OrbitRoute.Workouts> {
                    val workouts by workoutsViewModel.workouts.collectAsStateWithLifecycle()
                    val stats by workoutsViewModel.stats.collectAsStateWithLifecycle()
                    val weightKg by workoutsViewModel.userWeightKg.collectAsStateWithLifecycle()
                    val heightCm by workoutsViewModel.userHeightCm.collectAsStateWithLifecycle()
                    WorkoutsScreen(
                        workouts = workouts,
                        stats = stats,
                        liveState = liveWorkoutState,
                        userWeightKg = weightKg,
                        userHeightCm = heightCm,
                        onSaveBodyProfile = workoutsViewModel::saveBodyProfile,
                        onStartLiveWorkout = workoutsViewModel::startLiveWorkout,
                        onToggleLivePause = workoutsViewModel::toggleLivePause,
                        onFinishLiveWorkout = workoutsViewModel::finishLiveWorkout,
                        onConsumeFinishedDraft = workoutsViewModel::consumeFinishedDraft,
                        onLogWorkout = { type, title, duration, distance, calories, notes, images, routeJson, pace ->
                            workoutsViewModel.logWorkout(
                                type = type,
                                title = title,
                                durationMinutes = duration,
                                distanceKm = distance,
                                calories = calories,
                                notes = notes,
                                imagePaths = images,
                                routePointsJson = routeJson,
                                avgPaceMinPerKm = pace
                            )
                        },
                        onDeleteWorkout = workoutsViewModel::deleteWorkout,
                        onImportImage = workoutsViewModel::importImage
                    )
                }
                composable<OrbitRoute.Activity> {
                    val activityViewModel: ActivityViewModel = hiltViewModel()
                    val summary by activityViewModel.summary.collectAsStateWithLifecycle()
                    val timeframe by activityViewModel.timeframe.collectAsStateWithLifecycle()
                    val heatmapLevels by activityViewModel.heatmapLevels.collectAsStateWithLifecycle()
                    val weeklyReview by activityViewModel.weeklyReview.collectAsStateWithLifecycle()
                    val reviewLoading by activityViewModel.reviewLoading.collectAsStateWithLifecycle()
                    ActivityScreen(
                        summary = summary,
                        timeframe = timeframe,
                        onTimeframeChange = activityViewModel::setTimeframe,
                        heatmapLevels = heatmapLevels,
                        weeklyReview = weeklyReview,
                        reviewLoading = reviewLoading,
                        onGenerateWeeklyReview = activityViewModel::generateWeeklyReview
                    )
                }
                composable<OrbitRoute.Settings> {
                    SettingsScreen(
                        settings = settings,
                        backupMessage = backupMessage,
                        groqTestMessage = groqTestMessage,
                        onThemeModeChange = settingsViewModel::setThemeMode,
                        onAccentSelect = settingsViewModel::setAccentPreset,
                        onCustomAccentColor = settingsViewModel::setCustomAccentColor,
                        onPureOledDarkChange = settingsViewModel::setPureOledDark,
                        onSyncWallpaperAccent = settingsViewModel::syncAccentFromSystemWallpaper,
                        onImportBackdropWallpaper = settingsViewModel::importBackdropWallpaper,
                        onClearBackdropWallpaper = settingsViewModel::clearBackdropWallpaper,
                        onDynamicColorChange = settingsViewModel::setUseDynamicColor,
                        onGlassTierChange = settingsViewModel::setGlassTierPreference,
                        onReduceTransparencyChange = settingsViewModel::setReduceTransparency,
                        onRetentionDaysChange = settingsViewModel::setNotificationRetentionDays,
                        onAiCloudEnabledChange = settingsViewModel::setAiCloudEnabled,
                        onSaveGroqApiKey = settingsViewModel::saveGroqApiKey,
                        onTestGroqApiKey = settingsViewModel::testGroqApiKey,
                        onExportBackupJson = settingsViewModel::exportBackupJson,
                        onImportBackupJson = settingsViewModel::importBackupJson
                    )
                }
                composable<OrbitRoute.Inbox> {
                    val inboxViewModel: InboxViewModel = hiltViewModel()
                    InboxScreen(
                        viewModel = inboxViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            val showWorkoutMini = currentTab != OrbitRoute.Workouts && liveWorkoutState.isActive
            val showPausedFocusMini = currentTab != OrbitRoute.Focus && focusUiState.isPaused
            if (showWorkoutMini || showPausedFocusMini) {
                val colors = LocalOrbitColors.current
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showWorkoutMini) {
                        val m = liveWorkoutState.elapsedSeconds / 60
                        val s = liveWorkoutState.elapsedSeconds % 60
                        GlassCard(
                            onClick = {
                                navController.navigate(OrbitRoute.Workouts) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${liveWorkoutState.type.label} • %02d:%02d".format(m, s),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }
                                IconButton(onClick = workoutsViewModel::toggleLivePause, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = if (liveWorkoutState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        contentDescription = "Pause or resume workout",
                                        tint = colors.accentText
                                    )
                                }
                            }
                        }
                    }
                    if (showPausedFocusMini) {
                        val m = focusUiState.remainingSeconds / 60
                        val s = focusUiState.remainingSeconds % 60
                        GlassCard(
                            onClick = {
                                navController.navigate(OrbitRoute.Focus) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${focusUiState.selectedLabel} • Paused (%02d:%02d)".format(m, s),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }
                                IconButton(onClick = focusViewModel::togglePlayPause, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Resume focus",
                                        tint = colors.accentText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!(currentTab == OrbitRoute.Focus && focusUiState.isRunning)) {
                FloatingPillNav(
                    items = navItems,
                    currentRoute = currentTab,
                    onSelect = { target ->
                        navController.navigate(target) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onAddClick = { showQuickAdd = true },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (showQuickAdd) {
        QuickAddReminderSheet(
            onDismiss = { showQuickAdd = false },
            onParseNaturalLanguage = todayViewModel::parseQuickAdd,
            onCreateHabit = todayViewModel::createHabit,
            onCreateTask = todayViewModel::createTask,
            onCreateReminder = todayViewModel::createReminder
        )
    }

    if (showReliabilityCheck) {
        ReliabilityCheckSheet(
            onDismiss = { showReliabilityCheck = false },
            onStatusUpdated = {}
        )
    }

    if (showDailyBrief) {
        DailyBriefSheet(
            snapshot = dailyBrief,
            settings = settings,
            weatherState = weatherState,
            newsState = newsState,
            aiLoading = aiLoading,
            aiResponse = aiResponse,
            onRefreshFeeds = { todayViewModel.refreshBriefFeeds(forceRefresh = false) },
            onWeatherEnabledChange = todayViewModel::setBriefWeatherEnabled,
            onNewsEnabledChange = todayViewModel::setBriefNewsEnabled,
            onNewsCountChange = todayViewModel::setBriefNewsCount,
            onToggleNewsTopic = todayViewModel::toggleBriefNewsTopic,
            onToggleNewsRegion = todayViewModel::toggleBriefNewsRegion,
            onGenerateAiBrief = { todayViewModel.askOrbit("Summarize my daily brief and priorities concisely.") },
            onCatchMeUp = todayViewModel::catchMeUpUnread,
            onOpenSpecialBrief = {
                showDailyBrief = false
                todayViewModel.loadSpecialBrief()
                showSpecialBrief = true
            },
            onGiveBriefFeedback = todayViewModel::giveBriefFeedback,
            onMuteNoisyApp = todayViewModel::muteNoisyApp,
            onMarkAppGroupRead = todayViewModel::markAppGroupRead,
            onCompleteTopTask = todayViewModel::completeTopPriorityTask,
            onPeriodChange = todayViewModel::setBriefPeriodHours,
            onOpenInbox = { navController.navigate(OrbitRoute.Inbox) },
            onDismiss = { showDailyBrief = false }
        )
    }

    if (showSpecialBrief) {
        SpecialBriefSheet(
            state = specialBriefState,
            onMarkAllSeen = todayViewModel::markSpecialBriefSeen,
            onOpenInbox = { navController.navigate(OrbitRoute.Inbox) },
            onDismiss = { showSpecialBrief = false }
        )
    }

    if (showAssistant) {
        AskOrbitSheet(
            isCloudConfigured = settings.aiCloudEnabled && settings.hasGroqApiKey,
            isLoading = aiLoading,
            response = aiResponse,
            onAsk = todayViewModel::askOrbit,
            onDismiss = { showAssistant = false }
        )
    }

    if (showCalendar) {
        CalendarMonthSheet(
            selectedDate = selectedDate,
            activeDates = activeDates,
            onSelectDate = todayViewModel::selectDate,
            onDismiss = { showCalendar = false }
        )
    }
}
