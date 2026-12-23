package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.FloatingNavItem
import com.example.ui.components.FloatingPillNav
import com.example.ui.screens.history.HistoryScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.settings.DebugScreen
import com.example.ui.screens.settings.PrivacyPolicyScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.today.TodayScreen
import com.example.util.PermissionUtils

object EyeDRoutes {
    const val TODAY = "today"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val DEBUG = "debug"
}

private val floatingNavItems = listOf(
    FloatingNavItem(
        route = EyeDRoutes.TODAY,
        label = "Today",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_today"
    ),
    FloatingNavItem(
        route = EyeDRoutes.HISTORY,
        label = "History",
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_history"
    ),
    FloatingNavItem(
        route = EyeDRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun EyeDAppShell(viewModel: MainViewModel) {
    val prefsLoaded by viewModel.prefsLoaded.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val todaySummary by viewModel.todaySummary.collectAsStateWithLifecycle()
    val streakSummary by viewModel.streakSummary.collectAsStateWithLifecycle()
    val averageDailyMillis by viewModel.averageDailyMillis.collectAsStateWithLifecycle()
    val historyState by viewModel.historyUiState.collectAsStateWithLifecycle()
    val liveState by viewModel.liveTrackingState.collectAsStateWithLifecycle()
    val debugSnapshot by viewModel.debugSnapshot.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    if (!prefsLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            permissionStatus = permissionStatus,
            consentAccepted = preferences.accessibilityConsentAccepted,
            onConsentChange = viewModel::setAccessibilityConsent,
            onRefreshPermissions = viewModel::refreshPermissions,
            onFinish = {
                viewModel.refreshPermissions()
                viewModel.completeOnboarding()
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: EyeDRoutes.TODAY
    val showChrome = currentRoute in setOf(EyeDRoutes.TODAY, EyeDRoutes.HISTORY, EyeDRoutes.SETTINGS)

    val navigateTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(EyeDRoutes.TODAY) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (showChrome && !useRail) 84.dp else 12.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    if (showChrome && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            floatingNavItems.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = EyeDRoutes.TODAY,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(EyeDRoutes.TODAY) {
                            TodayScreen(
                                summary = todaySummary,
                                streakSummary = streakSummary,
                                dailyLimitMinutes = preferences.dailyLimitMinutes,
                                averageDailyMillis = averageDailyMillis,
                                isTrackingActive = permissionStatus.accessibilityEnabled || liveState.isServiceConnected,
                                isAccessibilityEnabled = permissionStatus.accessibilityEnabled,
                                wasTrackingPreviouslyEnabled = preferences.wasTrackingPreviouslyEnabled,
                                trackReelsEnabled = preferences.trackReelsEnabled,
                                trackShortsEnabled = preferences.trackShortsEnabled,
                                nudgesSnoozedUntilMs = preferences.nudgesSnoozedUntilMs,
                                nudgesMutedToday = preferences.nudgesMutedDate == com.example.data.repository.SessionRepository.todayDateKey(),
                                onResumeNudges = viewModel::resumeNudges,
                                onOpenFixPermissions = {
                                    if (!permissionStatus.accessibilityEnabled) {
                                        if (!preferences.accessibilityConsentAccepted) {
                                            viewModel.reopenOnboarding()
                                        } else {
                                            PermissionUtils.openAccessibilitySettings(context)
                                        }
                                    } else {
                                        navigateTab(EyeDRoutes.SETTINGS)
                                    }
                                },
                                onOpenHistory = {
                                    viewModel.selectHistoryAppFilter(null)
                                    navigateTab(EyeDRoutes.HISTORY)
                                },
                                onOpenHistoryFiltered = { appFilter ->
                                    viewModel.selectHistoryAppFilter(appFilter)
                                    navigateTab(EyeDRoutes.HISTORY)
                                }
                            )
                        }
                        composable(EyeDRoutes.HISTORY) {
                            HistoryScreen(
                                uiState = historyState,
                                canShiftForward = viewModel.canShiftHistoryForward(),
                                onSelectRange = viewModel::selectHistoryRange,
                                onSelectAppFilter = viewModel::selectHistoryAppFilter,
                                onShiftPeriod = viewModel::shiftHistoryPeriod,
                                onBarClick = viewModel::toggleHistoryBarSelection
                            )
                        }
                        composable(EyeDRoutes.SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                permissionStatus = permissionStatus,
                                onDailyLimitChange = viewModel::setDailyLimitMinutes,
                                onContinuousReminderEnabledChange = viewModel::setContinuousReminderEnabled,
                                onContinuousReminderMinutesChange = viewModel::setContinuousReminderMinutes,
                                onEscalatingNudgesEnabledChange = viewModel::setEscalatingNudgesEnabled,
                                onTrackReelsEnabledChange = viewModel::setTrackReelsEnabled,
                                onTrackShortsEnabledChange = viewModel::setTrackShortsEnabled,
                                onSnoozeNudges = viewModel::snoozeNudges,
                                onMuteNudgesToday = viewModel::muteNudgesToday,
                                onResumeNudges = viewModel::resumeNudges,
                                onPauseForUpi = viewModel::pauseTrackingForUpi,
                                onThemeModeChange = viewModel::setThemeMode,
                                onExportCsv = viewModel::exportCsvToUri,
                                onDeleteAllData = viewModel::deleteAllData,
                                onOpenPrivacyPolicy = { navController.navigate(EyeDRoutes.PRIVACY) },
                                onOpenDebugScreen = { navController.navigate(EyeDRoutes.DEBUG) },
                                onOpenOnboarding = viewModel::reopenOnboarding,
                                onRefreshPermissions = viewModel::refreshPermissions
                            )
                        }
                        composable(EyeDRoutes.PRIVACY) {
                            Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                            }
                        }
                        composable(EyeDRoutes.DEBUG) {
                            Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                                DebugScreen(
                                    snapshot = debugSnapshot,
                                    onClear = viewModel::clearDebugSnapshot,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }

                // Floating frosted pill dock anchored over scrollable content
                if (showChrome && !useRail) {
                    FloatingPillNav(
                        items = floatingNavItems,
                        currentRoute = currentRoute,
                        onSelect = navigateTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
