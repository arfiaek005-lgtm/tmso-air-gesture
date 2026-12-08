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
    EXPERIMENTAL,
    PLANNED
}

enum class GestureMode {
    POINTER,
    AIR_SCROLL
}

enum class GestureState {
    TRACKING,
    CURSOR,
    PINCH,
    DRAG,
    SMART_GLIDE,
    NOTIFICATION,
    QUICK_SETTINGS,
    SYSTEM_ACTION,
    TEMPORARY_LOST,
    NEUTRAL_COOLDOWN
}

enum class ScrollActivationGesture(val key: String) {
    TWO_FINGER_HOLD("two_finger_hold"),
    THREE_FINGER_HOLD("three_finger_hold");

    companion object {
        fun fromKey(key: String?): ScrollActivationGesture =
            entries.firstOrNull { it.key == key } ?: TWO_FINGER_HOLD
    }
}

enum class ScrollExitGesture(val key: String) {
    OPEN_PALM_HOLD("open_palm_hold"),
    CLOSED_FIST_HOLD("closed_fist_hold");

    companion object {
        fun fromKey(key: String?): ScrollExitGesture =
            entries.firstOrNull { it.key == key } ?: OPEN_PALM_HOLD
    }
}

enum class SmartLikeTrigger(val key: String) {
    THUMB_MIDDLE_SNAP("thumb_middle_snap"),
    THUMB_UP("thumb_up"),
    TWO_HAND_HEART("two_hand_heart");

    companion object {
        fun fromKey(key: String?): SmartLikeTrigger =
            entries.firstOrNull { it.key == key } ?: THUMB_MIDDLE_SNAP
    }
}

enum class CursorStyle(val key: String) {
    PRECISION_DOT("precision_dot"),
    CRIMSON_DEMON_BLADE("crimson_demon_blade"),
    SAMURAI_KATANA("samurai_katana"),
    DEFAULT_DOT("default_dot"),
    HANKO_EMBLEM("hanko_emblem"),
    SLEEK_ARROW("sleek_arrow"),
    NEON_RING("neon_ring"),
    CUSTOM_IMAGE("custom_image");

    companion object {
        fun fromKey(key: String?): CursorStyle =
            entries.firstOrNull { it.key == key } ?: PRECISION_DOT
    }
}

enum class GestureAction(val key: String) {
    SMART_LIKE("smart_like"),
    TAP_AT_CURSOR("tap_at_cursor"),
    DOUBLE_TAP_AT_CURSOR("double_tap_at_cursor"),
    NAVIGATE_BACK("navigate_back"),
    NAVIGATE_HOME("navigate_home"),
    NAVIGATE_RECENTS("navigate_recents"),
    OPEN_NOTIFICATIONS("open_notifications"),
    OPEN_QUICK_SETTINGS("open_quick_settings"),
    MEDIA_PLAY_PAUSE("media_play_pause"),
    VOLUME_UP("volume_up"),
    VOLUME_DOWN("volume_down"),
    LAUNCH_FAVORITE_APP("launch_favorite_app"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): GestureAction =
            entries.firstOrNull { it.key == key } ?: SMART_LIKE
    }
}

enum class AppContextCategory(val key: String, val knownPackages: List<String>) {
    INSTAGRAM("instagram", listOf("com.instagram.android")),
    TIKTOK("tiktok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme")),
    YOUTUBE("youtube", listOf("com.google.android.youtube")),
    OTHER("other", emptyList());

    companion object {
        fun fromPackageName(packageName: String?): AppContextCategory {
            if (packageName.isNullOrBlank()) return OTHER
            return entries.firstOrNull { cat ->
                cat.knownPackages.any { pkg -> packageName.equals(pkg, ignoreCase = true) }
            } ?: OTHER
        }

        fun fromKey(key: String?): AppContextCategory =
            entries.firstOrNull { it.key == key } ?: OTHER
    }
}

