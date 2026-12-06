package com.example.cursor

import com.example.data.CursorConfig
import com.example.data.NormalizedPoint
import com.example.data.ScreenBounds
import com.example.data.ScreenPoint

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

    fun mapAndSmooth(
        fingertip: NormalizedPoint,
        previousCursor: NormalizedPoint,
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

        val alpha = smoothingToAlpha(config.smoothingPercent)
        val smoothedX = (previousCursor.x + alpha * (targetX - previousCursor.x)).coerceIn(0f, 1f)
        val smoothedY = (previousCursor.y + alpha * (targetY - previousCursor.y)).coerceIn(0f, 1f)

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
