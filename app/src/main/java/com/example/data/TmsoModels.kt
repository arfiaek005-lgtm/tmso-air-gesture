package com.example.data

import androidx.annotation.StringRes

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    ARABIC("ar");

    companion object {
        fun fromTag(tag: String?): AppLanguage? =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
    }
}

enum class AppThemeMode(val key: String) {
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

enum class AirMouseStatus {
    STANDBY,
    ACTIVE_PREVIEW
}

enum class CameraPermissionStatus {
    GRANTED,
    NOT_GRANTED,
    DENIED_AFTER_PROMPT
}

enum class AccessibilityStatus {
    DISABLED,
    ENABLED
}

enum class GestureAvailability {
    SYSTEM_WIDE_V03,
    IN_APP_PREVIEW,
    PLANNED
}

data class CursorConfig(
    val diameterDp: Int = DEFAULT_CURSOR_DIAMETER_DP,
    val sensitivityMultiplier: Float = DEFAULT_SENSITIVITY,
    val smoothingPercent: Int = DEFAULT_SMOOTHING_PERCENT
) {
    companion object {
        const val MIN_CURSOR_DIAMETER_DP = 18
        const val MAX_CURSOR_DIAMETER_DP = 52
        const val DEFAULT_CURSOR_DIAMETER_DP = 28

        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        const val DEFAULT_SENSITIVITY = 1.2f

        const val MIN_SMOOTHING_PERCENT = 0
        const val MAX_SMOOTHING_PERCENT = 90
        const val DEFAULT_SMOOTHING_PERCENT = 65
    }
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f
)

data class ScreenBounds(
    val widthPx: Int,
    val heightPx: Int,
    val insetLeftPx: Int = 0,
    val insetTopPx: Int = 0,
    val insetRightPx: Int = 0,
    val insetBottomPx: Int = 0
)

data class ScreenPoint(
    val x: Float,
    val y: Float
)

data class HandTrackingFrame(
    val handDetected: Boolean = false,
    val landmarks: List<NormalizedPoint> = emptyList(),
    val indexFingertip: NormalizedPoint? = null,
    val thumbTip: NormalizedPoint? = null,
    val pinchDetected: Boolean = false,
    val frameWidth: Int = 0,
    val frameHeight: Int = 0,
    val inferenceTimeMs: Long = 0L
)

sealed interface CameraTrackingState {
    data object Paused : CameraTrackingState
    data object Initializing : CameraTrackingState
    data object Running : CameraTrackingState
    data class Error(val reason: String) : CameraTrackingState
}

sealed interface SystemTrackingState {
    data object Stopped : SystemTrackingState
    data object Starting : SystemTrackingState
    data object Active : SystemTrackingState
    data class Error(val reason: String) : SystemTrackingState
}

data class SystemCursorState(
    val visible: Boolean = false,
    val normalizedX: Float = 0.5f,
    val normalizedY: Float = 0.5f,
    val handDetected: Boolean = false,
    val isPinching: Boolean = false,
    val cursorDiameterDp: Int = CursorConfig.DEFAULT_CURSOR_DIAMETER_DP
)

data class GestureMapping(
    val id: String,
    @StringRes val nameResId: Int,
    @StringRes val triggerResId: Int,
    @StringRes val actionResId: Int,
    val targetVersion: String,
    val availability: GestureAvailability
)

data class TmsoUserPreferences(
    val cursorConfig: CursorConfig = CursorConfig(),
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val showLandmarkOverlay: Boolean = true
)

data class TmsoUiState(
    val airMouseStatus: AirMouseStatus = AirMouseStatus.STANDBY,
    val cameraPermissionStatus: CameraPermissionStatus = CameraPermissionStatus.NOT_GRANTED,
    val accessibilityStatus: AccessibilityStatus = AccessibilityStatus.DISABLED,
    val isAccessibilityConnected: Boolean = false,
    val systemTrackingState: SystemTrackingState = SystemTrackingState.Stopped,
    val systemCursorState: SystemCursorState = SystemCursorState(),
    val cursorConfig: CursorConfig = CursorConfig(),
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val showLandmarkOverlay: Boolean = true,
    val cameraTrackingState: CameraTrackingState = CameraTrackingState.Paused,
    val handFrame: HandTrackingFrame = HandTrackingFrame(),
    val cursorPosition: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
    val plannedGestures: List<GestureMapping> = emptyList(),
    val showCameraRationaleBanner: Boolean = false,
    val showAccessibilityPromptBanner: Boolean = false
)
