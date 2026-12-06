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
    val indexMiddleTipRatio: Float,
    val indexMiddlePipRatio: Float,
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
    val isThumbUpPose: Boolean,
    val isOpenRelaxedPalm: Boolean,
    val isMiddleOnlyScreenOffPose: Boolean,
    val isSmartGlideBasePosture: Boolean,
    val isSmartGlideOccludedCandidate: Boolean,
    val isTwoHandHeartPose: Boolean
) {
    fun matchesScrollActivation(gesture: ScrollActivationGesture): Boolean {
        if (!handDetected) return false
        return when (gesture) {
            ScrollActivationGesture.TWO_FINGER_HOLD -> isSmartGlideBasePosture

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
            ScrollExitGesture.OPEN_PALM_HOLD -> isOpenRelaxedPalm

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
                    indexMiddleTipRatio = 1f,
                    indexMiddlePipRatio = 1f,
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
                    isThumbUpPose = false,
                    isOpenRelaxedPalm = false,
                    isMiddleOnlyScreenOffPose = false,
                    isSmartGlideBasePosture = false,
                    isSmartGlideOccludedCandidate = false,
                    isTwoHandHeartPose = false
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
            val pinchRatio = pinchDist / palmScale
            val thumbMiddleRatio = thumbMiddleDist / palmScale
            val indexMiddleTipRatio = dist(indexTip, middleTip) / palmScale
            val indexMiddlePipRatio = dist(indexPip, middlePip) / palmScale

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

            // Open relaxed palm: all four fingers extended, thumb separated
            val openRelaxedPalm = indexExt &&
                middleExt &&
                ringExt &&
                pinkyExt &&
                pinchRatio > 0.40f

            // Experimental Screen Off pose: middle finger deliberately extended while index, ring, pinky curled
            val middleOnlyScreenOff = middleExt &&
                indexCurled &&
                ringCurled &&
                pinkyCurled &&
                pinchRatio > 0.34f &&
                thumbMiddleRatio > 0.36f &&
                !thumbUp

            // Smart Glide base posture: Index + Middle naturally extended together, Ring + Pinky closed
            val fingersAlignedTogether = indexMiddleTipRatio <= 0.68f || indexMiddlePipRatio <= 0.50f
            val smartGlideBase = indexExt &&
                middleExt &&
                !ringExt &&
                !pinkyExt &&
                fingersAlignedTogether &&
                pinchRatio > 0.38f &&
                thumbMiddleRatio > 0.38f

            // Occlusion tolerance candidate while already in Smart Glide:
            // Middle stays extended, ring/pinky curled, index is not deeply curled away and stays near middle ray
            val indexNotDeepCurled = dist(wrist, indexTip) >= dist(wrist, indexMcp) * 1.12f
            val smartGlideOccluded = middleExt &&
                ringCurled &&
                pinkyCurled &&
                thumbMiddleRatio > 0.36f &&
                indexNotDeepCurled &&
                (indexMiddleTipRatio <= 0.45f || indexMiddlePipRatio <= 0.38f)

            val twoHandHeart = checkTwoHandHeartPose(lm, frame.secondaryLandmarks, palmScale)

            val palmCenter = NormalizedPoint(
                x = ((wrist.x + middleMcp.x) * 0.5f).coerceIn(0f, 1f),
                y = ((wrist.y + middleMcp.y) * 0.5f).coerceIn(0f, 1f)
            )

            return HandPostureMetrics(
                handDetected = true,
                palmScale = palmScale,
                pinchRatio = pinchRatio,
                thumbMiddleRatio = thumbMiddleRatio,
                indexMiddleTipRatio = indexMiddleTipRatio,
                indexMiddlePipRatio = indexMiddlePipRatio,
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
                isThumbUpPose = thumbUp,
                isOpenRelaxedPalm = openRelaxedPalm,
                isMiddleOnlyScreenOffPose = middleOnlyScreenOff,
                isSmartGlideBasePosture = smartGlideBase,
                isSmartGlideOccludedCandidate = smartGlideOccluded,
                isTwoHandHeartPose = twoHandHeart
            )
        }

        private fun checkTwoHandHeartPose(
            primary: List<NormalizedPoint>,
            secondary: List<NormalizedPoint>,
            primaryScale: Float
        ): Boolean {
            if (primary.size <= PINKY_TIP || secondary.size <= PINKY_TIP) return false
            val secWrist = secondary[WRIST]
            val secMiddleMcp = secondary[MIDDLE_MCP]
            val secIndexMcp = secondary[INDEX_MCP]
            val secPinkyMcp = secondary[PINKY_MCP]
            val secScale = dist(secWrist, secMiddleMcp) * 0.78f +
                dist(secIndexMcp, secPinkyMcp) * 0.22f
            if (secScale < MIN_PALM_SCALE) return false

            val avgScale = (primaryScale + secScale) * 0.5f
            val pIndexTip = primary[INDEX_TIP]
            val pThumbTip = primary[THUMB_TIP]
            val sIndexTip = secondary[INDEX_TIP]
            val sThumbTip = secondary[THUMB_TIP]

            // Heart shape: opposing index tips meet near upper arch, thumb tips meet near lower point
            val topArchDistanceRatio = dist(pIndexTip, sIndexTip) / avgScale
            val bottomPointDistanceRatio = dist(pThumbTip, sThumbTip) / avgScale
            val topAboveBottom = ((pIndexTip.y + sIndexTip.y) * 0.5f) + avgScale * 0.12f <
                ((pThumbTip.y + sThumbTip.y) * 0.5f)
            val handsApartAtWrists = dist(primary[WRIST], secWrist) / avgScale > 0.75f

            return topArchDistanceRatio <= 0.75f &&
                bottomPointDistanceRatio <= 0.75f &&
                topAboveBottom &&
                handsApartAtWrists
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
