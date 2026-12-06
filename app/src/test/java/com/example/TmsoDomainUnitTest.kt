package com.example

import com.example.accessibility.AccessibilityStatusHelper
import com.example.cursor.CursorConfigController
import com.example.cursor.CursorCoordinateMapper
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseStatus
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.CursorConfig
import com.example.data.GestureAvailability
import com.example.data.HandTrackingFrame
import com.example.data.InMemoryTmsoSettingsRepository
import com.example.data.LocaleHelper
import com.example.data.NormalizedPoint
import com.example.gestures.GestureCatalog
import com.example.gestures.GesturePipeline
import com.example.gestures.PinchGestureRecognizer
import com.example.ui.TmsoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class TmsoDomainUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `cursor config controller clamps diameter, sensitivity, and smoothing`() {
        val high = CursorConfigController.sanitize(
            diameterDp = 120,
            sensitivity = 9.4f,
            smoothingPercent = 150
        )
        assertEquals(CursorConfig.MAX_CURSOR_DIAMETER_DP, high.diameterDp)
        assertEquals(CursorConfig.MAX_SENSITIVITY, high.sensitivityMultiplier, 0.001f)
        assertEquals(CursorConfig.MAX_SMOOTHING_PERCENT, high.smoothingPercent)

        val low = CursorConfigController.sanitize(
            diameterDp = 2,
            sensitivity = 0.1f,
            smoothingPercent = -10
        )
        assertEquals(CursorConfig.MIN_CURSOR_DIAMETER_DP, low.diameterDp)
        assertEquals(CursorConfig.MIN_SENSITIVITY, low.sensitivityMultiplier, 0.001f)
        assertEquals(CursorConfig.MIN_SMOOTHING_PERCENT, low.smoothingPercent)
    }

    @Test
    fun `cursor coordinate mapper normalizes, applies sensitivity, and smooths jitter`() {
        val config = CursorConfig(
            diameterDp = 28,
            sensitivityMultiplier = 1.0f,
            smoothingPercent = 50
        )
        val previous = NormalizedPoint(0.5f, 0.5f)
        val moved = CursorCoordinateMapper.mapAndSmooth(
            fingertip = NormalizedPoint(0.88f, 0.5f),
            previousCursor = previous,
            config = config
        )

        // Target is 1.0f on X; with 50% smoothing alpha (~0.57), cursor moves smoothly toward 1.0f
        assertTrue(moved.x > 0.7f && moved.x < 1.0f)
        assertEquals(0.5f, moved.y, 0.001f)
    }

    @Test
    fun `pinch gesture recognizer detects pinch accurately based on palm scale`() {
        val baseLandmarks = MutableList(21) { NormalizedPoint(0.5f, 0.5f) }
        baseLandmarks[0] = NormalizedPoint(0.5f, 0.8f) // wrist
        baseLandmarks[9] = NormalizedPoint(0.5f, 0.4f) // middle MCP -> palm span = 0.4

        // Pinching: thumb #4 and index #8 very close (dist = 0.04 -> ratio 0.10 <= 0.36)
        baseLandmarks[4] = NormalizedPoint(0.48f, 0.30f)
        baseLandmarks[8] = NormalizedPoint(0.52f, 0.30f)
        val pinchFrame = HandTrackingFrame(
            handDetected = true,
            landmarks = baseLandmarks.toList(),
            indexFingertip = baseLandmarks[8],
            thumbTip = baseLandmarks[4]
        )
        assertTrue(PinchGestureRecognizer.evaluate(pinchFrame))
        assertEquals(true, GesturePipeline().evaluateAll(pinchFrame)["gesture_pinch_click"])

        // Open hand: thumb #4 and index #8 far apart (dist = 0.24 -> ratio 0.60 > 0.36)
        baseLandmarks[4] = NormalizedPoint(0.35f, 0.30f)
        baseLandmarks[8] = NormalizedPoint(0.59f, 0.30f)
        val openFrame = pinchFrame.copy(landmarks = baseLandmarks.toList())
        assertFalse(PinchGestureRecognizer.evaluate(openFrame))
    }

    @Test
    fun `gesture catalog separates in-app preview gestures from planned gestures`() {
        val mappings = GestureCatalog.getMappings()
        assertEquals(7, mappings.size)
        assertEquals(2, mappings.count { it.availability == GestureAvailability.IN_APP_PREVIEW })
        assertEquals(5, mappings.count { it.availability == GestureAvailability.PLANNED })
    }

    @Test
    fun `locale helper defaults to arabic on arabic device and english otherwise`() {
        assertEquals(AppLanguage.ARABIC, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("ar-SA")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun `viewmodel manages permissions, live fingertip cursor, language, and theme`() = runTest {
        val repo = InMemoryTmsoSettingsRepository()
        val viewModel = TmsoViewModel(settingsRepository = repo)
        advanceUntilIdle()

        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(AppThemeMode.LIGHT, viewModel.uiState.value.themeMode)
        assertEquals(AccessibilityStatus.NOT_CONFIGURED_V02, viewModel.uiState.value.accessibilityStatus)

        var permissionRequested = false
        viewModel.onStartStopClicked { permissionRequested = true }
        assertTrue(permissionRequested)

        // Deny then grant
        viewModel.onCameraPermissionResult(granted = false)
        assertEquals(CameraPermissionStatus.DENIED_AFTER_PROMPT, viewModel.uiState.value.cameraPermissionStatus)
        assertTrue(viewModel.uiState.value.showCameraRationaleBanner)

        viewModel.onCameraPermissionResult(granted = true)
        assertEquals(CameraPermissionStatus.GRANTED, viewModel.uiState.value.cameraPermissionStatus)
        assertEquals(AirMouseStatus.ACTIVE_PREVIEW, viewModel.uiState.value.airMouseStatus)

        // Process live hand frame -> cursor moves toward fingertip
        viewModel.onCameraTrackingStateChanged(CameraTrackingState.Running)
        viewModel.onHandFrameProcessed(
            HandTrackingFrame(
                handDetected = true,
                indexFingertip = NormalizedPoint(0.75f, 0.25f),
                pinchDetected = true
            )
        )
        assertTrue(viewModel.uiState.value.cursorPosition.x > 0.5f)
        assertTrue(viewModel.uiState.value.cursorPosition.y < 0.5f)

        // Language & theme persistence
        viewModel.updateLanguage(AppLanguage.ARABIC)
        viewModel.updateThemeMode(AppThemeMode.DARK)
        viewModel.updateSmoothingPercent(80)
        advanceUntilIdle()
        assertEquals(AppLanguage.ARABIC, viewModel.uiState.value.language)
        assertEquals(AppThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(80, viewModel.uiState.value.cursorConfig.smoothingPercent)

        // Stop resets tracking state
        viewModel.onStartStopClicked { }
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(CameraTrackingState.Paused, viewModel.uiState.value.cameraTrackingState)
    }
}
