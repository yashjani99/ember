package ca.yashjani.ember.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import ca.yashjani.ember.feature.designsystem.DesignSystemScreen
import ca.yashjani.ember.feature.history.HistoryScreen
import ca.yashjani.ember.feature.home.HomeScreen
import ca.yashjani.ember.feature.logs.LogsScreen
import ca.yashjani.ember.feature.profile.ProfileScreen
import ca.yashjani.ember.feature.schedules.SchedulesScreen
import ca.yashjani.ember.feature.stages.StagesScreen

@Composable
fun EmberApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            val isTopLevel = TopLevelDestination.entries.any { dest ->
                currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
            }
            if (isTopLevel) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected =
                            currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTopLevel(destination) },
                            icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                            label = { Text(stringResource(destination.labelRes)) },
                            modifier = Modifier.testTag(destination.testTag)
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
            composable<StagesRoute> { entry ->
                StagesScreen(initialStage = entry.toRoute<StagesRoute>().stage, onBack = navController::popBackStack)
            }
            composable<SchedulesRoute> { SchedulesScreen(onBack = navController::popBackStack) }
            composable<HistoryRoute> { HistoryScreen() }
            composable<LogsRoute> { LogsScreen() }
            composable<ProfileRoute> {
                ProfileScreen(onOpenDesignSystem = { navController.navigate(DesignSystemRoute) })
            }
            composable<DesignSystemRoute> { DesignSystemScreen(onBack = navController::popBackStack) }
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
