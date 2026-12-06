package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camera.CameraPermissionHelper
import com.example.data.DataStoreTmsoSettingsRepository
import com.example.navigation.TmsoAppScaffold
import com.example.ui.TmsoViewModel
import com.example.ui.theme.TMSOTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            TMSOTheme {
                val context = LocalContext.current
                val settingsRepository = remember(context) {
                    DataStoreTmsoSettingsRepository(context.applicationContext)
                }
                val viewModel: TmsoViewModel = viewModel(
                    factory = TmsoViewModel.Factory(settingsRepository = settingsRepository)
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                val cameraPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { granted ->
                        viewModel.onCameraPermissionResult(granted)
                    }
                )

                LaunchedEffect(Unit) {
                    viewModel.syncCameraPermissionStatus(
                        CameraPermissionHelper.getCurrentStatus(context)
                    )
                }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.syncCameraPermissionStatus(
                        CameraPermissionHelper.getCurrentStatus(context)
                    )
                }

                TmsoAppScaffold(
                    uiState = uiState,
                    cameraSessionDescription = viewModel.cameraSessionDescription,
                    accessibilityReason = viewModel.accessibilityReason,
                    onStartStopClick = {
                        viewModel.onStartStopClicked {
                            cameraPermissionLauncher.launch(CameraPermissionHelper.CAMERA_PERMISSION)
                        }
                    },
                    onDismissCameraRationale = viewModel::dismissCameraRationaleBanner,
                    onCursorDiameterChange = viewModel::updateCursorDiameter,
                    onSensitivityChange = viewModel::updateSensitivity
                )
            }
        }
    }
}
