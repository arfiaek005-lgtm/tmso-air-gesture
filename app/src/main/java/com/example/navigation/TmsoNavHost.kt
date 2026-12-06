package com.example.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.TmsoUiState
import com.example.ui.screens.AirMouseScreen
import com.example.ui.screens.GestureStudioScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextSecondary

@Composable
fun TmsoAppScaffold(
    uiState: TmsoUiState,
    cameraSessionDescription: String,
    accessibilityReason: String,
    onStartStopClick: () -> Unit,
    onDismissCameraRationale: () -> Unit,
    onCursorDiameterChange: (Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TmsoDestination.ROUTE_HOME

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 640.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp
                    ) {
                        TmsoDestination.bottomNavDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = stringResource(destination.labelResId)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelResId),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface
                    ) {
                        TmsoDestination.bottomNavDestinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = stringResource(destination.labelResId)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelResId),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TmsoDestination.ROUTE_HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(TmsoDestination.ROUTE_HOME) {
                        HomeDashboardScreen(
                            uiState = uiState,
                            accessibilityReason = accessibilityReason,
                            onStartStopClick = onStartStopClick,
                            onOpenAirMouseClick = { navigateTo(TmsoDestination.ROUTE_AIR_MOUSE) },
                            onOpenSettingsClick = { navigateTo(TmsoDestination.ROUTE_SETTINGS) },
                            onDismissCameraRationale = onDismissCameraRationale
                        )
                    }
                    composable(TmsoDestination.ROUTE_AIR_MOUSE) {
                        AirMouseScreen(
                            uiState = uiState,
                            cameraSessionDescription = cameraSessionDescription
                        )
                    }
                    composable(TmsoDestination.ROUTE_GESTURE_STUDIO) {
                        GestureStudioScreen(
                            gestures = uiState.plannedGestures
                        )
                    }
                    composable(TmsoDestination.ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onCursorDiameterChange = onCursorDiameterChange,
                            onSensitivityChange = onSensitivityChange
                        )
                    }
                }
            }
        }
    }
}
