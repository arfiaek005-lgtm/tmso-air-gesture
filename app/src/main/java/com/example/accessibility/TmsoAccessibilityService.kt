package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.cursor.CursorCoordinateMapper
import com.example.data.AirMouseRuntimeBridge
import com.example.data.NormalizedPoint
import com.example.data.ScreenBounds
import com.example.data.SystemCursorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Opt-in AccessibilityService responsible for:
 * 1. Hosting the non-focusable, non-touchable Samurai Red floating cursor via TYPE_ACCESSIBILITY_OVERLAY.
 * 2. Dispatching system-wide single-tap gestures via dispatchGesture() when pinch transitions occur.
 */
class TmsoAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var cursorView: SamuraiFloatingCursorView? = null
    private var cursorLayoutParams: WindowManager.LayoutParams? = null
    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var isConnected = false

    @Volatile
    private var currentBounds = ScreenBounds(widthPx = 1080, heightPx = 2400)

    private var lastAppliedX: Int = Int.MIN_VALUE
    private var lastAppliedY: Int = Int.MIN_VALUE
    private var lastAppliedSize: Int = -1
    private var lastAppliedVisibility: Int = -1

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        AirMouseRuntimeBridge.setAccessibilityConnected(true)

        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        refreshScreenBounds()
        attachCursorOverlay()
        startObservingRuntimeBridge()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Privacy-first: TMSO does not read screen content or track accessibility events.
    }

    override fun onInterrupt() {
        hideCursorOverlay()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshScreenBounds()
        applyCursorState(AirMouseRuntimeBridge.cursorState.value)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }

    private fun startObservingRuntimeBridge() {
        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope

        scope.launch {
            AirMouseRuntimeBridge.cursorState.collect { state ->
                applyCursorState(state)
            }
        }

        scope.launch {
            AirMouseRuntimeBridge.tapEvents.collect { normalizedPoint ->
                if (isConnected) {
                    val screenPt = CursorCoordinateMapper.toScreenPixels(
                        normalized = normalizedPoint,
                        bounds = currentBounds
                    )
                    dispatchSystemTap(screenPt.x, screenPt.y)
                }
            }
        }
    }

    private fun attachCursorOverlay() {
        val wm = windowManager ?: return
        if (cursorView != null) return

        val view = SamuraiFloatingCursorView(this).apply {
            visibility = View.GONE
        }
        val windowSize = view.recommendedWindowSizePx(AirMouseRuntimeBridge.cursorState.value.cursorDiameterDp)

        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        val params = WindowManager.LayoutParams(
            windowSize,
            windowSize,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Always TOP | LEFT so screen pixel coordinates stay absolute even when UI is Arabic RTL
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0
            y = 0
        }

        try {
            wm.addView(view, params)
            cursorView = view
            cursorLayoutParams = params
            lastAppliedSize = windowSize
            lastAppliedVisibility = View.GONE
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to attach accessibility cursor overlay", t)
        }
    }

    private fun applyCursorState(state: SystemCursorState) {
        val wm = windowManager ?: return
        val view = cursorView ?: return
        val params = cursorLayoutParams ?: return

        val targetVisibility = if (state.visible && isConnected) View.VISIBLE else View.GONE
        if (targetVisibility != lastAppliedVisibility) {
            view.visibility = targetVisibility
            lastAppliedVisibility = targetVisibility
        }

        if (targetVisibility != View.VISIBLE) return

        view.updateVisualState(
            diameterDp = state.cursorDiameterDp,
            handDetected = state.handDetected,
            pinching = state.isPinching
        )

        val windowSize = view.recommendedWindowSizePx(state.cursorDiameterDp)
        val screenPoint = CursorCoordinateMapper.toScreenPixels(
            normalized = NormalizedPoint(state.normalizedX, state.normalizedY),
            bounds = currentBounds
        )
        val targetX = (screenPoint.x - windowSize / 2f).roundToInt()
        val targetY = (screenPoint.y - windowSize / 2f).roundToInt()

        if (targetX != lastAppliedX || targetY != lastAppliedY || windowSize != lastAppliedSize) {
            params.width = windowSize
            params.height = windowSize
            params.x = targetX
            params.y = targetY
            try {
                wm.updateViewLayout(view, params)
                lastAppliedX = targetX
                lastAppliedY = targetY
                lastAppliedSize = windowSize
            } catch (t: Throwable) {
                Log.w(TAG, "Failed updating cursor overlay position", t)
            }
        }
    }

    private fun dispatchSystemTap(xPx: Float, yPx: Float) {
        if (!isConnected) return
        val bounds = currentBounds
        if (bounds.widthPx <= 0 || bounds.heightPx <= 0) return

        val safeX = xPx.coerceIn(0f, (bounds.widthPx - 1).toFloat())
        val safeY = yPx.coerceIn(0f, (bounds.heightPx - 1).toFloat())

        val tapPath = Path().apply {
            moveTo(safeX, safeY)
        }
        val stroke = GestureDescription.StrokeDescription(tapPath, 0L, TAP_DURATION_MS)
        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        try {
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        Log.d(TAG, "Tap gesture cancelled by system")
                    }
                },
                null
            )
            if (!accepted) {
                Log.w(TAG, "dispatchGesture returned false at ($safeX, $safeY)")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "dispatchGesture failed", t)
        }
    }

    private fun refreshScreenBounds() {
        val wm = windowManager ?: return
        currentBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            val rect = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            ScreenBounds(
                widthPx = rect.width(),
                heightPx = rect.height(),
                insetLeftPx = insets.left,
                insetTopPx = insets.top,
                insetRightPx = insets.right,
                insetBottomPx = insets.bottom
            )
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getRealMetrics(dm)
            ScreenBounds(
                widthPx = dm.widthPixels,
                heightPx = dm.heightPixels
            )
        }
    }

    private fun hideCursorOverlay() {
        cursorView?.visibility = View.GONE
        lastAppliedVisibility = View.GONE
    }

    private fun teardown() {
        isConnected = false
        AirMouseRuntimeBridge.setAccessibilityConnected(false)
        serviceScope?.cancel()
        serviceScope = null

        val wm = windowManager
        val view = cursorView
        if (wm != null && view != null) {
            try {
                wm.removeViewImmediate(view)
            } catch (_: Throwable) {
            }
        }
        cursorView = null
        cursorLayoutParams = null
        windowManager = null
        lastAppliedX = Int.MIN_VALUE
        lastAppliedY = Int.MIN_VALUE
        lastAppliedSize = -1
        lastAppliedVisibility = -1
    }

    companion object {
        private const val TAG = "TmsoAccessibility"
        private const val TAP_DURATION_MS = 45L
    }
}
