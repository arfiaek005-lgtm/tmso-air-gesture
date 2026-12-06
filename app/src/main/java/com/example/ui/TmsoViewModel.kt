package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.accessibility.AccessibilityStatusHelper
import com.example.cursor.CursorCoordinateMapper
import com.example.data.AirMouseStatus
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.TmsoSettingsRepository
import com.example.data.TmsoUiState
import com.example.gestures.GestureCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TmsoViewModel(
    private val settingsRepository: TmsoSettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TmsoUiState(
            accessibilityStatus = AccessibilityStatusHelper.getStatus(),
            plannedGestures = GestureCatalog.getMappings()
        )
    )
    val uiState: StateFlow<TmsoUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.userPreferences.collect { prefs ->
                _uiState.update { current ->
                    current.copy(
                        cursorConfig = prefs.cursorConfig,
                        language = prefs.language,
                        themeMode = prefs.themeMode,
                        showLandmarkOverlay = prefs.showLandmarkOverlay
                    )
                }
            }
        }
    }

    fun syncCameraPermissionStatus(status: CameraPermissionStatus) {
        _uiState.update { current ->
            val effectiveStatus = if (
                status == CameraPermissionStatus.NOT_GRANTED &&
                current.cameraPermissionStatus == CameraPermissionStatus.DENIED_AFTER_PROMPT
            ) {
                CameraPermissionStatus.DENIED_AFTER_PROMPT
            } else {
                status
            }
            val updatedBanner = if (effectiveStatus == CameraPermissionStatus.GRANTED) {
                false
            } else {
                current.showCameraRationaleBanner
            }
            val updatedAirMouse = if (effectiveStatus != CameraPermissionStatus.GRANTED) {
                AirMouseStatus.STANDBY
            } else {
                current.airMouseStatus
            }
            current.copy(
                cameraPermissionStatus = effectiveStatus,
                airMouseStatus = updatedAirMouse,
                showCameraRationaleBanner = updatedBanner
            )
        }
    }

    fun onStartStopClicked(requestCameraPermission: () -> Unit) {
        val current = _uiState.value
        if (current.airMouseStatus == AirMouseStatus.ACTIVE_PREVIEW) {
            stopAirMouse()
            return
        }

        if (current.cameraPermissionStatus == CameraPermissionStatus.GRANTED) {
            activatePreview()
        } else {
            requestCameraPermission()
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        if (granted) {
            _uiState.update { current ->
                current.copy(
                    cameraPermissionStatus = CameraPermissionStatus.GRANTED,
                    airMouseStatus = AirMouseStatus.ACTIVE_PREVIEW,
                    showCameraRationaleBanner = false
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    cameraPermissionStatus = CameraPermissionStatus.DENIED_AFTER_PROMPT,
                    airMouseStatus = AirMouseStatus.STANDBY,
                    cameraTrackingState = CameraTrackingState.Paused,
                    handFrame = HandTrackingFrame(),
                    showCameraRationaleBanner = true
                )
            }
        }
    }

    fun onCameraTrackingStateChanged(trackingState: CameraTrackingState) {
        _uiState.update { current ->
            if (trackingState is CameraTrackingState.Paused) {
                current.copy(
                    cameraTrackingState = trackingState,
                    handFrame = HandTrackingFrame()
                )
            } else {
                current.copy(cameraTrackingState = trackingState)
            }
        }
    }

    fun onHandFrameProcessed(frame: HandTrackingFrame) {
        _uiState.update { current ->
            val updatedCursor = if (frame.handDetected && frame.indexFingertip != null) {
                CursorCoordinateMapper.mapAndSmooth(
                    fingertip = frame.indexFingertip,
                    previousCursor = current.cursorPosition,
                    config = current.cursorConfig
                )
            } else {
                current.cursorPosition
            }
            current.copy(
                handFrame = frame,
                cursorPosition = updatedCursor
            )
        }
    }

    fun resetCursorToCenter() {
        _uiState.update { it.copy(cursorPosition = NormalizedPoint(0.5f, 0.5f)) }
    }

    fun dismissCameraRationaleBanner() {
        _uiState.update { it.copy(showCameraRationaleBanner = false) }
    }

    fun updateCursorDiameter(diameterDp: Int) {
        viewModelScope.launch {
            settingsRepository.updateCursorDiameter(diameterDp)
        }
    }

    fun updateSensitivity(sensitivity: Float) {
        viewModelScope.launch {
            settingsRepository.updateSensitivity(sensitivity)
        }
    }

    fun updateSmoothingPercent(smoothingPercent: Int) {
        viewModelScope.launch {
            settingsRepository.updateSmoothingPercent(smoothingPercent)
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.updateLanguage(language)
        }
    }

    fun updateThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(themeMode)
        }
    }

    fun updateShowLandmarkOverlay(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateShowLandmarkOverlay(show)
        }
    }

    private fun activatePreview() {
        _uiState.update { current ->
            current.copy(
                airMouseStatus = AirMouseStatus.ACTIVE_PREVIEW,
                showCameraRationaleBanner = false
            )
        }
    }

    private fun stopAirMouse() {
        _uiState.update { current ->
            current.copy(
                airMouseStatus = AirMouseStatus.STANDBY,
                cameraTrackingState = CameraTrackingState.Paused,
                handFrame = HandTrackingFrame()
            )
        }
    }

    class Factory(
        private val settingsRepository: TmsoSettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TmsoViewModel(settingsRepository = settingsRepository) as T
        }
    }
}
