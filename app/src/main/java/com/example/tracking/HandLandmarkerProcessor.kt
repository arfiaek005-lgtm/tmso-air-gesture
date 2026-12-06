package com.example.tracking

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.gestures.GesturePipeline
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlin.math.hypot

/**
 * Standard 21-landmark MediaPipe hand skeletal connection pairs for overlay rendering.
 */
object HandSkeleton {
    const val THUMB_TIP_INDEX = 4
    const val INDEX_TIP_INDEX = 8

    val connections: List<Pair<Int, Int>> = listOf(
        0 to 1, 1 to 2, 2 to 3, 3 to 4,         // Thumb
        0 to 5, 5 to 6, 6 to 7, 7 to 8,         // Index
        5 to 9, 9 to 10, 10 to 11, 11 to 12,    // Middle
        9 to 13, 13 to 14, 14 to 15, 15 to 16,  // Ring
        13 to 17, 0 to 17, 17 to 18, 18 to 19, 19 to 20 // Pinky & Palm
    )
}

/**
 * On-device MediaPipe Hand Landmarker wrapper.
 * Runs strictly locally using the bundled hand_landmarker.task asset.
 * Defaults to lightweight single-hand detection (numHands = 1) and supports opt-in
 * two-hand mode with stable primary-hand tracking association for experimental features.
 */
class HandLandmarkerProcessor(
    context: Context,
    private val gesturePipeline: GesturePipeline = GesturePipeline(),
    initialTwoHandMode: Boolean = false
) : AutoCloseable {

    private val appContext = context.applicationContext
    private var twoHandEnabled: Boolean = initialTwoHandMode
    private var handLandmarker: HandLandmarker = createLandmarker(if (initialTwoHandMode) 2 else 1)
    private var lastPrimaryWrist: NormalizedPoint? = null

    private fun createLandmarker(numHands: Int): HandLandmarker {
        val baseOptions = BaseOptions.builder()
            .setModelAssetPath(MODEL_ASSET_PATH)
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setNumHands(numHands.coerceIn(1, 2))
            .setMinHandDetectionConfidence(0.5f)
            .setMinHandPresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()

        return HandLandmarker.createFromOptions(appContext, options)
    }

    @Synchronized
    fun setTwoHandEnabled(enabled: Boolean) {
        if (enabled == twoHandEnabled) return
        val next = createLandmarker(if (enabled) 2 else 1)
        try {
            handLandmarker.close()
        } catch (_: Throwable) {
        }
        handLandmarker = next
        twoHandEnabled = enabled
        if (!enabled) {
            lastPrimaryWrist = null
        }
    }

    @Synchronized
    fun processBitmap(bitmap: Bitmap): HandTrackingFrame {
        val startMs = SystemClock.uptimeMillis()
        val mpImage = BitmapImageBuilder(bitmap).build()
        val result = handLandmarker.detect(mpImage)
        val elapsedMs = SystemClock.uptimeMillis() - startMs

        val allHands = result.landmarks()
        if (allHands.isNullOrEmpty() || allHands.first().isEmpty()) {
            lastPrimaryWrist = null
            return HandTrackingFrame(
                handDetected = false,
                frameWidth = bitmap.width,
                frameHeight = bitmap.height,
                inferenceTimeMs = elapsedMs
            )
        }

        val mappedHands = allHands.filter { it.isNotEmpty() }.map { hand ->
            hand.map { lm ->
                NormalizedPoint(
                    x = lm.x().coerceIn(0f, 1f),
                    y = lm.y().coerceIn(0f, 1f),
                    z = lm.z()
                )
            }
        }

        // Preserve consistent primary-hand association so multi-hand detection never flips primary cursor hand
        val primaryIdx = choosePrimaryHandIndex(mappedHands)
        val points = mappedHands[primaryIdx]
        val secondaryPoints = mappedHands.getOrNull(if (primaryIdx == 0) 1 else 0).orEmpty()
        lastPrimaryWrist = points.firstOrNull()

        val rawFrame = HandTrackingFrame(
            handDetected = true,
            landmarks = points,
            secondaryLandmarks = secondaryPoints,
            indexFingertip = points.getOrNull(HandSkeleton.INDEX_TIP_INDEX),
            thumbTip = points.getOrNull(HandSkeleton.THUMB_TIP_INDEX),
            frameWidth = bitmap.width,
            frameHeight = bitmap.height,
            inferenceTimeMs = elapsedMs
        )

        val gestures = gesturePipeline.evaluateAll(rawFrame)
        return rawFrame.copy(
            pinchDetected = gestures["gesture_pinch_click"] == true
        )
    }

    private fun choosePrimaryHandIndex(hands: List<List<NormalizedPoint>>): Int {
        if (hands.size <= 1) return 0
        val prevWrist = lastPrimaryWrist ?: return 0
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        hands.forEachIndexed { index, landmarks ->
            val wrist = landmarks.firstOrNull() ?: return@forEachIndexed
            val d = hypot((wrist.x - prevWrist.x).toDouble(), (wrist.y - prevWrist.y).toDouble()).toFloat()
            if (d < bestDist) {
                bestDist = d
                bestIdx = index
            }
        }
        return bestIdx
    }

    @Synchronized
    override fun close() {
        handLandmarker.close()
    }

    companion object {
        const val MODEL_ASSET_PATH = "hand_landmarker.task"
    }
}
