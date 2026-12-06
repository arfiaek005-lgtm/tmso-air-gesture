package com.example.cursor

import com.example.data.CursorConfig
import kotlin.math.roundToInt

/**
 * Pure business logic for validating and normalizing TMSO cursor configuration values.
 */
object CursorConfigController {

    fun clampDiameter(diameterDp: Int): Int {
        return diameterDp.coerceIn(
            CursorConfig.MIN_CURSOR_DIAMETER_DP,
            CursorConfig.MAX_CURSOR_DIAMETER_DP
        )
    }

    fun clampSensitivity(sensitivity: Float): Float {
        val clamped = sensitivity.coerceIn(
            CursorConfig.MIN_SENSITIVITY,
            CursorConfig.MAX_SENSITIVITY
        )
        return (clamped * 10f).roundToInt() / 10f
    }

    fun sanitize(diameterDp: Int, sensitivity: Float): CursorConfig {
        return CursorConfig(
            diameterDp = clampDiameter(diameterDp),
            sensitivityMultiplier = clampSensitivity(sensitivity)
        )
    }
}