data class SmartPinchConfig(
    val enabled: Boolean = true,
    val enterThresholdRatio: Float = DEFAULT_ENTER_RATIO,
    val hysteresisGap: Float = DEFAULT_HYSTERESIS_GAP,
    val stabilityDurationMs: Long = DEFAULT_STABILITY_MS,
    val debounceCooldownMs: Long = DEFAULT_DEBOUNCE_MS,
    val allowDragAndLongPress: Boolean = true,
    val longPressThresholdMs: Long = DEFAULT_LONG_PRESS_MS
) {
    val releaseThresholdRatio: Float
        get() = (enterThresholdRatio + hysteresisGap).coerceAtMost(MAX_RELEASE_RATIO)

    fun sanitized(): SmartPinchConfig {
        val enter = enterThresholdRatio.coerceIn(MIN_ENTER_RATIO, MAX_ENTER_RATIO)
        val gap = hysteresisGap.coerceIn(MIN_HYSTERESIS_GAP, MAX_HYSTERESIS_GAP)
        return copy(
            enterThresholdRatio = enter,
            hysteresisGap = gap,
            stabilityDurationMs = stabilityDurationMs.coerceIn(MIN_STABILITY_MS, MAX_STABILITY_MS),
            debounceCooldownMs = debounceCooldownMs.coerceIn(MIN_DEBOUNCE_MS, MAX_DEBOUNCE_MS),
            longPressThresholdMs = longPressThresholdMs.coerceIn(MIN_LONG_PRESS_MS, MAX_LONG_PRESS_MS)
        )
    }

    companion object {
        const val MIN_ENTER_RATIO = 0.20f
        const val MAX_ENTER_RATIO = 0.40f
        const val DEFAULT_ENTER_RATIO = 0.30f

        const val MIN_HYSTERESIS_GAP = 0.08f
        const val MAX_HYSTERESIS_GAP = 0.22f
        const val DEFAULT_HYSTERESIS_GAP = 0.12f
        const val MAX_RELEASE_RATIO = 0.60f

        const val MIN_STABILITY_MS = 30L
        const val MAX_STABILITY_MS = 180L
        const val DEFAULT_STABILITY_MS = 65L

        const val MIN_DEBOUNCE_MS = 150L
        const val MAX_DEBOUNCE_MS = 600L
        const val DEFAULT_DEBOUNCE_MS = 300L

        const val MIN_LONG_PRESS_MS = 280L
        const val MAX_LONG_PRESS_MS = 800L
        const val DEFAULT_LONG_PRESS_MS = 420L
    }
}

data class AirScrollConfig(
    val enabled: Boolean = true,
    val autoGlideEnabled: Boolean = true,
    val horizontalEnabled: Boolean = true,
    val diagonalEnabled: Boolean = true,
    val returnSuppressionEnabled: Boolean = true,
    val activationGesture: ScrollActivationGesture = ScrollActivationGesture.TWO_FINGER_HOLD,
    val exitGesture: ScrollExitGesture = ScrollExitGesture.OPEN_PALM_HOLD,
    val activationHoldMs: Long = DEFAULT_ACTIVATION_HOLD_MS,
    val exitHoldMs: Long = DEFAULT_EXIT_HOLD_MS,
    val sensitivity: Float = DEFAULT_SCROLL_SENSITIVITY,
    val acceleration: Float = DEFAULT_ACCELERATION,
    val deadZone: Float = DEFAULT_DEAD_ZONE,
    val smoothingPercent: Int = DEFAULT_SMOOTHING_PERCENT,
    val naturalDirection: Boolean = true
) {
    fun sanitized(): AirScrollConfig = copy(
        activationHoldMs = activationHoldMs.coerceIn(MIN_HOLD_MS, MAX_HOLD_MS),
        exitHoldMs = exitHoldMs.coerceIn(MIN_HOLD_MS, MAX_HOLD_MS),
        sensitivity = sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
        acceleration = acceleration.coerceIn(MIN_ACCELERATION, MAX_ACCELERATION),
        deadZone = deadZone.coerceIn(MIN_DEAD_ZONE, MAX_DEAD_ZONE),
        smoothingPercent = smoothingPercent.coerceIn(MIN_SMOOTHING, MAX_SMOOTHING)
    )

    companion object {
        const val MIN_HOLD_MS = 150L
        const val MAX_HOLD_MS = 550L
        const val DEFAULT_ACTIVATION_HOLD_MS = 260L
        const val DEFAULT_EXIT_HOLD_MS = 240L

        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        const val DEFAULT_SCROLL_SENSITIVITY = 1.25f

        const val MIN_ACCELERATION = 0.0f
        const val MAX_ACCELERATION = 1.0f
        const val DEFAULT_ACCELERATION = 0.55f

        const val MIN_DEAD_ZONE = 0.010f
        const val MAX_DEAD_ZONE = 0.080f
        const val DEFAULT_DEAD_ZONE = 0.024f

        const val MIN_SMOOTHING = 20
        const val MAX_SMOOTHING = 85
        const val DEFAULT_SMOOTHING_PERCENT = 55
    }
}

