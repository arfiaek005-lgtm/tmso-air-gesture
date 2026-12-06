package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AirScrollConfig
import com.example.data.AppGestureRule
import com.example.data.GestureAction
import com.example.data.GestureAvailability
import com.example.data.GestureMapping
import com.example.data.HandTrackingFrame
import com.example.data.SmartLikeConfig
import com.example.data.SmartLikeTrigger
import com.example.data.SmartPinchConfig
import com.example.data.SystemGesturesConfig
import com.example.data.TmsoUiState
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureStudioScreen(
    uiState: TmsoUiState,
    onToggleTestBench: () -> Unit,
    onTestFrameProcessed: (HandTrackingFrame) -> Unit,
    onUpdatePinchConfig: ((SmartPinchConfig) -> SmartPinchConfig) -> Unit,
    onUpdateScrollConfig: ((AirScrollConfig) -> AirScrollConfig) -> Unit,
    onUpdateLikeConfig: ((SmartLikeConfig) -> SmartLikeConfig) -> Unit,
    onUpdateOtherAppAction: (GestureAction) -> Unit,
    onUpdateAppRule: (String, (AppGestureRule) -> AppGestureRule) -> Unit,
    onAddCustomAppRule: (String, String, GestureAction) -> Unit,
    onSaveChanges: () -> Unit,
    onRevertChanges: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier,
    onUpdateSystemGesturesConfig: ((SystemGesturesConfig) -> SystemGesturesConfig) -> Unit = {}
) {
    val activeGestures = uiState.plannedGestures.filter {
        it.availability == GestureAvailability.SYSTEM_WIDE_V03 ||
            it.availability == GestureAvailability.IN_APP_PREVIEW
    }
    val experimentalGestures = uiState.plannedGestures.filter {
        it.availability == GestureAvailability.EXPERIMENTAL
    }
    val plannedGestures = uiState.plannedGestures.filter {
        it.availability == GestureAvailability.PLANNED
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("gesture_studio_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = stringResource(R.string.gestures_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.gestures_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Save / Revert bar when user edits staged Gesture Studio config
        item {
            AnimatedVisibility(visible = uiState.hasUnsavedGestureChanges) {
                TmsoCard(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .testTag("studio_unsaved_banner"),
                    highlighted = true
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusChip(
                            label = stringResource(R.string.studio_unsaved_changes),
                            tone = StatusTone.WARNING,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onRevertChanges,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("studio_revert_button")
                            ) {
                                Text(stringResource(R.string.studio_revert_changes))
                            }
                            Button(
                                onClick = onSaveChanges,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("studio_save_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(stringResource(R.string.studio_save_changes))
                            }
                        }
                    }
                }
            }
        }

        // Overview Banner
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Text(
                    text = stringResource(R.string.gestures_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.gestures_banner_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Gesture Test Bench (test before saving)
        item {
            GestureTestBenchCard(
                isTestActive = uiState.isGestureTestBenchActive,
                cameraPermissionStatus = uiState.cameraPermissionStatus,
                telemetry = uiState.gestureTestTelemetry,
                onToggleTestClick = onToggleTestBench,
                onTestFrameProcessed = onTestFrameProcessed,
                twoHandMode = uiState.draftGestureConfig.likeConfig.enabled &&
                    uiState.draftGestureConfig.likeConfig.trigger == SmartLikeTrigger.TWO_HAND_HEART,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Smart Glide 2D Config
        item {
            AirScrollProSettingsCard(
                config = uiState.draftGestureConfig.scrollConfig,
                onUpdate = onUpdateScrollConfig,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // System Control Gestures Config (Notification Shade, Quick Settings, Experimental Screen Off)
        item {
            SystemGesturesSettingsCard(
                config = uiState.draftGestureConfig.systemGesturesConfig,
                onUpdate = onUpdateSystemGesturesConfig,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Smart Like Config
        item {
            SmartLikeSettingsCard(
                config = uiState.draftGestureConfig.likeConfig,
                onUpdate = onUpdateLikeConfig,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Smart Pinch Config
        item {
            SmartPinchSettingsCard(
                config = uiState.draftGestureConfig.pinchConfig,
                onUpdate = onUpdatePinchConfig,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Context-Aware App Rules
        item {
            ContextAwareAppRulesCard(
                config = uiState.draftGestureConfig,
                onUpdateRule = onUpdateAppRule,
                onUpdateOtherAction = onUpdateOtherAppAction,
                onAddCustomRule = onAddCustomAppRule,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }

        // Reset Defaults
        item {
            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("studio_reset_defaults_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.studio_reset_defaults))
            }
        }

        if (activeGestures.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.gestures_section_active),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            items(items = activeGestures, key = { it.id }) { gesture ->
                GestureMappingCard(
                    gesture = gesture,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }

        if (experimentalGestures.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.gestures_section_experimental),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(start = 4.dp, end = 4.dp, top = 6.dp)
                        .testTag("studio_experimental_header")
                )
            }

            items(items = experimentalGestures, key = { it.id }) { gesture ->
                GestureMappingCard(
                    gesture = gesture,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }

        if (plannedGestures.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.gestures_section_planned),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(start = 4.dp, end = 4.dp, top = 6.dp)
                )
            }

            items(items = plannedGestures, key = { it.id }) { gesture ->
                GestureMappingCard(
                    gesture = gesture,
                    modifier = Modifier.widthIn(max = 600.dp)
                )
            }
        }
    }
}

@Composable
private fun GestureMappingCard(
    gesture: GestureMapping,
    modifier: Modifier = Modifier
) {
    val isActive = gesture.availability == GestureAvailability.SYSTEM_WIDE_V03 ||
        gesture.availability == GestureAvailability.IN_APP_PREVIEW
    val isExperimental = gesture.availability == GestureAvailability.EXPERIMENTAL

    val badgeResId = when (gesture.availability) {
        GestureAvailability.SYSTEM_WIDE_V03 -> R.string.gesture_badge_system_wide
        GestureAvailability.IN_APP_PREVIEW -> R.string.gesture_badge_in_app
        GestureAvailability.EXPERIMENTAL -> R.string.gesture_badge_experimental
        GestureAvailability.PLANNED -> R.string.gesture_badge_planned
    }

    val badgeTone = when (gesture.availability) {
        GestureAvailability.SYSTEM_WIDE_V03,
        GestureAvailability.IN_APP_PREVIEW -> StatusTone.SUCCESS
        GestureAvailability.EXPERIMENTAL -> StatusTone.ACCENT
        GestureAvailability.PLANNED -> StatusTone.NEUTRAL
    }

    val icon = when (gesture.id) {
        "gesture_index_move" -> Icons.Filled.TouchApp
        "gesture_pinch_click" -> Icons.Filled.Pinch
        "gesture_pinch_drag", "gesture_scroll" -> Icons.Filled.Swipe
        "gesture_notification_shade" -> Icons.Filled.NotificationsActive
        "gesture_smart_like" -> Icons.Filled.Favorite
        "gesture_screen_off" -> Icons.Filled.Lock
        "gesture_flick_back" -> Icons.Filled.Gesture
        "gesture_palm_pause" -> Icons.Filled.PanTool
        else -> Icons.Filled.HourglassTop
    }

    TmsoCard(
        modifier = modifier.testTag("gesture_card_${gesture.id}"),
        highlighted = isActive || isExperimental
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive || isExperimental) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(gesture.nameResId),
                    tint = if (isActive || isExperimental) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(gesture.nameResId),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        label = gesture.targetVersion,
                        tone = StatusTone.NEUTRAL,
                        showDot = false
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(gesture.triggerResId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(gesture.actionResId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(10.dp))

                StatusChip(
                    label = stringResource(badgeResId),
                    tone = badgeTone
                )
            }
        }
    }
}
