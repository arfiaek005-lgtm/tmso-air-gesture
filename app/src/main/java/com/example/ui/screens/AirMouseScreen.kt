package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AirMouseStatus
import com.example.data.CameraPermissionStatus
import com.example.data.TmsoUiState
import com.example.ui.components.CursorPreviewCanvas
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanOutline
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBlack

@Composable
fun AirMouseScreen(
    uiState: TmsoUiState,
    cameraSessionDescription: String,
    modifier: Modifier = Modifier
) {
    val isPreviewActive = uiState.airMouseStatus == AirMouseStatus.PREVIEW_ACTIVE
    val isCameraGranted = uiState.cameraPermissionStatus == CameraPermissionStatus.GRANTED

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("air_mouse_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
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
                Text(
                    text = stringResource(R.string.air_mouse_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                StatusChip(
                    label = if (isPreviewActive) "PREVIEW ARMED" else "STANDBY",
                    tone = if (isPreviewActive) StatusTone.CYAN else StatusTone.MUTED
                )
            }
        }

        // Camera Preview Placeholder
        item {
            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.air_mouse_camera_placeholder_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusChip(
                        label = if (isCameraGranted) "AUTH READY" else "CAM OFF",
                        tone = if (isCameraGranted) StatusTone.EMERALD else StatusTone.AMBER
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    // Viewfinder reticle brackets & subtle calibration lines
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bracketLen = 24.dp.toPx()
                        val pad = 14.dp.toPx()
                        val stroke = 2.dp.toPx()
                        val bracketColor = ElectricCyan.copy(alpha = 0.55f)

                        // Top-left
                        drawLine(bracketColor, Offset(pad, pad), Offset(pad + bracketLen, pad), stroke)
                        drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + bracketLen), stroke)
                        // Top-right
                        drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - bracketLen, pad), stroke)
                        drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + bracketLen), stroke)
                        // Bottom-left
                        drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + bracketLen, size.height - pad), stroke)
                        drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - bracketLen), stroke)
                        // Bottom-right
                        drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - bracketLen, size.height - pad), stroke)
                        drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - bracketLen), stroke)
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideocamOff,
                            contentDescription = stringResource(R.string.air_mouse_camera_placeholder_title),
                            tint = ElectricCyan.copy(alpha = 0.85f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(R.string.air_mouse_camera_placeholder_sub),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = cameraSessionDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Hand Tracking Status Placeholder
        item {
            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.air_mouse_tracking_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    StatusChip(
                        label = uiState.trackingStatusLabel,
                        tone = if (isPreviewActive) StatusTone.CYAN else StatusTone.MUTED
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.air_mouse_tracking_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Glowing Circular Cursor Preview
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = isPreviewActive
            ) {
                Text(
                    text = stringResource(R.string.air_mouse_cursor_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.air_mouse_cursor_sub,
                        uiState.cursorConfig.diameterDp,
                        uiState.cursorConfig.sensitivityMultiplier
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, CyanOutline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CursorPreviewCanvas(
                        cursorDiameterDp = uiState.cursorConfig.diameterDp,
                        isArmed = isPreviewActive,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Future Milestone Instruction Card
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                containerColor = CyanContainer.copy(alpha = 0.35f),
                highlighted = true
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.air_mouse_notice_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.air_mouse_notice_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