data class SmartLikeConfig(
    val enabled: Boolean = true,
    val trigger: SmartLikeTrigger = SmartLikeTrigger.THUMB_MIDDLE_SNAP,
    val snapThresholdRatio: Float = DEFAULT_SNAP_RATIO,
    val stabilityHoldMs: Long = DEFAULT_HOLD_MS,
    val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    val preferAccessibilityNode: Boolean = true,
    val allowDoubleTapFallbackOnVideoApps: Boolean = true
) {
    fun sanitized(): SmartLikeConfig = copy(
        snapThresholdRatio = snapThresholdRatio.coerceIn(MIN_SNAP_RATIO, MAX_SNAP_RATIO),
        stabilityHoldMs = stabilityHoldMs.coerceIn(MIN_HOLD_MS, MAX_HOLD_MS),
        cooldownMs = cooldownMs.coerceIn(MIN_COOLDOWN_MS, MAX_COOLDOWN_MS)
    )

    companion object {
        const val MIN_SNAP_RATIO = 0.22f
        const val MAX_SNAP_RATIO = 0.46f
        const val DEFAULT_SNAP_RATIO = 0.34f

        const val MIN_HOLD_MS = 60L
        const val MAX_HOLD_MS = 320L
        const val DEFAULT_HOLD_MS = 120L

        const val MIN_COOLDOWN_MS = 350L
        const val MAX_COOLDOWN_MS = 1500L
        const val DEFAULT_COOLDOWN_MS = 650L
    }
}

data class SystemGesturesConfig(
    val notificationsEnabled: Boolean = true,
    val quickSettingsEnabled: Boolean = true,
    val screenOffExperimentalEnabled: Boolean = false
)

data class AppGestureRule(
    val id: String,
    val packageName: String,
    val category: AppContextCategory,
    val label: String,
    val smartLikeAction: GestureAction,
    val airScrollEnabled: Boolean = true
)

data class ContextAwareGestureConfig(
    val pinchConfig: SmartPinchConfig = SmartPinchConfig(),
    val scrollConfig: AirScrollConfig = AirScrollConfig(),
    val likeConfig: SmartLikeConfig = SmartLikeConfig(),
    val systemGesturesConfig: SystemGesturesConfig = SystemGesturesConfig(),
    val defaultOtherAppLikeAction: GestureAction = GestureAction.TAP_AT_CURSOR,
    val appRules: List<AppGestureRule> = defaultAppRules()
) {
    fun sanitized(): ContextAwareGestureConfig = copy(
        pinchConfig = pinchConfig.sanitized(),
        scrollConfig = scrollConfig.sanitized(),
        likeConfig = likeConfig.sanitized(),
        appRules = if (appRules.isEmpty()) defaultAppRules() else appRules
    )

    fun resolveLikeAction(packageName: String?): GestureAction {
        val normalized = packageName?.trim()?.lowercase().orEmpty()
        if (normalized.isNotEmpty()) {
            val exact = appRules.firstOrNull {
                it.packageName.equals(normalized, ignoreCase = true)
            }
            if (exact != null) return exact.smartLikeAction
        }

        val category = AppContextCategory.fromPackageName(normalized)
        if (category != AppContextCategory.OTHER) {
            val catRule = appRules.firstOrNull { it.category == category }
            if (catRule != null) return catRule.smartLikeAction
            return GestureAction.SMART_LIKE
        }

        return defaultOtherAppLikeAction
    }

    fun isAirScrollAllowedForApp(packageName: String?): Boolean {
        val normalized = packageName?.trim()?.lowercase().orEmpty()
        if (normalized.isNotEmpty()) {
            val exact = appRules.firstOrNull {
                it.packageName.equals(normalized, ignoreCase = true)
            }
            if (exact != null) return exact.airScrollEnabled
        }
        val category = AppContextCategory.fromPackageName(normalized)
        if (category != AppContextCategory.OTHER) {
            return appRules.firstOrNull { it.category == category }?.airScrollEnabled ?: true
        }
        return true
    }

    companion object {
        fun defaultAppRules(): List<AppGestureRule> = listOf(
            AppGestureRule(
                id = "rule_instagram",
                packageName = "com.instagram.android",
                category = AppContextCategory.INSTAGRAM,
                label = "Instagram Reels",
                smartLikeAction = GestureAction.SMART_LIKE,
                airScrollEnabled = true
            ),
            AppGestureRule(
                id = "rule_tiktok",
                packageName = "com.zhiliaoapp.musically",
                category = AppContextCategory.TIKTOK,
                label = "TikTok",
                smartLikeAction = GestureAction.SMART_LIKE,
                airScrollEnabled = true
            ),
            AppGestureRule(
                id = "rule_youtube",
                packageName = "com.google.android.youtube",
                category = AppContextCategory.YOUTUBE,
                label = "YouTube Shorts",
                smartLikeAction = GestureAction.SMART_LIKE,
                airScrollEnabled = true
            )
        )
    }
}

