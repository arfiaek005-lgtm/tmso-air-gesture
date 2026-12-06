package com.example.gestures

import com.example.R
import com.example.data.GestureAvailability
import com.example.data.GestureMapping

/**
 * Authoritative catalog of TMSO gestures using localized string resources.
 * Distinguishes honestly between system-wide, experimental, and planned gestures.
 */
object GestureCatalog {

    fun getMappings(): List<GestureMapping> = listOf(
        GestureMapping(
            id = "gesture_index_move",
            nameResId = R.string.gesture_index_move_name,
            triggerResId = R.string.gesture_index_move_trigger,
            actionResId = R.string.gesture_index_move_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_pinch_click",
            nameResId = R.string.gesture_pinch_click_name,
            triggerResId = R.string.gesture_pinch_click_trigger,
            actionResId = R.string.gesture_pinch_click_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_pinch_drag",
            nameResId = R.string.gesture_pinch_drag_name,
            triggerResId = R.string.gesture_pinch_drag_trigger,
            actionResId = R.string.gesture_pinch_drag_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_scroll",
            nameResId = R.string.gesture_scroll_name,
            triggerResId = R.string.gesture_scroll_trigger,
            actionResId = R.string.gesture_scroll_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_notification_shade",
            nameResId = R.string.gesture_notifications_name,
            triggerResId = R.string.gesture_notifications_trigger,
            actionResId = R.string.gesture_notifications_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_smart_like",
            nameResId = R.string.gesture_smart_like_name,
            triggerResId = R.string.gesture_smart_like_trigger,
            actionResId = R.string.gesture_smart_like_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.SYSTEM_WIDE_V03
        ),
        GestureMapping(
            id = "gesture_screen_off",
            nameResId = R.string.gesture_screen_off_name,
            triggerResId = R.string.gesture_screen_off_trigger,
            actionResId = R.string.gesture_screen_off_action,
            targetVersion = "V0.5",
            availability = GestureAvailability.EXPERIMENTAL
        ),
        GestureMapping(
            id = "gesture_flick_back",
            nameResId = R.string.gesture_flick_back_name,
            triggerResId = R.string.gesture_flick_back_trigger,
            actionResId = R.string.gesture_flick_back_action,
            targetVersion = "V0.6",
            availability = GestureAvailability.PLANNED
        ),
        GestureMapping(
            id = "gesture_dwell_click",
            nameResId = R.string.gesture_dwell_click_name,
            triggerResId = R.string.gesture_dwell_click_trigger,
            actionResId = R.string.gesture_dwell_click_action,
            targetVersion = "V0.6",
            availability = GestureAvailability.PLANNED
        )
    )
}
