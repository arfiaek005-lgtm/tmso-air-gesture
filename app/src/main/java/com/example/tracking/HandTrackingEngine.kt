package com.example.tracking

/**
 * Represents the state of the future on-device hand & fingertip tracking pipeline.
 * V0.1 deliberately avoids simulating hand landmarks.
 */
sealed interface HandTrackingState {
    data object Idle : HandTrackingState
    data object StandbyPreviewV01 : HandTrackingState
}

interface HandTrackingEngine {
    fun currentState(isAirMouseArmed: Boolean): HandTrackingState
    fun statusSummary(isAirMouseArmed: Boolean): String
}

class V01HandTrackingPlaceholder : HandTrackingEngine {
    override fun currentState(isAirMouseArmed: Boolean): HandTrackingState {
        return if (isAirMouseArmed) {
            HandTrackingState.StandbyPreviewV01
        } else {
            HandTrackingState.Idle
        }
    }

    override fun statusSummary(isAirMouseArmed: Boolean): String {
        return if (isAirMouseArmed) {
            "PREVIEW ARMED • AWAITING V0.2 LANDMARK ENGINE"
        } else {
            "STANDBY • V0.1"
        }
    }
}