data class CursorConfig(
    val diameterDp: Int = DEFAULT_CURSOR_DIAMETER_DP,
    val sensitivityMultiplier: Float = DEFAULT_SENSITIVITY,
    val smoothingPercent: Int = DEFAULT_SMOOTHING_PERCENT,
    val cursorStyle: CursorStyle = CursorStyle.DEFAULT_DOT,
    val customImageUri: String? = null,
    val visualEffectEnabled: Boolean = true,
    val effectType: String = "sparkle_trail"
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
    val secondaryLandmarks: List<NormalizedPoint> = emptyList(),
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
    val isDragging: Boolean = false,
    val gestureMode: GestureMode = GestureMode.POINTER,
    val gestureState: GestureState = GestureState.TRACKING,
    val cursorDiameterDp: Int = CursorConfig.DEFAULT_CURSOR_DIAMETER_DP
)

data class AirScrollDispatchEvent(
    val deltaYFraction: Float,
    val durationMs: Long,
    val timestampMs: Long,
    val deltaXFraction: Float = 0f
)

sealed interface DragGestureEvent {
    data class Start(val from: NormalizedPoint, val to: NormalizedPoint) : DragGestureEvent
    data class Move(val to: NormalizedPoint) : DragGestureEvent
    data class End(val point: NormalizedPoint) : DragGestureEvent
    data class LongPress(val point: NormalizedPoint) : DragGestureEvent
    data object Cancel : DragGestureEvent
}

sealed interface SystemGestureEvent {
    data object OpenNotifications : SystemGestureEvent
    data object OpenQuickSettings : SystemGestureEvent
    data object ScreenOff : SystemGestureEvent
}

data class SmartLikeDispatchRequest(
    val targetPackageName: String?,
    val action: GestureAction,
    val cursorPoint: NormalizedPoint,
    val preferAccessibilityNode: Boolean,
    val allowVideoDoubleTapFallback: Boolean
)

enum class LikeConfirmationStatus {
    CONFIRMED_NODE,
    ALREADY_LIKED,
    DISPATCHED_FALLBACK_UNCONFIRMED,
    ACTION_EXECUTED,
    UNAVAILABLE,
    FAILED
}

data class GestureFeedbackEvent(
    val id: Long,
    val status: LikeConfirmationStatus,
    val targetAppLabel: String,
    val detail: String,
    val timestampMs: Long
)

data class GestureTestTelemetry(
    val handDetected: Boolean = false,
    val gestureMode: GestureMode = GestureMode.POINTER,
    val gestureState: GestureState = GestureState.TRACKING,
    val pinchRatio: Float = 1f,
    val thumbMiddleRatio: Float = 1f,
    val isPinching: Boolean = false,
    val isDragging: Boolean = false,
    val isScrollStill: Boolean = true,
    val scrollSpeedNormalized: Float = 0f,
    val isReturnSuppressed: Boolean = false,
    val isOcclusionHold: Boolean = false,
    val smartLikeLatched: Boolean = false,
    val lastTriggeredLabel: String = ""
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
    val showLandmarkOverlay: Boolean = true,
    val gestureConfig: ContextAwareGestureConfig = ContextAwareGestureConfig(),
    val favoriteAppPackage: String? = null
)

data class TmsoUiState(
    val airMouseStatus: AirMouseStatus = AirMouseStatus.STANDBY,
    val cameraPermissionStatus: CameraPermissionStatus = CameraPermissionStatus.NOT_GRANTED,
    val accessibilityStatus: AccessibilityStatus = AccessibilityStatus.DISABLED,
    val isAccessibilityConnected: Boolean = false,
    val systemTrackingState: SystemTrackingState = SystemTrackingState.Stopped,
    val systemCursorState: SystemCursorState = SystemCursorState(),
    val activeGestureMode: GestureMode = GestureMode.POINTER,
    val activeForegroundPackage: String? = null,
    val latestGestureFeedback: GestureFeedbackEvent? = null,
    val cursorConfig: CursorConfig = CursorConfig(),
    val savedGestureConfig: ContextAwareGestureConfig = ContextAwareGestureConfig(),
    val draftGestureConfig: ContextAwareGestureConfig = ContextAwareGestureConfig(),
    val hasUnsavedGestureChanges: Boolean = false,
    val isGestureTestBenchActive: Boolean = false,
    val gestureTestTelemetry: GestureTestTelemetry = GestureTestTelemetry(),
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
