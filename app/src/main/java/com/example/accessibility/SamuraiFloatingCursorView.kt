package com.example.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.example.data.CursorConfig
import com.example.data.GestureMode
import kotlin.math.roundToInt

/**
 * Lightweight, non-interactive Samurai Red cursor view rendered inside an Accessibility overlay.
 * Visually differentiates between Pointer mode (click/drag reticle) and Air Scroll Pro mode.
 */
class SamuraiFloatingCursorView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density

    private var cursorDiameterPx: Float = CursorConfig.DEFAULT_CURSOR_DIAMETER_DP * density
    private var isPinching: Boolean = false
    private var isDragging: Boolean = false
    private var isHandDetected: Boolean = false
    private var gestureMode: GestureMode = GestureMode.POINTER

    private val chevronPath = Path()

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(56, 165, 31, 43)
    }

    private val contrastBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        color = Color.argb(220, 245, 245, 242)
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        color = Color.rgb(165, 31, 43)
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(42, 165, 31, 43)
    }

    private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(165, 31, 43)
    }

    private val dotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.argb(235, 245, 245, 242)
    }

    private val scrollBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(232, 23, 23, 23)
    }

    private val scrollArrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.rgb(245, 245, 242)
    }

    fun updateVisualState(
        diameterDp: Int,
        handDetected: Boolean,
        pinching: Boolean,
        dragging: Boolean,
        mode: GestureMode
    ): Boolean {
        val newDiameterPx = diameterDp * density
        val changed = newDiameterPx != cursorDiameterPx ||
            handDetected != isHandDetected ||
            pinching != isPinching ||
            dragging != isDragging ||
            mode != gestureMode
        if (changed) {
            cursorDiameterPx = newDiameterPx
            isHandDetected = handDetected
            isPinching = pinching
            isDragging = dragging
            gestureMode = mode
            alpha = if (handDetected || mode == GestureMode.AIR_SCROLL) 1.0f else 0.45f
            invalidate()
        }
        return changed
    }

    fun recommendedWindowSizePx(diameterDp: Int): Int {
        return ((diameterDp * 2.1f) * density).roundToInt().coerceAtLeast(1)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = cursorDiameterPx / 2f

        if (gestureMode == GestureMode.AIR_SCROLL) {
            val badgeRadius = (radius * 1.15f).coerceAtLeast(14f * density)
            canvas.drawCircle(cx, cy, badgeRadius * 1.25f, haloPaint)
            canvas.drawCircle(cx, cy, badgeRadius, scrollBadgePaint)
            canvas.drawCircle(cx, cy, badgeRadius, contrastBorderPaint)
            canvas.drawCircle(cx, cy, badgeRadius, ringPaint)

            // Up & down chevrons inside scroll badge
            val arrowHalfW = badgeRadius * 0.36f
            val arrowOffset = badgeRadius * 0.30f
            val arrowTip = badgeRadius * 0.24f

            chevronPath.reset()
            chevronPath.moveTo(cx - arrowHalfW, cy - arrowOffset + arrowTip * 0.55f)
            chevronPath.lineTo(cx, cy - arrowOffset - arrowTip * 0.55f)
            chevronPath.lineTo(cx + arrowHalfW, cy - arrowOffset + arrowTip * 0.55f)

            chevronPath.moveTo(cx - arrowHalfW, cy + arrowOffset - arrowTip * 0.55f)
            chevronPath.lineTo(cx, cy + arrowOffset + arrowTip * 0.55f)
            chevronPath.lineTo(cx + arrowHalfW, cy + arrowOffset - arrowTip * 0.55f)
            canvas.drawPath(chevronPath, scrollArrowPaint)
            return
        }

        if ((isPinching || isDragging) && isHandDetected) {
            canvas.drawCircle(cx, cy, radius * (if (isDragging) 1.8f else 1.6f), haloPaint)
        }

        fillPaint.alpha = when {
            isDragging && isHandDetected -> 125
            isPinching && isHandDetected -> 96
            else -> 38
        }
        canvas.drawCircle(cx, cy, radius * 0.92f, fillPaint)
        canvas.drawCircle(cx, cy, radius, contrastBorderPaint)
        canvas.drawCircle(cx, cy, radius, ringPaint)

        val dotRadius = (radius * 0.25f).coerceAtLeast(3f * density)
        canvas.drawCircle(cx, cy, dotRadius, centerDotPaint)
        canvas.drawCircle(cx, cy, dotRadius, dotBorderPaint)
    }
}
