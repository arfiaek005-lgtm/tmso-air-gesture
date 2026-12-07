package com.example.gestures

import com.example.data.AirScrollConfig
import com.example.data.AirScrollDispatchEvent
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

data class SmartGlideEvaluation(
    val isGlideActive: Boolean,
    val transitionActivated: Boolean = false,
    val transitionDeactivated: Boolean = false,
    val holdingActivationOrExit: Boolean = false,
    val isStill: Boolean = true,
    val isReturnSuppressed: Boolean = false,
    val isOcclusionHold: Boolean = false,
    val currentSpeedNormalized: Float = 0f,
    val dispatchEvent: AirScrollDispatchEvent? = null
)

/**
 * Advanced 2D Smart Glide engine supporting:
 * - Automatic natural recognition when Index + Middle fingers extend together (no separate hold trigger needed)
 * - Optional legacy Hybrid Hold mode when `autoGlideEnabled == false`
 * - Vertical, horizontal, and diagonal 2D scrolling
 * - Index-behind-middle temporal occlusion preservation
 * - Natural Return-Movement Intelligence (suppresses accidental counter-scrolls while hand returns to neutral,
 *   re-arming cleanly upon stillness stabilization, return-envelope exit, timeout, or decisive fast reverse)
 * - Slow comment-reading precision vs. fast feed browsing + controlled momentum that halts on stillness
 */
