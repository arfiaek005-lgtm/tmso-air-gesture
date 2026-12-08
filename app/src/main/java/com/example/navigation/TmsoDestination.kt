package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

sealed class TmsoDestination(
    val route: String,
    val labelResId: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    data object Home : TmsoDestination(
        route = ROUTE_HOME,
        labelResId = R.string.nav_home,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_home"
    )

    data object Gestures : TmsoDestination(
        route = ROUTE_GESTURES,
        labelResId = R.string.nav_gestures,
        selectedIcon = Icons.Filled.Gesture,
        unselectedIcon = Icons.Outlined.Gesture,
        testTag = "nav_gestures"
    )

    data object GestureLab : TmsoDestination(
        route = ROUTE_GESTURE_LAB,
        labelResId = R.string.nav_gesture_lab,
        selectedIcon = Icons.Filled.Science,
        unselectedIcon = Icons.Outlined.Science,
        testTag = "nav_gesture_lab"
    )

    data object Tools : TmsoDestination(
        route = ROUTE_TOOLS,
        labelResId = R.string.nav_tools,
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
        testTag = "nav_tools"
    )

    data object Settings : TmsoDestination(
        route = ROUTE_SETTINGS,
        labelResId = R.string.nav_settings,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_settings"
    )

    // Sub-destinations
    data object HandGestures : TmsoDestination(
        route = ROUTE_HAND_GESTURES,
        labelResId = R.string.nav_hand_gestures,
        selectedIcon = Icons.Filled.Gesture,
        unselectedIcon = Icons.Outlined.Gesture,
        testTag = "nav_hand_gestures"
    )

    data object FaceGestures : TmsoDestination(
        route = ROUTE_FACE_GESTURES,
        labelResId = R.string.nav_face_gestures,
        selectedIcon = Icons.Filled.Face,
        unselectedIcon = Icons.Outlined.Face,
        testTag = "nav_face_gestures"
    )

    data object SystemActions : TmsoDestination(
        route = ROUTE_SYSTEM_ACTIONS,
        labelResId = R.string.nav_system_actions,
        selectedIcon = Icons.Filled.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_system_actions"
    )

    data object CursorStudio : TmsoDestination(
        route = ROUTE_CURSOR_STUDIO,
        labelResId = R.string.nav_cursor_studio,
        selectedIcon = Icons.Filled.Mouse,
        unselectedIcon = Icons.Outlined.Mouse,
        testTag = "nav_cursor_studio"
    )

    data object CursorEffects : TmsoDestination(
        route = ROUTE_CURSOR_EFFECTS,
        labelResId = R.string.nav_cursor_effects,
        selectedIcon = Icons.Filled.AutoFixHigh,
        unselectedIcon = Icons.Outlined.AutoFixHigh,
        testTag = "nav_cursor_effects"
    )

    data object PermissionsDiagnostics : TmsoDestination(
        route = ROUTE_PERMISSIONS_DIAGNOSTICS,
        labelResId = R.string.nav_permissions_diagnostics,
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security,
        testTag = "nav_permissions_diagnostics"
    )

    companion object {
        const val ROUTE_HOME = "home_dashboard"
        const val ROUTE_GESTURES = "gestures_hub"
        const val ROUTE_GESTURE_LAB = "gesture_lab"
        const val ROUTE_TOOLS = "tools_hub"
        const val ROUTE_HAND_GESTURES = "hand_gestures"
        const val ROUTE_FACE_GESTURES = "face_gestures"
        const val ROUTE_SYSTEM_ACTIONS = "system_actions"
        const val ROUTE_CURSOR_STUDIO = "cursor_studio"
        const val ROUTE_CURSOR_EFFECTS = "cursor_effects"
        const val ROUTE_PERMISSIONS_DIAGNOSTICS = "permissions_diagnostics"
        const val ROUTE_SETTINGS = "settings"

        val bottomNavDestinations = listOf(
            Home,
            Gestures,
            GestureLab,
            Tools
        )
    }
}
