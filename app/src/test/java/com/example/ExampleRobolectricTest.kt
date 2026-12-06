package com.example

import android.content.Context
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.AccessibilityStatus
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraPermissionStatus
import com.example.data.LocaleHelper
import com.example.data.SystemTrackingState
import com.example.data.TmsoUiState
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TMSOTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read english and arabic strings and RTL layout direction`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TMSO", baseContext.getString(R.string.app_name))

        val arabicContext = LocaleHelper.applyLanguageContext(baseContext, AppLanguage.ARABIC)
        assertEquals("المؤشّر الهوائي", arabicContext.getString(R.string.nav_air_mouse))
        assertEquals(View.LAYOUT_DIRECTION_RTL, arabicContext.resources.configuration.layoutDirection)

        val englishContext = LocaleHelper.applyLanguageContext(baseContext, AppLanguage.ENGLISH)
        assertEquals("Air Mouse", englishContext.getString(R.string.nav_air_mouse))
        assertEquals(View.LAYOUT_DIRECTION_LTR, englishContext.resources.configuration.layoutDirection)
    }

    @Test
    fun `settings screen renders arabic RTL and switches theme and language callbacks`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val arabicContext = LocaleHelper.applyLanguageContext(baseContext, AppLanguage.ARABIC)

        var selectedLang = AppLanguage.ARABIC
        var selectedTheme = AppThemeMode.LIGHT

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides arabicContext,
                LocalConfiguration provides arabicContext.resources.configuration,
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                TMSOTheme(darkTheme = false, isArabic = true) {
                    SettingsScreen(
                        uiState = TmsoUiState(
                            language = AppLanguage.ARABIC,
                            themeMode = AppThemeMode.LIGHT
                        ),
                        onLanguageSelected = { selectedLang = it },
                        onThemeModeSelected = { selectedTheme = it },
                        onCursorDiameterChange = {},
                        onSensitivityChange = {},
                        onSmoothingChange = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("الإعدادات").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lang_english_option").performClick()
        composeTestRule.onNodeWithTag("theme_dark_option").performClick()

        assertEquals(AppLanguage.ENGLISH, selectedLang)
        assertEquals(AppThemeMode.DARK, selectedTheme)
    }

    @Test
    fun `home dashboard shows accessibility required state and opens settings action`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val englishContext = LocaleHelper.applyLanguageContext(baseContext, AppLanguage.ENGLISH)
        var startClicked = false
        var accessibilitySettingsClicked = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides englishContext,
                LocalConfiguration provides englishContext.resources.configuration,
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) {
                TMSOTheme(darkTheme = false, isArabic = false) {
                    HomeDashboardScreen(
                        uiState = TmsoUiState(
                            cameraPermissionStatus = CameraPermissionStatus.GRANTED,
                            accessibilityStatus = AccessibilityStatus.DISABLED,
                            systemTrackingState = SystemTrackingState.Stopped
                        ),
                        onSystemStartStopClick = { startClicked = true },
                        onOpenAirMouseClick = {},
                        onOpenSettingsClick = {},
                        onOpenAppSettingsClick = {},
                        onOpenAccessibilitySettingsClick = { accessibilitySettingsClicked = true },
                        onDismissCameraRationale = {},
                        onDismissAccessibilityPrompt = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Accessibility Required").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_stop_button").performClick()
        assertTrue(startClicked)

        composeTestRule.onNodeWithTag("home_dashboard_screen")
            .performScrollToNode(hasTestTag("open_accessibility_settings_button"))
        composeTestRule.onNodeWithTag("open_accessibility_settings_button").performClick()
        assertTrue(accessibilitySettingsClicked)
    }

    @Test
    fun `home dashboard shows tracking active state and privacy indicator note`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val englishContext = LocaleHelper.applyLanguageContext(baseContext, AppLanguage.ENGLISH)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalContext provides englishContext,
                LocalConfiguration provides englishContext.resources.configuration,
                LocalLayoutDirection provides LayoutDirection.Ltr
            ) {
                TMSOTheme(darkTheme = false, isArabic = false) {
                    HomeDashboardScreen(
                        uiState = TmsoUiState(
                            cameraPermissionStatus = CameraPermissionStatus.GRANTED,
                            accessibilityStatus = AccessibilityStatus.ENABLED,
                            systemTrackingState = SystemTrackingState.Active
                        ),
                        onSystemStartStopClick = {},
                        onOpenAirMouseClick = {},
                        onOpenSettingsClick = {},
                        onOpenAppSettingsClick = {},
                        onOpenAccessibilitySettingsClick = {},
                        onDismissCameraRationale = {},
                        onDismissAccessibilityPrompt = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Tracking Active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Stop Tracking").assertIsDisplayed()
    }
}
