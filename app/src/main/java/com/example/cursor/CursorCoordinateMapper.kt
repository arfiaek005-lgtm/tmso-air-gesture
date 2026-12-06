package com.example.cursor

import com.example.data.CursorConfig
import com.example.data.NormalizedPoint

/**
 * Maps raw normalized index fingertip coordinates [0..1] from the camera frame into
 * calibrated, sensitivity-scaled, jitter-smoothed in-app cursor coordinates [0..1].
 */
object CursorCoordinateMapper {

    private const val ACTIVE_EDGE_MARGIN = 0.12f

    fun mapAndSmooth(
        fingertip: NormalizedPoint,
        previousCursor: NormalizedPoint,
        config: CursorConfig
    ): NormalizedPoint {
        val span = 1f - 2f * ACTIVE_EDGE_MARGIN
        val centeredX = (fingertip.x - 0.5f) / span
        val centeredY = (fingertip.y - 0.5f) / span

        val targetX = (0.5f + centeredX * config.sensitivityMultiplier).coerceIn(0f, 1f)
        val targetY = (0.5f + centeredY * config.sensitivityMultiplier).coerceIn(0f, 1f)

        val alpha = smoothingToAlpha(config.smoothingPercent)
        val smoothedX = (previousCursor.x + alpha * (targetX - previousCursor.x)).coerceIn(0f, 1f)
        val smoothedY = (previousCursor.y + alpha * (targetY - previousCursor.y)).coerceIn(0f, 1f)

        return NormalizedPoint(x = smoothedX, y = smoothedY)
    }

    fun smoothingToAlpha(smoothingPercent: Int): Float {
        val clamped = CursorConfigController.clampSmoothing(smoothingPercent)
        return (1f - (clamped / 100f) * 0.86f).coerceIn(0.14f, 1f)
    }
}
