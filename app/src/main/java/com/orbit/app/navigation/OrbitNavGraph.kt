package com.orbit.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.orbit.app.core.datastore.AppearanceSettings
import com.orbit.app.core.designsystem.components.FloatingPillNav
import com.orbit.app.core.designsystem.components.GlassChip
import com.orbit.app.core.designsystem.components.OrbitBackdrop
import com.orbit.app.core.designsystem.components.OrbitNavItem
import com.orbit.app.core.designsystem.theme.LocalHazeState
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import com.orbit.app.feature.activity.ActivityScreen
import com.orbit.app.feature.focus.FocusScreen
import com.orbit.app.feature.settings.SettingsScreen
import com.orbit.app.feature.settings.SettingsViewModel
import com.orbit.app.feature.today.TodayScreen
import dev.chrisbanes.haze.hazeSource
import kotlinx.serialization.Serializable

sealed interface OrbitRoute {
    @Serializable data object Today : OrbitRoute
    @Serializable data object Focus : OrbitRoute
    @Serializable data object Activity : OrbitRoute
    @Serializable data object Settings : OrbitRoute
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitRootScaffold(
    settings: AppearanceSettings,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val hazeState = LocalHazeState.current
    val colors = LocalOrbitColors.current

    var showQuickAdd by remember { mutableStateOf(false) }

    val navItems = remember {
        listOf<OrbitNavItem<OrbitRoute>>(
            OrbitNavItem(OrbitRoute.Today, "Today", Icons.Rounded.Home),
            OrbitNavItem(OrbitRoute.Focus, "Focus", Icons.Rounded.Timer),
            OrbitNavItem(OrbitRoute.Activity, "Activity", Icons.Rounded.BarChart),
            OrbitNavItem(OrbitRoute.Settings, "Settings", Icons.Rounded.Settings)
        )
    }

    val currentTab: OrbitRoute = when {
        currentDestination?.hasRoute<OrbitRoute.Focus>() == true -> OrbitRoute.Focus
        currentDestination?.hasRoute<OrbitRoute.Activity>() == true -> OrbitRoute.Activity
        currentDestination?.hasRoute<OrbitRoute.Settings>() == true -> OrbitRoute.Settings
        else -> OrbitRoute.Today
    }

    OrbitBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = OrbitRoute.Today,
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
            ) {
                composable<OrbitRoute.Today> { TodayScreen() }
                composable<OrbitRoute.Focus> { FocusScreen() }
                composable<OrbitRoute.Activity> { ActivityScreen() }
                composable<OrbitRoute.Settings> {
                    SettingsScreen(
                        settings = settings,
                        onThemeModeChange = settingsViewModel::setThemeMode,
                        onAccentSelect = settingsViewModel::setAccentPreset,
                        onDynamicColorChange = settingsViewModel::setUseDynamicColor,
                        onGlassTierChange = settingsViewModel::setGlassTierPreference,
                        onReduceTransparencyChange = settingsViewModel::setReduceTransparency
                    )
                }
            }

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

    if (showQuickAdd) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAdd = false },
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "New Entry",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Habit", "Task", "Reminder", "Focus").forEachIndexed { idx, label ->
                        GlassChip(selected = idx == 0, onClick = { showQuickAdd = false }) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx == 0) colors.accentText else colors.textPrimary
                            )
                        }
                    }
                }
                Text(
                    text = "Creation flows will be wired in Phases 2 & 5.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }
    }
}
