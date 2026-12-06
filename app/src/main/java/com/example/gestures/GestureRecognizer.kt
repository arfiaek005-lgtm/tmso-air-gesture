package com.example.gestures

import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import kotlin.math.hypot

/**
 * Modular contract for gesture recognizers operating purely on normalized 21-point hand landmarks.
 * New gesture recognizers can be registered here without modifying the CameraX pipeline.
 */
interface GestureRecognizer {
    val gestureId: String
    fun evaluate(frame: HandTrackingFrame): Boolean
}

/**
 * Reliable, scale-invariant pinch detector comparing thumb tip (#4) and index fingertip (#8)
 * distance relative to palm size (wrist #0 to middle finger MCP #9).
 */
object PinchGestureRecognizer : GestureRecognizer {
    override val gestureId: String = "gesture_pinch_click"

    private const val WRIST_INDEX = 0
    private const val THUMB_TIP_INDEX = 4
    private const val INDEX_TIP_INDEX = 8
    private const val MIDDLE_MCP_INDEX = 9
    private const val MIN_PALM_SPAN = 0.03f
    private const val PINCH_TO_PALM_RATIO_THRESHOLD = 0.36f

    override fun evaluate(frame: HandTrackingFrame): Boolean {
        if (!frame.handDetected || frame.landmarks.size <= MIDDLE_MCP_INDEX) return false
        return evaluateLandmarks(frame.landmarks)
    }

    fun evaluateLandmarks(landmarks: List<NormalizedPoint>): Boolean {
        if (landmarks.size <= MIDDLE_MCP_INDEX) return false
        val wrist = landmarks[WRIST_INDEX]
        val thumbTip = landmarks[THUMB_TIP_INDEX]
        val indexTip = landmarks[INDEX_TIP_INDEX]
        val middleMcp = landmarks[MIDDLE_MCP_INDEX]

        val palmSpan = hypot(
            (middleMcp.x - wrist.x).toDouble(),
            (middleMcp.y - wrist.y).toDouble()
        ).toFloat()
        if (palmSpan < MIN_PALM_SPAN) return false

        val pinchDistance = hypot(
            (thumbTip.x - indexTip.x).toDouble(),
            (thumbTip.y - indexTip.y).toDouble()
        ).toFloat()

        return (pinchDistance / palmSpan) <= PINCH_TO_PALM_RATIO_THRESHOLD
    }
}

/**
 * Coordinates registered in-app gesture recognizers over each incoming HandTrackingFrame.
 */
class GesturePipeline(
    private val recognizers: List<GestureRecognizer> = listOf(PinchGestureRecognizer)
) {
    fun evaluateAll(frame: HandTrackingFrame): Map<String, Boolean> {
        return recognizers.associate { recognizer ->
            recognizer.gestureId to recognizer.evaluate(frame)
        }
    }
}
