package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.data.HandTrackingFrame
import com.example.tracking.HandSkeleton

/**
 * Draws the 21 MediaPipe hand landmarks and skeletal connections aligned with
 * CameraX PreviewView (ScaleType.FILL_CENTER).
 */
@Composable
fun HandLandmarkOverlay(
    frame: HandTrackingFrame,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val boneColor = Color.White.copy(alpha = 0.85f)
    val jointColor = Color(0xFF171717)

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!frame.handDetected || frame.landmarks.isEmpty()) return@Canvas
        if (frame.frameWidth <= 0 || frame.frameHeight <= 0) return@Canvas

        // Compute FILL_CENTER scale & offset so normalized [0..1] landmarks align with PreviewView
        val scale = maxOf(
            size.width / frame.frameWidth.toFloat(),
            size.height / frame.frameHeight.toFloat()
        )
        val scaledWidth = frame.frameWidth * scale
        val scaledHeight = frame.frameHeight * scale
        val offsetX = (size.width - scaledWidth) / 2f
        val offsetY = (size.height - scaledHeight) / 2f

        fun toCanvasOffset(nx: Float, ny: Float): Offset {
            return Offset(
                x = offsetX + nx * scaledWidth,
                y = offsetY + ny * scaledHeight
            )
        }

        val mappedPoints = frame.landmarks.map { toCanvasOffset(it.x, it.y) }

        // Skeletal connections
        val lineStroke = 2.dp.toPx()
        HandSkeleton.connections.forEach { (startIdx, endIdx) ->
            if (startIdx < mappedPoints.size && endIdx < mappedPoints.size) {
                drawLine(
                    color = boneColor,
                    start = mappedPoints[startIdx],
                    end = mappedPoints[endIdx],
                    strokeWidth = lineStroke,
                    cap = StrokeCap.Round
                )
            }
        }

        // Landmarks
        mappedPoints.forEachIndexed { index, pt ->
            val isIndexTip = index == HandSkeleton.INDEX_TIP_INDEX
            val isThumbTip = index == HandSkeleton.THUMB_TIP_INDEX
            when {
                isIndexTip -> {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = 12.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 6.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.2.dp.toPx(),
                        center = pt
                    )
                }
                isThumbTip -> {
                    drawCircle(
                        color = if (frame.pinchDetected) accentColor else Color.White,
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                }
                else -> {
                    drawCircle(
                        color = Color.White,
                        radius = 3.5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = jointColor,
                        radius = 1.8.dp.toPx(),
                        center = pt
                    )
                }
            }
        }
    }
}
