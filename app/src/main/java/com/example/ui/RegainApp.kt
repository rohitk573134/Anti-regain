package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.screens.AppPickerScreen
import com.example.ui.screens.BlockScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ScheduleEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.YouTubeStudyModeScreen
import kotlinx.serialization.Serializable

@Serializable object RouteHome
@Serializable object RouteFocus
@Serializable object RouteBlock
@Serializable object RouteInsights
@Serializable object RouteSettings
@Serializable data class RouteAppPicker(val initialPackage: String? = null)
@Serializable object RouteYouTubeStudyMode
@Serializable data class RouteScheduleEditor(val scheduleId: Long = -1L)

private data class RegainNavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val REGAIN_TABS = listOf(
    RegainNavTab(RouteHome, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    RegainNavTab(RouteFocus, "Focus", Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_focus"),
    RegainNavTab(RouteBlock, "Block", Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_block"),
    RegainNavTab(RouteInsights, "Insights", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_insights")
)

@Composable
fun RegainApp(viewModel: RegainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!state.prefs.onboardingCompleted) {
        OnboardingScreen(
            permissions = state.permissions,
            onRefreshPermissions = { viewModel.refreshSystemState() },
            onContinue = { viewModel.completeOnboarding() }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isTopLevelTab = currentDest?.let { dest ->
        dest.hasRoute<RouteHome>() ||
            dest.hasRoute<RouteFocus>() ||
            dest.hasRoute<RouteBlock>() ||
            dest.hasRoute<RouteInsights>()
    } ?: true

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && isTopLevelTab) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        REGAIN_TABS.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevelTab) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        REGAIN_TABS.forEach { tab ->
                            val selected = currentDest?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteHome,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<RouteHome> {
                        HomeScreen(
                            state = state,
                            getAppIcon = viewModel::getAppIcon,
                            onOpenSettings = { navController.navigate(RouteSettings) },
                            onNavigateToFocus = { navigateToTab(RouteFocus) },
                            onNavigateToBlock = { navigateToTab(RouteBlock) },
                            onNavigateToInsights = { navigateToTab(RouteInsights) }
                        )
                    }
                    composable<RouteFocus> {
                        FocusScreen(
                            state = state,
                            onStartTimer = viewModel::startTimer,
                            onPauseTimer = viewModel::pauseTimer,
                            onResumeTimer = viewModel::resumeTimer,
                            onStopTimer = viewModel::stopTimer,
                            onChangeSoundscape = viewModel::changeSoundscape,
                            onRefreshPermissions = viewModel::refreshSystemState
                        )
                    }
                    composable<RouteBlock> {
                        BlockScreen(
                            state = state,
                            getAppIcon = viewModel::getAppIcon,
                            onToggleYoutubeShorts = viewModel::setBlockYoutubeShorts,
                            onToggleInstagramReels = viewModel::setBlockInstagramReels,
                            onToggleSnapchatSpotlight = viewModel::setBlockSnapchatSpotlight,
                            onToggleFacebookReels = viewModel::setBlockFacebookReels,
                            onOpenYoutubeStudyMode = { navController.navigate(RouteYouTubeStudyMode) },
                            onOpenAppPicker = { navController.navigate(RouteAppPicker(null)) },
                            onEditAppLimit = { limit ->
                                navController.navigate(RouteAppPicker(limit.packageName))
                            },
                            onDeleteAppLimit = viewModel::deleteAppLimit,
                            onAddSchedule = { navController.navigate(RouteScheduleEditor(-1L)) },
                            onEditSchedule = { id -> navController.navigate(RouteScheduleEditor(id)) },
                            onToggleSchedule = viewModel::toggleSchedule,
                            onDeleteSchedule = viewModel::deleteSchedule
                        )
                    }
                    composable<RouteInsights> {
                        InsightsScreen(
                            state = state,
                            getAppIcon = viewModel::getAppIcon,
                            onQuickLimitApp = { app ->
                                navController.navigate(RouteAppPicker(app.packageName))
                            }
                        )
                    }
                    composable<RouteSettings> {
                        SettingsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onRefreshPermissions = viewModel::refreshSystemState,
                            onDailyGoalChange = viewModel::setDailyGoalMinutes,
                            onMindfulPauseSecondsChange = viewModel::setMindfulPauseSeconds,
                            onMindfulReflectionChange = viewModel::setMindfulReflectionText,
                            onStrictModeLockChange = viewModel::setStrictModeLockEnabled,
                            onResetData = viewModel::resetAllLocalData
                        )
                    }
                    composable<RouteAppPicker> { entry ->
                        val args = entry.toRoute<RouteAppPicker>()
                        AppPickerScreen(
                            state = state,
                            initialPackage = args.initialPackage,
                            getAppIcon = viewModel::getAppIcon,
                            onSaveAppLimit = viewModel::saveAppLimit,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<RouteYouTubeStudyMode> {
                        YouTubeStudyModeScreen(
                            state = state,
                            onToggleStudyMode = viewModel::setYoutubeStudyMode,
                            onAddChannel = viewModel::addStudyChannel,
                            onRemoveChannel = viewModel::removeStudyChannel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<RouteScheduleEditor> { entry ->
                        val args = entry.toRoute<RouteScheduleEditor>()
                        ScheduleEditorScreen(
                            state = state,
                            scheduleId = args.scheduleId,
                            getAppIcon = viewModel::getAppIcon,
                            onSaveSchedule = viewModel::saveSchedule,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