class SmartGlideStateMachine(
    private val minDispatchIntervalMs: Long = DEFAULT_DISPATCH_INTERVAL_MS,
    private val transitionCooldownMs: Long = DEFAULT_TRANSITION_COOLDOWN_MS,
    private val autoEnterStabilityMs: Long = DEFAULT_AUTO_ENTER_STABILITY_MS,
    private val autoExitStabilityMs: Long = DEFAULT_AUTO_EXIT_STABILITY_MS,
    private val occlusionHoldMaxMs: Long = DEFAULT_OCCLUSION_HOLD_MS
) {
    private var glideActive: Boolean = false
    private var enterSinceMs: Long = Long.MIN_VALUE
    private var exitSinceMs: Long = Long.MIN_VALUE
    private var occlusionStartedMs: Long = Long.MIN_VALUE
    private var lastTransitionMs: Long = Long.MIN_VALUE

    private var smoothedPalmX: Float? = null
    private var smoothedPalmY: Float? = null
    private var referencePalmX: Float? = null
    private var referencePalmY: Float? = null
    private var lastSampleTimestampMs: Long = Long.MIN_VALUE
    private var lastDispatchTimestampMs: Long = Long.MIN_VALUE

    // Return-Movement Intelligence tracking
    private var stillSinceMs: Long = Long.MIN_VALUE
    private var activeStrokeDirX: Float = 0f
    private var activeStrokeDirY: Float = 0f
    private var strokeOriginX: Float = 0.5f
    private var strokeOriginY: Float = 0.5f
    private var activeStrokeSpan: Float = 0f
    private var lastActiveStrokeSpeed: Float = 0f
    private var lastActiveStrokeMs: Long = Long.MIN_VALUE
    private var returnSuppressedActive: Boolean = false

    // Controlled momentum carry (cancels immediately on stillness, reversal, or posture exit)
    private var momentumDx: Float = 0f
    private var momentumDy: Float = 0f
    private var momentumTicksRemaining: Int = 0

    @Synchronized
    fun onFrame(
        metrics: HandPostureMetrics?,
        timestampMs: Long,
        config: AirScrollConfig,
        allowedInCurrentApp: Boolean = true,
        blockActivation: Boolean = false
    ): SmartGlideEvaluation {
        val clean = config.sanitized()
        if (!clean.enabled || !allowedInCurrentApp) {
            val wasActive = glideActive
            reset()
            return SmartGlideEvaluation(
                isGlideActive = false,
                transitionDeactivated = wasActive
            )
        }

        if (metrics == null || !metrics.handDetected) {
            clearTransientTrackingOnLoss()
            return SmartGlideEvaluation(isGlideActive = glideActive)
        }

        val inCooldown = lastTransitionMs != Long.MIN_VALUE &&
            (timestampMs - lastTransitionMs) < transitionCooldownMs

        if (clean.autoGlideEnabled) {
            val transitionResult = evaluateAutoPosture(metrics, timestampMs, inCooldown, blockActivation)
            if (transitionResult != null) return transitionResult
        } else {
            val hybridResult = evaluateLegacyHoldPosture(metrics, timestampMs, clean, inCooldown, blockActivation)
            if (hybridResult != null) return hybridResult
        }

        return evaluateMotionAndDispatch(metrics, timestampMs, clean, isOccludedHold = occlusionStartedMs != Long.MIN_VALUE)
    }

    private fun evaluateAutoPosture(
        metrics: HandPostureMetrics,
        timestampMs: Long,
        inCooldown: Boolean,
        blockActivation: Boolean
    ): SmartGlideEvaluation? {
        if (!glideActive) {
            if (!blockActivation && !inCooldown && metrics.isSmartGlideBasePosture) {
                if (enterSinceMs == Long.MIN_VALUE) {
                    enterSinceMs = timestampMs
                }
                if ((timestampMs - enterSinceMs) >= autoEnterStabilityMs) {
                    activateGlide(metrics, timestampMs)
                    return SmartGlideEvaluation(
                        isGlideActive = true,
                        transitionActivated = true
                    )
                }
                return SmartGlideEvaluation(
                    isGlideActive = false,
                    holdingActivationOrExit = true
                )
            } else {
                enterSinceMs = Long.MIN_VALUE
                return SmartGlideEvaluation(isGlideActive = false)
            }
        }

        // Currently in automatic Smart Glide:
        // Maintain cleanly on base posture, or tolerate brief index-behind-middle occlusion.
        if (metrics.isSmartGlideBasePosture) {
            exitSinceMs = Long.MIN_VALUE
            occlusionStartedMs = Long.MIN_VALUE
            return null
        }

        if (metrics.isSmartGlideOccludedCandidate) {
            exitSinceMs = Long.MIN_VALUE
            if (occlusionStartedMs == Long.MIN_VALUE) {
                occlusionStartedMs = timestampMs
            }
            if ((timestampMs - occlusionStartedMs) <= occlusionHoldMaxMs) {
                return null
            }
        } else {
            occlusionStartedMs = Long.MIN_VALUE
        }

        // Posture clearly switched away (e.g., cursor 1-finger, open palm, fist): validate brief exit stability
        if (exitSinceMs == Long.MIN_VALUE) {
            exitSinceMs = timestampMs
        }
        // Pause motion ticks while transitioning out so cursor transition stays smooth
        momentumTicksRemaining = 0
        if ((timestampMs - exitSinceMs) >= autoExitStabilityMs) {
            deactivateGlide(timestampMs)
            return SmartGlideEvaluation(
                isGlideActive = false,
                transitionDeactivated = true
            )
        }

        return SmartGlideEvaluation(
            isGlideActive = true,
            isStill = true
        )
    }

    private fun evaluateLegacyHoldPosture(
        metrics: HandPostureMetrics,
        timestampMs: Long,
        clean: AirScrollConfig,
        inCooldown: Boolean,
        blockActivation: Boolean
    ): SmartGlideEvaluation? {
        if (!glideActive) {
            if (!blockActivation && !inCooldown && metrics.matchesScrollActivation(clean.activationGesture)) {
                if (enterSinceMs == Long.MIN_VALUE) {
                    enterSinceMs = timestampMs
                }
                if ((timestampMs - enterSinceMs) >= clean.activationHoldMs) {
                    activateGlide(metrics, timestampMs)
                    return SmartGlideEvaluation(
                        isGlideActive = true,
                        transitionActivated = true,
                        holdingActivationOrExit = true
                    )
                }
                return SmartGlideEvaluation(
                    isGlideActive = false,
                    holdingActivationOrExit = true
                )
            } else {
                enterSinceMs = Long.MIN_VALUE
                return SmartGlideEvaluation(isGlideActive = false)
            }
        }

        if (!inCooldown && metrics.matchesScrollExit(clean.exitGesture)) {
            if (exitSinceMs == Long.MIN_VALUE) {
                exitSinceMs = timestampMs
            }
            if ((timestampMs - exitSinceMs) >= clean.exitHoldMs) {
                deactivateGlide(timestampMs)
                return SmartGlideEvaluation(
                    isGlideActive = false,
                    transitionDeactivated = true,
                    holdingActivationOrExit = true
                )
            }
            referencePalmX = metrics.palmCenter.x
            referencePalmY = metrics.palmCenter.y
            smoothedPalmX = metrics.palmCenter.x
            smoothedPalmY = metrics.palmCenter.y
            lastSampleTimestampMs = timestampMs
            momentumTicksRemaining = 0
            return SmartGlideEvaluation(
                isGlideActive = true,
                holdingActivationOrExit = true
            )
        } else {
            exitSinceMs = Long.MIN_VALUE
        }
        return null
    }

    private fun evaluateMotionAndDispatch(
        metrics: HandPostureMetrics,
        timestampMs: Long,
        clean: AirScrollConfig,
        isOccludedHold: Boolean
    ): SmartGlideEvaluation {
        val alpha = (1f - (clean.smoothingPercent / 100f) * 0.72f).coerceIn(0.22f, 0.90f)
        val smoothX = smoothedPalmX?.let { it + alpha * (metrics.palmCenter.x - it) } ?: metrics.palmCenter.x
        val smoothY = smoothedPalmY?.let { it + alpha * (metrics.palmCenter.y - it) } ?: metrics.palmCenter.y
        smoothedPalmX = smoothX
        smoothedPalmY = smoothY

        val refX = referencePalmX
        val refY = referencePalmY
        if (refX == null || refY == null || lastSampleTimestampMs == Long.MIN_VALUE) {
            referencePalmX = smoothX
            referencePalmY = smoothY
            lastSampleTimestampMs = timestampMs
            return SmartGlideEvaluation(isGlideActive = true, isOcclusionHold = isOccludedHold)
        }

        var rawDeltaX = if (clean.horizontalEnabled) smoothX - refX else 0f
        var rawDeltaY = smoothY - refY

        if (clean.horizontalEnabled && !clean.diagonalEnabled) {
            if (abs(rawDeltaX) > abs(rawDeltaY) * 1.15f) {
                rawDeltaY = 0f
            } else {
                rawDeltaX = 0f
            }
        } else if (clean.horizontalEnabled && clean.diagonalEnabled) {
            // Filter slight orthogonal drift on pure vertical/horizontal strokes
            if (abs(rawDeltaX) < clean.deadZone * 0.65f) rawDeltaX = 0f
            if (abs(rawDeltaY) < clean.deadZone * 0.65f) rawDeltaY = 0f
        }

        val displacement = hypot(rawDeltaX.toDouble(), rawDeltaY.toDouble()).toFloat()

        // Reliable stop when hand becomes still
        if (displacement < clean.deadZone) {
            momentumTicksRemaining = 0
            momentumDx = 0f
            momentumDy = 0f
            if (stillSinceMs == Long.MIN_VALUE) {
                stillSinceMs = timestampMs
            }
            if ((timestampMs - stillSinceMs) >= STILL_REARM_MS) {
                clearReturnState()
            }
            return SmartGlideEvaluation(
                isGlideActive = true,
                isStill = true,
                isReturnSuppressed = returnSuppressedActive,
                isOcclusionHold = isOccludedHold,
                currentSpeedNormalized = 0f
            )
        }

        stillSinceMs = Long.MIN_VALUE

        val dtMs = (timestampMs - lastSampleTimestampMs).coerceIn(16L, 250L)
        val dtSec = dtMs / 1000f
        val effectiveMag = displacement - clean.deadZone * 0.60f
        val speedNorm = effectiveMag / dtSec

        val dirX = rawDeltaX / displacement
        val dirY = rawDeltaY / displacement

        // Check return-movement suppression before dispatching
        if (clean.returnSuppressionEnabled && shouldSuppressReturnMovement(
                smoothX = smoothX,
                smoothY = smoothY,
                dirX = dirX,
                dirY = dirY,
                speedNorm = speedNorm,
                timestampMs = timestampMs
            )
        ) {
            returnSuppressedActive = true
            momentumTicksRemaining = 0
            // Advance reference along the return path so no tension accumulates against the reverse stroke
            referencePalmX = smoothX
            referencePalmY = smoothY
            lastSampleTimestampMs = timestampMs
            return SmartGlideEvaluation(
                isGlideActive = true,
                isStill = true,
                isReturnSuppressed = true,
                isOcclusionHold = isOccludedHold,
                currentSpeedNormalized = speedNorm
            )
        }
        returnSuppressedActive = false

        val sinceDispatch = if (lastDispatchTimestampMs == Long.MIN_VALUE) {
            Long.MAX_VALUE
        } else {
            timestampMs - lastDispatchTimestampMs
        }
        if (sinceDispatch < minDispatchIntervalMs) {
            return SmartGlideEvaluation(
                isGlideActive = true,
                isStill = false,
                isOcclusionHold = isOccludedHold,
                currentSpeedNormalized = speedNorm
            )
        }

        // Compute adaptive 2D dispatch vector
        val normalizedRate = (speedNorm / 0.45f).coerceIn(0.15f, 2.4f)
        val accelBoost = 1f + clean.acceleration * normalizedRate.toDouble().pow(1.35).toFloat()
        val scrollFractionMag = (effectiveMag * 2.15f * clean.sensitivity * accelBoost)
            .coerceIn(0.06f, 0.56f)

        val polarity = if (clean.naturalDirection) 1f else -1f
        val deltaXFrac = dirX * scrollFractionMag * polarity
        val deltaYFrac = dirY * scrollFractionMag * polarity

        val durationMs = when {
            speedNorm >= 0.42f -> 140L
            speedNorm >= 0.22f -> 185L
            else -> 240L
        }

        recordActiveStroke(
            startX = refX,
            startY = refY,
            dirX = dirX,
            dirY = dirY,
            stepMag = displacement,
            speedNorm = speedNorm,
            timestampMs = timestampMs
        )

        if (speedNorm >= MOMENTUM_MIN_SPEED) {
            momentumDx = deltaXFrac * 0.45f
            momentumDy = deltaYFrac * 0.45f
            momentumTicksRemaining = 1
        } else {
            momentumTicksRemaining = 0
        }

        referencePalmX = smoothX
        referencePalmY = smoothY
        lastSampleTimestampMs = timestampMs
        lastDispatchTimestampMs = timestampMs

        return SmartGlideEvaluation(
            isGlideActive = true,
            isStill = false,
            isReturnSuppressed = false,
            isOcclusionHold = isOccludedHold,
            currentSpeedNormalized = speedNorm,
            dispatchEvent = AirScrollDispatchEvent(
                deltaYFraction = deltaYFrac,
                deltaXFraction = deltaXFrac,
                durationMs = durationMs,
                timestampMs = timestampMs
            )
        )
    }

    private fun shouldSuppressReturnMovement(
        smoothX: Float,
        smoothY: Float,
        dirX: Float,
        dirY: Float,
        speedNorm: Float,
        timestampMs: Long
    ): Boolean {
        if (lastActiveStrokeMs == Long.MIN_VALUE || (activeStrokeDirX == 0f && activeStrokeDirY == 0f)) {
            return false
        }
        val elapsedSinceStroke = timestampMs - lastActiveStrokeMs
        if (elapsedSinceStroke > RETURN_SUPPRESSION_WINDOW_MS) {
            clearReturnState()
            return false
        }

        val vecX = smoothX - strokeOriginX
        val vecY = smoothY - strokeOriginY
        val distFromOrigin = hypot(vecX.toDouble(), vecY.toDouble()).toFloat()
        if (distFromOrigin < 0.015f) {
            clearReturnState()
            return false
        }

        val crossProductMag = abs(vecX * activeStrokeDirY - vecY * activeStrokeDirX)
        if (crossProductMag > RETURN_CORRIDOR_WIDTH) {
            clearReturnState()
            return false
        }

        val dot = dirX * activeStrokeDirX + dirY * activeStrokeDirY
        if (dot > -0.55f) {
            return false
        }

        val fastIntentionalReverse = speedNorm >= (lastActiveStrokeSpeed * 1.15f).coerceAtLeast(INTENTIONAL_REVERSE_MIN_SPEED)
        if (fastIntentionalReverse) {
            clearReturnState()
            return false
        }

        val projFromOrigin = vecX * activeStrokeDirX + vecY * activeStrokeDirY
        if (projFromOrigin < -RETURN_ENVELOPE_OVERSHOOT) {
            clearReturnState()
            return false
        }

        return true
    }

    private fun recordActiveStroke(
        startX: Float,
        startY: Float,
        dirX: Float,
        dirY: Float,
        stepMag: Float,
        speedNorm: Float,
        timestampMs: Long
    ) {
        val sameDirection = (activeStrokeDirX == 0f && activeStrokeDirY == 0f) ||
            (dirX * activeStrokeDirX + dirY * activeStrokeDirY) >= 0.45f
        if (!sameDirection || (timestampMs - lastActiveStrokeMs) > RETURN_SUPPRESSION_WINDOW_MS) {
            strokeOriginX = startX
            strokeOriginY = startY
            activeStrokeSpan = stepMag
        } else {
            activeStrokeSpan = (activeStrokeSpan + stepMag).coerceAtMost(0.75f)
        }
        activeStrokeDirX = dirX
        activeStrokeDirY = dirY
        lastActiveStrokeSpeed = speedNorm
        lastActiveStrokeMs = timestampMs
    }

    private fun activateGlide(metrics: HandPostureMetrics, timestampMs: Long) {
        glideActive = true
        enterSinceMs = Long.MIN_VALUE
        exitSinceMs = Long.MIN_VALUE
        occlusionStartedMs = Long.MIN_VALUE
        lastTransitionMs = timestampMs
        smoothedPalmX = metrics.palmCenter.x
        smoothedPalmY = metrics.palmCenter.y
        referencePalmX = metrics.palmCenter.x
        referencePalmY = metrics.palmCenter.y
        lastSampleTimestampMs = timestampMs
        lastDispatchTimestampMs = Long.MIN_VALUE
        clearReturnState()
        momentumTicksRemaining = 0
    }

    private fun deactivateGlide(timestampMs: Long) {
        glideActive = false
        enterSinceMs = Long.MIN_VALUE
        exitSinceMs = Long.MIN_VALUE
        occlusionStartedMs = Long.MIN_VALUE
        lastTransitionMs = timestampMs
        smoothedPalmX = null
        smoothedPalmY = null
        referencePalmX = null
        referencePalmY = null
        lastSampleTimestampMs = Long.MIN_VALUE
        clearReturnState()
        momentumTicksRemaining = 0
    }

    private fun clearTransientTrackingOnLoss() {
        enterSinceMs = Long.MIN_VALUE
        exitSinceMs = Long.MIN_VALUE
        occlusionStartedMs = Long.MIN_VALUE
        smoothedPalmX = null
        smoothedPalmY = null
        referencePalmX = null
        referencePalmY = null
        lastSampleTimestampMs = Long.MIN_VALUE
        momentumTicksRemaining = 0
    }

    private fun clearReturnState() {
        activeStrokeDirX = 0f
        activeStrokeDirY = 0f
        activeStrokeSpan = 0f
        lastActiveStrokeSpeed = 0f
        lastActiveStrokeMs = Long.MIN_VALUE
        returnSuppressedActive = false
    }

    @Synchronized
    fun forceExit(): SmartGlideEvaluation {
        val wasActive = glideActive
        reset()
        return SmartGlideEvaluation(
            isGlideActive = false,
            transitionDeactivated = wasActive
        )
    }

    @Synchronized
    fun reset() {
        glideActive = false
        enterSinceMs = Long.MIN_VALUE
        exitSinceMs = Long.MIN_VALUE
        occlusionStartedMs = Long.MIN_VALUE
        lastTransitionMs = Long.MIN_VALUE
        smoothedPalmX = null
        smoothedPalmY = null
        referencePalmX = null
        referencePalmY = null
        lastSampleTimestampMs = Long.MIN_VALUE
        lastDispatchTimestampMs = Long.MIN_VALUE
        stillSinceMs = Long.MIN_VALUE
        clearReturnState()
        momentumTicksRemaining = 0
        momentumDx = 0f
        momentumDy = 0f
    }

    companion object {
        const val DEFAULT_DISPATCH_INTERVAL_MS = 160L
        const val DEFAULT_TRANSITION_COOLDOWN_MS = 320L
        const val DEFAULT_AUTO_ENTER_STABILITY_MS = 95L
        const val DEFAULT_AUTO_EXIT_STABILITY_MS = 110L
        const val DEFAULT_OCCLUSION_HOLD_MS = 240L
        const val STILL_REARM_MS = 190L
        const val RETURN_SUPPRESSION_WINDOW_MS = 750L
        const val RETURN_ENVELOPE_OVERSHOOT = 0.025f
        const val RETURN_CORRIDOR_WIDTH = 0.085f
        const val INTENTIONAL_REVERSE_MIN_SPEED = 0.65f
        const val MOMENTUM_MIN_SPEED = 0.48f
    }
}
