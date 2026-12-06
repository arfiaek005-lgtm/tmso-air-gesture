package com.example.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.CameraHandTracker
import com.example.data.AirScrollConfig
import com.example.data.AppGestureRule
import com.example.data.CameraPermissionStatus
import com.example.data.ContextAwareGestureConfig
import com.example.data.GestureAction
import com.example.data.GestureMode
import com.example.data.GestureTestTelemetry
import com.example.data.HandTrackingFrame
import com.example.data.ScrollActivationGesture
import com.example.data.ScrollExitGesture
import com.example.data.SmartLikeConfig
import com.example.data.SmartLikeTrigger
import com.example.data.SmartPinchConfig
import com.example.data.SystemGesturesConfig
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard
import kotlin.math.roundToInt

@Composable
fun GestureTestBenchCard(
    isTestActive: Boolean,
    cameraPermissionStatus: CameraPermissionStatus,
    telemetry: GestureTestTelemetry,
    onToggleTestClick: () -> Unit,
    onTestFrameProcessed: (HandTrackingFrame) -> Unit,
    modifier: Modifier = Modifier,
    twoHandMode: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestFrameCallback by rememberUpdatedState(onTestFrameProcessed)
    val shouldRunCamera = isTestActive && cameraPermissionStatus == CameraPermissionStatus.GRANTED

    TmsoCard(
        modifier = modifier.testTag("gesture_test_bench_card"),
        highlighted = isTestActive,
        elevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Science,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.studio_test_bench_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            StatusChip(
                label = stringResource(
                    if (telemetry.gestureMode == GestureMode.AIR_SCROLL) {
                        R.string.mode_air_scroll
                    } else {
                        R.string.mode_pointer
                    }
                ),
                tone = if (telemetry.gestureMode == GestureMode.AIR_SCROLL) {
                    StatusTone.ACCENT
                } else {
                    StatusTone.NEUTRAL
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.studio_test_bench_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (shouldRunCamera) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            ) {
                var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
                var trackerRef by remember { mutableStateOf<CameraHandTracker?>(null) }

                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }.also { previewViewRef = it }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                val pv = previewViewRef
                if (pv != null) {
                    DisposableEffect(lifecycleOwner, pv) {
                        val tracker = CameraHandTracker(
                            context = context,
                            onTrackingStateChanged = {},
                            onFrameProcessed = { frame -> latestFrameCallback(frame) }
                        )
                        tracker.setTwoHandMode(twoHandMode)
                        trackerRef = tracker
                        tracker.start(lifecycleOwner, pv)
                        onDispose {
                            trackerRef = null
                            tracker.stop()
                        }
                    }
                }

                LaunchedEffect(twoHandMode) {
                    trackerRef?.setTwoHandMode(twoHandMode)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.studio_test_mode_label, telemetry.gestureState.name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.studio_test_pinch_ratio, telemetry.pinchRatio),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.studio_test_snap_ratio, telemetry.thumbMiddleRatio),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (telemetry.isScrollStill) {
                            stringResource(R.string.studio_test_scroll_still)
                        } else {
                            stringResource(R.string.studio_test_scroll_moving, telemetry.scrollSpeedNormalized)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (telemetry.isReturnSuppressed) {
                        Text(
                            text = stringResource(R.string.studio_test_return_filtered),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (telemetry.isOcclusionHold) {
                        Text(
                            text = stringResource(R.string.studio_test_occlusion_hold),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.studio_test_last_event,
                            telemetry.lastTriggeredLabel.ifEmpty { stringResource(R.string.studio_test_no_event) }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onToggleTestClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("studio_test_bench_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isTestActive) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        ) {
            Icon(
                imageVector = if (isTestActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(
                    if (isTestActive) R.string.studio_test_bench_stop else R.string.studio_test_bench_start
                ),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AirScrollProSettingsCard(
    config: AirScrollConfig,
    onUpdate: ((AirScrollConfig) -> AirScrollConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    TmsoCard(
        modifier = modifier.testTag("studio_air_scroll_card"),
        highlighted = config.enabled
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.studio_scroll_pro_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(enabled = enabled) } },
                modifier = Modifier.testTag("air_scroll_enabled_switch")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.studio_scroll_pro_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (config.enabled) {
            Spacer(modifier = Modifier.height(10.dp))

            StudioSwitchRow(
                label = stringResource(R.string.studio_scroll_auto_glide),
                checked = config.autoGlideEnabled,
                onCheckedChange = { auto -> onUpdate { it.copy(autoGlideEnabled = auto) } }
            )
            StudioSwitchRow(
                label = stringResource(R.string.studio_scroll_horizontal),
                checked = config.horizontalEnabled,
                onCheckedChange = { horiz -> onUpdate { it.copy(horizontalEnabled = horiz) } }
            )
            if (config.horizontalEnabled) {
                StudioSwitchRow(
                    label = stringResource(R.string.studio_scroll_diagonal),
                    checked = config.diagonalEnabled,
                    onCheckedChange = { diag -> onUpdate { it.copy(diagonalEnabled = diag) } }
                )
            }
            StudioSwitchRow(
                label = stringResource(R.string.studio_scroll_return_filter),
                checked = config.returnSuppressionEnabled,
                onCheckedChange = { filter -> onUpdate { it.copy(returnSuppressionEnabled = filter) } }
            )

            if (!config.autoGlideEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.studio_scroll_activate_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = config.activationGesture == ScrollActivationGesture.TWO_FINGER_HOLD,
                        onClick = {
                            onUpdate { it.copy(activationGesture = ScrollActivationGesture.TWO_FINGER_HOLD) }
                        },
                        label = { Text(stringResource(R.string.studio_scroll_two_finger)) }
                    )
                    FilterChip(
                        selected = config.activationGesture == ScrollActivationGesture.THREE_FINGER_HOLD,
                        onClick = {
                            onUpdate { it.copy(activationGesture = ScrollActivationGesture.THREE_FINGER_HOLD) }
                        },
                        label = { Text(stringResource(R.string.studio_scroll_three_finger)) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.studio_scroll_exit_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = config.exitGesture == ScrollExitGesture.OPEN_PALM_HOLD,
                        onClick = {
                            onUpdate { it.copy(exitGesture = ScrollExitGesture.OPEN_PALM_HOLD) }
                        },
                        label = { Text(stringResource(R.string.studio_scroll_open_palm)) }
                    )
                    FilterChip(
                        selected = config.exitGesture == ScrollExitGesture.CLOSED_FIST_HOLD,
                        onClick = {
                            onUpdate { it.copy(exitGesture = ScrollExitGesture.CLOSED_FIST_HOLD) }
                        },
                        label = { Text(stringResource(R.string.studio_scroll_closed_fist)) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                StudioLabeledSlider(
                    label = stringResource(R.string.studio_scroll_hold_duration, config.activationHoldMs.toInt()),
                    value = config.activationHoldMs.toFloat(),
                    range = AirScrollConfig.MIN_HOLD_MS.toFloat()..AirScrollConfig.MAX_HOLD_MS.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(activationHoldMs = v.roundToInt().toLong()) } }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            StudioLabeledSlider(
                label = stringResource(R.string.studio_scroll_sensitivity, config.sensitivity),
                value = config.sensitivity,
                range = AirScrollConfig.MIN_SENSITIVITY..AirScrollConfig.MAX_SENSITIVITY,
                onValueChange = { v -> onUpdate { it.copy(sensitivity = v) } }
            )
            StudioLabeledSlider(
                label = stringResource(R.string.studio_scroll_acceleration, (config.acceleration * 100f).roundToInt()),
                value = config.acceleration,
                range = AirScrollConfig.MIN_ACCELERATION..AirScrollConfig.MAX_ACCELERATION,
                onValueChange = { v -> onUpdate { it.copy(acceleration = v) } }
            )
            StudioLabeledSlider(
                label = stringResource(R.string.studio_scroll_dead_zone, config.deadZone * 100f),
                value = config.deadZone,
                range = AirScrollConfig.MIN_DEAD_ZONE..AirScrollConfig.MAX_DEAD_ZONE,
                onValueChange = { v -> onUpdate { it.copy(deadZone = v) } }
            )

            StudioSwitchRow(
                label = stringResource(R.string.studio_scroll_natural_dir),
                checked = config.naturalDirection,
                onCheckedChange = { natural -> onUpdate { it.copy(naturalDirection = natural) } }
            )
        }
    }
}

@Composable
fun SystemGesturesSettingsCard(
    config: SystemGesturesConfig,
    onUpdate: ((SystemGesturesConfig) -> SystemGesturesConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    TmsoCard(
        modifier = modifier.testTag("studio_system_gestures_card"),
        highlighted = config.notificationsEnabled || config.screenOffExperimentalEnabled
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.studio_system_gestures_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.studio_system_gestures_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))
        StudioSwitchRow(
            label = stringResource(R.string.studio_sys_notifications),
            checked = config.notificationsEnabled,
            onCheckedChange = { enabled -> onUpdate { it.copy(notificationsEnabled = enabled) } }
        )
        if (config.notificationsEnabled) {
            StudioSwitchRow(
                label = stringResource(R.string.studio_sys_quick_settings),
                checked = config.quickSettingsEnabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(quickSettingsEnabled = enabled) } }
            )
        }
        StudioSwitchRow(
            label = stringResource(R.string.studio_sys_screen_off_exp),
            checked = config.screenOffExperimentalEnabled,
            onCheckedChange = { enabled -> onUpdate { it.copy(screenOffExperimentalEnabled = enabled) } },
            switchTestTag = "screen_off_experimental_switch"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartLikeSettingsCard(
    config: SmartLikeConfig,
    onUpdate: ((SmartLikeConfig) -> SmartLikeConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    TmsoCard(
        modifier = modifier.testTag("studio_smart_like_card"),
        highlighted = config.enabled
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.studio_smart_like_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(enabled = enabled) } },
                modifier = Modifier.testTag("smart_like_enabled_switch")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.studio_smart_like_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (config.enabled) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.studio_like_trigger_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = config.trigger == SmartLikeTrigger.THUMB_MIDDLE_SNAP,
                    onClick = { onUpdate { it.copy(trigger = SmartLikeTrigger.THUMB_MIDDLE_SNAP) } },
                    label = { Text(stringResource(R.string.studio_like_trigger_snap)) }
                )
                FilterChip(
                    selected = config.trigger == SmartLikeTrigger.THUMB_UP,
                    onClick = { onUpdate { it.copy(trigger = SmartLikeTrigger.THUMB_UP) } },
                    label = { Text(stringResource(R.string.studio_like_trigger_thumb_up)) }
                )
                FilterChip(
                    selected = config.trigger == SmartLikeTrigger.TWO_HAND_HEART,
                    onClick = { onUpdate { it.copy(trigger = SmartLikeTrigger.TWO_HAND_HEART) } },
                    label = { Text(stringResource(R.string.studio_like_trigger_heart)) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            StudioLabeledSlider(
                label = stringResource(R.string.studio_like_hold_ms, config.stabilityHoldMs.toInt()),
                value = config.stabilityHoldMs.toFloat(),
                range = SmartLikeConfig.MIN_HOLD_MS.toFloat()..SmartLikeConfig.MAX_HOLD_MS.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(stabilityHoldMs = v.roundToInt().toLong()) } }
            )
            StudioLabeledSlider(
                label = stringResource(R.string.studio_like_cooldown_ms, config.cooldownMs.toInt()),
                value = config.cooldownMs.toFloat(),
                range = SmartLikeConfig.MIN_COOLDOWN_MS.toFloat()..SmartLikeConfig.MAX_COOLDOWN_MS.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(cooldownMs = v.roundToInt().toLong()) } }
            )

            StudioSwitchRow(
                label = stringResource(R.string.studio_like_prefer_node),
                checked = config.preferAccessibilityNode,
                onCheckedChange = { prefer -> onUpdate { it.copy(preferAccessibilityNode = prefer) } }
            )

            StudioSwitchRow(
                label = stringResource(R.string.studio_like_video_fallback),
                checked = config.allowDoubleTapFallbackOnVideoApps,
                onCheckedChange = { allow ->
                    onUpdate { it.copy(allowDoubleTapFallbackOnVideoApps = allow) }
                }
            )
        }
    }
}

@Composable
fun SmartPinchSettingsCard(
    config: SmartPinchConfig,
    onUpdate: ((SmartPinchConfig) -> SmartPinchConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    TmsoCard(
        modifier = modifier.testTag("studio_smart_pinch_card"),
        highlighted = config.enabled
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Pinch,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.studio_smart_pinch_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Switch(
                checked = config.enabled,
                onCheckedChange = { enabled -> onUpdate { it.copy(enabled = enabled) } },
                modifier = Modifier.testTag("smart_pinch_enabled_switch")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.studio_smart_pinch_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (config.enabled) {
            Spacer(modifier = Modifier.height(10.dp))
            StudioLabeledSlider(
                label = stringResource(R.string.studio_pinch_enter_ratio, config.enterThresholdRatio),
                value = config.enterThresholdRatio,
                range = SmartPinchConfig.MIN_ENTER_RATIO..SmartPinchConfig.MAX_ENTER_RATIO,
                onValueChange = { v -> onUpdate { it.copy(enterThresholdRatio = v) } }
            )
            Text(
                text = stringResource(R.string.studio_pinch_release_ratio, config.releaseThresholdRatio),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            StudioLabeledSlider(
                label = stringResource(R.string.studio_pinch_stability_ms, config.stabilityDurationMs.toInt()),
                value = config.stabilityDurationMs.toFloat(),
                range = SmartPinchConfig.MIN_STABILITY_MS.toFloat()..SmartPinchConfig.MAX_STABILITY_MS.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(stabilityDurationMs = v.roundToInt().toLong()) } }
            )
            StudioSwitchRow(
                label = stringResource(R.string.studio_pinch_drag_toggle),
                checked = config.allowDragAndLongPress,
                onCheckedChange = { allow -> onUpdate { it.copy(allowDragAndLongPress = allow) } }
            )
        }
    }
}

@Composable
fun ContextAwareAppRulesCard(
    config: ContextAwareGestureConfig,
    onUpdateRule: (String, (AppGestureRule) -> AppGestureRule) -> Unit,
    onUpdateOtherAction: (GestureAction) -> Unit,
    onAddCustomRule: (packageName: String, label: String, action: GestureAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var customPkgInput by rememberSaveable { mutableStateOf("") }

    TmsoCard(modifier = modifier.testTag("studio_context_rules_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.studio_context_rules_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.studio_context_rules_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        config.appRules.forEachIndexed { index, rule ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = rule.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.studio_allow_air_scroll),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Switch(
                            checked = rule.airScrollEnabled,
                            onCheckedChange = { allow ->
                                onUpdateRule(rule.id) { it.copy(airScrollEnabled = allow) }
                            }
                        )
                    }
                }

                ActionSelectorRow(
                    selectedAction = rule.smartLikeAction,
                    onSelect = { action ->
                        onUpdateRule(rule.id) { it.copy(smartLikeAction = action) }
                    }
                )
            }
            if (index < config.appRules.lastIndex) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
        Text(
            text = stringResource(R.string.studio_other_apps_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        ActionSelectorRow(
            selectedAction = config.defaultOtherAppLikeAction,
            onSelect = onUpdateOtherAction
        )

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = customPkgInput,
                onValueChange = { customPkgInput = it },
                placeholder = { Text(stringResource(R.string.studio_custom_pkg_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    if (customPkgInput.isNotBlank()) {
                        onAddCustomRule(
                            customPkgInput.trim(),
                            customPkgInput.trim().substringAfterLast('.'),
                            GestureAction.DOUBLE_TAP_AT_CURSOR
                        )
                        customPkgInput = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(stringResource(R.string.studio_add_custom_rule))
            }
        }
    }
}

@Composable
private fun StudioSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
private fun ActionSelectorRow(
    selectedAction: GestureAction,
    onSelect: (GestureAction) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        GestureAction.entries.forEach { action ->
            val labelRes = when (action) {
                GestureAction.SMART_LIKE -> R.string.action_smart_like
                GestureAction.TAP_AT_CURSOR -> R.string.action_tap_cursor
                GestureAction.DOUBLE_TAP_AT_CURSOR -> R.string.action_double_tap_cursor
                GestureAction.NAVIGATE_BACK -> R.string.action_navigate_back
                GestureAction.NONE -> R.string.action_none
            }
            FilterChip(
                selected = selectedAction == action,
                onClick = { onSelect(action) },
                label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall) }
            )
        }
    }
}

@Composable
private fun StudioLabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onValueChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary
        )
    )
}
