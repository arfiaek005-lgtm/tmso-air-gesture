package com.example

import com.example.cursor.AdaptiveCursorFilter
import com.example.cursor.CursorConfigController
import com.example.cursor.CursorCoordinateMapper
import com.example.cursor.CursorVisualEngine
import com.example.cursor.CursorVisualParameters
import com.example.cursor.CursorVisualStyle
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseRuntimeBridge
import com.example.data.AirMouseStatus
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.CursorConfig
import com.example.data.GestureAvailability
import com.example.data.GestureState
import com.example.data.HandTrackingFrame
import com.example.data.InMemoryTmsoSettingsRepository
import com.example.data.LocaleHelper
import com.example.data.NormalizedPoint
import com.example.data.ScreenBounds
import com.example.data.SystemCursorState
import com.example.data.SystemGestureEvent
import com.example.data.SystemGesturesConfig
import com.example.data.SystemTrackingState
import com.example.accessibility.AccessibilityLikeNodeMatcher
import com.example.accessibility.AccessibilityNodeSnapshot
import com.example.accessibility.NodeLikeMatchResult
import com.example.data.AirScrollConfig
import com.example.data.AppContextCategory
import com.example.data.AppGestureRule
import com.example.data.ContextAwareGestureConfig
import com.example.data.GestureAction
import com.example.data.GestureConfigSerializer
import com.example.data.GestureMode
import com.example.data.ScrollActivationGesture
import com.example.data.ScrollExitGesture
import com.example.data.SmartLikeConfig
import com.example.data.SmartLikeTrigger
import com.example.data.SmartPinchConfig
import com.example.data.DragGestureEvent
import com.example.gestures.AirScrollStateMachine
import com.example.gestures.ContextAwareGestureEngine
import com.example.gestures.FingerCurlStateMachine
import com.example.gestures.GestureCatalog
import com.example.gestures.GesturePipeline
import com.example.gestures.HandPostureMetrics
import com.example.gestures.PinchGestureRecognizer
import com.example.gestures.PinchTapStateMachine
import com.example.gestures.SmartGlideStateMachine
import com.example.gestures.SmartLikeStateMachine
import com.example.gestures.SmartPinchStateMachine
import com.example.gestures.SystemGestureRecognizer
import com.example.gestures.FaceGestureEngine
import com.example.gestures.FaceGestureEvent
import com.example.gestures.FaceTrackingFrame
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

        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 100L))

        val firstTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 200L)
        assertNotNull(firstTap)
        assertEquals(pos, firstTap)

        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 250L))
        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 600L))

        assertNull(machine.onFrame(handDetected = false, isPinching = true, cursorPosition = pos, timestampMs = 650L))
        val afterLossTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 700L)
        assertNotNull(afterLossTap)

        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 750L))
        assertNull(machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 800L))

        assertNull(machine.onFrame(handDetected = true, isPinching = false, cursorPosition = pos, timestampMs = 900L))
        val secondTap = machine.onFrame(handDetected = true, isPinching = true, cursorPosition = pos, timestampMs = 1050L)
        assertNotNull(secondTap)
    }

    @Test
    fun `pinch gesture recognizer detects pinch accurately based on palm scale`() {
        val frame = buildPinchFrame(pinchGap = 0.04f)
        assertTrue(PinchGestureRecognizer.evaluate(frame))
        assertEquals(true, GesturePipeline().evaluateAll(frame)["gesture_pinch_click"])

        val openFrame = buildPinchFrame(pinchGap = 0.24f)
        assertFalse(PinchGestureRecognizer.evaluate(openFrame))
    }

    @Test
    fun `gesture catalog separates v05 system-wide, experimental, and planned gestures`() {
        val mappings = GestureCatalog.getMappings()
        assertEquals(9, mappings.size)
        assertEquals(6, mappings.count { it.availability == GestureAvailability.SYSTEM_WIDE_V03 })
        assertEquals(1, mappings.count { it.availability == GestureAvailability.EXPERIMENTAL })
        assertEquals(2, mappings.count { it.availability == GestureAvailability.PLANNED })
    }

    @Test
    fun `locale helper defaults to arabic on arabic device and english otherwise`() {
        assertEquals(AppLanguage.ARABIC, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("ar-SA")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.ENGLISH, LocaleHelper.resolveInitialLanguage(Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun `smart pinch enforces stability, hysteresis, debounce, drag, and long-press`() {
        val machine = SmartPinchStateMachine()
        val config = SmartPinchConfig(
            enterThresholdRatio = 0.30f,
            hysteresisGap = 0.12f,
            stabilityDurationMs = 60L,
            debounceCooldownMs = 300L,
            allowDragAndLongPress = true,
            longPressThresholdMs = 320L
        )
        val anchor = NormalizedPoint(0.50f, 0.50f)

        // Short jitter pulse (30ms < 60ms) resets back to IDLE without engaging
        assertFalse(machine.onFrame(true, 0.25f, anchor, 100L, config).isPinched)
        assertFalse(machine.onFrame(true, 0.35f, anchor, 130L, config).isPinched)

        // Stable pinch >= 60ms engages and holds inside hysteresis band (0.36 < release 0.42)
        assertFalse(machine.onFrame(true, 0.24f, anchor, 200L, config).isPinched)
        val engaged = machine.onFrame(true, 0.24f, anchor, 270L, config)
        assertTrue(engaged.isPinched)
        val heldInHysteresis = machine.onFrame(true, 0.36f, anchor, 310L, config)
        assertTrue(heldInHysteresis.isPinched)
        assertNull(heldInHysteresis.tapPoint)

        // Release above releaseThresholdRatio (0.45 >= 0.42) fires single tap
        val tapped = machine.onFrame(true, 0.45f, anchor, 350L, config)
        assertEquals(anchor, tapped.tapPoint)

        // Re-pinch within debounce cooldown (65ms + < 300ms) suppresses duplicate click
        machine.onFrame(true, 0.22f, anchor, 400L, config)
        machine.onFrame(true, 0.22f, anchor, 470L, config)
        val suppressedTap = machine.onFrame(true, 0.46f, anchor, 520L, config)
        assertNull(suppressedTap.tapPoint)

        // Long press & Drag after cooldown: hold >= 320ms triggers LongPress and no release tap
        machine.onFrame(true, 0.22f, anchor, 1000L, config)
        machine.onFrame(true, 0.22f, anchor, 1070L, config)
        val longPressEval = machine.onFrame(true, 0.24f, anchor, 1400L, config)
        assertTrue(longPressEval.dragEvent is DragGestureEvent.LongPress)
        val afterLongPressRelease = machine.onFrame(true, 0.46f, anchor, 1450L, config)
        assertNull(afterLongPressRelease.tapPoint)

        // Move past drag slop enters DRAGGING -> Move -> End
        machine.onFrame(true, 0.22f, anchor, 2000L, config)
        machine.onFrame(true, 0.22f, anchor, 2070L, config)
        val dragStart = machine.onFrame(true, 0.22f, NormalizedPoint(0.56f, 0.50f), 2120L, config)
        assertTrue(dragStart.isDragging)
        assertTrue(dragStart.dragEvent is DragGestureEvent.Start)
        val dragEnd = machine.onFrame(true, 0.46f, NormalizedPoint(0.62f, 0.50f), 2200L, config)
        assertTrue(dragEnd.dragEvent is DragGestureEvent.End)
    }

    @Test
    fun `air scroll pro activates with hold, stops in dead zone, accelerates on fast movement, and exits cleanly`() {
        val machine = AirScrollStateMachine(minDispatchIntervalMs = 150L, transitionCooldownMs = 400L)
        val config = AirScrollConfig(
            autoGlideEnabled = false,
            activationGesture = ScrollActivationGesture.TWO_FINGER_HOLD,
            exitGesture = ScrollExitGesture.OPEN_PALM_HOLD,
            activationHoldMs = 250L,
            exitHoldMs = 220L,
            sensitivity = 1.25f,
            acceleration = 0.7f,
            deadZone = 0.03f,
            smoothingPercent = 20,
            naturalDirection = true
        )

        // Hold two fingers across 260ms -> activates scroll mode
        val twoFingersStart = buildMetrics(palmCenterY = 0.50f, twoFingerPose = true)
        assertFalse(machine.onFrame(twoFingersStart, 100L, config).isScrollModeActive)
        val activated = machine.onFrame(twoFingersStart, 360L, config)
        assertTrue(activated.isScrollModeActive)
        assertTrue(activated.transitionActivated)

        // Small jitter inside dead zone (< 0.03) -> stays still, no dispatch
        val tinyShift = buildMetrics(palmCenterY = 0.508f, twoFingerPose = true)
        val stillEval = machine.onFrame(tinyShift, 600L, config)
        assertTrue(stillEval.isStill)
        assertNull(stillEval.dispatchEvent)

        // Slow steady upward movement -> moderate scroll fraction
        val slowMove = buildMetrics(palmCenterY = 0.43f, twoFingerPose = true)
        val slowEval = machine.onFrame(slowMove, 1050L, config)
        assertNotNull(slowEval.dispatchEvent)
        val slowMag = kotlin.math.abs(slowEval.dispatchEvent!!.deltaYFraction)

        // Fast sweep movement -> stronger accelerated scroll fraction
        val fastMove = buildMetrics(palmCenterY = 0.25f, twoFingerPose = true)
        val fastEval = machine.onFrame(fastMove, 1220L, config)
        assertNotNull(fastEval.dispatchEvent)
        val fastMag = kotlin.math.abs(fastEval.dispatchEvent!!.deltaYFraction)
        assertTrue("Expected fast scroll ($fastMag) > slow scroll ($slowMag)", fastMag > slowMag)

        // Open palm hold >= 220ms exits back to pointer mode
        val openPalm = buildMetrics(palmCenterY = 0.30f, openPalmPose = true)
        assertTrue(machine.onFrame(openPalm, 1400L, config).isScrollModeActive)
        val exited = machine.onFrame(openPalm, 1650L, config)
        assertFalse(exited.isScrollModeActive)
        assertTrue(exited.transitionDeactivated)
    }

    @Test
    fun `smart like distinguishes thumb-middle snap from pinch, fires once, and enforces release plus cooldown`() {
        val machine = SmartLikeStateMachine()
        val config = SmartLikeConfig(
            trigger = SmartLikeTrigger.THUMB_MIDDLE_SNAP,
            snapThresholdRatio = 0.34f,
            stabilityHoldMs = 100L,
            cooldownMs = 500L
        )

        // Ordinary thumb-index pinch (pinchRatio = 0.15, thumbMiddleRatio = 0.25) MUST NOT trigger Smart Like
        val pinchMetrics = buildMetrics(pinchRatio = 0.15f, thumbMiddleRatio = 0.25f)
        assertFalse(machine.onFrame(pinchMetrics, 100L, config).isCandidateOrHeld)
        assertFalse(machine.onFrame(pinchMetrics, 300L, config).triggered)

        // Valid Thumb-Middle Snap (thumbMiddleRatio = 0.24 <= 0.34 AND pinchRatio = 0.55 >= 0.48)
        val snapMetrics = buildMetrics(pinchRatio = 0.55f, thumbMiddleRatio = 0.24f)
        assertFalse(machine.onFrame(snapMetrics, 400L, config).triggered)
        val triggered = machine.onFrame(snapMetrics, 510L, config)
        assertTrue(triggered.triggered)
        assertTrue(triggered.latchedWaitingRelease)

        // Continued hold must NOT re-trigger even after cooldown expires without clear release
        val stillHeld = machine.onFrame(snapMetrics, 1200L, config)
        assertFalse(stillHeld.triggered)
        assertTrue(stillHeld.latchedWaitingRelease)

        // Release clears latch, but re-snap inside cooldown (1350 - 510 = 840 >= 500; test inside 500ms first)
        val releaseMetrics = buildMetrics(pinchRatio = 0.65f, thumbMiddleRatio = 0.70f)
        assertFalse(machine.onFrame(releaseMetrics, 600L, config).latchedWaitingRelease)
        machine.onFrame(snapMetrics, 700L, config)
        val withinCooldown = machine.onFrame(snapMetrics, 820L, config)
        assertFalse(withinCooldown.triggered)

        // Release and snap after cooldown -> fires cleanly
        machine.onFrame(releaseMetrics, 900L, config)
        machine.onFrame(snapMetrics, 1050L, config)
        val secondLike = machine.onFrame(snapMetrics, 1170L, config)
        assertTrue(secondLike.triggered)
    }

    @Test
    fun `smart like supports thumb-up mode and detects thumb-up posture without false positives`() {
        val machine = SmartLikeStateMachine()
        val config = SmartLikeConfig(
            trigger = SmartLikeTrigger.THUMB_UP,
            stabilityHoldMs = 80L,
            cooldownMs = 400L
        )
        val thumbUp = buildMetrics(thumbUpPose = true)
        assertFalse(machine.onFrame(thumbUp, 100L, config).triggered)
        assertTrue(machine.onFrame(thumbUp, 190L, config).triggered)
    }

    @Test
    fun `context aware gesture engine prevents conflicts and resolves per-app rules`() {
        val engine = ContextAwareGestureEngine()
        val cursorConfig = CursorConfig()
        val gestureConfig = ContextAwareGestureConfig(
            scrollConfig = AirScrollConfig(activationHoldMs = 150L, exitHoldMs = 150L),
            likeConfig = SmartLikeConfig(stabilityHoldMs = 60L, cooldownMs = 350L),
            defaultOtherAppLikeAction = GestureAction.NAVIGATE_BACK,
            appRules = ContextAwareGestureConfig.defaultAppRules() + AppGestureRule(
                id = "custom_notes",
                packageName = "com.example.notes",
                category = AppContextCategory.OTHER,
                label = "Notes",
                smartLikeAction = GestureAction.DOUBLE_TAP_AT_CURSOR,
                airScrollEnabled = false
            )
        )

        // Verify per-app resolution
        assertEquals(GestureAction.SMART_LIKE, gestureConfig.resolveLikeAction("com.instagram.android"))
        assertEquals(GestureAction.SMART_LIKE, gestureConfig.resolveLikeAction("com.zhiliaoapp.musically"))
        assertEquals(GestureAction.SMART_LIKE, gestureConfig.resolveLikeAction("com.google.android.youtube"))
        assertEquals(GestureAction.DOUBLE_TAP_AT_CURSOR, gestureConfig.resolveLikeAction("com.example.notes"))
        assertEquals(GestureAction.NAVIGATE_BACK, gestureConfig.resolveLikeAction("com.android.chrome"))
        assertFalse(gestureConfig.isAirScrollAllowedForApp("com.example.notes"))

        // Enter Smart Glide on Instagram via two-finger hold -> pointer pinch clicks suppressed while in AIR_SCROLL
        val twoFingerFrame = buildLandmarksFrame(twoFingerPose = true, indexTip = NormalizedPoint(0.42f, 0.18f))
        engine.processFrame(twoFingerFrame, 100L, cursorConfig, gestureConfig, "com.instagram.android")
        val scrollActivated = engine.processFrame(twoFingerFrame, 280L, cursorConfig, gestureConfig, "com.instagram.android")
        assertEquals(GestureMode.AIR_SCROLL, scrollActivated.gestureMode)
        assertEquals(GestureState.SMART_GLIDE, scrollActivated.gestureState)
        val cursorBefore = scrollActivated.cursorPosition

        // Brief pinch during Smart Glide does not fire tap or move cursor
        val pinchWhileScrolling = buildPinchFrame(pinchGap = 0.02f)
        val duringScroll = engine.processFrame(pinchWhileScrolling, 350L, cursorConfig, gestureConfig, "com.instagram.android")
        assertEquals(GestureMode.AIR_SCROLL, duringScroll.gestureMode)
        assertNull(duringScroll.tapPoint)
        assertEquals(cursorBefore, duringScroll.cursorPosition)

        // Exiting Smart Glide -> Smart Like resolves Instagram SMART_LIKE action cleanly without triggering pinch tap
        val snapFrame = buildThumbMiddleSnapFrame()
        engine.processFrame(snapFrame, 500L, cursorConfig, gestureConfig, "com.instagram.android")
        val likeEval = engine.processFrame(snapFrame, 570L, cursorConfig, gestureConfig, "com.instagram.android")
        assertNotNull(likeEval.likeRequest)
        assertEquals(GestureAction.SMART_LIKE, likeEval.likeRequest?.action)
        assertNull(likeEval.tapPoint)
    }

    @Test
    fun `accessibility like node matcher identifies target apps and blocks already liked or negative nodes`() {
        val instaLike = AccessibilityNodeSnapshot(
            viewIdResourceName = "com.instagram.android:id/clips_like_button",
            contentDescription = "Like",
            text = null,
            isClickable = true,
            isCheckable = false,
            isChecked = false,
            isSelected = false,
            isEnabled = true
        )
        assertEquals(
            NodeLikeMatchResult.CLICKABLE_LIKE,
            AccessibilityLikeNodeMatcher.evaluateSnapshot(instaLike, AppContextCategory.INSTAGRAM)
        )

        val instaAlreadyLiked = instaLike.copy(isSelected = true, contentDescription = "Unlike")
        assertEquals(
            NodeLikeMatchResult.ALREADY_LIKED,
            AccessibilityLikeNodeMatcher.evaluateSnapshot(instaAlreadyLiked, AppContextCategory.INSTAGRAM)
        )

        val tiktokLike = AccessibilityNodeSnapshot(
            viewIdResourceName = "com.zhiliaoapp.musically:id/digg",
            contentDescription = "Like video",
            text = null,
            isClickable = true,
            isCheckable = false,
            isChecked = false,
            isSelected = false,
            isEnabled = true
        )
        assertEquals(
            NodeLikeMatchResult.CLICKABLE_LIKE,
            AccessibilityLikeNodeMatcher.evaluateSnapshot(tiktokLike, AppContextCategory.TIKTOK)
        )

        val youtubeDislike = AccessibilityNodeSnapshot(
            viewIdResourceName = "com.google.android.youtube:id/reel_dislike_button",
            contentDescription = "Dislike this video",
            text = null,
            isClickable = true,
            isCheckable = false,
            isChecked = false,
            isSelected = false,
            isEnabled = true
        )
        assertEquals(
            NodeLikeMatchResult.NOT_A_MATCH,
            AccessibilityLikeNodeMatcher.evaluateSnapshot(youtubeDislike, AppContextCategory.YOUTUBE)
        )
    }

    @Test
    fun `viewmodel stages draft gesture config, updates test bench telemetry, and saves or reverts`() = runTest {
        val repo = InMemoryTmsoSettingsRepository()
        val viewModel = TmsoViewModel(settingsRepository = repo)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasUnsavedGestureChanges)

        // Stage draft edit without saving
        viewModel.updateDraftScrollConfig { it.copy(sensitivity = 2.0f) }
        assertTrue(viewModel.uiState.value.hasUnsavedGestureChanges)
        assertEquals(2.0f, viewModel.uiState.value.draftGestureConfig.scrollConfig.sensitivity, 0.001f)
        assertEquals(
            AirScrollConfig.DEFAULT_SCROLL_SENSITIVITY,
            viewModel.uiState.value.savedGestureConfig.scrollConfig.sensitivity,
            0.001f
        )

        // Grant camera and run live gesture test bench
        viewModel.onCameraPermissionResult(granted = true, activateTestBenchOnGrant = true)
        assertTrue(viewModel.uiState.value.isGestureTestBenchActive)
        viewModel.onGestureTestFrameProcessed(buildPinchFrame(pinchGap = 0.03f), timestampMs = 100L)
        assertTrue(viewModel.uiState.value.gestureTestTelemetry.handDetected)

        // Save draft -> persists to repository and clears unsaved flag
        viewModel.saveDraftGestureConfig()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.hasUnsavedGestureChanges)
        assertEquals(2.0f, viewModel.uiState.value.savedGestureConfig.scrollConfig.sensitivity, 0.001f)

        // Another edit -> revert restores saved config
        viewModel.updateDraftLikeConfig { it.copy(trigger = SmartLikeTrigger.THUMB_UP) }
        assertTrue(viewModel.uiState.value.hasUnsavedGestureChanges)
        viewModel.revertDraftGestureConfig()
        assertFalse(viewModel.uiState.value.hasUnsavedGestureChanges)
        assertEquals(
            SmartLikeTrigger.THUMB_MIDDLE_SNAP,
            viewModel.uiState.value.draftGestureConfig.likeConfig.trigger
        )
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

        viewModel.onCameraPermissionResult(granted = false)
        assertEquals(CameraPermissionStatus.DENIED_AFTER_PROMPT, viewModel.uiState.value.cameraPermissionStatus)
        assertTrue(viewModel.uiState.value.showCameraRationaleBanner)

        viewModel.onCameraPermissionResult(granted = true, activateDiagnosticPreviewOnGrant = true)
        assertEquals(CameraPermissionStatus.GRANTED, viewModel.uiState.value.cameraPermissionStatus)
        assertEquals(AirMouseStatus.ACTIVE_PREVIEW, viewModel.uiState.value.airMouseStatus)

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

        viewModel.updateLanguage(AppLanguage.ARABIC)
        viewModel.updateThemeMode(AppThemeMode.DARK)
        viewModel.updateSmoothingPercent(80)
        advanceUntilIdle()
        assertEquals(AppLanguage.ARABIC, viewModel.uiState.value.language)
        assertEquals(AppThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(80, viewModel.uiState.value.cursorConfig.smoothingPercent)

        viewModel.onStartStopClicked(requestCameraPermission = { })
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(CameraTrackingState.Paused, viewModel.uiState.value.cameraTrackingState)
    }

    @Test
    fun `adaptive cursor filter suppresses micro jitter, adapts to speed, damps edges, and recovers smoothly`() {
        val filter = AdaptiveCursorFilter()
        val config = CursorConfig(diameterDp = 28, sensitivityMultiplier = 1.0f, smoothingPercent = 65)

        val initial = filter.update(NormalizedPoint(0.50f, 0.50f), 100L, config)
        // Sub-deadband jitter holds exact stabilized position
        val jitter = filter.update(NormalizedPoint(0.5008f, 0.5006f), 133L, config)
        assertEquals(initial, jitter)

        // Slow precision move blends cautiously; fast sweep moves farther per step
        val slowFilter = AdaptiveCursorFilter()
        slowFilter.update(NormalizedPoint(0.50f, 0.50f), 100L, config)
        val slowMove = slowFilter.update(NormalizedPoint(0.515f, 0.50f), 133L, config)

        val fastFilter = AdaptiveCursorFilter()
        fastFilter.update(NormalizedPoint(0.50f, 0.50f), 100L, config)
        val fastMove = fastFilter.update(NormalizedPoint(0.75f, 0.50f), 133L, config)
        val slowRatio = (slowMove.x - 0.50f) / 0.015f
        val fastRatio = (fastMove.x - 0.50f) / 0.25f
        assertTrue("Expected fast step ratio ($fastRatio) > slow step ratio ($slowRatio)", fastRatio > slowRatio)

        // Tracking loss holds position and limits jump on first recovery frame
        val held = filter.onTrackingLost(200L)
        assertEquals(jitter, held)
        val recovered = filter.update(NormalizedPoint(0.85f, 0.50f), 400L, config)
        assertTrue(recovered.x - held.x < 0.16f)
    }

    @Test
    fun `smart pinch squeeze stabilization flags pre-engagement transition and cancels cleanly on loss`() {
        val machine = SmartPinchStateMachine()
        val config = SmartPinchConfig(enterThresholdRatio = 0.30f, stabilityDurationMs = 70L)
        val pos = NormalizedPoint(0.45f, 0.45f)

        machine.onFrame(true, 0.24f, pos, 100L, config)
        assertTrue(machine.isSqueezeStabilizing())

        val engaged = machine.onFrame(true, 0.24f, pos, 180L, config)
        assertTrue(engaged.isPinched)
        assertFalse(machine.isSqueezeStabilizing())

        val dragStart = machine.onFrame(true, 0.24f, NormalizedPoint(0.52f, 0.45f), 220L, config)
        assertTrue(dragStart.isDragging)

        val cancelled = machine.cancelAndReset()
        assertFalse(cancelled.isPinched)
        assertFalse(cancelled.isDragging)
        assertTrue(cancelled.dragEvent is DragGestureEvent.Cancel)
    }

    @Test
    fun `smart glide auto activates on index-middle, supports 2D scrolling, occlusion tolerance, and return suppression`() {
        val machine = SmartGlideStateMachine(minDispatchIntervalMs = 120L)
        val config = AirScrollConfig(
            autoGlideEnabled = true,
            horizontalEnabled = true,
            diagonalEnabled = true,
            returnSuppressionEnabled = true,
            sensitivity = 1.25f,
            deadZone = 0.024f,
            naturalDirection = true
        )

        // Automatic entry when Index + Middle extended together
        val startPose = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.50f, twoFingerPose = true)
        assertFalse(machine.onFrame(startPose, 100L, config).isGlideActive)
        val entered = machine.onFrame(startPose, 200L, config)
        assertTrue(entered.isGlideActive)
        assertTrue(entered.transitionActivated)

        // Diagonal 2D stroke produces both deltaXFraction and deltaYFraction
        val diagMove = buildMetrics(palmCenterX = 0.60f, palmCenterY = 0.40f, twoFingerPose = true)
        val diagEval = machine.onFrame(diagMove, 360L, config)
        val diagEvent = diagEval.dispatchEvent!!
        assertTrue(diagEvent.deltaXFraction > 0.01f)
        assertTrue(diagEvent.deltaYFraction < -0.01f)

        // Brief index-behind-middle occlusion preserves Smart Glide without dropping out
        val occluded = buildMetrics(
            palmCenterX = 0.62f,
            palmCenterY = 0.39f,
            twoFingerPose = false,
            occludedGlidePose = true
        )
        val occludedEval = machine.onFrame(occluded, 430L, config)
        assertTrue(occludedEval.isGlideActive)
        assertTrue(occludedEval.isOcclusionHold)

        // Downward return movement immediately after upward scroll is suppressed while repositioning toward origin
        val downStroke = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.25f, twoFingerPose = true)
        val strokeEval = machine.onFrame(downStroke, 600L, config)
        val strokeEvent = strokeEval.dispatchEvent!!
        assertTrue(strokeEvent.deltaYFraction < 0f)

        val slowReturn = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.42f, twoFingerPose = true)
        val returnEval = machine.onFrame(slowReturn, 820L, config)
        assertTrue(returnEval.isReturnSuppressed)
        assertNull(returnEval.dispatchEvent)

        // Hold still >= STILL_REARM_MS re-arms cleanly, then new reverse swipe dispatches
        val holdStill = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.42f, twoFingerPose = true)
        machine.onFrame(holdStill, 920L, config)
        machine.onFrame(holdStill, 1140L, config)
        val rearmed = machine.onFrame(holdStill, 1360L, config)
        assertFalse(rearmed.isReturnSuppressed)

        val newReverseSwipe = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.56f, twoFingerPose = true)
        val dispatchedAfterRearm = machine.onFrame(newReverseSwipe, 1540L, config)
        val rearmedEvent = dispatchedAfterRearm.dispatchEvent!!
        assertTrue(rearmedEvent.deltaYFraction > 0f)

        // Changing to 1-finger cursor posture exits Smart Glide cleanly
        val singleFinger = buildMetrics(palmCenterX = 0.50f, palmCenterY = 0.46f, twoFingerPose = false)
        assertTrue(machine.onFrame(singleFinger, 1580L, config).isGlideActive)
        val exited = machine.onFrame(singleFinger, 1710L, config)
        assertFalse(exited.isGlideActive)
        assertTrue(exited.transitionDeactivated)
    }

    @Test
    fun `system gesture recognizer opens notification shade, quick settings follow-up, and experimental screen off`() {
        val recognizer = SystemGestureRecognizer()
        val config = SystemGesturesConfig(
            notificationsEnabled = true,
            quickSettingsEnabled = true,
            screenOffExperimentalEnabled = true
        )

        // Open palm stabilized for arming window (no immediate trigger while opening fingers)
        val openPalmTop = buildMetrics(palmCenterY = 0.35f, openPalmPose = true)
        assertNull(recognizer.onFrame(openPalmTop, 100L, config).event)
        assertNull(recognizer.onFrame(openPalmTop, 240L, config).event)

        // Deliberate downward sweep -> Notification Shade
        val sweptDown = buildMetrics(palmCenterY = 0.52f, openPalmPose = true)
        val notifEval = recognizer.onFrame(sweptDown, 420L, config)
        assertEquals(SystemGestureEvent.OpenNotifications, notifEval.event)
        assertEquals(GestureState.NOTIFICATION, notifEval.activeState)

        // Lift palm back up inside Quick Settings follow-up window and sweep down again -> Quick Settings
        val lifted = buildMetrics(palmCenterY = 0.38f, openPalmPose = true)
        assertNull(recognizer.onFrame(lifted, 700L, config).event)
        val secondSweep = buildMetrics(palmCenterY = 0.56f, openPalmPose = true)
        val qsEval = recognizer.onFrame(secondSweep, 920L, config)
        assertEquals(SystemGestureEvent.OpenQuickSettings, qsEval.event)
        assertEquals(GestureState.QUICK_SETTINGS, qsEval.activeState)

        // Experimental Screen Off: middle finger steady hold fires once and requires neutral reset before re-arming
        val screenOffPose = buildMetrics(palmCenterY = 0.50f, middleOnlyScreenOffPose = true)
        assertNull(recognizer.onFrame(screenOffPose, 1200L, config).event)
        val offEval = recognizer.onFrame(screenOffPose, 1720L, config)
        assertEquals(SystemGestureEvent.ScreenOff, offEval.event)
        assertEquals(GestureState.SYSTEM_ACTION, offEval.activeState)

        // Holding even after cooldown cannot refire without neutral reset
        assertNull(recognizer.onFrame(screenOffPose, 4500L, config).event)

        // Neutral reset + cooldown elapsed allows firing again cleanly
        val neutral = buildMetrics(palmCenterY = 0.50f)
        assertNull(recognizer.onFrame(neutral, 4600L, config).event)
        assertNull(recognizer.onFrame(screenOffPose, 4700L, config).event)
        assertEquals(SystemGestureEvent.ScreenOff, recognizer.onFrame(screenOffPose, 5220L, config).event)
    }

    @Test
    fun `two-hand heart pose triggers experimental smart like without colliding with single hand pinch`() {
        val frame = buildTwoHandHeartFrame()
        val metrics = HandPostureMetrics.fromFrame(frame)
        assertNotNull(metrics)
        assertTrue(metrics!!.isTwoHandHeartPose)

        val machine = SmartLikeStateMachine()
        val config = SmartLikeConfig(
            trigger = SmartLikeTrigger.TWO_HAND_HEART,
            stabilityHoldMs = 100L,
            cooldownMs = 500L
        )
        assertFalse(machine.onFrame(metrics, 100L, config).triggered)
        assertTrue(machine.onFrame(metrics, 210L, config).triggered)
    }

    @Test
    fun `context aware gesture engine suppresses accidental shade trigger immediately after exiting smart glide`() {
        val engine = ContextAwareGestureEngine()
        val cursorConfig = CursorConfig()
        val gestureConfig = ContextAwareGestureConfig()

        // Enter Smart Glide via automatic Index+Middle posture
        val twoFingerFrame = buildLandmarksFrame(twoFingerPose = true, indexTip = NormalizedPoint(0.42f, 0.18f))
        engine.processFrame(twoFingerFrame, 100L, cursorConfig, gestureConfig, "com.android.chrome")
        val entered = engine.processFrame(twoFingerFrame, 210L, cursorConfig, gestureConfig, "com.android.chrome")
        assertEquals(GestureState.SMART_GLIDE, entered.gestureState)

        // Switch immediately to open palm: exits Smart Glide without falsely opening notifications during guard window
        val openPalmHigh = buildOpenPalmFrame(centerOffsetY = -0.10f)
        engine.processFrame(openPalmHigh, 260L, cursorConfig, gestureConfig, "com.android.chrome")
        val exited = engine.processFrame(openPalmHigh, 390L, cursorConfig, gestureConfig, "com.android.chrome")
        assertEquals(GestureMode.POINTER, exited.gestureMode)
        assertNull(exited.systemGestureEvent)

        // Tracking loss transitions safely into TEMPORARY_LOST without moving cursor
        val lost = engine.processFrame(HandTrackingFrame(handDetected = false), 450L, cursorConfig, gestureConfig, "com.android.chrome")
        assertEquals(GestureState.TEMPORARY_LOST, lost.gestureState)
    }

    private fun buildPinchFrame(pinchGap: Float): HandTrackingFrame {
        val baseLandmarks = MutableList(21) { NormalizedPoint(0.5f, 0.5f) }
        baseLandmarks[0] = NormalizedPoint(0.5f, 0.8f)
        baseLandmarks[5] = NormalizedPoint(0.45f, 0.45f)
        baseLandmarks[9] = NormalizedPoint(0.5f, 0.4f)
        baseLandmarks[17] = NormalizedPoint(0.58f, 0.48f)
        baseLandmarks[4] = NormalizedPoint(0.50f - pinchGap / 2f, 0.30f)
        baseLandmarks[8] = NormalizedPoint(0.50f + pinchGap / 2f, 0.30f)
        return HandTrackingFrame(
            handDetected = true,
            landmarks = baseLandmarks.toList(),
            indexFingertip = baseLandmarks[8],
            thumbTip = baseLandmarks[4]
        )
    }

    private fun buildThumbMiddleSnapFrame(): HandTrackingFrame {
        val lm = MutableList(21) { NormalizedPoint(0.5f, 0.6f) }
        lm[0] = NormalizedPoint(0.5f, 0.8f)
        lm[5] = NormalizedPoint(0.44f, 0.50f)
        lm[9] = NormalizedPoint(0.50f, 0.48f)
        lm[17] = NormalizedPoint(0.58f, 0.52f)
        // Thumb & Middle touching
        lm[4] = NormalizedPoint(0.49f, 0.36f)
        lm[12] = NormalizedPoint(0.52f, 0.36f)
        // Index far away so pinchRatio stays well above safe separation
        lm[6] = NormalizedPoint(0.32f, 0.36f)
        lm[8] = NormalizedPoint(0.26f, 0.24f)
        return HandTrackingFrame(
            handDetected = true,
            landmarks = lm.toList(),
            indexFingertip = lm[8],
            thumbTip = lm[4]
        )
    }

    private fun buildLandmarksFrame(
        twoFingerPose: Boolean = false,
        indexTip: NormalizedPoint = NormalizedPoint(0.42f, 0.18f)
    ): HandTrackingFrame {
        val lm = MutableList(21) { NormalizedPoint(0.5f, 0.65f) }
        lm[0] = NormalizedPoint(0.5f, 0.85f)
        lm[5] = NormalizedPoint(0.42f, 0.55f)
        lm[9] = NormalizedPoint(0.50f, 0.52f)
        lm[17] = NormalizedPoint(0.60f, 0.56f)
        lm[3] = NormalizedPoint(0.30f, 0.62f)
        lm[4] = NormalizedPoint(0.24f, 0.56f)
        if (twoFingerPose) {
            lm[6] = NormalizedPoint(0.42f, 0.36f)
            lm[8] = indexTip
            lm[10] = NormalizedPoint(0.50f, 0.36f)
            lm[12] = NormalizedPoint(0.50f, 0.18f)
            lm[14] = NormalizedPoint(0.55f, 0.58f)
            lm[16] = NormalizedPoint(0.55f, 0.68f)
            lm[18] = NormalizedPoint(0.60f, 0.60f)
            lm[20] = NormalizedPoint(0.60f, 0.70f)
        }
        return HandTrackingFrame(
            handDetected = true,
            landmarks = lm.toList(),
            indexFingertip = lm[8],
            thumbTip = lm[4]
        )
    }

    private fun buildOpenPalmFrame(centerOffsetY: Float = 0f): HandTrackingFrame {
        val lm = MutableList(21) { NormalizedPoint(0.5f, 0.5f + centerOffsetY) }
        lm[0] = NormalizedPoint(0.5f, 0.82f + centerOffsetY)
        lm[5] = NormalizedPoint(0.42f, 0.52f + centerOffsetY)
        lm[9] = NormalizedPoint(0.50f, 0.49f + centerOffsetY)
        lm[17] = NormalizedPoint(0.60f, 0.53f + centerOffsetY)
        lm[3] = NormalizedPoint(0.28f, 0.60f + centerOffsetY)
        lm[4] = NormalizedPoint(0.22f, 0.54f + centerOffsetY)
        lm[6] = NormalizedPoint(0.41f, 0.38f + centerOffsetY)
        lm[8] = NormalizedPoint(0.40f, 0.18f + centerOffsetY)
        lm[10] = NormalizedPoint(0.50f, 0.35f + centerOffsetY)
        lm[12] = NormalizedPoint(0.50f, 0.14f + centerOffsetY)
        lm[14] = NormalizedPoint(0.58f, 0.38f + centerOffsetY)
        lm[16] = NormalizedPoint(0.59f, 0.18f + centerOffsetY)
        lm[18] = NormalizedPoint(0.64f, 0.44f + centerOffsetY)
        lm[20] = NormalizedPoint(0.67f, 0.25f + centerOffsetY)
        return HandTrackingFrame(
            handDetected = true,
            landmarks = lm.toList(),
            indexFingertip = lm[8],
            thumbTip = lm[4]
        )
    }

    private fun buildTwoHandHeartFrame(): HandTrackingFrame {
        val primary = MutableList(21) { NormalizedPoint(0.38f, 0.62f) }
        primary[0] = NormalizedPoint(0.32f, 0.80f)
        primary[5] = NormalizedPoint(0.38f, 0.52f)
        primary[9] = NormalizedPoint(0.36f, 0.50f)
        primary[17] = NormalizedPoint(0.30f, 0.55f)
        primary[4] = NormalizedPoint(0.49f, 0.52f)
        primary[8] = NormalizedPoint(0.49f, 0.26f)

        val secondary = MutableList(21) { NormalizedPoint(0.62f, 0.62f) }
        secondary[0] = NormalizedPoint(0.68f, 0.80f)
        secondary[5] = NormalizedPoint(0.62f, 0.52f)
        secondary[9] = NormalizedPoint(0.64f, 0.50f)
        secondary[17] = NormalizedPoint(0.70f, 0.55f)
        secondary[4] = NormalizedPoint(0.51f, 0.52f)
        secondary[8] = NormalizedPoint(0.51f, 0.26f)

        return HandTrackingFrame(
            handDetected = true,
            landmarks = primary,
            secondaryLandmarks = secondary,
            indexFingertip = primary[8],
            thumbTip = primary[4]
        )
    }

    private fun buildMetrics(
        palmCenterX: Float = 0.5f,
        palmCenterY: Float = 0.5f,
        pinchRatio: Float = 0.65f,
        thumbMiddleRatio: Float = 0.65f,
        twoFingerPose: Boolean = false,
        occludedGlidePose: Boolean = false,
        openPalmPose: Boolean = false,
        thumbUpPose: Boolean = false,
        middleOnlyScreenOffPose: Boolean = false,
        twoHandHeartPose: Boolean = false
    ): HandPostureMetrics {
        val middleExtended = twoFingerPose || occludedGlidePose || openPalmPose || middleOnlyScreenOffPose
        val indexExtended = twoFingerPose || openPalmPose
        return HandPostureMetrics(
            handDetected = true,
            palmScale = 0.28f,
            pinchRatio = pinchRatio,
            thumbMiddleRatio = thumbMiddleRatio,
            indexMiddleTipRatio = if (twoFingerPose || occludedGlidePose) 0.22f else 0.72f,
            indexMiddlePipRatio = if (twoFingerPose || occludedGlidePose) 0.20f else 0.60f,
            indexTip = NormalizedPoint(palmCenterX, palmCenterY - 0.15f),
            palmCenter = NormalizedPoint(palmCenterX, palmCenterY),
            isIndexExtended = indexExtended,
            isMiddleExtended = middleExtended,
            isRingExtended = openPalmPose,
            isPinkyExtended = openPalmPose,
            isIndexCurled = thumbUpPose || middleOnlyScreenOffPose,
            isMiddleCurled = thumbUpPose,
            isRingCurled = thumbUpPose || occludedGlidePose || middleOnlyScreenOffPose,
            isPinkyCurled = thumbUpPose || occludedGlidePose || middleOnlyScreenOffPose,
            isThumbUpPose = thumbUpPose,
            isOpenRelaxedPalm = openPalmPose,
            isMiddleOnlyScreenOffPose = middleOnlyScreenOffPose,
            isSmartGlideBasePosture = twoFingerPose,
            isSmartGlideOccludedCandidate = occludedGlidePose,
            isTwoHandHeartPose = twoHandHeartPose
        )
    }

    @Test
    fun `finger curl state machine detects sequential curl progression without false positives`() {
        val machine = FingerCurlStateMachine(curlHoldMs = 100L)
        val metricsExtended = buildMetrics(pinchRatio = 0.60f)
        assertFalse(machine.onFrame(metricsExtended, 100L).isCurled)

        val metricsCurled = HandPostureMetrics(
            handDetected = true,
            palmScale = 0.28f,
            pinchRatio = 0.50f,
            thumbMiddleRatio = 0.50f,
            indexMiddleTipRatio = 0.50f,
            indexMiddlePipRatio = 0.50f,
            indexTip = NormalizedPoint(0.5f, 0.4f),
            palmCenter = NormalizedPoint(0.5f, 0.5f),
            isIndexExtended = false,
            isMiddleExtended = false,
            isRingExtended = false,
            isPinkyExtended = false,
            isIndexCurled = true,
            isMiddleCurled = true,
            isRingCurled = true,
            isPinkyCurled = true,
            isThumbUpPose = false,
            isOpenRelaxedPalm = false,
            isMiddleOnlyScreenOffPose = false,
            isSmartGlideBasePosture = false,
            isSmartGlideOccludedCandidate = false,
            isTwoHandHeartPose = false
        )
        assertFalse(machine.onFrame(metricsCurled, 200L).triggered)
        val triggeredEval = machine.onFrame(metricsCurled, 320L)
        assertTrue(triggeredEval.triggered)
        assertTrue(triggeredEval.isCurled)
    }

    @Test
    fun `cursor visual engine resolves colors for states and styles`() {
        val params = CursorVisualParameters(style = CursorVisualStyle.GLOWING_CYAN_ORB)
        assertEquals(CursorVisualStyle.GLOWING_CYAN_ORB.defaultGlowColor, CursorVisualEngine.resolveColor(params, false, false))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00E676), CursorVisualEngine.resolveColor(params, true, false))
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFF9100), CursorVisualEngine.resolveColor(params, false, true))
    }

    @Test
    fun `face gesture engine detects wink and smile locally without uploads`() {
        val engine = FaceGestureEngine(winkThreshold = 0.3f)
        val neutralFrame = FaceTrackingFrame(faceDetected = true, leftEyeOpenRatio = 0.9f, rightEyeOpenRatio = 0.9f, smileRatio = 0.1f)
        assertNull(engine.processFrame(neutralFrame, 100L))

        val winkFrame = FaceTrackingFrame(faceDetected = true, leftEyeOpenRatio = 0.2f, rightEyeOpenRatio = 0.9f, smileRatio = 0.1f)
        assertEquals(FaceGestureEvent.LeftWink, engine.processFrame(winkFrame, 1000L))

        val smileFrame = FaceTrackingFrame(faceDetected = true, leftEyeOpenRatio = 0.9f, rightEyeOpenRatio = 0.9f, smileRatio = 0.85f)
        assertEquals(FaceGestureEvent.SmileGesture, engine.processFrame(smileFrame, 2000L))
    }
}
