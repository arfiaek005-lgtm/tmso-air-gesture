package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AirScrollConfig
import com.example.data.AppGestureRule
import com.example.data.GestureAction
import com.example.data.HandTrackingFrame
import com.example.data.SmartLikeConfig
import com.example.data.SmartPinchConfig
import com.example.data.SystemGesturesConfig
import com.example.data.TmsoUiState
import com.example.ui.components.TmsoBrandHeader

@Composable
fun GesturesHubScreen(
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
    onUpdateSystemGesturesConfig: ((SystemGesturesConfig) -> SystemGesturesConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("gestures_hub_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            TmsoBrandHeader()
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.gestures_hub_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.gestures_hub_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 0.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.tab_hand_gestures)) },
                    modifier = Modifier.testTag("tab_hand_gestures")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.tab_face_gestures)) },
                    modifier = Modifier.testTag("tab_face_gestures")
                )
            }
        }

        when (selectedTab) {
            0 -> GestureStudioScreen(
                uiState = uiState,
                onToggleTestBench = onToggleTestBench,
                onTestFrameProcessed = onTestFrameProcessed,
                onUpdatePinchConfig = onUpdatePinchConfig,
                onUpdateScrollConfig = onUpdateScrollConfig,
                onUpdateLikeConfig = onUpdateLikeConfig,
                onUpdateOtherAppAction = onUpdateOtherAppAction,
                onUpdateAppRule = onUpdateAppRule,
                onAddCustomAppRule = onAddCustomAppRule,
                onSaveChanges = onSaveChanges,
                onRevertChanges = onRevertChanges,
                onResetDefaults = onResetDefaults,
                onUpdateSystemGesturesConfig = onUpdateSystemGesturesConfig,
                modifier = Modifier.weight(1f)
            )
            1 -> FaceGesturesScreen(
                uiState = uiState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}
