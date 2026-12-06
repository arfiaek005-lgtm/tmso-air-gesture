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
 * foreground service, the AccessibilityService cursor/tap executor, and the UI ViewModel.
 */
object AirMouseRuntimeBridge {

    private val _systemTrackingState = MutableStateFlow<SystemTrackingState>(SystemTrackingState.Stopped)
    val systemTrackingState: StateFlow<SystemTrackingState> = _systemTrackingState.asStateFlow()

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _cursorState = MutableStateFlow(SystemCursorState())
    val cursorState: StateFlow<SystemCursorState> = _cursorState.asStateFlow()

    private val _tapEvents = MutableSharedFlow<NormalizedPoint>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val tapEvents: SharedFlow<NormalizedPoint> = _tapEvents.asSharedFlow()

    fun setTrackingState(state: SystemTrackingState) {
        _systemTrackingState.value = state
        if (state !is SystemTrackingState.Active) {
            _cursorState.value = _cursorState.value.copy(
                visible = false,
                handDetected = false,
                isPinching = false
            )
        }
    }

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun updateCursorState(state: SystemCursorState) {
        _cursorState.value = state
    }

    fun emitTap(point: NormalizedPoint) {
        _tapEvents.tryEmit(point)
    }

    fun reset() {
        _systemTrackingState.value = SystemTrackingState.Stopped
        _cursorState.value = SystemCursorState()
    }
}
