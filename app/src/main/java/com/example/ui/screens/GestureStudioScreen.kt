package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.HourglassTop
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

@Composable
fun GestureStudioScreen(
    gestures: List<GestureMapping>,
    modifier: Modifier = Modifier
) {
    val activeGestures = gestures.filter {
        it.availability == GestureAvailability.SYSTEM_WIDE_V03 ||
            it.availability == GestureAvailability.IN_APP_PREVIEW
    }
    val plannedGestures = gestures.filter { it.availability == GestureAvailability.PLANNED }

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
    val isActive = gesture.availability != GestureAvailability.PLANNED
    val badgeResId = when (gesture.availability) {
        GestureAvailability.SYSTEM_WIDE_V03 -> R.string.gesture_badge_system_wide
        GestureAvailability.IN_APP_PREVIEW -> R.string.gesture_badge_in_app
        GestureAvailability.PLANNED -> R.string.gesture_badge_planned
    }

    val icon = when (gesture.id) {
        "gesture_index_move" -> Icons.Filled.TouchApp
        "gesture_pinch_click" -> Icons.Filled.Pinch
        "gesture_pinch_drag", "gesture_scroll" -> Icons.Filled.Swipe
        "gesture_flick_back" -> Icons.Filled.Gesture
        "gesture_palm_pause" -> Icons.Filled.PanTool
        else -> Icons.Filled.HourglassTop
    }

    TmsoCard(
        modifier = modifier.testTag("gesture_card_${gesture.id}"),
        highlighted = isActive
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
                        if (isActive) {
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
                    tint = if (isActive) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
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
                    tone = if (isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL
                )
            }
        }
    }
}
