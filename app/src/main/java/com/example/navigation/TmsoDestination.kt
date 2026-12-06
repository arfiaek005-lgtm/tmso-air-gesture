package com.example.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Radar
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

    data object AirMouse : TmsoDestination(
        route = ROUTE_AIR_MOUSE,
        labelResId = R.string.nav_air_mouse,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_air_mouse"
    )

    data object GestureStudio : TmsoDestination(
        route = ROUTE_GESTURE_STUDIO,
        labelResId = R.string.nav_gestures,
        selectedIcon = Icons.Filled.Gesture,
        unselectedIcon = Icons.Outlined.Gesture,
        testTag = "nav_gesture_studio"
    )

    data object Settings : TmsoDestination(
        route = ROUTE_SETTINGS,
        labelResId = R.string.nav_settings,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_settings"
    )

    companion object {
        const val ROUTE_HOME = "home_dashboard"
        const val ROUTE_AIR_MOUSE = "air_mouse"
        const val ROUTE_GESTURE_STUDIO = "gesture_studio"
        const val ROUTE_SETTINGS = "settings"

        val bottomNavDestinations = listOf(Home, AirMouse, GestureStudio, Settings)
    }
}
