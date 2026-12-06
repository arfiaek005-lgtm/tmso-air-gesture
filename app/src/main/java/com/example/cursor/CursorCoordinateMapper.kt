package com.example.cursor

import com.example.data.CursorConfig
import com.example.data.NormalizedPoint
import com.example.data.ScreenBounds
import com.example.data.ScreenPoint

import kotlin.math.hypot

/**
 * Maps raw normalized index fingertip coordinates [0..1] from the camera frame into
 * calibrated, sensitivity-scaled, jitter-smoothed coordinates [0..1] and usable screen pixels.
 */
object CursorCoordinateMapper {

    private const val ACTIVE_EDGE_MARGIN = 0.12f

    fun mirrorNormalizedX(
        rawX: Float,
        alreadyMirrored: Boolean
    ): Float {
        val mirrored = if (alreadyMirrored) rawX else 1f - rawX
        return mirrored.coerceIn(0f, 1f)
    }

    fun mapToTarget(
        fingertip: NormalizedPoint,
        config: CursorConfig,
        alreadyMirrored: Boolean = true
    ): NormalizedPoint {
        val inputX = mirrorNormalizedX(fingertip.x, alreadyMirrored)
        val inputY = fingertip.y.coerceIn(0f, 1f)

        val span = 1f - 2f * ACTIVE_EDGE_MARGIN
        val centeredX = (inputX - 0.5f) / span
        val centeredY = (inputY - 0.5f) / span

        val targetX = (0.5f + centeredX * config.sensitivityMultiplier).coerceIn(0f, 1f)
        val targetY = (0.5f + centeredY * config.sensitivityMultiplier).coerceIn(0f, 1f)
        return NormalizedPoint(x = targetX, y = targetY)
    }

    fun mapAndSmooth(
        fingertip: NormalizedPoint,
        previousCursor: NormalizedPoint,
        config: CursorConfig,
        alreadyMirrored: Boolean = true
    ): NormalizedPoint {
        val target = mapToTarget(fingertip, config, alreadyMirrored)
        val alpha = smoothingToAlpha(config.smoothingPercent)
        val smoothedX = (previousCursor.x + alpha * (target.x - previousCursor.x)).coerceIn(0f, 1f)
        val smoothedY = (previousCursor.y + alpha * (target.y - previousCursor.y)).coerceIn(0f, 1f)

        return NormalizedPoint(x = smoothedX, y = smoothedY)
    }

    fun toScreenPixels(
        normalized: NormalizedPoint,
        bounds: ScreenBounds
    ): ScreenPoint {
        if (bounds.widthPx <= 0 || bounds.heightPx <= 0) {
            return ScreenPoint(0f, 0f)
        }

        val minX = bounds.insetLeftPx.coerceIn(0, bounds.widthPx - 1).toFloat()
        val maxX = (bounds.widthPx - 1 - bounds.insetRightPx).coerceIn(minX.toInt(), bounds.widthPx - 1).toFloat()
        val minY = bounds.insetTopPx.coerceIn(0, bounds.heightPx - 1).toFloat()
        val maxY = (bounds.heightPx - 1 - bounds.insetBottomPx).coerceIn(minY.toInt(), bounds.heightPx - 1).toFloat()

        val clampedX = normalized.x.coerceIn(0f, 1f)
        val clampedY = normalized.y.coerceIn(0f, 1f)

        return ScreenPoint(
            x = minX + clampedX * (maxX - minX),
            y = minY + clampedY * (maxY - minY)
        )
    }

    fun smoothingToAlpha(smoothingPercent: Int): Float {
        val clamped = CursorConfigController.clampSmoothing(smoothingPercent)
        return (1f - (clamped / 100f) * 0.86f).coerceIn(0.14f, 1f)
    }
}

/**
 * Stateful velocity-adaptive cursor filter:
 * - Suppresses sub-threshold camera micro-jitter while keeping cursor locked on small targets
 * - Adapts EMA alpha based on normalized movement speed (slow = precision, fast = low latency)
 * - Softens jitter along screen edges
 * - Smoothly interpolates on tracking recovery to avoid abrupt cursor teleports
 */
