package com.example.gestures

import com.example.data.GestureState
import com.example.data.SystemGestureEvent
import com.example.data.SystemGesturesConfig
import kotlin.math.abs
import kotlin.math.hypot

data class SystemGestureEvaluation(
    val activeState: GestureState? = null,
    val holdingGesture: Boolean = false,
    val event: SystemGestureEvent? = null
)

/**
 * Recognizes dedicated system-level gestures cleanly without interfering with cursor movement or scrolling:
 * - Notification Shade: Open relaxed palm stabilized, followed by a deliberate downward sweep
 * - Quick Settings: Second deliberate downward sweep inside follow-up window after Notification Shade
 * - Screen Off (Experimental, API 28+): Deliberate steady hold of middle finger extended with Index, Ring,
 *   and Pinky folded; fires at most once until neutral hand reset + cooldown
 */
class SystemGestureRecognizer(
    private val palmArmMs: Long = DEFAULT_PALM_ARM_MS,
    private val sweepDistanceThreshold: Float = DEFAULT_SWEEP_DISTANCE,
    private val minSweepSpeedPerSec: Float = DEFAULT_MIN_SWEEP_SPEED,
    private val followUpQuickSettingsWindowMs: Long = DEFAULT_QUICK_SETTINGS_WINDOW_MS,
    private val actionCooldownMs: Long = DEFAULT_ACTION_COOLDOWN_MS,
    private val screenOffHoldMs: Long = DEFAULT_SCREEN_OFF_HOLD_MS,
    private val screenOffCooldownMs: Long = DEFAULT_SCREEN_OFF_COOLDOWN_MS
) {
    private var palmCandidateSinceMs: Long = Long.MIN_VALUE
    private var palmArmStartX: Float = 0.5f
    private var palmArmStartY: Float = 0.5f
    private var lastSweepSampleMs: Long = Long.MIN_VALUE
    private var notificationOpenedAtMs: Long = Long.MIN_VALUE
    private var awaitPalmReleaseAfterShadeAction: Boolean = false
    private var lastShadeActionMs: Long = Long.MIN_VALUE

    private var screenOffHoldSinceMs: Long = Long.MIN_VALUE
    private var screenOffAnchorX: Float = 0.5f
    private var screenOffAnchorY: Float = 0.5f
    private var screenOffRequiresNeutralReset: Boolean = false
    private var lastScreenOffMs: Long = Long.MIN_VALUE

    @Synchronized
    fun onFrame(
        metrics: HandPostureMetrics?,
        timestampMs: Long,
        config: SystemGesturesConfig,
        suppressedByActiveDrag: Boolean = false
    ): SystemGestureEvaluation {
        if (metrics == null || !metrics.handDetected || suppressedByActiveDrag) {
            clearPalmSweep()
            screenOffHoldSinceMs = Long.MIN_VALUE
            if (metrics == null) {
                screenOffRequiresNeutralReset = false
            }
            return SystemGestureEvaluation()
        }

        // Priority A: Experimental Screen Off hold (middle finger extended, others curled)
        if (!metrics.isMiddleOnlyScreenOffPose) {
            screenOffHoldSinceMs = Long.MIN_VALUE
            screenOffRequiresNeutralReset = false
        } else if (config.screenOffExperimentalEnabled) {
            val inCooldown = lastScreenOffMs != Long.MIN_VALUE &&
                (timestampMs - lastScreenOffMs) < screenOffCooldownMs
            if (!screenOffRequiresNeutralReset && !inCooldown) {
                val movement = hypot(
                    (metrics.palmCenter.x - screenOffAnchorX).toDouble(),
                    (metrics.palmCenter.y - screenOffAnchorY).toDouble()
                ).toFloat()
                if (screenOffHoldSinceMs == Long.MIN_VALUE || movement > MAX_SCREEN_OFF_HOLD_DRIFT) {
                    screenOffHoldSinceMs = timestampMs
                    screenOffAnchorX = metrics.palmCenter.x
                    screenOffAnchorY = metrics.palmCenter.y
                    return SystemGestureEvaluation(holdingGesture = true)
                }
                if ((timestampMs - screenOffHoldSinceMs) >= screenOffHoldMs) {
                    screenOffRequiresNeutralReset = true
                    screenOffHoldSinceMs = Long.MIN_VALUE
                    lastScreenOffMs = timestampMs
                    clearPalmSweep()
                    return SystemGestureEvaluation(
                        activeState = GestureState.SYSTEM_ACTION,
                        holdingGesture = true,
                        event = SystemGestureEvent.ScreenOff
                    )
                }
                return SystemGestureEvaluation(holdingGesture = true)
            } else {
                return SystemGestureEvaluation(holdingGesture = true)
            }
        }

        // Priority B: Open relaxed palm + deliberate downward sweep -> Notification / Quick Settings
        val canDetectShade = config.notificationsEnabled || config.quickSettingsEnabled
        if (!canDetectShade || !metrics.isOpenRelaxedPalm) {
            clearPalmSweep()
            awaitPalmReleaseAfterShadeAction = false
            return SystemGestureEvaluation()
        }

        // Prevent repeated firing during the same continuous downward motion until hand repositions/relaxes
        if (awaitPalmReleaseAfterShadeAction) {
            // Re-arm inside open palm only if hand lifts smoothly back upward >= 0.055f or breaks open palm
            val liftedUp = (palmArmStartY - metrics.palmCenter.y) >= REARM_LIFT_DELTA
            if (liftedUp) {
                awaitPalmReleaseAfterShadeAction = false
                palmCandidateSinceMs = timestampMs
                palmArmStartX = metrics.palmCenter.x
                palmArmStartY = metrics.palmCenter.y
                lastSweepSampleMs = timestampMs
            }
            return SystemGestureEvaluation(holdingGesture = true)
        }

        if (palmCandidateSinceMs == Long.MIN_VALUE) {
            palmCandidateSinceMs = timestampMs
            palmArmStartX = metrics.palmCenter.x
            palmArmStartY = metrics.palmCenter.y
            lastSweepSampleMs = timestampMs
            return SystemGestureEvaluation(holdingGesture = false)
        }

        val heldFor = timestampMs - palmCandidateSinceMs
        if (heldFor < palmArmMs) {
            // Update anchor gently during initial open-hand stabilization so finger opening never creates sweep offset
            palmArmStartX = metrics.palmCenter.x
            palmArmStartY = metrics.palmCenter.y
            return SystemGestureEvaluation(holdingGesture = false)
        }

        // Track downward sweep from stabilized anchor
        val dy = metrics.palmCenter.y - palmArmStartY
        val dx = metrics.palmCenter.x - palmArmStartX

        // If hand moved noticeably upward before sweeping down, raise anchor to peak so downward stroke measures cleanly
        if (dy < -0.02f) {
            palmArmStartX = metrics.palmCenter.x
            palmArmStartY = metrics.palmCenter.y
            lastSweepSampleMs = timestampMs
            return SystemGestureEvaluation(holdingGesture = true)
        }

        val sweepDtSec = ((timestampMs - lastSweepSampleMs).coerceIn(30L, 900L)) / 1000f
        val verticalSpeed = dy / sweepDtSec

        val cooldownElapsed = lastShadeActionMs == Long.MIN_VALUE ||
            (timestampMs - lastShadeActionMs) >= actionCooldownMs

        val deliberateDownwardSweep = cooldownElapsed &&
            dy >= sweepDistanceThreshold &&
            abs(dx) <= dy * 0.78f &&
            verticalSpeed >= minSweepSpeedPerSec

        if (deliberateDownwardSweep) {
            val inQuickSettingsWindow = notificationOpenedAtMs != Long.MIN_VALUE &&
                (timestampMs - notificationOpenedAtMs) <= followUpQuickSettingsWindowMs

            awaitPalmReleaseAfterShadeAction = true
            palmArmStartX = metrics.palmCenter.x
            palmArmStartY = metrics.palmCenter.y
            lastSweepSampleMs = timestampMs
            lastShadeActionMs = timestampMs

            return if (inQuickSettingsWindow && config.quickSettingsEnabled) {
                notificationOpenedAtMs = Long.MIN_VALUE
                SystemGestureEvaluation(
                    activeState = GestureState.QUICK_SETTINGS,
                    holdingGesture = true,
                    event = SystemGestureEvent.OpenQuickSettings
                )
            } else if (config.notificationsEnabled) {
                notificationOpenedAtMs = timestampMs
                SystemGestureEvaluation(
                    activeState = GestureState.NOTIFICATION,
                    holdingGesture = true,
                    event = SystemGestureEvent.OpenNotifications
                )
            } else {
                SystemGestureEvaluation(holdingGesture = true)
            }
        }

        return SystemGestureEvaluation(holdingGesture = true)
    }

    private fun clearPalmSweep() {
        palmCandidateSinceMs = Long.MIN_VALUE
        lastSweepSampleMs = Long.MIN_VALUE
    }

    @Synchronized
    fun reset() {
        clearPalmSweep()
        notificationOpenedAtMs = Long.MIN_VALUE
        awaitPalmReleaseAfterShadeAction = false
        lastShadeActionMs = Long.MIN_VALUE
        screenOffHoldSinceMs = Long.MIN_VALUE
        screenOffRequiresNeutralReset = false
        lastScreenOffMs = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_PALM_ARM_MS = 120L
        const val DEFAULT_SWEEP_DISTANCE = 0.11f
        const val DEFAULT_MIN_SWEEP_SPEED = 0.22f
        const val DEFAULT_QUICK_SETTINGS_WINDOW_MS = 2600L
        const val DEFAULT_ACTION_COOLDOWN_MS = 450L
        const val DEFAULT_SCREEN_OFF_HOLD_MS = 480L
        const val DEFAULT_SCREEN_OFF_COOLDOWN_MS = 2500L
        private const val MAX_SCREEN_OFF_HOLD_DRIFT = 0.032f
        private const val REARM_LIFT_DELTA = 0.055f
    }
}
