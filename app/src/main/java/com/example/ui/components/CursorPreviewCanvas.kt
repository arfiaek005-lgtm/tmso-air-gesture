package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.NormalizedPoint

/**
 * Interactive cursor preview arena driven in real time by normalized index fingertip coordinates.
 */
@Composable
fun CursorPreviewCanvas(
    cursorDiameterDp: Int,
    cursorPosition: NormalizedPoint,
    isTrackingHand: Boolean,
    isPinching: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedDiameter by animateDpAsState(
        targetValue = cursorDiameterDp.dp,
        animationSpec = tween(durationMillis = 120),
        label = "cursor_diameter"
    )
    val animatedX by animateFloatAsState(
        targetValue = cursorPosition.x.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 45),
        label = "cursor_x"
    )
    val animatedY by animateFloatAsState(
        targetValue = cursorPosition.y.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 45),
        label = "cursor_y"
    )

    val accentColor = MaterialTheme.colorScheme.primary
    val inkColor = MaterialTheme.colorScheme.onSurface
    val gridColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = (animatedDiameter.toPx() / 2f) + 6.dp.toPx()
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val usableH = (size.height - pad * 2f).coerceAtLeast(1f)

            val cursorCenter = Offset(
                x = pad + animatedX * usableW,
                y = pad + animatedY * usableH
            )

            // Calm architectural crosshair grid
            val midX = size.width / 2f
            val midY = size.height / 2f
            drawLine(
                color = gridColor.copy(alpha = 0.65f),
                start = Offset(midX, 16.dp.toPx()),
                end = Offset(midX, size.height - 16.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor.copy(alpha = 0.65f),
                start = Offset(16.dp.toPx(), midY),
                end = Offset(size.width - 16.dp.toPx(), midY),
                strokeWidth = 1.dp.toPx()
            )

            val baseRadius = animatedDiameter.toPx() / 2f

            // Pinch feedback ring
            if (isPinching && isTrackingHand) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.24f),
                    radius = baseRadius * 1.7f,
                    center = cursorCenter
                )
            }

            // Soft precision shadow
            drawCircle(
                color = inkColor.copy(alpha = 0.10f),
                radius = baseRadius * 1.12f,
                center = cursorCenter + Offset(0f, 2.dp.toPx())
            )

            // Outer ring
            val ringColor = if (isTrackingHand) accentColor else inkColor.copy(alpha = 0.5f)
            drawCircle(
                color = ringColor,
                radius = baseRadius,
                center = cursorCenter,
                style = Stroke(width = 2.2.dp.toPx())
            )

            // Translucent interior
            drawCircle(
                color = ringColor.copy(alpha = if (isPinching && isTrackingHand) 0.35f else 0.14f),
                radius = baseRadius * 0.88f,
                center = cursorCenter
            )

            // Precision focal point
            drawCircle(
                color = if (isTrackingHand) accentColor else inkColor,
                radius = (baseRadius * 0.26f).coerceAtLeast(3.dp.toPx()),
                center = cursorCenter
            )
        }
    }
}
