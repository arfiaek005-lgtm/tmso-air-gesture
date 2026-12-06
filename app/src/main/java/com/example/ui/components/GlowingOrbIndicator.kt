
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GlowingOrbIndicator(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    orbSize: Dp = 112.dp
) {
    val infiniteTransition = rememberInfiniteTransition(
        label = "tmso_orb_pulse"
    )

    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 1500 else 2800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val primaryColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val glowAlpha = if (isActive) 0.30f else 0.10f

    Box(
        modifier = modifier.size(orbSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(orbSize)
        ) {
            val center = this.center
            val maxRadius = size.minDimension / 2f

            // Outer radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = glowAlpha),
                        primaryColor.copy(alpha = glowAlpha * 0.3f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * pulseProgress
                ),
                radius = maxRadius * pulseProgress,
                center = center
            )

            // Outer precision ring
            drawCircle(
                color = primaryColor.copy(
                    alpha = if (isActive) 0.65f else 0.25f
                ),
                radius = maxRadius * 0.78f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Inner reticle ring
            drawCircle(
                color = primaryColor.copy(
                    alpha = if (isActive) 0.9f else 0.35f
                ),
                radius = maxRadius * 0.54f,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Core dot fill
            drawCircle(
                color = primaryColor.copy(
                    alpha = if (isActive) 0.16f else 0.06f
                ),
                radius = maxRadius * 0.52f,
                center = center
            )
        }

        Icon(
            imageVector = if (isActive) {
                Icons.Filled.Adjust
            } else {
                Icons.Outlined.RadioButtonChecked
            },
            contentDescription = if (isActive) {
                "Air Mouse preview active"
            } else {
                "Air Mouse standby"
            },
            tint = primaryColor,
            modifier = Modifier.size(28.dp)
        )
    }
}
