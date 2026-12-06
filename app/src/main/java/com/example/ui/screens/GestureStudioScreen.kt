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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GestureAvailability
import com.example.data.GestureMapping
import com.example.ui.components.StatusChip
import com.example.ui.components.StatusTone
import com.example.ui.components.TmsoCard
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.TextSecondary

@Composable
fun GestureStudioScreen(
    gestures: List<GestureMapping>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("gesture_studio_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    text = stringResource(R.string.gestures_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                StatusChip(
                    label = stringResource(R.string.gesture_badge_unavailable),
                    tone = StatusTone.MUTED
                )
            }
        }

        item {
            TmsoCard(
                modifier = Modifier.widthIn(max = 600.dp),
                containerColor = CyanContainer.copy(alpha = 0.30f),
                highlighted = true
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

        items(
            items = gestures,
            key = { it.id }
        ) { gesture ->
            GestureMappingCard(
                gesture = gesture,
                modifier = Modifier.widthIn(max = 600.dp)
            )
        }
    }
}

@Composable
private fun GestureMappingCard(
    gesture: GestureMapping,
    modifier: Modifier = Modifier
) {
    val icon = when (gesture.id) {
        "gesture_index_point" -> Icons.Filled.TouchApp
        "gesture_pinch_tap" -> Icons.Filled.Pinch
        "gesture_pinch_hold_drag" -> Icons.Filled.Swipe
        "gesture_two_finger_spread" -> Icons.Filled.Gesture
        "gesture_open_palm_pause" -> Icons.Filled.PanTool
        else -> Icons.Filled.LockClock
    }

    val badgeLabel = when (gesture.availability) {
        GestureAvailability.COMING_SOON -> stringResource(R.string.gesture_badge_coming_soon)
        GestureAvailability.UNAVAILABLE_IN_V01 -> stringResource(R.string.gesture_badge_unavailable)
    }

    TmsoCard(
        modifier = modifier.testTag("gesture_card_${gesture.id}")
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
                    .background(ObsidianCardElevated)
                    .border(1.dp, SlateOutline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = gesture.name,
                    tint = ElectricCyan.copy(alpha = 0.78f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = gesture.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        label = gesture.targetVersion,
                        tone = StatusTone.CYAN,
                        showDot = false
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Trigger: ${gesture.gestureTrigger}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Action: ${gesture.plannedAction}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(10.dp))

                StatusChip(
                    label = badgeLabel,
                    tone = StatusTone.MUTED
                )
            }
        }
    }
}
