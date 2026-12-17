package ca.yashjani.ember.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import ca.yashjani.ember.MainActivity
import ca.yashjani.ember.core.designsystem.component.CelebrationOverlay
import ca.yashjani.ember.core.security.LockScreen
import ca.yashjani.ember.feature.designsystem.DesignSystemScreen
import ca.yashjani.ember.feature.goals.GoalsScreen
import ca.yashjani.ember.feature.history.HistoryScreen
import ca.yashjani.ember.feature.home.HomeScreen
import ca.yashjani.ember.feature.logs.LogsScreen
import ca.yashjani.ember.feature.onboarding.LocalTourTargets
import ca.yashjani.ember.feature.onboarding.OnboardingScreen
import ca.yashjani.ember.feature.onboarding.TourOverlay
import ca.yashjani.ember.feature.onboarding.TourTargets
import ca.yashjani.ember.feature.onboarding.tourTarget
import ca.yashjani.ember.feature.profile.BadgesScreen
import ca.yashjani.ember.feature.profile.ProfileScreen
import ca.yashjani.ember.feature.recap.RecapScreen
import ca.yashjani.ember.feature.schedules.SchedulesScreen
import ca.yashjani.ember.feature.settings.PrivacyScreen
import ca.yashjani.ember.feature.settings.SettingsScreen
import ca.yashjani.ember.feature.settings.SourcesScreen
import ca.yashjani.ember.feature.stages.StagesScreen
import ca.yashjani.ember.work.Notifications

@Composable
fun EmberApp(
    openRequest: String? = null,
    onOpenRequestHandled: () -> Unit = {},
    onRequestUnlock: (onSuccess: () -> Unit) -> Unit = { it() },
    navController: NavHostController = rememberNavController(),
    appViewModel: AppViewModel = hiltViewModel()
) {
    val settings by appViewModel.settingsState.collectAsStateWithLifecycle()
    val locked by appViewModel.locked.collectAsStateWithLifecycle()
    val s = settings ?: return
    if (!s.onboardingDone) {
        OnboardingScreen()
        return
    }
    if (s.appLockEnabled && locked) {
        LockScreen(onUnlock = { onRequestUnlock { appViewModel.unlocked() } })
        return
    }
    val tourTargets = remember { TourTargets() }
    LaunchedEffect(openRequest) {
        when (openRequest) {
            Notifications.OPEN_RECAP -> navController.navigate(RecapRoute)
            MainActivity.OPEN_PRIVACY -> navController.navigate(PrivacyRoute)
        }
        if (openRequest != null) onOpenRequestHandled()
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val pendingBadge by appViewModel.pendingBadge.collectAsStateWithLifecycle()
    val back: () -> Unit = { navController.popBackStack() }

    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                bottomBar = {
                    val isTopLevel =
                        TopLevelDestination.entries.any { dest ->
                            currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
                        }
                    if (isTopLevel) {
                        NavigationBar {
                            TopLevelDestination.entries.forEach { destination ->
                                val selected = currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navController.navigateToTopLevel(destination) },
                                    icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                                    label = { Text(stringResource(destination.labelRes)) },
                                    modifier = Modifier.testTag(destination.testTag).tourTarget(destination.testTag)
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.padding(padding)
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            onOpenStages = { navController.navigate(StagesRoute(it)) },
                            onOpenSchedules = { navController.navigate(SchedulesRoute) }
                        )
                    }
                    composable<HistoryRoute> { HistoryScreen() }
                    composable<LogsRoute> { LogsScreen() }
                    composable<ProfileRoute> {
                        ProfileScreen(
                            onOpenBadges = { navController.navigate(BadgesRoute) },
                            onOpenGoals = { navController.navigate(GoalsRoute) },
                            onOpenSchedule = { navController.navigate(SchedulesRoute) },
                            onOpenStages = { navController.navigate(StagesRoute()) },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }
                    composable<StagesRoute> { entry -> StagesScreen(initialStage = entry.toRoute<StagesRoute>().stage, onBack = back) }
                    composable<SchedulesRoute> { SchedulesScreen(onBack = back) }
                    composable<BadgesRoute> { BadgesScreen(onBack = back) }
                    composable<GoalsRoute> { GoalsScreen(onBack = back) }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = back,
                            onOpenSchedule = { navController.navigate(SchedulesRoute) },
                            onOpenPrivacy = { navController.navigate(PrivacyRoute) },
                            onOpenSources = { navController.navigate(SourcesRoute) },
                            onOpenDesignSystem = { navController.navigate(DesignSystemRoute) },
                            onWiped = { navController.navigateToTopLevel(TopLevelDestination.HOME) }
                        )
                    }
                    composable<PrivacyRoute> { PrivacyScreen(onBack = back) }
                    composable<SourcesRoute> { SourcesScreen(onBack = back) }
                    composable<RecapRoute> { RecapScreen(onBack = back) }
                    composable<DesignSystemRoute> { DesignSystemScreen(onBack = back) }
                }
            }

            pendingBadge?.let { badge ->
                CelebrationOverlay(
                    symbol = badge.symbol,
                    title = "Badge unlocked: ${badge.title}",
                    message = badge.description,
                    onDismiss = { appViewModel.dismissBadge(badge.id) }
                )
            }
            val onHome = currentDestination?.hierarchy?.any { it.hasRoute(HomeRoute::class) } == true
            if (!s.tourDone && onHome && pendingBadge == null) {
                TourOverlay(onFinish = { appViewModel.finishTour() })
            }
        }
    }
}

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
