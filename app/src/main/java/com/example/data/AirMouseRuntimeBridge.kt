package com.example.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe and lifecycle-safe runtime state bridge connecting the camera tracking
 * foreground service, the AccessibilityService gesture executor, and the UI ViewModel.
 */
object AirMouseRuntimeBridge {

    private val _systemTrackingState = MutableStateFlow<SystemTrackingState>(SystemTrackingState.Stopped)
    val systemTrackingState: StateFlow<SystemTrackingState> = _systemTrackingState.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _cursorState = MutableStateFlow(SystemCursorState())
    val cursorState: StateFlow<SystemCursorState> = _cursorState.asStateFlow()

    private val _gestureMode = MutableStateFlow(GestureMode.POINTER)
    val gestureMode: StateFlow<GestureMode> = _gestureMode.asStateFlow()

    private val _activePackageName = MutableStateFlow<String?>(null)
    val activePackageName: StateFlow<String?> = _activePackageName.asStateFlow()

    private val _latestGestureFeedback = MutableStateFlow<GestureFeedbackEvent?>(null)
    val latestGestureFeedback: StateFlow<GestureFeedbackEvent?> = _latestGestureFeedback.asStateFlow()

    private val _tapEvents = MutableSharedFlow<NormalizedPoint>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val tapEvents: SharedFlow<NormalizedPoint> = _tapEvents.asSharedFlow()

    private val _dragEvents = MutableSharedFlow<DragGestureEvent>(
        replay = 0,
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val dragEvents: SharedFlow<DragGestureEvent> = _dragEvents.asSharedFlow()

    private val _scrollEvents = MutableSharedFlow<AirScrollDispatchEvent>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val scrollEvents: SharedFlow<AirScrollDispatchEvent> = _scrollEvents.asSharedFlow()

    private val _likeEvents = MutableSharedFlow<SmartLikeDispatchRequest>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val likeEvents: SharedFlow<SmartLikeDispatchRequest> = _likeEvents.asSharedFlow()

    fun setTrackingState(state: SystemTrackingState) {
        _systemTrackingState.value = state
        if (state !is SystemTrackingState.Active) {
            _gestureMode.value = GestureMode.POINTER
            _cursorState.value = _cursorState.value.copy(
                visible = false,
                handDetected = false,
                isPinching = false,
                isDragging = false,
                gestureMode = GestureMode.POINTER
            )
        }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
        if (!connected) {
            _activePackageName.value = null
        }
    }

    fun updateCursorState(state: SystemCursorState) {
        _cursorState.value = state
        _gestureMode.value = state.gestureMode
    }

    fun updateGestureMode(mode: GestureMode) {
        _gestureMode.value = mode
    }

    fun updateActivePackageName(packageName: String?) {
        _activePackageName.value = packageName
    }

    fun emitTap(point: NormalizedPoint) {
        _tapEvents.tryEmit(point)
    }

    fun emitDrag(event: DragGestureEvent) {
        _dragEvents.tryEmit(event)
    }

    fun emitScroll(event: AirScrollDispatchEvent) {
        _scrollEvents.tryEmit(event)
    }

    fun emitLike(request: SmartLikeDispatchRequest) {
        _likeEvents.tryEmit(request)
    }

    fun publishFeedback(event: GestureFeedbackEvent) {
        _latestGestureFeedback.value = event
    }

    fun reset() {
        _systemTrackingState.value = SystemTrackingState.Stopped
        _cursorState.value = SystemCursorState()
        _gestureMode.value = GestureMode.POINTER
        _latestGestureFeedback.value = null
    }
}