class AdaptiveCursorFilter(
    private val microDeadband: Float = DEFAULT_MICRO_DEADBAND,
    private val edgeMargin: Float = DEFAULT_EDGE_STABILITY_MARGIN
) {
    private var currentCursor: NormalizedPoint = NormalizedPoint(0.5f, 0.5f)
    private var lastRawTarget: NormalizedPoint? = null
    private var lastTimestampMs: Long = Long.MIN_VALUE
    private var trackingLostSinceMs: Long = Long.MIN_VALUE
    private var recoveryFramesRemaining: Int = 0

    @Synchronized
    fun update(
        fingertip: NormalizedPoint,
        timestampMs: Long,
        config: CursorConfig,
        alreadyMirrored: Boolean = true,
        squeezeDampingFactor: Float = 1f
    ): NormalizedPoint {
        val rawTarget = CursorCoordinateMapper.mapToTarget(fingertip, config, alreadyMirrored)

        if (trackingLostSinceMs != Long.MIN_VALUE) {
            recoveryFramesRemaining = RECOVERY_BLEND_FRAMES
            trackingLostSinceMs = Long.MIN_VALUE
        }

        val prevRaw = lastRawTarget
        val dtSec = if (lastTimestampMs == Long.MIN_VALUE) {
            0.033f
        } else {
            ((timestampMs - lastTimestampMs).coerceIn(8L, 200L)) / 1000f
        }

        lastRawTarget = rawTarget
        lastTimestampMs = timestampMs

        if (prevRaw == null) {
            currentCursor = rawTarget
            return currentCursor
        }

        val deltaToCursor = hypot(
            (rawTarget.x - currentCursor.x).toDouble(),
            (rawTarget.y - currentCursor.y).toDouble()
        ).toFloat()

        // Micro-jitter deadband when hand is hovering nearly still (skipped during recovery blend)
        if (recoveryFramesRemaining == 0 && deltaToCursor < microDeadband) {
            return currentCursor
        }

        val rawStep = hypot(
            (rawTarget.x - prevRaw.x).toDouble(),
            (rawTarget.y - prevRaw.y).toDouble()
        ).toFloat()
        val speedPerSec = rawStep / dtSec

        // Adaptive alpha bounded by user smoothing preference:
        // slow movement -> smooth precision; fast movement -> crisp responsiveness
        val baseSlowAlpha = (CursorCoordinateMapper.smoothingToAlpha(config.smoothingPercent) * 0.72f)
            .coerceIn(0.11f, 0.65f)
        val fastAlpha = (baseSlowAlpha + (1f - baseSlowAlpha) * 0.78f).coerceIn(0.45f, 0.94f)
        val speedNorm = ((speedPerSec - SLOW_SPEED_REF) / (FAST_SPEED_REF - SLOW_SPEED_REF))
            .coerceIn(0f, 1f)
        var alpha = baseSlowAlpha + speedNorm * (fastAlpha - baseSlowAlpha)

        // Edge stability damping so borders don't jitter off UI controls
        val nearEdge = currentCursor.x < edgeMargin ||
            currentCursor.x > 1f - edgeMargin ||
            currentCursor.y < edgeMargin ||
            currentCursor.y > 1f - edgeMargin
        if (nearEdge && speedNorm < 0.35f) {
            alpha *= 0.76f
        }

        // Pinch-squeeze micro-damping prevents pointer drift right before click fires
        alpha *= squeezeDampingFactor.coerceIn(0.25f, 1f)

        // Smooth tracking-loss recovery to avoid sudden jump after hand briefly leaves view
        if (recoveryFramesRemaining > 0) {
            alpha = alpha.coerceAtMost(RECOVERY_MAX_ALPHA)
            recoveryFramesRemaining--
        }

        alpha = alpha.coerceIn(0.08f, 0.96f)
        currentCursor = NormalizedPoint(
            x = (currentCursor.x + alpha * (rawTarget.x - currentCursor.x)).coerceIn(0f, 1f),
            y = (currentCursor.y + alpha * (rawTarget.y - currentCursor.y)).coerceIn(0f, 1f)
        )
        return currentCursor
    }

    @Synchronized
    fun onTrackingLost(timestampMs: Long): NormalizedPoint {
        if (trackingLostSinceMs == Long.MIN_VALUE) {
            trackingLostSinceMs = timestampMs
        }
        return currentCursor
    }

    @Synchronized
    fun currentPosition(): NormalizedPoint = currentCursor

    @Synchronized
    fun resetToCenter() {
        currentCursor = NormalizedPoint(0.5f, 0.5f)
        lastRawTarget = null
        lastTimestampMs = Long.MIN_VALUE
        trackingLostSinceMs = Long.MIN_VALUE
        recoveryFramesRemaining = 0
    }

    companion object {
        const val DEFAULT_MICRO_DEADBAND = 0.0022f
        const val DEFAULT_EDGE_STABILITY_MARGIN = 0.045f
        private const val SLOW_SPEED_REF = 0.08f
        private const val FAST_SPEED_REF = 0.85f
        private const val RECOVERY_BLEND_FRAMES = 5
        private const val RECOVERY_MAX_ALPHA = 0.28f
    }
}
