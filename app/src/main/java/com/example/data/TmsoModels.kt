package com.example.data

enum class AirMouseStatus {
    STANDBY,
    PREVIEW_ACTIVE
}

enum class CameraPermissionStatus {
    GRANTED,
    NOT_GRANTED,
    DENIED_AFTER_PROMPT
}

enum class AccessibilityStatus {
    NOT_CONFIGURED_V01,
    DISABLED,
    ENABLED
}

enum class GestureAvailability {
    COMING_SOON,
    UNAVAILABLE_IN_V01
}

data class CursorConfig(
    val diameterDp: Int = DEFAULT_CURSOR_DIAMETER_DP,
    val sensitivityMultiplier: Float = DEFAULT_SENSITIVITY
) {
    companion object {
        const val MIN_CURSOR_DIAMETER_DP = 20
        const val MAX_CURSOR_DIAMETER_DP = 56
        const val DEFAULT_CURSOR_DIAMETER_DP = 34
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        const val DEFAULT_SENSITIVITY = 1.0f
    }
}

data class GestureMapping(
    val id: String,
    val name: String,
    val gestureTrigger: String,
    val plannedAction: String,
    val targetVersion: String,
    val availability: GestureAvailability
)

data class TmsoUiState(
    val airMouseStatus: AirMouseStatus = AirMouseStatus.STANDBY,
    val cameraPermissionStatus: CameraPermissionStatus = CameraPermissionStatus.NOT_GRANTED,
    val accessibilityStatus: AccessibilityStatus = AccessibilityStatus.NOT_CONFIGURED_V01,
    val cursorConfig: CursorConfig = CursorConfig(),
    val trackingStatusLabel: String = "STANDBY • V0.1",
    val plannedGestures: List<GestureMapping> = emptyList(),
    val showCameraRationaleBanner: Boolean = false
)
