package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.accessibility.AccessibilityStatusHelper
import com.example.camera.CameraSessionContract
import com.example.camera.V01CameraSessionStub
import com.example.data.AirMouseStatus
import com.example.data.CameraPermissionStatus
import com.example.data.TmsoSettingsRepository
import com.example.data.TmsoUiState
import com.example.gestures.GestureCatalog
import com.example.tracking.HandTrackingEngine
import com.example.tracking.V01HandTrackingPlaceholder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TmsoViewModel(
    private val settingsRepository: TmsoSettingsRepository,
    private val trackingEngine: HandTrackingEngine = V01HandTrackingPlaceholder(),
    private val cameraSessionContract: CameraSessionContract = V01CameraSessionStub()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TmsoUiState(
            accessibilityStatus = AccessibilityStatusHelper.getStatus(),
            trackingStatusLabel = trackingEngine.statusSummary(isAirMouseArmed = false),
            plannedGestures = GestureCatalog.getPlannedMappings()
        )
    )
    val uiState: StateFlow<TmsoUiState> = _uiState.asStateFlow()

    val cameraSessionDescription: String
        get() = cameraSessionContract.describeSessionState()

    val accessibilityReason: String
        get() = AccessibilityStatusHelper.getFutureRequirementReason()

    init {
        viewModelScope.launch {
            settingsRepository.cursorConfig.collect { config ->
                _uiState.update { current ->
                    current.copy(cursorConfig = config)
                }
            }
        }
    }

    fun syncCameraPermissionStatus(status: CameraPermissionStatus) {
        _uiState.update { current ->
            val updatedBanner = if (status == CameraPermissionStatus.GRANTED) {
                false
            } else {
                current.showCameraRationaleBanner
            }
            current.copy(
                cameraPermissionStatus = status,
                showCameraRationaleBanner = updatedBanner
            )
        }
    }

    /**
     * Called when the user explicitly taps the Start/Stop button on the Home Dashboard.
     * Camera permission is only requested when starting while permission is not yet granted.
     */
    fun onStartStopClicked(requestCameraPermission: () -> Unit) {
        val current = _uiState.value
        if (current.airMouseStatus == AirMouseStatus.PREVIEW_ACTIVE) {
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
                    airMouseStatus = AirMouseStatus.PREVIEW_ACTIVE,
                    trackingStatusLabel = trackingEngine.statusSummary(isAirMouseArmed = true),
                    showCameraRationaleBanner = false
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    cameraPermissionStatus = CameraPermissionStatus.DENIED_AFTER_PROMPT,
                    airMouseStatus = AirMouseStatus.STANDBY,
                    trackingStatusLabel = trackingEngine.statusSummary(isAirMouseArmed = false),
                    showCameraRationaleBanner = true
                )
            }
        }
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

    private fun activatePreview() {
        _uiState.update { current ->
            current.copy(
                airMouseStatus = AirMouseStatus.PREVIEW_ACTIVE,
                trackingStatusLabel = trackingEngine.statusSummary(isAirMouseArmed = true),
                showCameraRationaleBanner = false
            )
        }
    }

    private fun stopAirMouse() {
        _uiState.update { current ->
            current.copy(
                airMouseStatus = AirMouseStatus.STANDBY,
                trackingStatusLabel = trackingEngine.statusSummary(isAirMouseArmed = false)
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
