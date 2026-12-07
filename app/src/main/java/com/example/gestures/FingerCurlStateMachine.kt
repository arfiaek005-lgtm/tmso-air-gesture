package com.example.gestures

/**
 * Finger Curl State Machine (V0.6 Intelligent Interaction Upgrade):
 * Detects sequential progressive finger-bending (curling) over time for vertical
 * navigation or secondary actions, with temporal validation and hysteresis to prevent
 * accidental triggers or collisions with Pinch/Smart Glide.
 */
class FingerCurlStateMachine(
    private val curlHoldMs: Long = 180L,
    private val releaseHoldMs: Long = 140L
) {
    private var curlState: CurlState = CurlState.EXTENDED
    private var stateEnteredTimestampMs: Long = 0L
    private var lastTriggeredTimestampMs: Long = 0L

    enum class CurlState {
        EXTENDED,
        CANDIDATE_CURLED,
        CURLED_LATCHED,
        RETURNING
    }

    data class CurlEvaluation(
        val isCurled: Boolean,
        val curlProgress: Float,
        val triggered: Boolean,
        val state: CurlState
    )

    fun onFrame(
        metrics: HandPostureMetrics?,
        timestampMs: Long
    ): CurlEvaluation {
        if (metrics == null || !metrics.handDetected) {
            curlState = CurlState.EXTENDED
            return CurlEvaluation(false, 0f, false, curlState)
        }

        val isCurledPose = metrics.isIndexCurled && metrics.isMiddleCurled && metrics.pinchRatio > 0.40f
        var triggered = false

        when (curlState) {
            CurlState.EXTENDED -> {
                if (isCurledPose) {
                    curlState = CurlState.CANDIDATE_CURLED
                    stateEnteredTimestampMs = timestampMs
                }
            }
            CurlState.CANDIDATE_CURLED -> {
                if (!isCurledPose) {
                    curlState = CurlState.EXTENDED
                } else if (timestampMs - stateEnteredTimestampMs >= curlHoldMs) {
                    curlState = CurlState.CURLED_LATCHED
                    lastTriggeredTimestampMs = timestampMs
                    triggered = true
                }
            }
            CurlState.CURLED_LATCHED -> {
                if (!isCurledPose) {
                    curlState = CurlState.RETURNING
                    stateEnteredTimestampMs = timestampMs
                }
            }
            CurlState.RETURNING -> {
                if (isCurledPose) {
                    curlState = CurlState.CURLED_LATCHED
                } else if (timestampMs - stateEnteredTimestampMs >= releaseHoldMs) {
                    curlState = CurlState.EXTENDED
                }
            }
        }

        val progress = when (curlState) {
            CurlState.EXTENDED -> 0.0f
            CurlState.CANDIDATE_CURLED -> ((timestampMs - stateEnteredTimestampMs).toFloat() / curlHoldMs).coerceIn(0f, 1f)
            CurlState.CURLED_LATCHED -> 1.0f
            CurlState.RETURNING -> 1.0f - ((timestampMs - stateEnteredTimestampMs).toFloat() / releaseHoldMs).coerceIn(0f, 1f)
        }

        return CurlEvaluation(
            isCurled = curlState == CurlState.CURLED_LATCHED || curlState == CurlState.CANDIDATE_CURLED,
            curlProgress = progress,
            triggered = triggered,
            state = curlState
        )
    }

    fun reset() {
        curlState = CurlState.EXTENDED
        stateEnteredTimestampMs = 0L
        lastTriggeredTimestampMs = 0L
    }
}
