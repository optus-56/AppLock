package com.lockly.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lockly.app.ui.applist.AppListScreen
import com.lockly.app.ui.components.LocklyBackground
import com.lockly.app.ui.components.LocklyBottomBar
import com.lockly.app.ui.dashboard.DashboardScreen
import com.lockly.app.ui.navigation.Routes
import com.lockly.app.ui.settings.SettingsScreen
import androidx.compose.foundation.layout.navigationBarsPadding

@Composable
fun LocklyApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute == Routes.Dashboard || currentRoute == Routes.Apps

    LocklyBackground {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (showBottomBar) {
                    LocklyBottomBar(
                        currentRoute = currentRoute,
                        onNavigate = { route ->
                            navController.navigate(route) {
                                popUpTo(Routes.Dashboard) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.navigationBarsPadding(),
                    )
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.Dashboard,
                modifier = Modifier.padding(innerPadding),
                enterTransition = {
                    fadeIn(animationSpec = tween(durationMillis = 240))
                },
                exitTransition = {
                    fadeOut(animationSpec = tween(durationMillis = 160))
                },
                popEnterTransition = {
                    fadeIn(animationSpec = tween(durationMillis = 240))
                },
                popExitTransition = {
                    fadeOut(animationSpec = tween(durationMillis = 160))
                },
            ) {
                composable(Routes.Dashboard) {
                    DashboardScreen(
                        onManageApps = { navController.navigateToTab(Routes.Apps) },
                        onOpenSettings = { navController.navigate(Routes.Settings) },
                    )
                }
                composable(Routes.Apps) {
                    AppListScreen(
                        onOpenSettings = { navController.navigate(Routes.Settings) },
                    )
                }
                composable(Routes.Settings) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onManageApps = {
                            navController.navigate(Routes.Apps) {
                                popUpTo(Routes.Dashboard) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun androidx.navigation.NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.Dashboard) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
