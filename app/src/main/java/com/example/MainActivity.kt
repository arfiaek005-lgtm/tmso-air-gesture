package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camera.CameraPermissionHelper
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.DataStoreTmsoSettingsRepository
import com.example.data.LocaleHelper
import com.example.navigation.TmsoAppScaffold
import com.example.ui.TmsoViewModel
import com.example.ui.theme.TMSOTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val initialLang = LocaleHelper.getCachedOrDefaultLanguage(newBase)
        super.attachBaseContext(LocaleHelper.applyLanguageContext(newBase, initialLang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val baseContext = LocalContext.current
            val settingsRepository = remember(baseContext) {
                DataStoreTmsoSettingsRepository(baseContext.applicationContext)
            }
            val viewModel: TmsoViewModel = viewModel(
                factory = TmsoViewModel.Factory(settingsRepository = settingsRepository)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val isArabic = uiState.language == AppLanguage.ARABIC
            val localizedContext = remember(baseContext, uiState.language) {
                LocaleHelper.applyLanguageContext(baseContext, uiState.language)
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { granted ->
                    viewModel.onCameraPermissionResult(granted)
                }
            )

            LaunchedEffect(Unit) {
                viewModel.syncCameraPermissionStatus(
                    CameraPermissionHelper.getCurrentStatus(baseContext)
                )
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.syncCameraPermissionStatus(
                    CameraPermissionHelper.getCurrentStatus(baseContext)
                )
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                TMSOTheme(
                    darkTheme = uiState.themeMode == AppThemeMode.DARK,
                    isArabic = isArabic
                ) {
                    TmsoAppScaffold(
                        uiState = uiState,
                        onStartStopClick = {
                            viewModel.onStartStopClicked {
                                cameraPermissionLauncher.launch(CameraPermissionHelper.CAMERA_PERMISSION)
                            }
                        },
                        onOpenAppSettingsClick = {
                            CameraPermissionHelper.openAppSettings(baseContext)
                        },
                        onDismissCameraRationale = viewModel::dismissCameraRationaleBanner,
                        onCameraTrackingStateChanged = viewModel::onCameraTrackingStateChanged,
                        onHandFrameProcessed = viewModel::onHandFrameProcessed,
                        onToggleLandmarkOverlay = viewModel::updateShowLandmarkOverlay,
                        onResetCursorClick = viewModel::resetCursorToCenter,
                        onLanguageSelected = viewModel::updateLanguage,
                        onThemeModeSelected = viewModel::updateThemeMode,
                        onCursorDiameterChange = viewModel::updateCursorDiameter,
                        onSensitivityChange = viewModel::updateSensitivity,
                        onSmoothingChange = viewModel::updateSmoothingPercent
                    )
                }
            }
        }
    }
}
