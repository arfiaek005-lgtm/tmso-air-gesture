package com.example.gestures

import com.example.data.AirScrollConfig
import com.example.data.AirScrollDispatchEvent
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

data class AirScrollEvaluation(
    val isScrollModeActive: Boolean,
    val transitionActivated: Boolean = false,
    val transitionDeactivated: Boolean = false,
    val holdingActivationOrExit: Boolean = false,
    val isStill: Boolean = true,
    val currentSpeedNormalized: Float = 0f,
    val dispatchEvent: AirScrollDispatchEvent? = null
)

/**
 * Stateful Hybrid Air Scroll Pro engine.
 * - Requires a deliberate configurable hold gesture to activate, and a distinct hold gesture to exit.
 * - Applies EMA smoothing, configurable dead zone (reliable stillness stop), adaptive slow/fast
 *   acceleration, and dispatch rate control for smooth Accessibility scrolling.
 */
class AirScrollStateMachine(
    private val minDispatchIntervalMs: Long = DEFAULT_DISPATCH_INTERVAL_MS,
    private val transitionCooldownMs: Long = DEFAULT_TRANSITION_COOLDOWN_MS
) {
    private var scrollModeActive: Boolean = false
    private var activationHoldSinceMs: Long = Long.MIN_VALUE
    private var exitHoldSinceMs: Long = Long.MIN_VALUE
    private var lastModeTransitionMs: Long = Long.MIN_VALUE

    private var smoothedPalmY: Float? = null
    private var referencePalmY: Float? = null
    private var lastSampleTimestampMs: Long = Long.MIN_VALUE
    private var lastDispatchTimestampMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onFrame(
        metrics: HandPostureMetrics?,
        timestampMs: Long,
        config: AirScrollConfig,
        allowedInCurrentApp: Boolean = true
    ): AirScrollEvaluation {
        val clean = config.sanitized()
        if (!clean.enabled || !allowedInCurrentApp) {
            val wasActive = scrollModeActive
            reset()
            return AirScrollEvaluation(
                isScrollModeActive = false,
                transitionDeactivated = wasActive
            )
        }

        if (metrics == null || !metrics.handDetected) {
            activationHoldSinceMs = Long.MIN_VALUE
            exitHoldSinceMs = Long.MIN_VALUE
            smoothedPalmY = null
            referencePalmY = null
            lastSampleTimestampMs = Long.MIN_VALUE
            return AirScrollEvaluation(isScrollModeActive = scrollModeActive)
        }

        val inTransitionCooldown = lastModeTransitionMs != Long.MIN_VALUE &&
            (timestampMs - lastModeTransitionMs) < transitionCooldownMs

        if (!scrollModeActive) {
            if (!inTransitionCooldown && metrics.matchesScrollActivation(clean.activationGesture)) {
                if (activationHoldSinceMs == Long.MIN_VALUE) {
                    activationHoldSinceMs = timestampMs
                }
                val heldFor = timestampMs - activationHoldSinceMs
                if (heldFor >= clean.activationHoldMs) {
                    scrollModeActive = true
                    activationHoldSinceMs = Long.MIN_VALUE
                    exitHoldSinceMs = Long.MIN_VALUE
                    lastModeTransitionMs = timestampMs
                    smoothedPalmY = metrics.palmCenter.y
                    referencePalmY = metrics.palmCenter.y
                    lastSampleTimestampMs = timestampMs
                    lastDispatchTimestampMs = Long.MIN_VALUE
                    return AirScrollEvaluation(
                        isScrollModeActive = true,
                        transitionActivated = true,
                        holdingActivationOrExit = true
                    )
                }
                return AirScrollEvaluation(
                    isScrollModeActive = false,
                    holdingActivationOrExit = true
                )
            } else {
                activationHoldSinceMs = Long.MIN_VALUE
                return AirScrollEvaluation(isScrollModeActive = false)
            }
        }

        // Currently in Air Scroll Pro mode: check separate Exit gesture first
        if (!inTransitionCooldown && metrics.matchesScrollExit(clean.exitGesture)) {
            if (exitHoldSinceMs == Long.MIN_VALUE) {
                exitHoldSinceMs = timestampMs
            }
            val heldFor = timestampMs - exitHoldSinceMs
            if (heldFor >= clean.exitHoldMs) {
                scrollModeActive = false
                exitHoldSinceMs = Long.MIN_VALUE
                activationHoldSinceMs = Long.MIN_VALUE
                lastModeTransitionMs = timestampMs
                smoothedPalmY = null
                referencePalmY = null
                lastSampleTimestampMs = Long.MIN_VALUE
                return AirScrollEvaluation(
                    isScrollModeActive = false,
                    transitionDeactivated = true,
                    holdingActivationOrExit = true
                )
            }
            // Pause scroll output while holding exit posture so page does not jump
            referencePalmY = metrics.palmCenter.y
            smoothedPalmY = metrics.palmCenter.y
            lastSampleTimestampMs = timestampMs
            return AirScrollEvaluation(
                isScrollModeActive = true,
                holdingActivationOrExit = true
            )
        } else {
            exitHoldSinceMs = Long.MIN_VALUE
        }

        // Smooth palm center vertical movement
        val alpha = (1f - (clean.smoothingPercent / 100f) * 0.72f).coerceIn(0.22f, 0.90f)
        val prevSmooth = smoothedPalmY
        val currentSmooth = if (prevSmooth == null) {
            metrics.palmCenter.y
        } else {
            prevSmooth + alpha * (metrics.palmCenter.y - prevSmooth)
        }
        smoothedPalmY = currentSmooth

        val refY = referencePalmY
        if (refY == null || lastSampleTimestampMs == Long.MIN_VALUE) {
            referencePalmY = currentSmooth
            lastSampleTimestampMs = timestampMs
            return AirScrollEvaluation(isScrollModeActive = true)
        }

        val rawDeltaY = currentSmooth - refY
        val absDelta = abs(rawDeltaY)

        // Configurable dead zone: stop scrolling reliably when hand becomes still
        if (absDelta < clean.deadZone) {
            return AirScrollEvaluation(
                isScrollModeActive = true,
                isStill = true,
                currentSpeedNormalized = 0f
            )
        }

        val dtMs = (timestampMs - lastSampleTimestampMs).coerceIn(16L, 250L)
        val dtSec = dtMs / 1000f
        val effectiveMag = absDelta - clean.deadZone * 0.65f
        val speedNorm = effectiveMag / dtSec

        // Throttle Accessibility gesture dispatch while keeping reference anchor accurate
        val sinceDispatch = if (lastDispatchTimestampMs == Long.MIN_VALUE) {
            Long.MAX_VALUE
        } else {
            timestampMs - lastDispatchTimestampMs
        }
        if (sinceDispatch < minDispatchIntervalMs) {
            return AirScrollEvaluation(
                isScrollModeActive = true,
                isStill = false,
                currentSpeedNormalized = speedNorm
            )
        }

        // Adaptive sensitivity + acceleration:
        // slow movement -> gentle precision scroll for reading comments;
        // fast sweep -> accelerated longer scroll for browsing feeds.
        val normalizedRate = (speedNorm / 0.45f).coerceIn(0.15f, 2.4f)
        val accelBoost = 1f + clean.acceleration * normalizedRate.toDouble().pow(1.35).toFloat()
        val scrollFractionMag = (effectiveMag * 2.1f * clean.sensitivity * accelBoost)
            .coerceIn(0.06f, 0.56f)

        val directionSign = if (clean.naturalDirection) {
            rawDeltaY.sign // hand moves up (rawDeltaY < 0) -> swipe up (-delta) to scroll feed down
        } else {
            -rawDeltaY.sign
        }

        val durationMs = when {
            speedNorm >= 0.40f -> 145L
            speedNorm >= 0.22f -> 185L
            else -> 240L
        }

        referencePalmY = currentSmooth
        lastSampleTimestampMs = timestampMs
        lastDispatchTimestampMs = timestampMs

        return AirScrollEvaluation(
            isScrollModeActive = true,
            isStill = false,
            currentSpeedNormalized = speedNorm,
            dispatchEvent = AirScrollDispatchEvent(
                deltaYFraction = directionSign * scrollFractionMag,
                durationMs = durationMs,
                timestampMs = timestampMs
            )
        )
    }

    @Synchronized
    fun forceExit(): AirScrollEvaluation {
        val wasActive = scrollModeActive
        reset()
        return AirScrollEvaluation(
            isScrollModeActive = false,
            transitionDeactivated = wasActive
        )
    }

    @Synchronized
    fun reset() {
        scrollModeActive = false
        activationHoldSinceMs = Long.MIN_VALUE
        exitHoldSinceMs = Long.MIN_VALUE
        lastModeTransitionMs = Long.MIN_VALUE
        smoothedPalmY = null
        referencePalmY = null
        lastSampleTimestampMs = Long.MIN_VALUE
        lastDispatchTimestampMs = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_DISPATCH_INTERVAL_MS = 165L
        const val DEFAULT_TRANSITION_COOLDOWN_MS = 450L
    }
}
