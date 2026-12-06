package com.example.gestures

import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.ScrollActivationGesture
import com.example.data.ScrollExitGesture
import kotlin.math.hypot

/**
 * Computed once per incoming hand tracking frame with minimal overhead.
 * All ratios are normalized by the user's hand scale so thresholds adapt to hand size and distance.
 */
data class HandPostureMetrics(
    val handDetected: Boolean,
    val palmScale: Float,
    val pinchRatio: Float,
    val thumbMiddleRatio: Float,
    val indexTip: NormalizedPoint,
    val palmCenter: NormalizedPoint,
    val isIndexExtended: Boolean,
    val isMiddleExtended: Boolean,
    val isRingExtended: Boolean,
    val isPinkyExtended: Boolean,
    val isIndexCurled: Boolean,
    val isMiddleCurled: Boolean,
    val isRingCurled: Boolean,
    val isPinkyCurled: Boolean,
    val isThumbUpPose: Boolean
) {
    fun matchesScrollActivation(gesture: ScrollActivationGesture): Boolean {
        if (!handDetected) return false
        return when (gesture) {
            ScrollActivationGesture.TWO_FINGER_HOLD ->
                isIndexExtended &&
                    isMiddleExtended &&
                    !isRingExtended &&
                    !isPinkyExtended &&
                    pinchRatio > 0.42f &&
                    thumbMiddleRatio > 0.42f

            ScrollActivationGesture.THREE_FINGER_HOLD ->
                isIndexExtended &&
                    isMiddleExtended &&
                    isRingExtended &&
                    !isPinkyExtended &&
                    pinchRatio > 0.42f
        }
    }

    fun matchesScrollExit(gesture: ScrollExitGesture): Boolean {
        if (!handDetected) return false
        return when (gesture) {
            ScrollExitGesture.OPEN_PALM_HOLD ->
                isIndexExtended &&
                    isMiddleExtended &&
                    isRingExtended &&
                    isPinkyExtended &&
                    pinchRatio > 0.42f

            ScrollExitGesture.CLOSED_FIST_HOLD ->
                isIndexCurled &&
                    isMiddleCurled &&
                    isRingCurled &&
                    isPinkyCurled &&
                    !isThumbUpPose
        }
    }

    companion object {
        private const val WRIST = 0
        private const val THUMB_IP = 3
        private const val THUMB_TIP = 4
        private const val INDEX_MCP = 5
        private const val INDEX_PIP = 6
        private const val INDEX_TIP = 8
        private const val MIDDLE_MCP = 9
        private const val MIDDLE_PIP = 10
        private const val MIDDLE_TIP = 12
        private const val RING_PIP = 14
        private const val RING_TIP = 16
        private const val PINKY_MCP = 17
        private const val PINKY_PIP = 18
        private const val PINKY_TIP = 20
        private const val MIN_PALM_SCALE = 0.03f

        fun fromFrame(frame: HandTrackingFrame): HandPostureMetrics? {
            if (!frame.handDetected) return null
            val lm = frame.landmarks
            if (lm.size <= PINKY_TIP) {
                val indexTip = frame.indexFingertip ?: return null
                val thumbTip = frame.thumbTip
                val fallbackPinchRatio = if (thumbTip != null) {
                    dist(thumbTip, indexTip) / 0.18f
                } else {
                    1f
                }
                return HandPostureMetrics(
                    handDetected = true,
                    palmScale = 0.18f,
                    pinchRatio = fallbackPinchRatio,
                    thumbMiddleRatio = 1f,
                    indexTip = indexTip,
                    palmCenter = indexTip,
                    isIndexExtended = true,
                    isMiddleExtended = false,
                    isRingExtended = false,
                    isPinkyExtended = false,
                    isIndexCurled = false,
                    isMiddleCurled = true,
                    isRingCurled = true,
                    isPinkyCurled = true,
                    isThumbUpPose = false
                )
            }

            val wrist = lm[WRIST]
            val thumbIp = lm[THUMB_IP]
            val thumbTip = lm[THUMB_TIP]
            val indexMcp = lm[INDEX_MCP]
            val indexPip = lm[INDEX_PIP]
            val indexTip = lm[INDEX_TIP]
            val middleMcp = lm[MIDDLE_MCP]
            val middlePip = lm[MIDDLE_PIP]
            val middleTip = lm[MIDDLE_TIP]
            val ringPip = lm[RING_PIP]
            val ringTip = lm[RING_TIP]
            val pinkyMcp = lm[PINKY_MCP]
            val pinkyPip = lm[PINKY_PIP]
            val pinkyTip = lm[PINKY_TIP]

            val palmLength = dist(wrist, middleMcp)
            val palmWidth = dist(indexMcp, pinkyMcp)
            val palmScale = palmLength * 0.78f + palmWidth * 0.22f
            if (palmScale < MIN_PALM_SCALE) return null

            val pinchDist = dist(thumbTip, indexTip)
            val thumbMiddleDist = dist(thumbTip, middleTip)

            val indexExt = isFingerExtended(wrist, indexPip, indexTip)
            val middleExt = isFingerExtended(wrist, middlePip, middleTip)
            val ringExt = isFingerExtended(wrist, ringPip, ringTip)
            val pinkyExt = isFingerExtended(wrist, pinkyPip, pinkyTip)

            val indexCurled = isFingerCurled(wrist, indexPip, indexTip)
            val middleCurled = isFingerCurled(wrist, middlePip, middleTip)
            val ringCurled = isFingerCurled(wrist, ringPip, ringTip)
            val pinkyCurled = isFingerCurled(wrist, pinkyPip, pinkyTip)

            val thumbUp = indexCurled &&
                middleCurled &&
                ringCurled &&
                pinkyCurled &&
                (wrist.y - thumbTip.y) > palmScale * 0.58f &&
                (thumbIp.y - thumbTip.y) > palmScale * 0.10f &&
                (indexMcp.y - thumbTip.y) > palmScale * 0.16f

            val palmCenter = NormalizedPoint(
                x = ((wrist.x + middleMcp.x) * 0.5f).coerceIn(0f, 1f),
                y = ((wrist.y + middleMcp.y) * 0.5f).coerceIn(0f, 1f)
            )

            return HandPostureMetrics(
                handDetected = true,
                palmScale = palmScale,
                pinchRatio = pinchDist / palmScale,
                thumbMiddleRatio = thumbMiddleDist / palmScale,
                indexTip = indexTip,
                palmCenter = palmCenter,
                isIndexExtended = indexExt,
                isMiddleExtended = middleExt,
                isRingExtended = ringExt,
                isPinkyExtended = pinkyExt,
                isIndexCurled = indexCurled,
                isMiddleCurled = middleCurled,
                isRingCurled = ringCurled,
                isPinkyCurled = pinkyCurled,
                isThumbUpPose = thumbUp
            )
        }

        private fun isFingerExtended(
            wrist: NormalizedPoint,
            pip: NormalizedPoint,
            tip: NormalizedPoint
        ): Boolean {
            return dist(wrist, tip) > dist(wrist, pip) * 1.12f
        }

        private fun isFingerCurled(
            wrist: NormalizedPoint,
            pip: NormalizedPoint,
            tip: NormalizedPoint
        ): Boolean {
            return dist(wrist, tip) < dist(wrist, pip) * 1.04f
        }

        private fun dist(a: NormalizedPoint, b: NormalizedPoint): Float {
            return hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
        }
    }
}
