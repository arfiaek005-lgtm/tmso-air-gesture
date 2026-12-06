package com.example.gestures

import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.SmartPinchConfig

/**
 * Modular contract for gesture recognizers operating purely on normalized 21-point hand landmarks.
 * New gesture recognizers can be registered here without modifying the CameraX pipeline.
 */
interface GestureRecognizer {
    val gestureId: String
    fun evaluate(frame: HandTrackingFrame): Boolean
}

/**
 * Scale-invariant pinch detector comparing thumb tip (#4) and index fingertip (#8)
 * distance relative to the user's hand scale.
 */
object PinchGestureRecognizer : GestureRecognizer {
    override val gestureId: String = "gesture_pinch_click"

    private const val PINCH_TO_PALM_RATIO_THRESHOLD = 0.36f

    override fun evaluate(frame: HandTrackingFrame): Boolean {
        val metrics = HandPostureMetrics.fromFrame(frame) ?: return false
        return metrics.pinchRatio <= PINCH_TO_PALM_RATIO_THRESHOLD
    }

    fun evaluateLandmarks(
        landmarks: List<NormalizedPoint>,
        thresholdRatio: Float = SmartPinchConfig.DEFAULT_ENTER_RATIO
    ): Boolean {
        val metrics = HandPostureMetrics.fromFrame(
            HandTrackingFrame(
                handDetected = landmarks.isNotEmpty(),
                landmarks = landmarks,
                indexFingertip = landmarks.getOrNull(8),
                thumbTip = landmarks.getOrNull(4)
            )
        ) ?: return false
        return metrics.pinchRatio <= thresholdRatio
    }
}

/**
 * Coordinates registered frame-level gesture recognizers over each incoming HandTrackingFrame.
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
