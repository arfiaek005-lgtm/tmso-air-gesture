package com.example.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.example.data.CursorConfig
import kotlin.math.roundToInt

/**
 * Lightweight, non-interactive Samurai Red cursor view rendered inside an Accessibility overlay.
 */
class SamuraiFloatingCursorView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density

    private var cursorDiameterPx: Float = CursorConfig.DEFAULT_CURSOR_DIAMETER_DP * density
    private var isPinching: Boolean = false
    private var isHandDetected: Boolean = false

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

    fun updateVisualState(
        diameterDp: Int,
        handDetected: Boolean,
        pinching: Boolean
    ): Boolean {
        val newDiameterPx = diameterDp * density
        val changed = newDiameterPx != cursorDiameterPx ||
            handDetected != isHandDetected ||
            pinching != isPinching
        if (changed) {
            cursorDiameterPx = newDiameterPx
            isHandDetected = handDetected
            isPinching = pinching
            val alphaFactor = if (handDetected) 1.0f else 0.45f
            alpha = alphaFactor
            invalidate()
        }
        return changed
    }

    fun recommendedWindowSizePx(diameterDp: Int): Int {
        return ((diameterDp * 1.9f) * density).roundToInt().coerceAtLeast(1)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = cursorDiameterPx / 2f

        if (isPinching && isHandDetected) {
            canvas.drawCircle(cx, cy, radius * 1.65f, haloPaint)
        }

        fillPaint.alpha = if (isPinching && isHandDetected) 96 else 38
        canvas.drawCircle(cx, cy, radius * 0.92f, fillPaint)
        canvas.drawCircle(cx, cy, radius, contrastBorderPaint)
        canvas.drawCircle(cx, cy, radius, ringPaint)

        val dotRadius = (radius * 0.25f).coerceAtLeast(3f * density)
        canvas.drawCircle(cx, cy, dotRadius, centerDotPaint)
        canvas.drawCircle(cx, cy, dotRadius, dotBorderPaint)
    }
}
