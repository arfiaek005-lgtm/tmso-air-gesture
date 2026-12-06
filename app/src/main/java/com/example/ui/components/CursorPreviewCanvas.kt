package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TealAccent

@Composable
fun CursorPreviewCanvas(
    cursorDiameterDp: Int,
    isArmed: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedDiameter by animateDpAsState(
        targetValue = cursorDiameterDp.dp,
        animationSpec = tween(durationMillis = 180),
        label = "cursor_diameter"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "cursor_glow_anim")
    val haloFactor by infiniteTransition.animateFloat(
        initialValue = 1.6f,
        targetValue = 2.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_factor"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = this.center
            val baseRadiusPx = (animatedDiameter.toPx() / 2f)
            val haloRadius = baseRadiusPx * haloFactor
            val primaryColor = if (isArmed) ElectricCyan else TealAccent

            // Subtle concentric calibration grid
            drawCircle(
                color = primaryColor.copy(alpha = 0.08f),
                radius = size.minDimension * 0.42f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            drawLine(
                color = primaryColor.copy(alpha = 0.08f),
                start = Offset(center.x - size.minDimension * 0.42f, center.y),
                end = Offset(center.x + size.minDimension * 0.42f, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = primaryColor.copy(alpha = 0.08f),
                start = Offset(center.x, center.y - size.minDimension * 0.42f),
                end = Offset(center.x, center.y + size.minDimension * 0.42f),
                strokeWidth = 1.dp.toPx()
            )

            // Luminous cursor outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = if (isArmed) 0.48f else 0.28f),
                        primaryColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )

            // Cursor outer ring
            drawCircle(
                color = primaryColor,
                radius = baseRadiusPx,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Translucent inner fill
            drawCircle(
                color = primaryColor.copy(alpha = 0.20f),
                radius = baseRadiusPx * 0.86f,
                center = center
            )

            // Precision core dot
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = (baseRadiusPx * 0.24f).coerceAtLeast(3.dp.toPx()),
                center = center
            )
        }
    }
}
