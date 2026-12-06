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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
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
    onOpenAirMouseClick: () -> Unit,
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

    var isAccessibilityExpanded by rememberSaveable { mutableStateOf(false) }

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
                    statusTone = if (uiState.cameraPermissionStatus == CameraPermissionStatus.DENIED_AFTER_PROMPT) {
                        StatusTone.WARNING
                    } else {
                        StatusTone.NEUTRAL
                    }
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
                                val feedbackTone = when (feedback.status) {
                                    LikeConfirmationStatus.CONFIRMED_NODE,
                                    LikeConfirmationStatus.ACTION_EXECUTED -> StatusTone.SUCCESS
                                    LikeConfirmationStatus.ALREADY_LIKED,
                                    LikeConfirmationStatus.DISPATCHED_FALLBACK_UNCONFIRMED -> StatusTone.NEUTRAL
                                    LikeConfirmationStatus.UNAVAILABLE,
                                    LikeConfirmationStatus.FAILED -> StatusTone.WARNING
                                }
                                StatusChip(
                                    label = "${feedback.targetAppLabel}: ${feedback.detail}",
                                    tone = feedbackTone
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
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
                        },
                        contentColor = if (isTrackingRunning) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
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

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenAirMouseClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_air_mouse_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.home_action_open_air_mouse),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Accessibility Service Prompt Banner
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
                        TextButton(
                            onClick = onDismissAccessibilityPrompt,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.perm_dismiss),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        TextButton(
                            onClick = onOpenAccessibilitySettingsClick,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.perm_accessibility_enable_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Camera permission denied rationale banner
        item {
            AnimatedVisibility(visible = uiState.showCameraRationaleBanner) {
                TmsoCard(
                    modifier = Modifier.widthIn(max = 600.dp),
                    highlighted = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.perm_camera_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(
                            label = stringResource(R.string.perm_camera_declined),
                            tone = StatusTone.WARNING
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.perm_camera_denied_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        TextButton(
                            onClick = onDismissCameraRationale,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.perm_dismiss),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        TextButton(
                            onClick = onOpenAppSettingsClick,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.perm_open_app_settings),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Permissions & Readiness header
        item {
            Text(
                text = stringResource(R.string.perm_section_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        // Camera Access Status Card
        item {
            val isDeclined = uiState.cameraPermissionStatus == CameraPermissionStatus.DENIED_AFTER_PROMPT

            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = stringResource(R.string.perm_camera_title),
                            tint = if (isCameraGranted) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.perm_camera_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    StatusChip(
                        label = stringResource(
                            when {
                                isCameraGranted -> R.string.perm_camera_granted
                                isDeclined -> R.string.perm_camera_declined
                                else -> R.string.perm_camera_required
                            }
                        ),
                        tone = when {
                            isCameraGranted -> StatusTone.SUCCESS
                            isDeclined -> StatusTone.WARNING
                            else -> StatusTone.NEUTRAL
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(
                        if (isCameraGranted) {
                            R.string.perm_camera_desc_granted
                        } else {
                            R.string.perm_camera_desc_denied
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // System Touch Control (Accessibility) Card
        item {
            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccessibilityNew,
                            contentDescription = stringResource(R.string.perm_accessibility_title),
                            tint = if (isAccessibilityEnabled) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.perm_accessibility_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusChip(
                        label = stringResource(
                            if (isAccessibilityEnabled) {
                                R.string.perm_accessibility_enabled
                            } else {
                                R.string.perm_accessibility_disabled
                            }
                        ),
                        tone = if (isAccessibilityEnabled) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.perm_accessibility_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = onOpenAccessibilitySettingsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_accessibility_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isAccessibilityEnabled) 0.35f else 0.7f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.perm_accessibility_enable_action),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { isAccessibilityExpanded = !isAccessibilityExpanded }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 4.dp, horizontal = 4.dp)
                        .testTag("accessibility_why_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.perm_accessibility_why_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = if (isAccessibilityExpanded) {
                            Icons.Filled.ExpandLess
                        } else {
                            Icons.Filled.ExpandMore
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                AnimatedVisibility(visible = isAccessibilityExpanded) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = stringResource(R.string.perm_accessibility_why_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        // Quick Settings Navigation Card
        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenSettingsClick)
                    .minimumInteractiveComponentSize()
                    .testTag("quick_settings_card"),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = 1.dp,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.home_action_quick_settings),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.home_action_quick_settings_sub),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
