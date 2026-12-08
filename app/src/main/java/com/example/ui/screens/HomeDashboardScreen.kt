package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccessibilityStatus
import com.example.data.CameraPermissionStatus
import com.example.data.GestureMode
import com.example.data.LikeConfirmationStatus
import com.example.data.SystemTrackingState
import com.example.data.TmsoUiState
import com.example.ui.components.HankoReticleEmblem
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoBrandHeader
import com.example.ui.components.TmsoCard

@Composable
fun HomeDashboardScreen(
    uiState: TmsoUiState,
    onSystemStartStopClick: () -> Unit,
    onOpenHandGesturesClick: () -> Unit,
    onOpenFaceGesturesClick: () -> Unit,
    onOpenGestureLabClick: () -> Unit,
    onOpenSystemActionsClick: () -> Unit,
    onOpenCursorStudioClick: () -> Unit,
    onOpenCursorEffectsClick: () -> Unit,
    onOpenDiagnosticsClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onOpenAccessibilitySettingsClick: () -> Unit,
    onDismissCameraRationale: () -> Unit,
    onDismissAccessibilityPrompt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemState = uiState.systemTrackingState
    val isTrackingActive = systemState is SystemTrackingState.Active
    val isTrackingRunning = isTrackingActive || systemState is SystemTrackingState.Starting
    val isCameraGranted = uiState.cameraPermissionStatus == CameraPermissionStatus.GRANTED
    val isAccessibilityEnabled = uiState.accessibilityStatus == AccessibilityStatus.ENABLED

    val statusLabel: String
    val statusTone: StatusTone
    val statusDescription: String

    when (systemState) {
        is SystemTrackingState.Active -> {
            statusLabel = stringResource(R.string.state_tracking_active)
            statusTone = StatusTone.ACCENT
            statusDescription = stringResource(R.string.home_desc_active)
        }
        is SystemTrackingState.Starting -> {
            statusLabel = stringResource(R.string.state_starting)
            statusTone = StatusTone.ACCENT
            statusDescription = stringResource(R.string.home_desc_starting)
        }
        is SystemTrackingState.Error -> {
            statusLabel = stringResource(R.string.state_error)
            statusTone = StatusTone.WARNING
            statusDescription = stringResource(R.string.home_desc_error, systemState.reason)
        }
        is SystemTrackingState.Stopped -> {
            when {
                !isCameraGranted -> {
                    statusLabel = stringResource(R.string.state_camera_required)
                    statusTone = StatusTone.WARNING
                    statusDescription = stringResource(R.string.home_desc_camera_required)
                }
                !isAccessibilityEnabled -> {
                    statusLabel = stringResource(R.string.state_accessibility_required)
                    statusTone = StatusTone.WARNING
                    statusDescription = stringResource(R.string.home_desc_accessibility_required)
                }
                else -> {
                    statusLabel = stringResource(R.string.state_ready)
                    statusTone = StatusTone.SUCCESS
                    statusDescription = stringResource(R.string.home_desc_ready)
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            TmsoBrandHeader(modifier = Modifier.widthIn(max = 600.dp))
        }

        // Hero Air Mouse Control Card
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = isTrackingRunning,
                elevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_hero_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.home_air_mouse_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    StatusChip(
                        label = statusLabel,
                        tone = statusTone
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HankoReticleEmblem(
                        isActive = isTrackingRunning,
                        contentDesc = statusLabel,
                        size = 100.dp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = statusDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    AnimatedVisibility(visible = isTrackingRunning) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                StatusChip(
                                    label = "${feedback.targetAppLabel}: ${feedback.detail}",
                                    tone = StatusTone.SUCCESS
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onSystemStartStopClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_stop_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTrackingRunning) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (isTrackingRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(
                            if (isTrackingRunning) R.string.home_action_stop else R.string.home_action_start
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Accessibility Prompt Banner
        item {
            AnimatedVisibility(visible = uiState.showAccessibilityPromptBanner && !isAccessibilityEnabled) {
                TmsoCard(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .testTag("accessibility_prompt_banner"),
                    highlighted = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.perm_accessibility_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(
                            label = stringResource(R.string.state_accessibility_required),
                            tone = StatusTone.WARNING
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.perm_accessibility_prompt_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(onClick = onDismissAccessibilityPrompt) {
                            Text(stringResource(R.string.perm_dismiss))
                        }
                        TextButton(
                            onClick = onOpenAccessibilitySettingsClick,
                            modifier = Modifier.testTag("open_accessibility_settings_button")
                        ) {
                            Text(stringResource(R.string.perm_accessibility_enable_action), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Quick Navigation Hub
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.dashboard_command_center),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                DashboardNavTile(
                    title = stringResource(R.string.nav_hand_gestures),
                    subtitle = stringResource(R.string.gestures_subtitle),
                    icon = Icons.Filled.Gesture,
                    onClick = onOpenHandGesturesClick,
                    testTag = "nav_tile_hand"
                )
                DashboardNavTile(
                    title = stringResource(R.string.face_gestures_title),
                    subtitle = stringResource(R.string.face_gestures_subtitle),
                    icon = Icons.Filled.Face,
                    onClick = onOpenFaceGesturesClick,
                    testTag = "nav_tile_face"
                )
                DashboardNavTile(
                    title = stringResource(R.string.face_lab_title),
                    subtitle = stringResource(R.string.face_lab_subtitle),
                    icon = Icons.Filled.Science,
                    onClick = onOpenGestureLabClick,
                    testTag = "nav_tile_lab"
                )
                DashboardNavTile(
                    title = stringResource(R.string.system_actions_title),
                    subtitle = stringResource(R.string.system_actions_subtitle),
                    icon = Icons.Filled.Bolt,
                    onClick = onOpenSystemActionsClick,
                    testTag = "nav_tile_actions"
                )
                DashboardNavTile(
                    title = stringResource(R.string.cursor_studio_title),
                    subtitle = stringResource(R.string.cursor_studio_subtitle),
                    icon = Icons.Filled.Mouse,
                    onClick = onOpenCursorStudioClick,
                    testTag = "nav_tile_studio"
                )
                DashboardNavTile(
                    title = stringResource(R.string.cursor_effects_title),
                    subtitle = stringResource(R.string.cursor_effects_subtitle),
                    icon = Icons.Filled.AutoFixHigh,
                    onClick = onOpenCursorEffectsClick,
                    testTag = "nav_tile_effects"
                )
                DashboardNavTile(
                    title = stringResource(R.string.permissions_diagnostics_title),
                    subtitle = stringResource(R.string.permissions_diagnostics_subtitle),
                    icon = Icons.Filled.Security,
                    onClick = onOpenDiagnosticsClick,
                    testTag = "nav_tile_diagnostics"
                )
                DashboardNavTile(
                    title = stringResource(R.string.nav_settings),
                    subtitle = stringResource(R.string.settings_subtitle),
                    icon = Icons.Filled.Tune,
                    onClick = onOpenSettingsClick,
                    testTag = "nav_tile_settings"
                )
            }
        }
    }
}

@Composable
private fun DashboardNavTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 0.5.dp,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
