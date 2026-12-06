package com.example.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.example.data.CursorConfig
import com.example.data.GestureMode
import com.example.data.GestureState
import kotlin.math.roundToInt

/**
 * Lightweight, non-interactive Samurai Red cursor view rendered inside an Accessibility overlay.
 * Visually differentiates between Pointer mode, Smart Glide 2D mode, and Temporary Lost dim state.
 */
class SamuraiFloatingCursorView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density

    private var cursorDiameterPx: Float = CursorConfig.DEFAULT_CURSOR_DIAMETER_DP * density
    private var isPinching: Boolean = false
    private var isDragging: Boolean = false
    private var isHandDetected: Boolean = false
    private var gestureMode: GestureMode = GestureMode.POINTER
    private var gestureState: GestureState = GestureState.TRACKING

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
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.rgb(245, 245, 242)
    }

    fun updateVisualState(
        diameterDp: Int,
        handDetected: Boolean,
        pinching: Boolean,
        dragging: Boolean,
        mode: GestureMode,
        state: GestureState = GestureState.CURSOR
    ): Boolean {
        val newDiameterPx = diameterDp * density
        val changed = newDiameterPx != cursorDiameterPx ||
            handDetected != isHandDetected ||
            pinching != isPinching ||
            dragging != isDragging ||
            mode != gestureMode ||
            state != gestureState
        if (changed) {
            cursorDiameterPx = newDiameterPx
            isHandDetected = handDetected
            isPinching = pinching
            isDragging = dragging
            gestureMode = mode
            gestureState = state
            alpha = when {
                state == GestureState.TEMPORARY_LOST || !handDetected -> 0.42f
                else -> 1.0f
            }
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

        if (gestureMode == GestureMode.AIR_SCROLL || gestureState == GestureState.SMART_GLIDE) {
            val badgeRadius = (radius * 1.2f).coerceAtLeast(15f * density)
            canvas.drawCircle(cx, cy, badgeRadius * 1.25f, haloPaint)
            canvas.drawCircle(cx, cy, badgeRadius, scrollBadgePaint)
            canvas.drawCircle(cx, cy, badgeRadius, contrastBorderPaint)
            canvas.drawCircle(cx, cy, badgeRadius, ringPaint)

            // 4-directional Smart Glide 2D chevrons
            val wing = badgeRadius * 0.25f
            val offset = badgeRadius * 0.48f
            val tip = badgeRadius * 0.20f

            chevronPath.reset()
            // Top
            chevronPath.moveTo(cx - wing, cy - offset + tip)
            chevronPath.lineTo(cx, cy - offset - tip * 0.55f)
            chevronPath.lineTo(cx + wing, cy - offset + tip)
            // Bottom
            chevronPath.moveTo(cx - wing, cy + offset - tip)
            chevronPath.lineTo(cx, cy + offset + tip * 0.55f)
            chevronPath.lineTo(cx + wing, cy + offset - tip)
            // Left
            chevronPath.moveTo(cx - offset + tip, cy - wing)
            chevronPath.lineTo(cx - offset - tip * 0.55f, cy)
            chevronPath.lineTo(cx - offset + tip, cy + wing)
            // Right
            chevronPath.moveTo(cx + offset - tip, cy - wing)
            chevronPath.lineTo(cx + offset + tip * 0.55f, cy)
            chevronPath.lineTo(cx + offset - tip, cy + wing)

            canvas.drawPath(chevronPath, scrollArrowPaint)
            canvas.drawCircle(cx, cy, (badgeRadius * 0.14f).coerceAtLeast(2.5f * density), centerDotPaint)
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
