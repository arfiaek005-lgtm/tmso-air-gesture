package com.example.gestures

import com.example.data.GestureAvailability
import com.example.data.GestureMapping

/**
 * Planned gesture vocabulary for TMSO.
 * V0.1 exposes these mappings strictly as unavailable / coming soon without simulating recognition.
 */
object GestureCatalog {

    fun getPlannedMappings(): List<GestureMapping> = listOf(
        GestureMapping(
            id = "gesture_index_point",
            name = "Index Fingertip Tracking",
            gestureTrigger = "Extend index finger toward front camera",
            plannedAction = "Move floating Air Mouse cursor smoothly across screen",
            targetVersion = "V0.2",
            availability = GestureAvailability.COMING_SOON
        ),
        GestureMapping(
            id = "gesture_pinch_tap",
            name = "Precision Pinch Tap",
            gestureTrigger = "Pinch index fingertip and thumb together briefly",
            plannedAction = "Trigger primary tap / click at cursor position",
            targetVersion = "V0.3",
            availability = GestureAvailability.COMING_SOON
        ),
        GestureMapping(
            id = "gesture_pinch_hold_drag",
            name = "Pinch Hold & Drag",
            gestureTrigger = "Hold pinch while moving hand vertically or horizontally",
            plannedAction = "Scroll feeds or drag UI elements touchlessly",
            targetVersion = "V0.3",
            availability = GestureAvailability.UNAVAILABLE_IN_V01
        ),
        GestureMapping(
            id = "gesture_two_finger_spread",
            name = "Two-Finger Flick Back",
            gestureTrigger = "Quick lateral flick with index and middle fingers",
            plannedAction = "Perform Android system Back navigation",
            targetVersion = "V0.3",
            availability = GestureAvailability.UNAVAILABLE_IN_V01
        ),
        GestureMapping(
            id = "gesture_open_palm_pause",
            name = "Open Palm Pause",
            gestureTrigger = "Hold open palm steady for 1.0 second",
            plannedAction = "Pause cursor output without closing session",
            targetVersion = "V0.4",
            availability = GestureAvailability.UNAVAILABLE_IN_V01
        ),
        GestureMapping(
            id = "gesture_dwell_click",
            name = "Dwell Auto-Click",
            gestureTrigger = "Keep fingertip steady over target for 800 ms",
            plannedAction = "Hands-free selection option for accessibility",
            targetVersion = "V0.4",
            availability = GestureAvailability.UNAVAILABLE_IN_V01
        )
    )
}
