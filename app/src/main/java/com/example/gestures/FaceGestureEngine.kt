package com.example.gestures

import com.example.data.NormalizedPoint

/**
 * Face Gesture Engine Foundation (V0.6 Intelligent Interaction Upgrade):
 * Modular architecture for local, on-device facial landmark detection, wink/smile analysis,
 * and extensible face gesture definition. Processes 100% locally with zero server uploads.
 */
data class FaceTrackingFrame(
    val faceDetected: Boolean = false,
    val faceLandmarks: List<NormalizedPoint> = emptyList(),
    val leftEyeOpenRatio: Float = 1.0f,
    val rightEyeOpenRatio: Float = 1.0f,
    val smileRatio: Float = 0.0f,
    val headPitch: Float = 0.0f,
    val headYaw: Float = 0.0f,
    val inferenceTimeMs: Long = 0L
)

sealed interface FaceGestureEvent {
    data object LeftWink : FaceGestureEvent
    data object RightWink : FaceGestureEvent
    data object SmileGesture : FaceGestureEvent
    data object HeadNod : FaceGestureEvent
}

class FaceGestureEngine(
    private val winkThreshold: Float = 0.32f,
    private val confidenceMin: Float = 0.75f
) {
    private var lastWinkTimestampMs: Long = 0L

    fun processFrame(
        frame: FaceTrackingFrame,
        timestampMs: Long
    ): FaceGestureEvent? {
        if (!frame.faceDetected) return null

        // Detect wink if one eye closed while other remains open
        val leftWink = frame.leftEyeOpenRatio < winkThreshold && frame.rightEyeOpenRatio > 0.65f
        val rightWink = frame.rightEyeOpenRatio < winkThreshold && frame.leftEyeOpenRatio > 0.65f

        if (timestampMs - lastWinkTimestampMs > 800L) {
            if (leftWink) {
                lastWinkTimestampMs = timestampMs
                return FaceGestureEvent.LeftWink
            }
            if (rightWink) {
                lastWinkTimestampMs = timestampMs
                return FaceGestureEvent.RightWink
            }
        }

        if (frame.smileRatio > 0.72f) {
            return FaceGestureEvent.SmileGesture
        }

        return null
    }

    fun reset() {
        lastWinkTimestampMs = 0L
    }
}
