package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AirMouseStatus
import com.example.data.CursorConfig
import com.example.data.TmsoUiState
import com.example.ui.components.CursorPreviewCanvas
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard
import com.example.ui.theme.CyanOutline
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.StatusEmerald
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: TmsoUiState,
    onCursorDiameterChange: (Int) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isArmed = uiState.airMouseStatus == AirMouseStatus.PREVIEW_ACTIVE

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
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
                    text = stringResource(R.string.settings_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                StatusChip(label = "LOCAL ONLY", tone = StatusTone.EMERALD)
            }
        }

        // Cursor Size Preview + Sensitivity Placeholder
        item {
            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Text(
                    text = stringResource(R.string.settings_cursor_section),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ObsidianBlack)
                        .border(1.dp, CyanOutline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CursorPreviewCanvas(
                        cursorDiameterDp = uiState.cursorConfig.diameterDp,
                        isArmed = isArmed,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_cursor_size_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_cursor_size_value,
                            uiState.cursorConfig.diameterDp
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                }

                Slider(
                    value = uiState.cursorConfig.diameterDp.toFloat(),
                    onValueChange = { onCursorDiameterChange(it.roundToInt()) },
                    valueRange = CursorConfig.MIN_CURSOR_DIAMETER_DP.toFloat()..CursorConfig.MAX_CURSOR_DIAMETER_DP.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cursor_size_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = SlateOutline
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_sensitivity_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        label = stringResource(
                            R.string.settings_sensitivity_value,
                            uiState.cursorConfig.sensitivityMultiplier
                        ),
                        tone = StatusTone.MUTED,
                        showDot = false
                    )
                }

                Slider(
                    value = uiState.cursorConfig.sensitivityMultiplier,
                    onValueChange = onSensitivityChange,
                    valueRange = CursorConfig.MIN_SENSITIVITY..CursorConfig.MAX_SENSITIVITY,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sensitivity_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = SlateOutline
                    )
                )

                Text(
                    text = stringResource(R.string.settings_sensitivity_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Theme Information Card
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
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_theme_section),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_theme_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.settings_theme_details),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeColorDot(color = ObsidianBlack, label = "#06090E")
                    ThemeColorDot(color = ObsidianCard, label = "#101925")
                    ThemeColorDot(color = ElectricCyan, label = "#00E5FF")
                }
            }
        }

        // Privacy Information Card
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = true
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = StatusEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_privacy_section),
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusEmerald
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrivacyBullet(stringResource(R.string.settings_privacy_point_1))
                    PrivacyBullet(stringResource(R.string.settings_privacy_point_2))
                    PrivacyBullet(stringResource(R.string.settings_privacy_point_3))
                    PrivacyBullet(stringResource(R.string.settings_privacy_point_4))
                }
            }
        }
    }
}

@Composable
private fun ThemeColorDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, SlateOutline, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = ElectricCyan
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
