package com.example.gestures

import com.example.data.SmartLikeConfig
import com.example.data.SmartLikeTrigger

data class SmartLikeEvaluation(
    val isCandidateOrHeld: Boolean = false,
    val latchedWaitingRelease: Boolean = false,
    val triggered: Boolean = false
)

/**
 * Detects the Smart Like gesture (default: Thumb-to-Middle snap with Index free; optional: Thumb Up)
 * and enforces:
 * - Zero overlap with ordinary thumb-index pinch/click
 * - Stability hold before triggering
 * - Single trigger per completed gesture + mandatory clear release before next trigger
 */
class SmartLikeStateMachine {

    private var candidateSinceMs: Long = Long.MIN_VALUE
    private var latchedUntilRelease: Boolean = false
    private var lastTriggerTimestampMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onFrame(
        metrics: HandPostureMetrics?,
        timestampMs: Long,
        config: SmartLikeConfig
    ): SmartLikeEvaluation {
        val clean = config.sanitized()
        if (!clean.enabled || metrics == null || !metrics.handDetected) {
            candidateSinceMs = Long.MIN_VALUE
            latchedUntilRelease = false
            return SmartLikeEvaluation()
        }

        val matches = matchesTrigger(metrics, clean)
        if (!matches) {
            candidateSinceMs = Long.MIN_VALUE
            latchedUntilRelease = false
            return SmartLikeEvaluation()
        }

        if (latchedUntilRelease) {
            return SmartLikeEvaluation(
                isCandidateOrHeld = true,
                latchedWaitingRelease = true
            )
        }

        if (candidateSinceMs == Long.MIN_VALUE) {
            candidateSinceMs = timestampMs
        }

        val heldFor = timestampMs - candidateSinceMs
        if (heldFor < clean.stabilityHoldMs) {
            return SmartLikeEvaluation(isCandidateOrHeld = true)
        }

        val elapsedCooldown = if (lastTriggerTimestampMs == Long.MIN_VALUE) {
            Long.MAX_VALUE
        } else {
            timestampMs - lastTriggerTimestampMs
        }

        // Latch immediately once stability hold completes so the user must cleanly release before another like
        latchedUntilRelease = true
        if (elapsedCooldown < clean.cooldownMs) {
            return SmartLikeEvaluation(
                isCandidateOrHeld = true,
                latchedWaitingRelease = true
            )
        }

        lastTriggerTimestampMs = timestampMs
        return SmartLikeEvaluation(
            isCandidateOrHeld = true,
            latchedWaitingRelease = true,
            triggered = true
        )
    }

    @Synchronized
    fun reset() {
        candidateSinceMs = Long.MIN_VALUE
        latchedUntilRelease = false
        lastTriggerTimestampMs = Long.MIN_VALUE
    }

    private fun matchesTrigger(
        metrics: HandPostureMetrics,
        config: SmartLikeConfig
    ): Boolean {
        return when (config.trigger) {
            SmartLikeTrigger.THUMB_MIDDLE_SNAP -> {
                val safeIndexSeparation = (config.snapThresholdRatio + 0.14f).coerceAtLeast(0.42f)
                metrics.thumbMiddleRatio <= config.snapThresholdRatio &&
                    metrics.pinchRatio >= safeIndexSeparation
            }

            SmartLikeTrigger.THUMB_UP -> {
                metrics.isThumbUpPose
            }

            SmartLikeTrigger.TWO_HAND_HEART -> {
                metrics.isTwoHandHeartPose
            }
        }
    }
}
