package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Calm, Japanese-inspired geometric seal indicator representing TMSO readiness.
 */
@Composable
fun HankoReticleEmblem(
    isActive: Boolean,
    contentDesc: String,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hanko_pulse")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 1600 else 3200,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_scale"
    )

    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryInk = MaterialTheme.colorScheme.onSurface
    val subtleRing = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = this.center
            val maxR = this.size.minDimension / 2f

            // Outer calm halo when active
            if (isActive) {
                drawCircle(
                    color = primaryAccent.copy(alpha = 0.10f),
                    radius = maxR * 0.94f * breathingScale,
                    center = center
                )
            }

            // Outer precision ring
            drawCircle(
                color = if (isActive) primaryAccent else subtleRing,
                radius = maxR * 0.78f,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Four cardinal precision tick marks
            val tickOuter = maxR * 0.78f
            val tickInner = maxR * 0.62f
            val tickColor = secondaryInk.copy(alpha = if (isActive) 0.7f else 0.35f)
            val tickStroke = 1.5.dp.toPx()

            drawLine(tickColor, Offset(center.x, center.y - tickOuter), Offset(center.x, center.y - tickInner), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x, center.y + tickOuter), Offset(center.x, center.y + tickInner), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x - tickOuter, center.y), Offset(center.x - tickInner, center.y), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x + tickOuter, center.y), Offset(center.x + tickInner, center.y), tickStroke, StrokeCap.Round)

            // Center hanko focal point
            drawCircle(
                color = if (isActive) primaryAccent else secondaryInk.copy(alpha = 0.45f),
                radius = maxR * (if (isActive) 0.16f else 0.12f) * if (isActive) breathingScale else 1f,
                center = center
            )
        }
    }
}
