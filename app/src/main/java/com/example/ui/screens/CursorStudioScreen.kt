package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CursorConfig
import com.example.data.CursorStyle
import com.example.data.NormalizedPoint
import com.example.data.TmsoUiState
import com.example.ui.components.CursorPreviewCanvas
import com.example.ui.components.TmsoCard
import kotlin.math.roundToInt

@Composable
fun CursorStudioScreen(
    uiState: TmsoUiState,
    onCursorStyleSelected: (CursorStyle) -> Unit,
    onCursorDiameterChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentStyle = uiState.cursorConfig.cursorStyle

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cursor_studio_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = stringResource(R.string.cursor_studio_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.cursor_studio_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Cursor Preview Arena
        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                highlighted = true
            ) {
                Text(
                    text = "Live Cursor Preview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CursorPreviewCanvas(
                        cursorDiameterDp = uiState.cursorConfig.diameterDp,
                        cursorPosition = NormalizedPoint(0.5f, 0.5f),
                        isTrackingHand = true,
                        isPinching = false,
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_cursor_size_value,
                            uiState.cursorConfig.diameterDp
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = uiState.cursorConfig.diameterDp.toFloat(),
                    onValueChange = { onCursorDiameterChange(it.roundToInt()) },
                    valueRange = CursorConfig.MIN_CURSOR_DIAMETER_DP.toFloat()..CursorConfig.MAX_CURSOR_DIAMETER_DP.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cursor_studio_size_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // Built-in Cursor Styles Gallery
        item {
            TmsoCard(modifier = Modifier.widthIn(max = 600.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mouse,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Built-in Cursor Styles",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CursorStyleOptionCard(
                        title = "Precision Dot",
                        description = "Minimal red precision point. Small, lightweight, and accurate. Hotspot: center.",
                        selected = currentStyle == CursorStyle.PRECISION_DOT,
                        onClick = { onCursorStyleSelected(CursorStyle.PRECISION_DOT) }
                    )
                    CursorStyleOptionCard(
                        title = "Crimson Demon Blade",
                        description = "Dark demonic blade with crimson glowing cracks. Hotspot: upper-left blade tip.",
                        selected = currentStyle == CursorStyle.CRIMSON_DEMON_BLADE,
                        onClick = { onCursorStyleSelected(CursorStyle.CRIMSON_DEMON_BLADE) }
                    )
                    CursorStyleOptionCard(
                        title = "Samurai Katana",
                        description = "Silver samurai sword with subtle cyan energy glow. Hotspot: blade tip.",
                        selected = currentStyle == CursorStyle.SAMURAI_KATANA,
                        onClick = { onCursorStyleSelected(CursorStyle.SAMURAI_KATANA) }
                    )
                    CursorStyleOptionCard(
                        title = "Default Samurai Dot",
                        description = "Minimal precision crimson focal point with dynamic halo and contrast ring.",
                        selected = currentStyle == CursorStyle.DEFAULT_DOT,
                        onClick = { onCursorStyleSelected(CursorStyle.DEFAULT_DOT) }
                    )
                    CursorStyleOptionCard(
                        title = "Hanko Emblem",
                        description = "Traditional Japanese seal reticle emblem designed for calm, centered accuracy.",
                        selected = currentStyle == CursorStyle.HANKO_EMBLEM,
                        onClick = { onCursorStyleSelected(CursorStyle.HANKO_EMBLEM) }
                    )
                    CursorStyleOptionCard(
                        title = "Sleek Arrow Pointer",
                        description = "Sharp precision arrowhead pointing upward for exact touchless control.",
                        selected = currentStyle == CursorStyle.SLEEK_ARROW,
                        onClick = { onCursorStyleSelected(CursorStyle.SLEEK_ARROW) }
                    )
                    CursorStyleOptionCard(
                        title = "Neon Ring",
                        description = "Futuristic cyan-crimson glowing outer ring with responsive click feedback.",
                        selected = currentStyle == CursorStyle.NEON_RING,
                        onClick = { onCursorStyleSelected(CursorStyle.NEON_RING) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CursorStyleOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.75.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(20.dp)
                        .padding(start = 8.dp)
                )
            }
        }
    }
}
