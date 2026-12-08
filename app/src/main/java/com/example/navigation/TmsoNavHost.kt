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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AirScrollConfig
import com.example.data.AppGestureRule
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraTrackingState
import com.example.data.CursorStyle
import com.example.data.GestureAction
import com.example.data.HandTrackingFrame
import com.example.data.SmartLikeConfig
import com.example.data.SmartPinchConfig
import com.example.data.SystemGesturesConfig
import com.example.data.TmsoUiState
import com.example.ui.screens.CursorEffectsScreen
import com.example.ui.screens.CursorStudioScreen
import com.example.ui.screens.FaceGestureLabScreen
import com.example.ui.screens.FaceGesturesScreen
import com.example.ui.screens.GestureStudioScreen
import com.example.ui.screens.GesturesHubScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PermissionsDiagnosticsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SystemActionsScreen
import com.example.ui.screens.ToolsHubScreen

@Composable
fun TmsoAppScaffold(
    uiState: TmsoUiState,
    onSystemStartStopClick: () -> Unit,
    onDiagnosticPreviewToggle: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onOpenAccessibilitySettingsClick: () -> Unit,
    onDismissCameraRationale: () -> Unit,
    onDismissAccessibilityPrompt: () -> Unit,
    onCameraTrackingStateChanged: (CameraTrackingState) -> Unit,
    onHandFrameProcessed: (HandTrackingFrame) -> Unit,
    onToggleLandmarkOverlay: (Boolean) -> Unit,
    onResetCursorClick: () -> Unit,
    onToggleGestureTestBench: () -> Unit,
    onGestureTestFrameProcessed: (HandTrackingFrame) -> Unit,
    onUpdateDraftPinchConfig: ((SmartPinchConfig) -> SmartPinchConfig) -> Unit,
    onUpdateDraftScrollConfig: ((AirScrollConfig) -> AirScrollConfig) -> Unit,
    onUpdateDraftLikeConfig: ((SmartLikeConfig) -> SmartLikeConfig) -> Unit,
    onUpdateDraftOtherAppAction: (GestureAction) -> Unit,
    onUpdateDraftAppRule: (String, (AppGestureRule) -> AppGestureRule) -> Unit,
    onAddCustomAppRule: (String, String, GestureAction) -> Unit,
    onSaveGestureConfig: () -> Unit,
    onRevertGestureConfig: () -> Unit,
    onResetGestureDefaults: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onCursorDiameterChange: (Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSmoothingChange: (Int) -> Unit,
    onCursorStyleSelected: (CursorStyle) -> Unit,
    onVisualEffectToggle: (Boolean) -> Unit,
    onFavoriteAppSelected: (String) -> Unit,
    navController: NavHostController = rememberNavController(),
    onUpdateDraftSystemGesturesConfig: ((SystemGesturesConfig) -> SystemGesturesConfig) -> Unit = {}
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
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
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
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(destination.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
                            onSystemStartStopClick = onSystemStartStopClick,
                            onOpenHandGesturesClick = { navigateTo(TmsoDestination.ROUTE_GESTURES) },
                            onOpenFaceGesturesClick = { navigateTo(TmsoDestination.ROUTE_GESTURES) },
                            onOpenGestureLabClick = { navigateTo(TmsoDestination.ROUTE_GESTURE_LAB) },
                            onOpenSystemActionsClick = { navigateTo(TmsoDestination.ROUTE_TOOLS) },
                            onOpenCursorStudioClick = { navigateTo(TmsoDestination.ROUTE_TOOLS) },
                            onOpenCursorEffectsClick = { navigateTo(TmsoDestination.ROUTE_TOOLS) },
                            onOpenDiagnosticsClick = { navigateTo(TmsoDestination.ROUTE_TOOLS) },
                            onOpenSettingsClick = { navigateTo(TmsoDestination.ROUTE_SETTINGS) },
                            onOpenAppSettingsClick = onOpenAppSettingsClick,
                            onOpenAccessibilitySettingsClick = onOpenAccessibilitySettingsClick,
                            onDismissCameraRationale = onDismissCameraRationale,
                            onDismissAccessibilityPrompt = onDismissAccessibilityPrompt
                        )
                    }
                    composable(TmsoDestination.ROUTE_GESTURES) {
                        GesturesHubScreen(
                            uiState = uiState,
                            onToggleTestBench = onToggleGestureTestBench,
                            onTestFrameProcessed = onGestureTestFrameProcessed,
                            onUpdatePinchConfig = onUpdateDraftPinchConfig,
                            onUpdateScrollConfig = onUpdateDraftScrollConfig,
                            onUpdateLikeConfig = onUpdateDraftLikeConfig,
                            onUpdateOtherAppAction = onUpdateDraftOtherAppAction,
                            onUpdateAppRule = onUpdateDraftAppRule,
                            onAddCustomAppRule = onAddCustomAppRule,
                            onSaveChanges = onSaveGestureConfig,
                            onRevertChanges = onRevertGestureConfig,
                            onResetDefaults = onResetGestureDefaults,
                            onUpdateSystemGesturesConfig = onUpdateDraftSystemGesturesConfig
                        )
                    }
                    composable(TmsoDestination.ROUTE_TOOLS) {
                        ToolsHubScreen(
                            uiState = uiState,
                            onOpenSystemActions = { navigateTo(TmsoDestination.ROUTE_SYSTEM_ACTIONS) },
                            onOpenCursorStudio = { navigateTo(TmsoDestination.ROUTE_CURSOR_STUDIO) },
                            onOpenCursorEffects = { navigateTo(TmsoDestination.ROUTE_CURSOR_EFFECTS) },
                            onOpenDiagnostics = { navigateTo(TmsoDestination.ROUTE_PERMISSIONS_DIAGNOSTICS) },
                            onOpenAirMouse = { navigateTo(TmsoDestination.ROUTE_PERMISSIONS_DIAGNOSTICS) }
                        )
                    }
                    composable(TmsoDestination.ROUTE_HAND_GESTURES) {
                        GestureStudioScreen(
                            uiState = uiState,
                            onToggleTestBench = onToggleGestureTestBench,
                            onTestFrameProcessed = onGestureTestFrameProcessed,
                            onUpdatePinchConfig = onUpdateDraftPinchConfig,
                            onUpdateScrollConfig = onUpdateDraftScrollConfig,
                            onUpdateLikeConfig = onUpdateDraftLikeConfig,
                            onUpdateOtherAppAction = onUpdateDraftOtherAppAction,
                            onUpdateAppRule = onUpdateDraftAppRule,
                            onAddCustomAppRule = onAddCustomAppRule,
                            onSaveChanges = onSaveGestureConfig,
                            onRevertChanges = onRevertGestureConfig,
                            onResetDefaults = onResetGestureDefaults,
                            onUpdateSystemGesturesConfig = onUpdateDraftSystemGesturesConfig
                        )
                    }
                    composable(TmsoDestination.ROUTE_FACE_GESTURES) {
                        FaceGesturesScreen(uiState = uiState)
                    }
                    composable(TmsoDestination.ROUTE_GESTURE_LAB) {
                        FaceGestureLabScreen(uiState = uiState)
                    }
                    composable(TmsoDestination.ROUTE_SYSTEM_ACTIONS) {
                        SystemActionsScreen(
                            uiState = uiState,
                            onFavoriteAppSelected = onFavoriteAppSelected
                        )
                    }
                    composable(TmsoDestination.ROUTE_CURSOR_STUDIO) {
                        CursorStudioScreen(
                            uiState = uiState,
                            onCursorStyleSelected = onCursorStyleSelected,
                            onCursorDiameterChange = onCursorDiameterChange
                        )
                    }
                    composable(TmsoDestination.ROUTE_CURSOR_EFFECTS) {
                        CursorEffectsScreen(
                            uiState = uiState,
                            onVisualEffectToggle = onVisualEffectToggle
                        )
                    }
                    composable(TmsoDestination.ROUTE_PERMISSIONS_DIAGNOSTICS) {
                        PermissionsDiagnosticsScreen(
                            uiState = uiState,
                            onOpenAppSettingsClick = onOpenAppSettingsClick,
                            onOpenAccessibilitySettingsClick = onOpenAccessibilitySettingsClick
                        )
                    }
                    composable(TmsoDestination.ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            onLanguageSelected = onLanguageSelected,
                            onThemeModeSelected = onThemeModeSelected,
                            onCursorDiameterChange = onCursorDiameterChange,
                            onSensitivityChange = onSensitivityChange,
                            onSmoothingChange = onSmoothingChange
                        )
                    }
                }
            }
        }
    }
}
