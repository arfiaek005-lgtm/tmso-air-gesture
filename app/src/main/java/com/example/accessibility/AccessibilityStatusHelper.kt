package com.example.accessibility

import com.example.data.AccessibilityStatus

/**
 * Reports accessibility readiness for TMSO.
 * V0.2 does not register or auto-enable an AccessibilityService; cursor preview operates strictly in-app.
 */
object AccessibilityStatusHelper {

    fun getStatus(): AccessibilityStatus = AccessibilityStatus.NOT_CONFIGURED_V02
}
