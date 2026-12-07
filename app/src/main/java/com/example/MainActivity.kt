package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.accessibility.AccessibilityStatusHelper
import com.example.camera.AirMouseTrackingService
import com.example.camera.CameraPermissionHelper
import com.example.data.AccessibilityStatus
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

            var pendingDiagnosticAfterCamera by remember { mutableStateOf(false) }
            var pendingSystemStartAfterCamera by remember { mutableStateOf(false) }
            var pendingTestBenchAfterCamera by remember { mutableStateOf(false) }
            var promptedNotificationPermission by remember { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = {
                    AirMouseTrackingService.start(baseContext)
                }
            )

            val launchSystemTrackingService = remember(baseContext) {
                {
                    val needsNotificationPermission =
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !promptedNotificationPermission &&
                            ContextCompat.checkSelfPermission(
                                baseContext,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED

                    if (needsNotificationPermission) {
                        promptedNotificationPermission = true
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        AirMouseTrackingService.start(baseContext)
                    }
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { granted ->
                    val activateDiagnostic = pendingDiagnosticAfterCamera
                    val startSystemIfReady = pendingSystemStartAfterCamera
                    val activateTestBench = pendingTestBenchAfterCamera
                    pendingDiagnosticAfterCamera = false
                    pendingSystemStartAfterCamera = false
                    pendingTestBenchAfterCamera = false

                    viewModel.onCameraPermissionResult(
                        granted = granted,
                        activateDiagnosticPreviewOnGrant = activateDiagnostic,
                        activateTestBenchOnGrant = activateTestBench
                    )

                    if (granted && startSystemIfReady) {
                        if (AccessibilityStatusHelper.getStatus(baseContext) == AccessibilityStatus.ENABLED) {
                            launchSystemTrackingService()
                        } else {
                            AccessibilityStatusHelper.openAccessibilitySettings(baseContext)
                        }
                    }
                }
            )

            LaunchedEffect(Unit) {
                viewModel.syncSystemPermissions(
                    cameraStatus = CameraPermissionHelper.getCurrentStatus(baseContext),
                    accessibilityStatus = AccessibilityStatusHelper.getStatus(baseContext),
                    stopSystemServiceIfRevoked = { AirMouseTrackingService.stop(baseContext) }
                )
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                viewModel.syncSystemPermissions(
                    cameraStatus = CameraPermissionHelper.getCurrentStatus(baseContext),
                    accessibilityStatus = AccessibilityStatusHelper.getStatus(baseContext),
                    stopSystemServiceIfRevoked = { AirMouseTrackingService.stop(baseContext) }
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
                        onSystemStartStopClick = {
                            viewModel.onSystemStartStopClicked(
                                requestCameraPermission = {
                                    pendingDiagnosticAfterCamera = false
                                    pendingTestBenchAfterCamera = false
                                    pendingSystemStartAfterCamera = true
                                    cameraPermissionLauncher.launch(CameraPermissionHelper.CAMERA_PERMISSION)
                                },
                                onAccessibilityMissing = {
                                    AccessibilityStatusHelper.openAccessibilitySettings(baseContext)
                                },
                                startSystemTrackingService = launchSystemTrackingService,
                                stopSystemTrackingService = {
                                    AirMouseTrackingService.stop(baseContext)
                                }
                            )
                        },
                        onDiagnosticPreviewToggle = {
                            viewModel.onStartStopClicked(
                                stopSystemTrackingService = {
                                    AirMouseTrackingService.stop(baseContext)
                                },
                                requestCameraPermission = {
                                    pendingSystemStartAfterCamera = false
                                    pendingTestBenchAfterCamera = false
                                    pendingDiagnosticAfterCamera = true
                                    cameraPermissionLauncher.launch(CameraPermissionHelper.CAMERA_PERMISSION)
                                }
                            )
                        },
                        onOpenAppSettingsClick = {
                            CameraPermissionHelper.openAppSettings(baseContext)
                        },
                        onOpenAccessibilitySettingsClick = {
                            AccessibilityStatusHelper.openAccessibilitySettings(baseContext)
                        },
                        onDismissCameraRationale = viewModel::dismissCameraRationaleBanner,
                        onDismissAccessibilityPrompt = viewModel::dismissAccessibilityPromptBanner,
                        onCameraTrackingStateChanged = viewModel::onCameraTrackingStateChanged,
                        onHandFrameProcessed = viewModel::onHandFrameProcessed,
                        onToggleLandmarkOverlay = viewModel::updateShowLandmarkOverlay,
                        onResetCursorClick = viewModel::resetCursorToCenter,
                        onToggleGestureTestBench = {
                            viewModel.toggleGestureTestBench(
                                stopSystemTrackingService = {
                                    AirMouseTrackingService.stop(baseContext)
                                },
                                requestCameraPermission = {
                                    pendingSystemStartAfterCamera = false
                                    pendingDiagnosticAfterCamera = false
                                    pendingTestBenchAfterCamera = true
                                    cameraPermissionLauncher.launch(CameraPermissionHelper.CAMERA_PERMISSION)
                                }
                            )
                        },
                        onGestureTestFrameProcessed = { frame ->
                            viewModel.onGestureTestFrameProcessed(frame)
                        },
                        onUpdateDraftPinchConfig = viewModel::updateDraftPinchConfig,
                        onUpdateDraftScrollConfig = viewModel::updateDraftScrollConfig,
                        onUpdateDraftLikeConfig = viewModel::updateDraftLikeConfig,
                        onUpdateDraftSystemGesturesConfig = viewModel::updateDraftSystemGesturesConfig,
                        onUpdateDraftOtherAppAction = viewModel::updateDraftOtherAppLikeAction,
                        onUpdateDraftAppRule = viewModel::updateDraftAppRule,
                        onAddCustomAppRule = viewModel::addOrUpdateCustomAppRule,
                        onSaveGestureConfig = viewModel::saveDraftGestureConfig,
                        onRevertGestureConfig = viewModel::revertDraftGestureConfig,
                        onResetGestureDefaults = viewModel::resetGestureDefaultsToDraft,
                        onLanguageSelected = viewModel::updateLanguage,
                        onThemeModeSelected = viewModel::updateThemeMode,
                        onCursorDiameterChange = viewModel::updateCursorDiameter,
                        onSensitivityChange = viewModel::updateSensitivity,
                        onSmoothingChange = viewModel::updateSmoothingPercent,
                        onCursorStyleSelected = viewModel::updateCursorStyle,
                        onVisualEffectToggle = viewModel::updateVisualEffectEnabled,
                        onFavoriteAppSelected = viewModel::updateFavoriteAppPackage
                    )
                }
            }
        }
    }
}
