package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.cursor.CursorCoordinateMapper
import com.example.data.AirMouseRuntimeBridge
import com.example.data.AirScrollDispatchEvent
import com.example.data.AppContextCategory
import com.example.data.DragGestureEvent
import com.example.data.GestureAction
import com.example.data.GestureFeedbackEvent
import com.example.data.GestureMode
import com.example.data.GestureState
import com.example.data.LikeConfirmationStatus
import com.example.data.NormalizedPoint
import com.example.data.ScreenBounds
import com.example.data.SmartLikeDispatchRequest
import com.example.data.SystemCursorState
import com.example.data.SystemGestureEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Opt-in AccessibilityService responsible for:
 * 1. Hosting the non-focusable, non-touchable floating cursor / scroll badge via TYPE_ACCESSIBILITY_OVERLAY.
 * 2. Dispatching system taps, continued-stroke drags, long-presses, and vertical Air Scroll gestures.
 * 3. Executing Context-Aware Smart Like using accessible UI node inspection first and safe fallbacks second.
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

    // Serialized scroll gesture state (prevents overlapping gesture cancellation)
    private var isScrollGestureInFlight: Boolean = false
    private var lastScrollStartedAtMs: Long = 0L

    // Serialized continued-stroke drag state
    private var activeDragStroke: GestureDescription.StrokeDescription? = null
    private var lastDragScreenX: Float = 0f
    private var lastDragScreenY: Float = 0f
    private var isDragStrokeInFlight: Boolean = false
    private var pendingDragPoint: Pair<Float, Float>? = null
    private var pendingDragEnd: Boolean = false

    private val feedbackIdGenerator = AtomicLong(1L)

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        AirMouseRuntimeBridge.setAccessibilityConnected(true)

        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        refreshScreenBounds()
        updateActivePackageFromWindowOrEvent(null)
        attachCursorOverlay()
        startObservingRuntimeBridge()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isConnected) return
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            updateActivePackageFromWindowOrEvent(event.packageName?.toString())
        }
    }

    override fun onInterrupt() {
        cancelActiveDragStroke()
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

        scope.launch {
            AirMouseRuntimeBridge.dragEvents.collect { event ->
                if (isConnected) {
                    handleDragEvent(event)
                }
            }
        }

        scope.launch {
            AirMouseRuntimeBridge.scrollEvents.collect { scrollEvent ->
                if (isConnected) {
                    dispatch2DScroll(scrollEvent)
                }
            }
        }

        scope.launch {
            AirMouseRuntimeBridge.likeEvents.collect { likeRequest ->
                if (isConnected) {
                    handleSmartLikeRequest(likeRequest)
                }
            }
        }

        scope.launch {
            AirMouseRuntimeBridge.systemGestureEvents.collect { systemEvent ->
                if (isConnected) {
                    handleSystemGestureEvent(systemEvent)
                }
            }
        }
    }

    private fun updateActivePackageFromWindowOrEvent(eventPackage: String?) {
        val resolved = eventPackage?.takeIf { it.isNotBlank() }
            ?: try {
                rootInActiveWindow?.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
        if (!resolved.isNullOrBlank() && resolved != "com.android.systemui") {
            AirMouseRuntimeBridge.updateActivePackageName(resolved)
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
            pinching = state.isPinching,
            dragging = state.isDragging,
            mode = state.gestureMode,
            state = state.gestureState
        )

        val windowSize = view.recommendedWindowSizePx(state.cursorDiameterDp)
        val screenPoint = if (state.gestureMode == GestureMode.AIR_SCROLL) {
            // Dock scroll mode badge calmly near top-center/side of usable screen so it never obscures feeds
            CursorCoordinateMapper.toScreenPixels(
                normalized = NormalizedPoint(0.88f, 0.14f),
                bounds = currentBounds
            )
        } else {
            CursorCoordinateMapper.toScreenPixels(
                normalized = NormalizedPoint(state.normalizedX, state.normalizedY),
                bounds = currentBounds
            )
        }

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

    private fun dispatchSystemTap(
        xPx: Float,
        yPx: Float,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (!isConnected) {
            onComplete?.invoke(false)
            return
        }
        val bounds = currentBounds
        if (bounds.widthPx <= 0 || bounds.heightPx <= 0) {
            onComplete?.invoke(false)
            return
        }

        val safeX = xPx.coerceIn(0f, (bounds.widthPx - 1).toFloat())
        val safeY = yPx.coerceIn(0f, (bounds.heightPx - 1).toFloat())

        val tapPath = Path().apply { moveTo(safeX, safeY) }
        val stroke = GestureDescription.StrokeDescription(tapPath, 0L, TAP_DURATION_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        try {
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onComplete?.invoke(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onComplete?.invoke(false)
                    }
                },
                null
            )
            if (!accepted) {
                onComplete?.invoke(false)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "dispatchSystemTap failed", t)
            onComplete?.invoke(false)
        }
    }

    private fun dispatchDoubleTap(
        xPx: Float,
        yPx: Float,
        onComplete: (Boolean) -> Unit
    ) {
        if (!isConnected) {
            onComplete(false)
            return
        }
        val bounds = currentBounds
        if (bounds.widthPx <= 0 || bounds.heightPx <= 0) {
            onComplete(false)
            return
        }

        val safeX = xPx.coerceIn(0f, (bounds.widthPx - 1).toFloat())
        val safeY = yPx.coerceIn(0f, (bounds.heightPx - 1).toFloat())

        val tap1Path = Path().apply { moveTo(safeX, safeY) }
        val tap2Path = Path().apply { moveTo(safeX, safeY) }

        val stroke1 = GestureDescription.StrokeDescription(tap1Path, 0L, TAP_DURATION_MS)
        val stroke2 = GestureDescription.StrokeDescription(tap2Path, TAP_DURATION_MS + DOUBLE_TAP_GAP_MS, TAP_DURATION_MS)

        val gesture = GestureDescription.Builder()
            .addStroke(stroke1)
            .addStroke(stroke2)
            .build()

        try {
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onComplete(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onComplete(false)
                    }
                },
                null
            )
            if (!accepted) {
                onComplete(false)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "dispatchDoubleTap failed", t)
            onComplete(false)
        }
    }

    private fun dispatch2DScroll(event: AirScrollDispatchEvent) {
        val now = SystemClock.uptimeMillis()
        if (isScrollGestureInFlight && (now - lastScrollStartedAtMs) < SCROLL_SAFETY_TIMEOUT_MS) {
            return
        }

        val bounds = currentBounds
        val safeLeft = bounds.insetLeftPx + bounds.widthPx * 0.20f
        val safeRight = bounds.widthPx - bounds.insetRightPx - bounds.widthPx * 0.20f
        val safeTop = bounds.insetTopPx + bounds.heightPx * 0.22f
        val safeBottom = bounds.heightPx - bounds.insetBottomPx - bounds.heightPx * 0.22f

        val usableWidth = (safeRight - safeLeft).coerceAtLeast(100f)
        val usableHeight = (safeBottom - safeTop).coerceAtLeast(120f)
        val centerX = (safeLeft + safeRight) * 0.5f
        val centerY = (safeTop + safeBottom) * 0.5f

        val halfStrokeX = (event.deltaXFraction * usableWidth * 0.5f)
            .coerceIn(-usableWidth * 0.42f, usableWidth * 0.42f)
        val halfStrokeY = (event.deltaYFraction * usableHeight * 0.5f)
            .coerceIn(-usableHeight * 0.42f, usableHeight * 0.42f)

        val startX = (centerX - halfStrokeX).coerceIn(safeLeft, safeRight)
        val endX = (centerX + halfStrokeX).coerceIn(safeLeft, safeRight)
        val startY = (centerY - halfStrokeY).coerceIn(safeTop, safeBottom)
        val endY = (centerY + halfStrokeY).coerceIn(safeTop, safeBottom)

        val distance = kotlin.math.hypot((endX - startX).toDouble(), (endY - startY).toDouble())
        if (distance < 8.0) return

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, event.durationMs.coerceIn(100L, 420L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        isScrollGestureInFlight = true
        lastScrollStartedAtMs = now
        try {
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        isScrollGestureInFlight = false
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        isScrollGestureInFlight = false
                    }
                },
                null
            )
            if (!accepted) {
                isScrollGestureInFlight = false
            }
        } catch (t: Throwable) {
            isScrollGestureInFlight = false
            Log.w(TAG, "dispatch2DScroll failed", t)
        }
    }

    private fun handleSystemGestureEvent(event: SystemGestureEvent) {
        when (event) {
            SystemGestureEvent.OpenNotifications -> {
                val ok = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = "System",
                    detail = if (ok) "Notification shade opened" else "Unable to open notifications"
                )
            }

            SystemGestureEvent.OpenQuickSettings -> {
                val ok = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = "System",
                    detail = if (ok) "Quick Settings opened" else "Unable to open Quick Settings"
                )
            }

            SystemGestureEvent.ScreenOff -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val ok = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                    publishFeedback(
                        status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.UNAVAILABLE,
                        appLabel = "System",
                        detail = if (ok) "Screen Off executed" else "Screen lock blocked by device or policy"
                    )
                } else {
                    publishFeedback(
                        status = LikeConfirmationStatus.UNAVAILABLE,
                        appLabel = "System",
                        detail = "Screen Off requires Android 9 (API 28) or higher"
                    )
                }
            }
        }
    }

    private fun handleDragEvent(event: DragGestureEvent) {
        when (event) {
            is DragGestureEvent.LongPress -> {
                val pt = CursorCoordinateMapper.toScreenPixels(event.point, currentBounds)
                val path = Path().apply { moveTo(pt.x, pt.y) }
                val stroke = GestureDescription.StrokeDescription(path, 0L, LONG_PRESS_DURATION_MS)
                try {
                    dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
                } catch (t: Throwable) {
                    Log.w(TAG, "LongPress dispatch failed", t)
                }
            }

            is DragGestureEvent.Start -> {
                val fromPt = CursorCoordinateMapper.toScreenPixels(event.from, currentBounds)
                val toPt = CursorCoordinateMapper.toScreenPixels(event.to, currentBounds)
                val path = Path().apply {
                    moveTo(fromPt.x, fromPt.y)
                    lineTo(toPt.x, toPt.y)
                }
                val stroke = GestureDescription.StrokeDescription(path, 0L, DRAG_SEGMENT_MS, true)
                activeDragStroke = stroke
                lastDragScreenX = toPt.x
                lastDragScreenY = toPt.y
                pendingDragPoint = null
                pendingDragEnd = false
                dispatchDragSegment(stroke)
            }

            is DragGestureEvent.Move -> {
                val pt = CursorCoordinateMapper.toScreenPixels(event.to, currentBounds)
                if (isDragStrokeInFlight) {
                    pendingDragPoint = pt.x to pt.y
                } else {
                    continueDragTo(pt.x, pt.y, willContinue = true)
                }
            }

            is DragGestureEvent.End -> {
                val pt = CursorCoordinateMapper.toScreenPixels(event.point, currentBounds)
                if (isDragStrokeInFlight) {
                    pendingDragPoint = pt.x to pt.y
                    pendingDragEnd = true
                } else {
                    continueDragTo(pt.x, pt.y, willContinue = false)
                }
            }

            is DragGestureEvent.Cancel -> {
                cancelActiveDragStroke()
            }
        }
    }

    private fun dispatchDragSegment(stroke: GestureDescription.StrokeDescription) {
        isDragStrokeInFlight = true
        try {
            val accepted = dispatchGesture(
                GestureDescription.Builder().addStroke(stroke).build(),
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        isDragStrokeInFlight = false
                        if (!stroke.willContinue()) {
                            activeDragStroke = null
                            pendingDragPoint = null
                            pendingDragEnd = false
                            return
                        }
                        val nextPt = pendingDragPoint
                        val shouldEnd = pendingDragEnd
                        pendingDragPoint = null
                        pendingDragEnd = false
                        if (shouldEnd) {
                            val endX = nextPt?.first ?: lastDragScreenX
                            val endY = nextPt?.second ?: lastDragScreenY
                            continueDragTo(endX, endY, willContinue = false)
                        } else if (nextPt != null) {
                            continueDragTo(nextPt.first, nextPt.second, willContinue = true)
                        }
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        isDragStrokeInFlight = false
                        activeDragStroke = null
                        pendingDragPoint = null
                        pendingDragEnd = false
                    }
                },
                null
            )
            if (!accepted) {
                isDragStrokeInFlight = false
                activeDragStroke = null
            }
        } catch (_: Throwable) {
            isDragStrokeInFlight = false
            activeDragStroke = null
        }
    }

    private fun continueDragTo(targetX: Float, targetY: Float, willContinue: Boolean) {
        val currentStroke = activeDragStroke ?: return
        val path = Path().apply {
            moveTo(lastDragScreenX, lastDragScreenY)
            lineTo(targetX, targetY)
        }
        val nextStroke = currentStroke.continueStroke(path, 0L, DRAG_SEGMENT_MS, willContinue)
        lastDragScreenX = targetX
        lastDragScreenY = targetY
        activeDragStroke = if (willContinue) nextStroke else null
        dispatchDragSegment(nextStroke)
    }

    private fun cancelActiveDragStroke() {
        val currentStroke = activeDragStroke
        if (currentStroke != null && !isDragStrokeInFlight) {
            continueDragTo(lastDragScreenX, lastDragScreenY, willContinue = false)
        } else {
            pendingDragEnd = true
        }
    }

    private fun handleSmartLikeRequest(request: SmartLikeDispatchRequest) {
        val livePkg = try {
            rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        } ?: request.targetPackageName

        val category = AppContextCategory.fromPackageName(livePkg)
        val appLabel = when (category) {
            AppContextCategory.INSTAGRAM -> "Instagram"
            AppContextCategory.TIKTOK -> "TikTok"
            AppContextCategory.YOUTUBE -> "YouTube"
            AppContextCategory.OTHER -> livePkg?.substringAfterLast('.') ?: "Current App"
        }

        when (request.action) {
            GestureAction.NONE -> Unit

            GestureAction.NAVIGATE_BACK -> {
                val ok = performGlobalAction(GLOBAL_ACTION_BACK)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = appLabel,
                    detail = if (ok) "System Back dispatched" else "Back action unavailable"
                )
            }

            GestureAction.NAVIGATE_HOME -> {
                val ok = performGlobalAction(GLOBAL_ACTION_HOME)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = appLabel,
                    detail = if (ok) "Home action dispatched" else "Home action unavailable"
                )
            }

            GestureAction.NAVIGATE_RECENTS -> {
                val ok = performGlobalAction(GLOBAL_ACTION_RECENTS)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = appLabel,
                    detail = if (ok) "Recents action dispatched" else "Recents action unavailable"
                )
            }

            GestureAction.OPEN_NOTIFICATIONS -> {
                val ok = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = appLabel,
                    detail = if (ok) "Notifications opened" else "Notifications unavailable"
                )
            }

            GestureAction.OPEN_QUICK_SETTINGS -> {
                val ok = performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                publishFeedback(
                    status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                    appLabel = appLabel,
                    detail = if (ok) "Quick Settings opened" else "Quick Settings unavailable"
                )
            }

            GestureAction.MEDIA_PLAY_PAUSE -> {
                try {
                    val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
                    val eventTime = SystemClock.uptimeMillis()
                    val downEvent = android.view.KeyEvent(eventTime, eventTime, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                    val upEvent = android.view.KeyEvent(eventTime, eventTime, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                    am?.dispatchMediaKeyEvent(downEvent)
                    am?.dispatchMediaKeyEvent(upEvent)
                    publishFeedback(
                        status = LikeConfirmationStatus.ACTION_EXECUTED,
                        appLabel = appLabel,
                        detail = "Media Play/Pause dispatched"
                    )
                } catch (t: Throwable) {
                    publishFeedback(
                        status = LikeConfirmationStatus.FAILED,
                        appLabel = appLabel,
                        detail = "Media control failed: ${t.message}"
                    )
                }
            }

            GestureAction.VOLUME_UP -> {
                try {
                    val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
                    am?.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI)
                    publishFeedback(
                        status = LikeConfirmationStatus.ACTION_EXECUTED,
                        appLabel = appLabel,
                        detail = "Volume Up"
                    )
                } catch (t: Throwable) {
                    publishFeedback(
                        status = LikeConfirmationStatus.FAILED,
                        appLabel = appLabel,
                        detail = "Volume adjustment failed"
                    )
                }
            }

            GestureAction.VOLUME_DOWN -> {
                try {
                    val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
                    am?.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
                    publishFeedback(
                        status = LikeConfirmationStatus.ACTION_EXECUTED,
                        appLabel = appLabel,
                        detail = "Volume Down"
                    )
                } catch (t: Throwable) {
                    publishFeedback(
                        status = LikeConfirmationStatus.FAILED,
                        appLabel = appLabel,
                        detail = "Volume adjustment failed"
                    )
                }
            }

            GestureAction.LAUNCH_FAVORITE_APP -> {
                val pkg = AirMouseRuntimeBridge.favoriteAppPackage.value.takeIf { !it.isNullOrBlank() }
                if (pkg != null) {
                    val intent = packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            startActivity(intent)
                            publishFeedback(
                                status = LikeConfirmationStatus.ACTION_EXECUTED,
                                appLabel = appLabel,
                                detail = "Launched $pkg"
                            )
                        } catch (t: Throwable) {
                            publishFeedback(
                                status = LikeConfirmationStatus.FAILED,
                                appLabel = appLabel,
                                detail = "Unable to launch app: ${t.message}"
                            )
                        }
                    } else {
                        publishFeedback(
                            status = LikeConfirmationStatus.UNAVAILABLE,
                            appLabel = appLabel,
                            detail = "Favorite app intent not found"
                        )
                    }
                } else {
                    publishFeedback(
                        status = LikeConfirmationStatus.UNAVAILABLE,
                        appLabel = appLabel,
                        detail = "No favorite app configured. Set one in Settings or Action Center."
                    )
                }
            }

            GestureAction.TAP_AT_CURSOR -> {
                val pt = CursorCoordinateMapper.toScreenPixels(request.cursorPoint, currentBounds)
                dispatchSystemTap(pt.x, pt.y) { ok ->
                    publishFeedback(
                        status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                        appLabel = appLabel,
                        detail = if (ok) "Tap dispatched at cursor" else "Tap dispatch cancelled"
                    )
                }
            }

            GestureAction.DOUBLE_TAP_AT_CURSOR -> {
                val pt = CursorCoordinateMapper.toScreenPixels(request.cursorPoint, currentBounds)
                dispatchDoubleTap(pt.x, pt.y) { ok ->
                    publishFeedback(
                        status = if (ok) LikeConfirmationStatus.ACTION_EXECUTED else LikeConfirmationStatus.FAILED,
                        appLabel = appLabel,
                        detail = if (ok) "Double-tap dispatched at cursor" else "Double-tap cancelled"
                    )
                }
            }

            GestureAction.SMART_LIKE -> {
                // Step 1: Prefer accessible UI node identification when available & permitted
                if (request.preferAccessibilityNode) {
                    val root = try {
                        rootInActiveWindow
                    } catch (_: Throwable) {
                        null
                    }
                    when (val outcome = AccessibilityLikeNodeMatcher.findLikeTarget(root, category)) {
                        is NodeSearchOutcome.AlreadyLiked -> {
                            publishFeedback(
                                status = LikeConfirmationStatus.ALREADY_LIKED,
                                appLabel = appLabel,
                                detail = "Already liked — skipped to prevent unlike"
                            )
                            return
                        }

                        is NodeSearchOutcome.ClickTarget -> {
                            val clicked = outcome.node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                            if (outcome.node !== root) {
                                AccessibilityLikeNodeMatcher.safeRecycle(outcome.node)
                            }
                            if (clicked) {
                                publishFeedback(
                                    status = LikeConfirmationStatus.CONFIRMED_NODE,
                                    appLabel = appLabel,
                                    detail = "Like confirmed via UI node"
                                )
                                return
                            }
                        }

                        NodeSearchOutcome.NotFound -> Unit
                    }
                }

                // Step 2: Carefully managed fallback ONLY on supported short-video platforms where double-tap is idempotent Like
                val isShortVideoPlatform = category == AppContextCategory.INSTAGRAM ||
                    category == AppContextCategory.TIKTOK ||
                    category == AppContextCategory.YOUTUBE
                if (isShortVideoPlatform && request.allowVideoDoubleTapFallback) {
                    val bounds = currentBounds
                    val fallbackX = bounds.widthPx * 0.48f
                    val fallbackY = bounds.heightPx * 0.46f
                    dispatchDoubleTap(fallbackX, fallbackY) { ok ->
                        publishFeedback(
                            status = if (ok) {
                                LikeConfirmationStatus.DISPATCHED_FALLBACK_UNCONFIRMED
                            } else {
                                LikeConfirmationStatus.FAILED
                            },
                            appLabel = appLabel,
                            detail = if (ok) {
                                "Double-tap dispatched (unconfirmed by app UI)"
                            } else {
                                "Could not dispatch Like gesture"
                            }
                        )
                    }
                } else {
                    publishFeedback(
                        status = LikeConfirmationStatus.UNAVAILABLE,
                        appLabel = appLabel,
                        detail = "No accessible Like button found"
                    )
                }
            }
        }
    }

    private fun publishFeedback(
        status: LikeConfirmationStatus,
        appLabel: String,
        detail: String
    ) {
        AirMouseRuntimeBridge.publishFeedback(
            GestureFeedbackEvent(
                id = feedbackIdGenerator.getAndIncrement(),
                status = status,
                targetAppLabel = appLabel,
                detail = detail,
                timestampMs = SystemClock.uptimeMillis()
            )
        )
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
        cancelActiveDragStroke()
        isScrollGestureInFlight = false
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
        private const val DOUBLE_TAP_GAP_MS = 85L
        private const val LONG_PRESS_DURATION_MS = 600L
        private const val DRAG_SEGMENT_MS = 38L
        private const val SCROLL_SAFETY_TIMEOUT_MS = 600L
    }
}
