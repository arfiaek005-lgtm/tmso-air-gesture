package com.example

import com.example.cursor.CursorConfigController
import com.example.cursor.CursorCoordinateMapper
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseRuntimeBridge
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
import com.example.data.ScreenBounds
import com.example.data.SystemCursorState
import com.example.data.SystemTrackingState
import com.example.gestures.GestureCatalog
import com.example.gestures.GesturePipeline
import com.example.gestures.PinchGestureRecognizer
import com.example.gestures.PinchTapStateMachine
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        AirMouseRuntimeBridge.reset()
        AirMouseRuntimeBridge.setAccessibilityConnected(false)
    }

    @After
    fun tearDown() {
        AirMouseRuntimeBridge.reset()
        AirMouseRuntimeBridge.setAccessibilityConnected(false)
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
    fun `cursor coordinate mapper mirrors, normalizes, applies sensitivity, and smooths jitter`() {
        assertEquals(0.25f, CursorCoordinateMapper.mirrorNormalizedX(0.75f, alreadyMirrored = false), 0.001f)
        assertEquals(0.75f, CursorCoordinateMapper.mirrorNormalizedX(0.75f, alreadyMirrored = true), 0.001f)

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

        assertTrue(moved.x > 0.7f && moved.x < 1.0f)
        assertEquals(0.5f, moved.y, 0.001f)
    }

    @Test
    fun `cursor coordinate mapper maps normalized coordinates to screen pixels respecting insets`() {
        val bounds = ScreenBounds(
            widthPx = 1080,
            heightPx = 2400,
            insetLeftPx = 0,
            insetTopPx = 100,
            insetRightPx = 0,
            insetBottomPx = 100
        )
        val topLeft = CursorCoordinateMapper.toScreenPixels(NormalizedPoint(-0.2f, 0f), bounds)
        assertEquals(0f, topLeft.x, 0.01f)
        assertEquals(100f, topLeft.y, 0.01f)

        val bottomRight = CursorCoordinateMapper.toScreenPixels(NormalizedPoint(1.5f, 1f), bounds)
        assertEquals(1079f, bottomRight.x, 0.01f)
        assertEquals(2299f, bottomRight.y, 0.01f)

        val zeroBounds = CursorCoordinateMapper.toScreenPixels(NormalizedPoint(0.5f, 0.5f), ScreenBounds(0, 0))
        assertEquals(0f, zeroBounds.x, 0.01f)
        assertEquals(0f, zeroBounds.y, 0.01f)
    }

    @Test
    fun `pinch tap state machine fires once on rising edge and suppresses repeat while held`() {
        val machine = PinchTapStateMachine(minTapCooldownMs = 300L)
        val pos = NormalizedPoint(0.42f, 0.65f)

        // Open hand -> no tap
        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 100L))

        // Pinch rising edge -> fires once
        val firstTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 200L)
        assertNotNull(firstTap)
        assertEquals(pos, firstTap)

        // Held pinch -> suppressed (even past cooldown window)
        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 250L))
        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 600L))

        // Hand loss resets hold, and re-pinch fires once elapsed >= cooldown
        assertNull(machine.onFrame(handDetected = false, isPinching = true, cursorPosition = pos, timestampMs = 650L))
        val afterLossTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 700L)
        assertNotNull(afterLossTap)

        // Release and immediate re-pinch within cooldown (800 - 700 = 100ms < 300ms) -> suppressed
        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 750L))
        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 800L))

        // Release and re-pinch after cooldown (1050 - 700 = 350ms >= 300ms) -> fires
        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 900L))
        val secondTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 1050L)
        assertNotNull(secondTap)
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
    fun `gesture catalog separates v03 system-wide gestures from planned gestures`() {
        val mappings = GestureCatalog.getMappings()
        assertEquals(7, mappings.size)
        assertEquals(2, mappings.count { it.availability == GestureAvailability.SYSTEM_WIDE_V03 })
        assertEquals(5, mappings.count { it.availability == GestureAvailability.PLANNED })
    }

    @Test
    fun `locale helper defaults to arabic on arabic device and english otherwise`() {
        assertEquals(AppLanguage.ARABIC, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("ar-SA")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun `viewmodel manages system-wide start stop flow, permissions, and runtime bridge`() = runTest {
        val repo = InMemoryTmsoSettingsRepository()
        val viewModel = TmsoViewModel(settingsRepository = repo)
        advanceUntilIdle()

        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(AppThemeMode.LIGHT, viewModel.uiState.value.themeMode)
        assertEquals(AccessibilityStatus.DISABLED, viewModel.uiState.value.accessibilityStatus)
        assertEquals(SystemTrackingState.Stopped, viewModel.uiState.value.systemTrackingState)

        // 1. Missing camera permission triggers camera request first
        var cameraRequested = 0
        var accessibilityMissing = 0
        var serviceStarted = 0
        var serviceStopped = 0

        viewModel.onSystemStartStopClicked(
            requestCameraPermission = { cameraRequested++ },
            onAccessibilityMissing = { accessibilityMissing++ },
            startSystemTrackingService = { serviceStarted++ },
            stopSystemTrackingService = { serviceStopped++ }
        )
        assertEquals(1, cameraRequested)
        assertEquals(0, accessibilityMissing)
        assertEquals(0, serviceStarted)

        // 2. Grant camera permission while accessibility is still disabled -> prompts accessibility
        viewModel.onCameraPermissionResult(granted = true)
        assertEquals(CameraPermissionStatus.GRANTED, viewModel.uiState.value.cameraPermissionStatus)
        assertTrue(viewModel.uiState.value.showAccessibilityPromptBanner)

        viewModel.onSystemStartStopClicked(
            requestCameraPermission = { cameraRequested++ },
            onAccessibilityMissing = { accessibilityMissing++ },
            startSystemTrackingService = { serviceStarted++ },
            stopSystemTrackingService = { serviceStopped++ }
        )
        assertEquals(1, accessibilityMissing)
        assertEquals(0, serviceStarted)

        // 3. Enable accessibility via bridge -> system start succeeds
        AirMouseRuntimeBridge.setAccessibilityConnected(true)
        advanceUntilIdle()
        assertEquals(AccessibilityStatus.ENABLED, viewModel.uiState.value.accessibilityStatus)
        assertFalse(viewModel.uiState.value.showAccessibilityPromptBanner)

        viewModel.onSystemStartStopClicked(
            requestCameraPermission = { cameraRequested++ },
            onAccessibilityMissing = { accessibilityMissing++ },
            startSystemTrackingService = { serviceStarted++ },
            stopSystemTrackingService = { serviceStopped++ }
        )
        assertEquals(1, serviceStarted)

        // 4. Bridge active state updates ViewModel cursor & stops cleanly on tap
        AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Active)
        AirMouseRuntimeBridge.updateCursorState(
            SystemCursorState(visible = true, normalizedX = 0.72f, normalizedY = 0.31f, handDetected = true)
        )
        advanceUntilIdle()
        assertEquals(SystemTrackingState.Active, viewModel.uiState.value.systemTrackingState)
        assertEquals(0.72f, viewModel.uiState.value.cursorPosition.x, 0.001f)
        assertEquals(0.31f, viewModel.uiState.value.cursorPosition.y, 0.001f)

        viewModel.onSystemStartStopClicked(
            requestCameraPermission = { cameraRequested++ },
            onAccessibilityMissing = { accessibilityMissing++ },
            startSystemTrackingService = { serviceStarted++ },
            stopSystemTrackingService = { serviceStopped++ }
        )
        assertEquals(1, serviceStopped)

        // 5. Revoking camera permission while active requests service stop
        var revokedStopCalled = false
        viewModel.syncSystemPermissions(
            cameraStatus = CameraPermissionStatus.NOT_GRANTED,
            accessibilityStatus = AccessibilityStatus.ENABLED,
            stopSystemServiceIfRevoked = { revokedStopCalled = true }
        )
        assertTrue(revokedStopCalled)
    }

    @Test
    fun `viewmodel manages diagnostic preview, language, and theme persistence`() = runTest {
        val repo = InMemoryTmsoSettingsRepository()
        val viewModel = TmsoViewModel(settingsRepository = repo)
        advanceUntilIdle()

        var permissionRequested = false
        viewModel.onStartStopClicked(requestCameraPermission = { permissionRequested = true })
        assertTrue(permissionRequested)

        // Deny then grant for diagnostic preview
        viewModel.onCameraPermissionResult(granted = false)
        assertEquals(CameraPermissionStatus.DENIED_AFTER_PROMPT, viewModel.uiState.value.cameraPermissionStatus)
        assertTrue(viewModel.uiState.value.showCameraRationaleBanner)

        viewModel.onCameraPermissionResult(granted = true, activateDiagnosticPreviewOnGrant = true)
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

        // Stop resets diagnostic tracking state
        viewModel.onStartStopClicked(requestCameraPermission = { })
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(CameraTrackingState.Paused, viewModel.uiState.value.cameraTrackingState)
    }
}
