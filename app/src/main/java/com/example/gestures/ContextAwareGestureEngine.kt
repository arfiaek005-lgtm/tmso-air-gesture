package com.example.gestures

import com.example.cursor.AdaptiveCursorFilter
import com.example.data.AirScrollDispatchEvent
import com.example.data.ContextAwareGestureConfig
import com.example.data.CursorConfig
import com.example.data.DragGestureEvent
import com.example.data.GestureAction
import com.example.data.GestureMode
import com.example.data.GestureState
import com.example.data.GestureTestTelemetry
import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.SmartLikeDispatchRequest
import com.example.data.SystemGestureEvent

data class ContextGestureResult(
    val gestureMode: GestureMode,
    val gestureState: GestureState = GestureState.TRACKING,
    val cursorPosition: NormalizedPoint,
    val handDetected: Boolean,
    val isPinching: Boolean,
    val isDragging: Boolean,
    val tapPoint: NormalizedPoint? = null,
    val dragEvent: DragGestureEvent? = null,
    val scrollEvent: AirScrollDispatchEvent? = null,
    val likeRequest: SmartLikeDispatchRequest? = null,
    val systemGestureEvent: SystemGestureEvent? = null,
    val telemetry: GestureTestTelemetry = GestureTestTelemetry()
)

/**
 * Centralized Gesture State Machine coordinating:
 * - Adaptive smooth cursor tracking (`CURSOR`)
 * - Smart Pinch & Drag (`PINCH`, `DRAG`) with priority protection during active drags
 * - Automatic 2D Smart Glide (`SMART_GLIDE`) with occlusion preservation & return suppression
 * - Dedicated System Gestures (`NOTIFICATION`, `QUICK_SETTINGS`, `SYSTEM_ACTION`)
 * - Smart Like (1-hand & experimental 2-hand heart)
 * - Safe loss recovery (`TEMPORARY_LOST`) and conflict-free cooldowns (`NEUTRAL_COOLDOWN`)
 */
