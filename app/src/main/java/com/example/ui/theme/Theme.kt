package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val SamuraiLightColorScheme = lightColorScheme(
    primary = SamuraiRed,
    onPrimary = IvoryBackground,
    primaryContainer = SamuraiRedLightTint,
    onPrimaryContainer = SamuraiRed,
    secondary = InkBlack,
    onSecondary = IvoryBackground,
    secondaryContainer = StoneSurface,
    onSecondaryContainer = InkBlack,
    tertiary = JadeSuccess,
    onTertiary = IvoryBackground,
    background = IvoryBackground,
    onBackground = InkBlack,
    surface = IvoryBackground,
    onSurface = InkBlack,
    surfaceVariant = StoneSurface,
    onSurfaceVariant = NeutralGray,
    surfaceContainerLowest = IvoryElevated,
    surfaceContainerLow = IvoryElevated,
    surfaceContainer = StoneSurface,
    surfaceContainerHigh = StoneSurfacePressed,
    outline = LightHairline,
    outlineVariant = LightHairline,
    error = SamuraiRed,
    onError = IvoryBackground
)

private val SamuraiDarkColorScheme = darkColorScheme(
    primary = SamuraiRed,
    onPrimary = WarmWhite,
    primaryContainer = SamuraiRedDarkTint,
    onPrimaryContainer = SamuraiRedDarkHighlight,
    secondary = WarmWhite,
    onSecondary = CharcoalBackground,
    secondaryContainer = CharcoalSurface,
    onSecondaryContainer = WarmWhite,
    tertiary = JadeSuccess,
    onTertiary = WarmWhite,
    background = CharcoalBackground,
    onBackground = WarmWhite,
    surface = CharcoalBackground,
    onSurface = WarmWhite,
    surfaceVariant = CharcoalSurface,
    onSurfaceVariant = MutedStone,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = CharcoalElevated,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalSurfaceHigh,
    outline = DarkHairline,
    outlineVariant = DarkHairline,
    error = SamuraiRedDarkHighlight,
    onError = CharcoalBackground
)

@Composable
fun TMSOTheme(
    darkTheme: Boolean = false,
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) SamuraiDarkColorScheme else SamuraiLightColorScheme,
        typography = buildTmsoTypography(isArabic = isArabic),
        content = content
    )
}
