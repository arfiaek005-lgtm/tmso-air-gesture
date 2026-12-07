package com.example.cursor

import androidx.compose.ui.graphics.Color

/**
 * Cursor Visual Engine Foundation (V0.6 Intelligent Interaction Upgrade):
 * Extensible visual rendering architecture separating cursor motion logic from visual styles.
 * Supports preset styles (Glowing Cyan Orb, Particle Trails, Sparkle, Minimal Ring)
 * while preserving the signature TMSO cyan glow as default.
 */
enum class CursorVisualStyle(val key: String, val defaultGlowColor: Color) {
    GLOWING_CYAN_ORB("glowing_cyan_orb", Color(0xFF00E5FF)),
    PARTICLE_TRAIL_PULSE("particle_trail_pulse", Color(0xFF00B0FF)),
    SAMURAI_EMBLEM_RING("samurai_emblem_ring", Color(0xFFFF1744)),
    MINIMAL_SHARP("minimal_sharp", Color(0xFFFFFFFF));

    companion object {
        fun fromKey(key: String?): CursorVisualStyle =
            entries.firstOrNull { it.key == key } ?: GLOWING_CYAN_ORB
    }
}

data class CursorVisualParameters(
    val style: CursorVisualStyle = CursorVisualStyle.GLOWING_CYAN_ORB,
    val diameterDp: Int = 28,
    val glowIntensity: Float = 1.0f,
    val enableTrail: Boolean = false,
    val enableSparkle: Boolean = false
)

object CursorVisualEngine {
    fun resolveColor(parameters: CursorVisualParameters, isPinched: Boolean, isDragging: Boolean): Color {
        return when {
            isDragging -> Color(0xFFFF9100) // Amber for drag
            isPinched -> Color(0xFF00E676)  // Green for pinch/click
            else -> parameters.style.defaultGlowColor
        }
    }
}
