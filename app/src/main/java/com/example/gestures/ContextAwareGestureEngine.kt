package com.example.gestures

import com.example.cursor.CursorCoordinateMapper
import com.example.data.AirScrollDispatchEvent
import com.example.data.ContextAwareGestureConfig
import com.example.data.CursorConfig
import com.example.data.DragGestureEvent
import com.example.data.GestureAction
import com.example.data.GestureMode
import com.example.data.GestureTestTelemetry
import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.SmartLikeDispatchRequest

data class ContextGestureResult(
    val gestureMode: GestureMode,
    val cursorPosition: NormalizedPoint,
    val handDetected: Boolean,
    val isPinching: Boolean,
    val isDragging: Boolean,
    val tapPoint: NormalizedPoint? = null,
    val dragEvent: DragGestureEvent? = null,
    val scrollEvent: AirScrollDispatchEvent? = null,
    val likeRequest: SmartLikeDispatchRequest? = null,
    val telemetry: GestureTestTelemetry = GestureTestTelemetry()
)

/**
 * Coordinates Smart Pinch, Air Scroll Pro (Hybrid Mode), Smart Like, and cursor mapping
 * with explicit priority rules and per-app/per-mode context resolution so gestures never conflict.
 */
class ContextAwareGestureEngine(
    private val pinchStateMachine: SmartPinchStateMachine = SmartPinchStateMachine(),
    private val scrollStateMachine: AirScrollStateMachine = AirScrollStateMachine(),
    private val likeStateMachine: SmartLikeStateMachine = SmartLikeStateMachine()
) {
    private var lastCursorPosition: NormalizedPoint = NormalizedPoint(0.5f, 0.5f)
    private var lastTriggeredLabel: String = ""

    @Synchronized
    fun processFrame(
        frame: HandTrackingFrame,
        timestampMs: Long,
        cursorConfig: CursorConfig,
        gestureConfig: ContextAwareGestureConfig,
        activePackageName: String?,
        alreadyMirrored: Boolean = true
    ): ContextGestureResult {
        val cleanConfig = gestureConfig.sanitized()
        val metrics = HandPostureMetrics.fromFrame(frame)

        // Priority 1: Air Scroll Pro state transitions & vertical scroll motion
        val scrollAllowed = cleanConfig.isAirScrollAllowedForApp(activePackageName)
        val scrollEval = scrollStateMachine.onFrame(
            metrics = metrics,
            timestampMs = timestampMs,
            config = cleanConfig.scrollConfig,
            allowedInCurrentApp = scrollAllowed
        )
        val currentMode = if (scrollEval.isScrollModeActive) {
            GestureMode.AIR_SCROLL
        } else {
            GestureMode.POINTER
        }

        if (scrollEval.transitionActivated) {
            lastTriggeredLabel = "Air Scroll Activated"
        } else if (scrollEval.transitionDeactivated) {
            lastTriggeredLabel = "Pointer Mode Restored"
        }

        // Priority 2: Smart Like gesture (suppressed only while holding scroll activation/exit)
        val likeEval = if (scrollEval.holdingActivationOrExit || metrics == null) {
            likeStateMachine.onFrame(metrics = null, timestampMs = timestampMs, config = cleanConfig.likeConfig)
        } else {
            likeStateMachine.onFrame(metrics = metrics, timestampMs = timestampMs, config = cleanConfig.likeConfig)
        }

        val resolvedLikeAction = cleanConfig.resolveLikeAction(activePackageName)
        val likeRequest = if (likeEval.triggered && resolvedLikeAction != GestureAction.NONE) {
            lastTriggeredLabel = "Smart Like (${resolvedLikeAction.key})"
            SmartLikeDispatchRequest(
                targetPackageName = activePackageName,
                action = resolvedLikeAction,
                cursorPoint = lastCursorPosition,
                preferAccessibilityNode = cleanConfig.likeConfig.preferAccessibilityNode,
                allowVideoDoubleTapFallback = cleanConfig.likeConfig.allowDoubleTapFallbackOnVideoApps
            )
        } else {
            null
        }

        // Priority 3: Cursor movement + Smart Pinch (only in POINTER mode, and suppressed when scroll-holding or like-holding)
        var tapPoint: NormalizedPoint? = null
        var dragEvent: DragGestureEvent? = null
        var isPinching = false
        var isDragging = false

        if (currentMode == GestureMode.AIR_SCROLL || scrollEval.holdingActivationOrExit || likeEval.isCandidateOrHeld) {
            val cancelResult = pinchStateMachine.cancelAndReset()
            dragEvent = cancelResult.dragEvent
        } else if (metrics != null && metrics.handDetected) {
            lastCursorPosition = CursorCoordinateMapper.mapAndSmooth(
                fingertip = metrics.indexTip,
                previousCursor = lastCursorPosition,
                config = cursorConfig,
                alreadyMirrored = alreadyMirrored
            )

            val pinchEval = pinchStateMachine.onFrame(
                handDetected = true,
                pinchRatio = metrics.pinchRatio,
                cursorPosition = lastCursorPosition,
                timestampMs = timestampMs,
                config = cleanConfig.pinchConfig
            )
            isPinching = pinchEval.isPinched
            isDragging = pinchEval.isDragging
            tapPoint = pinchEval.tapPoint
            dragEvent = pinchEval.dragEvent

            when {
                tapPoint != null -> lastTriggeredLabel = "Smart Pinch Tap"
                dragEvent is DragGestureEvent.LongPress -> lastTriggeredLabel = "Long Press"
                dragEvent is DragGestureEvent.Start -> lastTriggeredLabel = "Drag Started"
                dragEvent is DragGestureEvent.End -> lastTriggeredLabel = "Drag Completed"
            }
        } else {
            val cancelResult = pinchStateMachine.cancelAndReset()
            dragEvent = cancelResult.dragEvent
        }

        val telemetry = GestureTestTelemetry(
            handDetected = metrics?.handDetected == true,
            gestureMode = currentMode,
            pinchRatio = metrics?.pinchRatio ?: 1f,
            thumbMiddleRatio = metrics?.thumbMiddleRatio ?: 1f,
            isPinching = isPinching,
            isDragging = isDragging,
            isScrollStill = scrollEval.isStill,
            scrollSpeedNormalized = scrollEval.currentSpeedNormalized,
            smartLikeLatched = likeEval.latchedWaitingRelease,
            lastTriggeredLabel = lastTriggeredLabel
        )

        return ContextGestureResult(
            gestureMode = currentMode,
            cursorPosition = lastCursorPosition,
            handDetected = metrics?.handDetected == true,
            isPinching = isPinching,
            isDragging = isDragging,
            tapPoint = tapPoint,
            dragEvent = dragEvent,
            scrollEvent = if (currentMode == GestureMode.AIR_SCROLL && !likeEval.isCandidateOrHeld) {
                scrollEval.dispatchEvent
            } else {
                null
            },
            likeRequest = likeRequest,
            telemetry = telemetry
        )
    }

    @Synchronized
    fun resetCursorToCenter() {
        lastCursorPosition = NormalizedPoint(0.5f, 0.5f)
    }

    @Synchronized
    fun resetAll() {
        lastCursorPosition = NormalizedPoint(0.5f, 0.5f)
        lastTriggeredLabel = ""
        pinchStateMachine.resetAll()
        scrollStateMachine.reset()
        likeStateMachine.reset()
    }
}
