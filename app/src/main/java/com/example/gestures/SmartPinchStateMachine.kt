package com.example.gestures

import com.example.data.DragGestureEvent
import com.example.data.NormalizedPoint
import com.example.data.SmartPinchConfig
import kotlin.math.hypot

/**
 * Output of SmartPinchStateMachine for a single evaluated frame.
 */
data class SmartPinchEvaluation(
    val isPinched: Boolean = false,
    val isDragging: Boolean = false,
    val tapPoint: NormalizedPoint? = null,
    val dragEvent: DragGestureEvent? = null
)

/**
 * Smart Pinch state machine featuring:
 * - Adaptive hand-size normalized threshold
 * - Hysteresis (separate enter and release thresholds)
 * - Short stability validation before engaging
 * - Debouncing & duplicate-click suppression
 * - Smooth drag and long-press transition support
 */
class SmartPinchStateMachine(
    private val dragSlopNormalized: Float = DEFAULT_DRAG_SLOP_NORMALIZED,
    private val minMoveStepNormalized: Float = DEFAULT_MIN_MOVE_STEP_NORMALIZED
) {
    private enum class Phase {
        IDLE,
        CANDIDATE,
        ENGAGED,
        DRAGGING
    }

    private var phase: Phase = Phase.IDLE
    private var candidateSinceMs: Long = 0L
    private var engagedSinceMs: Long = 0L
    private var anchorPoint: NormalizedPoint = NormalizedPoint(0.5f, 0.5f)
    private var lastSentDragPoint: NormalizedPoint = NormalizedPoint(0.5f, 0.5f)
    private var longPressDispatched: Boolean = false
    private var lastClickTimestampMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onFrame(
        handDetected: Boolean,
        pinchRatio: Float,
        cursorPosition: NormalizedPoint,
        timestampMs: Long,
        config: SmartPinchConfig,
        allowEngage: Boolean = true
    ): SmartPinchEvaluation {
        val clean = config.sanitized()
        if (!clean.enabled || !handDetected) {
            return cancelAndReset()
        }

        return when (phase) {
            Phase.IDLE -> {
                if (allowEngage && pinchRatio <= clean.enterThresholdRatio) {
                    phase = Phase.CANDIDATE
                    candidateSinceMs = timestampMs
                    anchorPoint = cursorPosition
                }
                SmartPinchEvaluation()
            }

            Phase.CANDIDATE -> {
                if (pinchRatio > clean.enterThresholdRatio) {
                    // Jitter filtered out before stability duration elapsed
                    phase = Phase.IDLE
                    SmartPinchEvaluation()
                } else if ((timestampMs - candidateSinceMs) >= clean.stabilityDurationMs) {
                    phase = Phase.ENGAGED
                    engagedSinceMs = timestampMs
                    anchorPoint = cursorPosition
                    lastSentDragPoint = cursorPosition
                    longPressDispatched = false
                    SmartPinchEvaluation(isPinched = true)
                } else {
                    SmartPinchEvaluation()
                }
            }

            Phase.ENGAGED -> {
                if (pinchRatio >= clean.releaseThresholdRatio) {
                    val elapsedSinceLastClick = if (lastClickTimestampMs == Long.MIN_VALUE) {
                        Long.MAX_VALUE
                    } else {
                        timestampMs - lastClickTimestampMs
                    }
                    val shouldTap = !longPressDispatched &&
                        elapsedSinceLastClick >= clean.debounceCooldownMs
                    val emittedAnchor = anchorPoint
                    phase = Phase.IDLE
                    longPressDispatched = false
                    if (shouldTap) {
                        lastClickTimestampMs = timestampMs
                        SmartPinchEvaluation(tapPoint = emittedAnchor)
                    } else {
                        SmartPinchEvaluation()
                    }
                } else if (clean.allowDragAndLongPress) {
                    val dragDistance = distance(anchorPoint, cursorPosition)
                    if (dragDistance >= dragSlopNormalized) {
                        phase = Phase.DRAGGING
                        lastSentDragPoint = cursorPosition
                        SmartPinchEvaluation(
                            isPinched = true,
                            isDragging = true,
                            dragEvent = DragGestureEvent.Start(from = anchorPoint, to = cursorPosition)
                        )
                    } else if (!longPressDispatched && (timestampMs - engagedSinceMs) >= clean.longPressThresholdMs) {
                        longPressDispatched = true
                        SmartPinchEvaluation(
                            isPinched = true,
                            dragEvent = DragGestureEvent.LongPress(point = anchorPoint)
                        )
                    } else {
                        SmartPinchEvaluation(isPinched = true)
                    }
                } else {
                    SmartPinchEvaluation(isPinched = true)
                }
            }

            Phase.DRAGGING -> {
                if (pinchRatio >= clean.releaseThresholdRatio) {
                    phase = Phase.IDLE
                    longPressDispatched = false
                    lastClickTimestampMs = timestampMs
                    SmartPinchEvaluation(
                        dragEvent = DragGestureEvent.End(point = cursorPosition)
                    )
                } else {
                    val step = distance(lastSentDragPoint, cursorPosition)
                    val moveEvent = if (step >= minMoveStepNormalized) {
                        lastSentDragPoint = cursorPosition
                        DragGestureEvent.Move(to = cursorPosition)
                    } else {
                        null
                    }
                    SmartPinchEvaluation(
                        isPinched = true,
                        isDragging = true,
                        dragEvent = moveEvent
                    )
                }
            }
        }
    }

    @Synchronized
    fun cancelAndReset(): SmartPinchEvaluation {
        val wasDragging = phase == Phase.DRAGGING
        phase = Phase.IDLE
        candidateSinceMs = 0L
        engagedSinceMs = 0L
        longPressDispatched = false
        return if (wasDragging) {
            SmartPinchEvaluation(dragEvent = DragGestureEvent.Cancel)
        } else {
            SmartPinchEvaluation()
        }
    }

    @Synchronized
    fun isSqueezeStabilizing(): Boolean = phase == Phase.CANDIDATE

    @Synchronized
    fun resetAll() {
        phase = Phase.IDLE
        candidateSinceMs = 0L
        engagedSinceMs = 0L
        longPressDispatched = false
        lastClickTimestampMs = Long.MIN_VALUE
    }

    private fun distance(a: NormalizedPoint, b: NormalizedPoint): Float {
        return hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
    }

    companion object {
        const val DEFAULT_DRAG_SLOP_NORMALIZED = 0.032f
        const val DEFAULT_MIN_MOVE_STEP_NORMALIZED = 0.008f
    }
}
