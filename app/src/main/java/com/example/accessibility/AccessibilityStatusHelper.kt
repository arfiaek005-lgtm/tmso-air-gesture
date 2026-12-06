package com.example.accessibility

import com.example.data.AccessibilityStatus

/**
 * Reports accessibility readiness for TMSO.
 * V0.1 does not register or auto-enable an AccessibilityService.
 */
object AccessibilityStatusHelper {

    fun getStatus(): AccessibilityStatus {
        return AccessibilityStatus.NOT_CONFIGURED_V01
    }

    fun getFutureRequirementReason(): String {
        return "Android restricts apps from performing taps, drags, or back gestures inside other apps " +
            "without an explicit AccessibilityService opt-in. TMSO V0.1 does not register or auto-enable " +
            "any accessibility service."
    }
}
