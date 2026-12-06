package com.example.gestures

import com.example.data.NormalizedPoint

/**
 * Edge-triggered single-tap state machine for thumb-index pinch.
 * Fires once on the transition from open -> pinched, and suppresses repeated clicks
 * while the user's fingers remain pinched or during the short anti-bounce cooldown.
 */
class PinchTapStateMachine(
    private val minTapCooldownMs: Long = DEFAULT_TAP_COOLDOWN_MS
) {
    private var wasPinching: Boolean = false
    private var lastTapTimestampMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onFrame(
        handDetected: Boolean,
        isPinching: Boolean,
        cursorPosition: NormalizedPoint,
        timestampMs: Long
    ): NormalizedPoint? {
        if (!handDetected) {
            wasPinching = false
            return null
        }

        val isRisingEdge = !wasPinching && isPinching
        wasPinching = isPinching

        if (!isRisingEdge) {
            return null
        }

        val elapsedSinceLastTap = if (lastTapTimestampMs == Long.MIN_VALUE) {
            Long.MAX_VALUE
        } else {
            timestampMs - lastTapTimestampMs
        }

        if (elapsedSinceLastTap < minTapCooldownMs) {
            return null
        }

        lastTapTimestampMs = timestampMs
        return cursorPosition
    }

    @Synchronized
    fun reset() {
        wasPinching = false
        lastTapTimestampMs = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_TAP_COOLDOWN_MS = 320L
    }
}
