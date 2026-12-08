package com.example.gestures

import com.example.data.NormalizedPoint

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
    data object DoubleWink : FaceGestureEvent
    data object SmileGesture : FaceGestureEvent
    data object HeadNod : FaceGestureEvent
}

class FaceGestureEngine(
    private val winkThreshold: Float = 0.32f,
    private val confidenceMin: Float = 0.75f
) {
    private var lastWinkTimestampMs: Long = 0L
    private var winkCountWithinWindow: Int = 0
    private var firstWinkTimeMs: Long = 0L

    fun processFrame(
        frame: FaceTrackingFrame,
        timestampMs: Long
    ): FaceGestureEvent? {
        if (!frame.faceDetected) return null

        val leftWink = frame.leftEyeOpenRatio < winkThreshold && frame.rightEyeOpenRatio > 0.65f
        val rightWink = frame.rightEyeOpenRatio < winkThreshold && frame.leftEyeOpenRatio > 0.65f
        val isWinking = leftWink || rightWink

        if (isWinking && timestampMs - lastWinkTimestampMs > 500L) {
            lastWinkTimestampMs = timestampMs
            if (winkCountWithinWindow == 0) {
                firstWinkTimeMs = timestampMs
                winkCountWithinWindow = 1
                return if (leftWink) FaceGestureEvent.LeftWink else FaceGestureEvent.RightWink
            } else {
                if (timestampMs - firstWinkTimeMs <= 1200L) {
                    winkCountWithinWindow = 0
                    return FaceGestureEvent.DoubleWink
                } else {
                    firstWinkTimeMs = timestampMs
                    winkCountWithinWindow = 1
                    return if (leftWink) FaceGestureEvent.LeftWink else FaceGestureEvent.RightWink
                }
            }
        }

        if (winkCountWithinWindow > 0 && timestampMs - firstWinkTimeMs > 1200L) {
            winkCountWithinWindow = 0
        }

        if (frame.smileRatio > 0.72f) {
            return FaceGestureEvent.SmileGesture
        }

        return null
    }

    fun reset() {
        lastWinkTimestampMs = 0L
        winkCountWithinWindow = 0
        firstWinkTimeMs = 0L
    }
}
