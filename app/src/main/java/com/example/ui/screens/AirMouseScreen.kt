package com.example.ui.screens

import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.CameraHandTracker
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseStatus
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.CursorConfig
import com.example.data.GestureMode
import com.example.data.HandTrackingFrame
import com.example.data.LikeConfirmationStatus
import com.example.data.SystemTrackingState
import com.example.data.TmsoUiState
import com.example.ui.components.CursorPreviewCanvas
import com.example.ui.components.HandLandmarkOverlay
import com.example.ui.components.HankoReticleEmblem
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard
import kotlin.math.roundToInt

@Composable
fun AirMouseScreen(
    uiState: TmsoUiState,
    onSystemStartStopClick: () -> Unit,
    onDiagnosticPreviewToggle: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onOpenAccessibilitySettingsClick: () -> Unit,
    onCameraTrackingStateChanged: (CameraTrackingState) -> Unit,
    onHandFrameProcessed: (HandTrackingFrame) -> Unit,
    onToggleLandmarkOverlay: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSmoothingChange: (Int) -> Unit,
    onResetCursorClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemState = uiState.systemTrackingState
    val isSystemActiveOrStarting = systemState is SystemTrackingState.Active ||
        systemState is SystemTrackingState.Starting
    val isPermissionGranted = uiState.cameraPermissionStatus == CameraPermissionStatus.GRANTED
    val isAccessibilityEnabled = uiState.accessibilityStatus == AccessibilityStatus.ENABLED

    // Camera preview and 21-landmark overlay are strictly hidden during normal system-wide mode.
    val isDiagnosticActive = !isSystemActiveOrStarting && uiState.airMouseStatus == AirMouseStatus.ACTIVE_PREVIEW
    val shouldRunDiagnosticCamera = isDiagnosticActive && isPermissionGranted

    val isHandTrackedLive = when {
        systemState is SystemTrackingState.Active -> uiState.systemCursorState.handDetected
        shouldRunDiagnosticCamera -> uiState.handFrame.handDetected
        else -> false
    }
    val isPinchingLive = when {
        systemState is SystemTrackingState.Active -> uiState.systemCursorState.isPinching
        shouldRunDiagnosticCamera -> uiState.handFrame.pinchDetected
        else -> false
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestTrackingStateCallback by rememberUpdatedState(onCameraTrackingStateChanged)
    val latestFrameCallback by rememberUpdatedState(onHandFrameProcessed)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("air_mouse_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.air_mouse_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.air_mouse_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusChip(
                    label = stringResource(
                        when {
                            systemState is SystemTrackingState.Starting -> R.string.state_starting
                            systemState is SystemTrackingState.Error -> R.string.state_error
                            !isSystemActiveOrStarting && !shouldRunDiagnosticCamera -> R.string.state_ready
                            isHandTrackedLive -> R.string.air_mouse_hand_detected
                            else -> R.string.air_mouse_no_hand
                        }
                    ),
                    tone = when {
                        systemState is SystemTrackingState.Error -> StatusTone.WARNING
                        systemState is SystemTrackingState.Starting -> StatusTone.ACCENT
                        !isSystemActiveOrStarting && !shouldRunDiagnosticCamera -> StatusTone.NEUTRAL
                        isHandTrackedLive -> StatusTone.SUCCESS
                        else -> StatusTone.WARNING
                    }
                )
            }
        }

        // System-Wide Control Card (hides camera preview & landmark skeleton during normal operation)
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = isSystemActiveOrStarting,
                elevation = 2.dp
            ) {
                if (isSystemActiveOrStarting) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("system_wide_active_card"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HankoReticleEmblem(
                            isActive = true,
                            contentDesc = stringResource(R.string.air_mouse_system_active_title),
                            size = 84.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                if (systemState is SystemTrackingState.Starting) {
                                    R.string.state_starting
                                } else {
                                    R.string.air_mouse_system_active_title
                                }
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.air_mouse_system_active_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusChip(
                            label = stringResource(
                                if (uiState.activeGestureMode == GestureMode.AIR_SCROLL) {
                                    R.string.mode_air_scroll
                                } else {
                                    R.string.mode_pointer
                                }
                            ),
                            tone = if (uiState.activeGestureMode == GestureMode.AIR_SCROLL) {
                                StatusTone.ACCENT
                            } else {
                                StatusTone.SUCCESS
                            }
                        )
                        uiState.latestGestureFeedback?.let { feedback ->
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusChip(
                                label = "${feedback.targetAppLabel}: ${feedback.detail}",
                                tone = when (feedback.status) {
                                    LikeConfirmationStatus.CONFIRMED_NODE,
                                    LikeConfirmationStatus.ACTION_EXECUTED -> StatusTone.SUCCESS
                                    LikeConfirmationStatus.ALREADY_LIKED,
                                    LikeConfirmationStatus.DISPATCHED_FALLBACK_UNCONFIRMED -> StatusTone.NEUTRAL
                                    LikeConfirmationStatus.UNAVAILABLE,
                                    LikeConfirmationStatus.FAILED -> StatusTone.WARNING
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Text(
                                text = stringResource(R.string.tracking_privacy_indicator_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onSystemStartStopClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("air_mouse_system_stop_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.home_action_stop),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.air_mouse_system_standby_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.air_mouse_system_standby_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onSystemStartStopClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("air_mouse_system_start_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.home_action_start),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (!isAccessibilityEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettingsClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.perm_accessibility_enable_action),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = onDiagnosticPreviewToggle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("air_mouse_start_stop_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
                        )
                    ) {
                        Icon(
                            imageVector = if (isDiagnosticActive) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(
                                if (isDiagnosticActive) {
                                    R.string.air_mouse_close_diagnostic
                                } else {
                                    R.string.air_mouse_open_diagnostic
                                }
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Optional Diagnostic CameraX Preview & 21-Point Landmark Card (only when explicitly opened)
        if (isDiagnosticActive) {
            item {
                TmsoCard(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .testTag("diagnostic_preview_card"),
                    highlighted = shouldRunDiagnosticCamera,
                    elevation = 2.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (shouldRunDiagnosticCamera) {
                            var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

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
                                        onTrackingStateChanged = { state ->
                                            latestTrackingStateCallback(state)
                                        },
                                        onFrameProcessed = { frame ->
                                            latestFrameCallback(frame)
                                        }
                                    )
                                    tracker.start(lifecycleOwner, pv)
                                    onDispose {
                                        tracker.stop()
                                    }
                                }
                            }

                            if (uiState.showLandmarkOverlay) {
                                HandLandmarkOverlay(
                                    frame = uiState.handFrame,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            when (val trackingState = uiState.cameraTrackingState) {
                                is CameraTrackingState.Initializing -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.48f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(20.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = MaterialTheme.colorScheme.primary,
                                                strokeWidth = 2.5.dp
                                            )
                                            Text(
                                                text = stringResource(R.string.air_mouse_initializing),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                is CameraTrackingState.Error -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.air_mouse_camera_error_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.air_mouse_camera_error_desc,
                                                    trackingState.reason
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                is CameraTrackingState.Running -> {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color.Black.copy(alpha = 0.62f)
                                        ) {
                                            Text(
                                                text = if (uiState.handFrame.handDetected) {
                                                    stringResource(R.string.air_mouse_landmarks_label)
                                                } else {
                                                    stringResource(R.string.air_mouse_no_hand)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }

                                        if (uiState.handFrame.handDetected && uiState.handFrame.pinchDetected) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.air_mouse_pinch_detected),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (!uiState.handFrame.handDetected) {
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(12.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.Black.copy(alpha = 0.65f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PanTool,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.air_mouse_no_hand_hint),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                                CameraTrackingState.Paused -> Unit
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideocamOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = stringResource(R.string.air_mouse_camera_permission_needed_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = stringResource(R.string.air_mouse_camera_permission_needed_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = onOpenAppSettingsClick,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(stringResource(R.string.perm_open_app_settings))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.air_mouse_toggle_overlay),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = uiState.showLandmarkOverlay,
                                onCheckedChange = onToggleLandmarkOverlay,
                                modifier = Modifier.testTag("landmark_overlay_switch")
                            )
                        }
                    }
                }
            }
        }

        // Interactive Cursor Position & Quick Calibration Pad
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = isHandTrackedLive
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.air_mouse_cursor_arena_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.air_mouse_cursor_arena_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onResetCursorClick,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.air_mouse_recenter_cursor),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                ) {
                    CursorPreviewCanvas(
                        cursorDiameterDp = uiState.cursorConfig.diameterDp,
                        cursorPosition = uiState.cursorPosition,
                        isTrackingHand = isHandTrackedLive,
                        isPinching = isPinchingLive,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Inline Quick Calibration
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.air_mouse_quick_calibration),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_sensitivity_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_sensitivity_value,
                            uiState.cursorConfig.sensitivityMultiplier
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = uiState.cursorConfig.sensitivityMultiplier,
                    onValueChange = onSensitivityChange,
                    valueRange = CursorConfig.MIN_SENSITIVITY..CursorConfig.MAX_SENSITIVITY,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_smoothing_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_smoothing_value,
                            uiState.cursorConfig.smoothingPercent
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = uiState.cursorConfig.smoothingPercent.toFloat(),
                    onValueChange = { onSmoothingChange(it.roundToInt()) },
                    valueRange = CursorConfig.MIN_SMOOTHING_PERCENT.toFloat()..CursorConfig.MAX_SMOOTHING_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // Honest V0.3 Scope Notice
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.air_mouse_scope_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