class ContextAwareGestureEngine(
    private val pinchStateMachine: SmartPinchStateMachine = SmartPinchStateMachine(),
    private val glideStateMachine: SmartGlideStateMachine = SmartGlideStateMachine(),
    private val likeStateMachine: SmartLikeStateMachine = SmartLikeStateMachine(),
    private val systemGestureRecognizer: SystemGestureRecognizer = SystemGestureRecognizer(),
    private val cursorFilter: AdaptiveCursorFilter = AdaptiveCursorFilter()
) {
    private var lastTriggeredLabel: String = ""
    private var hasSeenHand: Boolean = false
    private var wasPinchingOrDragging: Boolean = false
    private var wasGlideActive: Boolean = false
    private var neutralCooldownUntilMs: Long = Long.MIN_VALUE
    private var glideExitGuardUntilMs: Long = Long.MIN_VALUE
    private var lastSystemActionState: GestureState = GestureState.NEUTRAL_COOLDOWN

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

        // Case 1: Tracking lost or invalid frame -> safe TEMPORARY_LOST without cursor jump
        if (metrics == null || !metrics.handDetected) {
            val heldCursor = cursorFilter.onTrackingLost(timestampMs)
            val cancelResult = pinchStateMachine.cancelAndReset()
            wasPinchingOrDragging = false
            glideStateMachine.onFrame(metrics = null, timestampMs = timestampMs, config = cleanConfig.scrollConfig)
            likeStateMachine.onFrame(metrics = null, timestampMs = timestampMs, config = cleanConfig.likeConfig)
            systemGestureRecognizer.onFrame(metrics = null, timestampMs = timestampMs, config = cleanConfig.systemGesturesConfig)
            val lostState = if (hasSeenHand) GestureState.TEMPORARY_LOST else GestureState.TRACKING
            return ContextGestureResult(
                gestureMode = if (wasGlideActive) GestureMode.AIR_SCROLL else GestureMode.POINTER,
                gestureState = lostState,
                cursorPosition = heldCursor,
                handDetected = false,
                isPinching = false,
                isDragging = false,
                dragEvent = cancelResult.dragEvent,
                telemetry = GestureTestTelemetry(
                    handDetected = false,
                    gestureMode = if (wasGlideActive) GestureMode.AIR_SCROLL else GestureMode.POINTER,
                    gestureState = lostState,
                    lastTriggeredLabel = lastTriggeredLabel
                )
            )
        }

        hasSeenHand = true
        val inNeutralCooldown = neutralCooldownUntilMs != Long.MIN_VALUE &&
            timestampMs < neutralCooldownUntilMs
        val inGlideExitGuard = glideExitGuardUntilMs != Long.MIN_VALUE &&
            timestampMs < glideExitGuardUntilMs

        // Priority 1: Active Drag or Engaged Pinch continues without interference
        var systemEval = SystemGestureEvaluation()
        if (!wasPinchingOrDragging && !wasGlideActive && !inGlideExitGuard) {
            systemEval = systemGestureRecognizer.onFrame(
                metrics = metrics,
                timestampMs = timestampMs,
                config = cleanConfig.systemGesturesConfig,
                suppressedByActiveDrag = false
            )
        } else {
            systemGestureRecognizer.onFrame(
                metrics = null,
                timestampMs = timestampMs,
                config = cleanConfig.systemGesturesConfig,
                suppressedByActiveDrag = true
            )
        }

        if (systemEval.event != null) {
            neutralCooldownUntilMs = timestampMs + SYSTEM_ACTION_COOLDOWN_MS
            lastSystemActionState = systemEval.activeState ?: GestureState.SYSTEM_ACTION
            lastTriggeredLabel = when (systemEval.event) {
                SystemGestureEvent.OpenNotifications -> "Notification Shade"
                SystemGestureEvent.OpenQuickSettings -> "Quick Settings"
                SystemGestureEvent.ScreenOff -> "Screen Off (Experimental)"
            }
            val cancelPinch = pinchStateMachine.cancelAndReset()
            wasPinchingOrDragging = false
            glideStateMachine.forceExit()
            wasGlideActive = false

            return ContextGestureResult(
                gestureMode = GestureMode.POINTER,
                gestureState = lastSystemActionState,
                cursorPosition = cursorFilter.currentPosition(),
                handDetected = true,
                isPinching = false,
                isDragging = false,
                dragEvent = cancelPinch.dragEvent,
                systemGestureEvent = systemEval.event,
                telemetry = GestureTestTelemetry(
                    handDetected = true,
                    gestureMode = GestureMode.POINTER,
                    gestureState = lastSystemActionState,
                    pinchRatio = metrics.pinchRatio,
                    thumbMiddleRatio = metrics.thumbMiddleRatio,
                    lastTriggeredLabel = lastTriggeredLabel
                )
            )
        }

        // Priority 2: Smart Glide 2D (blocked during active drag, system gesture hold, or post-action cooldown)
        val scrollAllowed = cleanConfig.isAirScrollAllowedForApp(activePackageName)
        val glideEval = if (wasPinchingOrDragging) {
            SmartGlideEvaluation(isGlideActive = false)
        } else {
            glideStateMachine.onFrame(
                metrics = metrics,
                timestampMs = timestampMs,
                config = cleanConfig.scrollConfig,
                allowedInCurrentApp = scrollAllowed,
                blockActivation = systemEval.holdingGesture || inNeutralCooldown
            )
        }

        wasGlideActive = glideEval.isGlideActive
        if (glideEval.transitionActivated) {
            lastTriggeredLabel = "Smart Glide 2D Active"
        } else if (glideEval.transitionDeactivated) {
            glideExitGuardUntilMs = timestampMs + GLIDE_EXIT_SYSTEM_GUARD_MS
            lastTriggeredLabel = "Cursor Mode"
        }

        val currentMode = if (glideEval.isGlideActive) GestureMode.AIR_SCROLL else GestureMode.POINTER

        // Priority 3: Smart Like (suppressed during active drag, Smart Glide, or system gesture holds)
        val likeEval = if (
            wasPinchingOrDragging ||
            glideEval.isGlideActive ||
            glideEval.holdingActivationOrExit ||
            systemEval.holdingGesture ||
            inNeutralCooldown
        ) {
            likeStateMachine.onFrame(metrics = null, timestampMs = timestampMs, config = cleanConfig.likeConfig)
        } else {
            likeStateMachine.onFrame(metrics = metrics, timestampMs = timestampMs, config = cleanConfig.likeConfig)
        }

        val resolvedLikeAction = cleanConfig.resolveLikeAction(activePackageName)
        val likeRequest = if (likeEval.triggered && resolvedLikeAction != GestureAction.NONE) {
            lastTriggeredLabel = "Smart Like (${resolvedLikeAction.key})"
            neutralCooldownUntilMs = timestampMs + LIKE_COOLDOWN_MS
            lastSystemActionState = GestureState.NEUTRAL_COOLDOWN
            SmartLikeDispatchRequest(
                targetPackageName = activePackageName,
                action = resolvedLikeAction,
                cursorPoint = cursorFilter.currentPosition(),
                preferAccessibilityNode = cleanConfig.likeConfig.preferAccessibilityNode,
                allowVideoDoubleTapFallback = cleanConfig.likeConfig.allowDoubleTapFallbackOnVideoApps
            )
        } else {
            null
        }

        // Priority 4: Cursor Movement + Smart Pinch / Drag
        var tapPoint: NormalizedPoint? = null
        var dragEvent: DragGestureEvent? = null
        var isPinching = false
        var isDragging = false

        val suppressPointerForOtherGesture = currentMode == GestureMode.AIR_SCROLL ||
            glideEval.holdingActivationOrExit ||
            likeEval.isCandidateOrHeld ||
            systemEval.holdingGesture ||
            inNeutralCooldown

        if (suppressPointerForOtherGesture) {
            val cancelResult = pinchStateMachine.cancelAndReset()
            dragEvent = cancelResult.dragEvent
            wasPinchingOrDragging = false
        } else {
            val squeezeFactor = if (pinchStateMachine.isSqueezeStabilizing()) 0.45f else 1f
            val updatedCursor = cursorFilter.update(
                fingertip = metrics.indexTip,
                timestampMs = timestampMs,
                config = cursorConfig,
                alreadyMirrored = alreadyMirrored,
                squeezeDampingFactor = squeezeFactor
            )

            val allowPinchEngage = !metrics.isSmartGlideBasePosture &&
                !metrics.isOpenRelaxedPalm &&
                !metrics.isMiddleOnlyScreenOffPose

            val pinchEval = pinchStateMachine.onFrame(
                handDetected = true,
                pinchRatio = metrics.pinchRatio,
                cursorPosition = updatedCursor,
                timestampMs = timestampMs,
                config = cleanConfig.pinchConfig,
                allowEngage = allowPinchEngage
            )
            isPinching = pinchEval.isPinched
            isDragging = pinchEval.isDragging
            tapPoint = pinchEval.tapPoint
            dragEvent = pinchEval.dragEvent
            wasPinchingOrDragging = isPinching || isDragging

            when {
                tapPoint != null -> lastTriggeredLabel = "Smart Pinch Tap"
                dragEvent is DragGestureEvent.LongPress -> lastTriggeredLabel = "Long Press"
                dragEvent is DragGestureEvent.Start -> lastTriggeredLabel = "Drag Started"
                dragEvent is DragGestureEvent.End -> lastTriggeredLabel = "Drag Completed"
            }
        }

        val resolvedState = when {
            inNeutralCooldown -> GestureState.NEUTRAL_COOLDOWN
            isDragging -> GestureState.DRAG
            isPinching -> GestureState.PINCH
            currentMode == GestureMode.AIR_SCROLL -> GestureState.SMART_GLIDE
            else -> GestureState.CURSOR
        }

        val telemetry = GestureTestTelemetry(
            handDetected = true,
            gestureMode = currentMode,
            gestureState = resolvedState,
            pinchRatio = metrics.pinchRatio,
            thumbMiddleRatio = metrics.thumbMiddleRatio,
            isPinching = isPinching,
            isDragging = isDragging,
            isScrollStill = glideEval.isStill,
            scrollSpeedNormalized = glideEval.currentSpeedNormalized,
            isReturnSuppressed = glideEval.isReturnSuppressed,
            isOcclusionHold = glideEval.isOcclusionHold,
            smartLikeLatched = likeEval.latchedWaitingRelease,
            lastTriggeredLabel = lastTriggeredLabel
        )

        return ContextGestureResult(
            gestureMode = currentMode,
            gestureState = resolvedState,
            cursorPosition = cursorFilter.currentPosition(),
            handDetected = true,
            isPinching = isPinching,
            isDragging = isDragging,
            tapPoint = tapPoint,
            dragEvent = dragEvent,
            scrollEvent = if (currentMode == GestureMode.AIR_SCROLL && !likeEval.isCandidateOrHeld) {
                glideEval.dispatchEvent
            } else {
                null
            },
            likeRequest = likeRequest,
            telemetry = telemetry
        )
    }

    @Synchronized
    fun resetCursorToCenter() {
        cursorFilter.resetToCenter()
    }

    @Synchronized
    fun resetAll() {
        cursorFilter.resetToCenter()
        lastTriggeredLabel = ""
        hasSeenHand = false
        wasPinchingOrDragging = false
        wasGlideActive = false
        neutralCooldownUntilMs = Long.MIN_VALUE
        glideExitGuardUntilMs = Long.MIN_VALUE
        pinchStateMachine.resetAll()
        glideStateMachine.reset()
        likeStateMachine.reset()
        systemGestureRecognizer.reset()
    }

    companion object {
        private const val SYSTEM_ACTION_COOLDOWN_MS = 550L
        private const val LIKE_COOLDOWN_MS = 220L
        private const val GLIDE_EXIT_SYSTEM_GUARD_MS = 320L
    }
}
