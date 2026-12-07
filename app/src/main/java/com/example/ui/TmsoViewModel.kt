package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cursor.AdaptiveCursorFilter
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseRuntimeBridge
import com.example.data.AirMouseStatus
import com.example.data.AirScrollConfig
import com.example.data.AppContextCategory
import com.example.data.AppGestureRule
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.ContextAwareGestureConfig
import com.example.data.CursorStyle
import com.example.data.GestureAction
import com.example.data.GestureTestTelemetry
import com.example.data.HandTrackingFrame
import com.example.data.NormalizedPoint
import com.example.data.SmartLikeConfig
import com.example.data.SmartPinchConfig
import com.example.data.SystemGesturesConfig
import com.example.data.SystemTrackingState
import com.example.data.TmsoSettingsRepository
import com.example.data.TmsoUiState
import com.example.gestures.ContextAwareGestureEngine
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
            plannedGestures = GestureCatalog.getMappings()
        )
    )
    val uiState: StateFlow<TmsoUiState> = _uiState.asStateFlow()

    private val testBenchEngine = ContextAwareGestureEngine()
    private val diagnosticCursorFilter = AdaptiveCursorFilter()

    init {
        viewModelScope.launch {
            settingsRepository.userPreferences.collect { prefs ->
                _uiState.update { current ->
                    val cleanSaved = prefs.gestureConfig.sanitized()
                    val nextDraft = if (current.hasUnsavedGestureChanges) {
                        current.draftGestureConfig
                    } else {
                        cleanSaved
                    }
                    current.copy(
                        cursorConfig = prefs.cursorConfig,
                        language = prefs.language,
                        themeMode = prefs.themeMode,
                        showLandmarkOverlay = prefs.showLandmarkOverlay,
                        savedGestureConfig = cleanSaved,
                        draftGestureConfig = nextDraft,
                        hasUnsavedGestureChanges = nextDraft != cleanSaved
                    )
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.systemTrackingState.collect { trackingState ->
                _uiState.update { current ->
                    current.copy(systemTrackingState = trackingState)
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.gestureMode.collect { mode ->
                _uiState.update { current ->
                    current.copy(activeGestureMode = mode)
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.activePackageName.collect { pkg ->
                _uiState.update { current ->
                    current.copy(activeForegroundPackage = pkg)
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.latestGestureFeedback.collect { feedback ->
                _uiState.update { current ->
                    current.copy(latestGestureFeedback = feedback)
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.accessibilityConnected.collect { connected ->
                _uiState.update { current ->
                    current.copy(
                        isAccessibilityConnected = connected,
                        accessibilityStatus = if (connected) {
                            AccessibilityStatus.ENABLED
                        } else {
                            current.accessibilityStatus
                        },
                        showAccessibilityPromptBanner = if (connected) {
                            false
                        } else {
                            current.showAccessibilityPromptBanner
                        }
                    )
                }
            }
        }

        viewModelScope.launch {
            AirMouseRuntimeBridge.cursorState.collect { cursorState ->
                _uiState.update { current ->
                    val shouldUpdatePosition = current.systemTrackingState is SystemTrackingState.Active
                    current.copy(
                        systemCursorState = cursorState,
                        cursorPosition = if (shouldUpdatePosition) {
                            NormalizedPoint(cursorState.normalizedX, cursorState.normalizedY)
                        } else {
                            current.cursorPosition
                        }
                    )
                }
            }
        }
    }

    fun syncSystemPermissions(
        cameraStatus: CameraPermissionStatus,
        accessibilityStatus: AccessibilityStatus,
        stopSystemServiceIfRevoked: () -> Unit = {}
    ) {
        val wasSystemActive = _uiState.value.systemTrackingState is SystemTrackingState.Active ||
            _uiState.value.systemTrackingState is SystemTrackingState.Starting

        if (wasSystemActive && cameraStatus != CameraPermissionStatus.GRANTED) {
            stopSystemServiceIfRevoked()
        }

        _uiState.update { current ->
            val effectiveCamera = if (
                cameraStatus == CameraPermissionStatus.NOT_GRANTED &&
                current.cameraPermissionStatus == CameraPermissionStatus.DENIED_AFTER_PROMPT
            ) {
                CameraPermissionStatus.DENIED_AFTER_PROMPT
            } else {
                cameraStatus
            }
            val effectiveAccessibility = if (current.isAccessibilityConnected) {
                AccessibilityStatus.ENABLED
            } else {
                accessibilityStatus
            }

            current.copy(
                cameraPermissionStatus = effectiveCamera,
                accessibilityStatus = effectiveAccessibility,
                airMouseStatus = if (effectiveCamera != CameraPermissionStatus.GRANTED) {
                    AirMouseStatus.STANDBY
                } else {
                    current.airMouseStatus
                },
                isGestureTestBenchActive = if (effectiveCamera != CameraPermissionStatus.GRANTED) {
                    false
                } else {
                    current.isGestureTestBenchActive
                },
                showCameraRationaleBanner = if (effectiveCamera == CameraPermissionStatus.GRANTED) {
                    false
                } else {
                    current.showCameraRationaleBanner
                },
                showAccessibilityPromptBanner = if (effectiveAccessibility == AccessibilityStatus.ENABLED) {
                    false
                } else {
                    current.showAccessibilityPromptBanner
                }
            )
        }
    }

    fun syncCameraPermissionStatus(status: CameraPermissionStatus) {
        syncSystemPermissions(
            cameraStatus = status,
            accessibilityStatus = _uiState.value.accessibilityStatus
        )
    }

    /**
     * Primary System-Wide Start/Stop action.
     * Ensures explicit camera permission and opt-in AccessibilityService before starting foreground tracking.
     */
    fun onSystemStartStopClicked(
        requestCameraPermission: () -> Unit,
        onAccessibilityMissing: () -> Unit,
        startSystemTrackingService: () -> Unit,
        stopSystemTrackingService: () -> Unit
    ) {
        val current = _uiState.value
        val isSystemRunning = current.systemTrackingState is SystemTrackingState.Active ||
            current.systemTrackingState is SystemTrackingState.Starting

        if (isSystemRunning) {
            stopSystemTrackingService()
            return
        }

        if (current.cameraPermissionStatus != CameraPermissionStatus.GRANTED) {
            requestCameraPermission()
            return
        }

        if (current.accessibilityStatus != AccessibilityStatus.ENABLED) {
            _uiState.update { it.copy(showAccessibilityPromptBanner = true) }
            onAccessibilityMissing()
            return
        }

        // Stop in-app cameras first so there is never more than one active CameraX instance
        if (current.airMouseStatus == AirMouseStatus.ACTIVE_PREVIEW) {
            stopDiagnosticPreview()
        }
        if (current.isGestureTestBenchActive) {
            stopGestureTestBench()
        }

        _uiState.update { it.copy(showAccessibilityPromptBanner = false) }
        startSystemTrackingService()
    }

    /**
     * Diagnostic in-app preview toggle. Stops system-wide foreground tracking and test bench if running
     * to guarantee single-camera exclusivity.
     */
    fun onStartStopClicked(
        stopSystemTrackingService: () -> Unit = {},
        requestCameraPermission: () -> Unit
    ) {
        val current = _uiState.value
        if (current.airMouseStatus == AirMouseStatus.ACTIVE_PREVIEW) {
            stopDiagnosticPreview()
            return
        }

        if (current.systemTrackingState is SystemTrackingState.Active ||
            current.systemTrackingState is SystemTrackingState.Starting
        ) {
            stopSystemTrackingService()
        }
        if (current.isGestureTestBenchActive) {
            stopGestureTestBench()
        }

        if (current.cameraPermissionStatus == CameraPermissionStatus.GRANTED) {
            activateDiagnosticPreview()
        } else {
            requestCameraPermission()
        }
    }

    /**
     * Gesture Studio "Test Gestures Before Saving" camera toggle.
     */
    fun toggleGestureTestBench(
        stopSystemTrackingService: () -> Unit = {},
        requestCameraPermission: () -> Unit
    ) {
        val current = _uiState.value
        if (current.isGestureTestBenchActive) {
            stopGestureTestBench()
            return
        }

        if (current.systemTrackingState is SystemTrackingState.Active ||
            current.systemTrackingState is SystemTrackingState.Starting
        ) {
            stopSystemTrackingService()
        }
        if (current.airMouseStatus == AirMouseStatus.ACTIVE_PREVIEW) {
            stopDiagnosticPreview()
        }

        if (current.cameraPermissionStatus == CameraPermissionStatus.GRANTED) {
            testBenchEngine.resetAll()
            _uiState.update {
                it.copy(
                    isGestureTestBenchActive = true,
                    gestureTestTelemetry = GestureTestTelemetry()
                )
            }
        } else {
            requestCameraPermission()
        }
    }

    fun stopGestureTestBench() {
        testBenchEngine.resetAll()
        _uiState.update {
            it.copy(
                isGestureTestBenchActive = false,
                gestureTestTelemetry = GestureTestTelemetry()
            )
        }
    }

    fun onGestureTestFrameProcessed(
        frame: HandTrackingFrame,
        timestampMs: Long = System.nanoTime() / 1_000_000L
    ) {
        val current = _uiState.value
        val result = testBenchEngine.processFrame(
            frame = frame,
            timestampMs = timestampMs,
            cursorConfig = current.cursorConfig,
            gestureConfig = current.draftGestureConfig,
            activePackageName = current.activeForegroundPackage,
            alreadyMirrored = true
        )
        _uiState.update { state ->
            state.copy(gestureTestTelemetry = result.telemetry)
        }
    }

    fun onCameraPermissionResult(
        granted: Boolean,
        activateDiagnosticPreviewOnGrant: Boolean = false,
        activateTestBenchOnGrant: Boolean = false
    ) {
        if (granted) {
            _uiState.update { current ->
                val needsAccessibility = current.accessibilityStatus != AccessibilityStatus.ENABLED
                current.copy(
                    cameraPermissionStatus = CameraPermissionStatus.GRANTED,
                    airMouseStatus = if (activateDiagnosticPreviewOnGrant) {
                        AirMouseStatus.ACTIVE_PREVIEW
                    } else {
                        current.airMouseStatus
                    },
                    isGestureTestBenchActive = if (activateTestBenchOnGrant) {
                        true
                    } else {
                        current.isGestureTestBenchActive
                    },
                    showCameraRationaleBanner = false,
                    showAccessibilityPromptBanner = if (
                        !activateDiagnosticPreviewOnGrant &&
                        !activateTestBenchOnGrant &&
                        needsAccessibility
                    ) {
                        true
                    } else {
                        current.showAccessibilityPromptBanner
                    }
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    cameraPermissionStatus = CameraPermissionStatus.DENIED_AFTER_PROMPT,
                    airMouseStatus = AirMouseStatus.STANDBY,
                    isGestureTestBenchActive = false,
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

    fun onHandFrameProcessed(
        frame: HandTrackingFrame,
        timestampMs: Long = System.nanoTime() / 1_000_000L
    ) {
        _uiState.update { current ->
            val updatedCursor = if (frame.handDetected && frame.indexFingertip != null) {
                diagnosticCursorFilter.update(
                    fingertip = frame.indexFingertip,
                    timestampMs = timestampMs,
                    config = current.cursorConfig,
                    alreadyMirrored = true
                )
            } else {
                diagnosticCursorFilter.onTrackingLost(timestampMs)
            }
            current.copy(
                handFrame = frame,
                cursorPosition = updatedCursor
            )
        }
    }

    // Gesture Studio Draft Configuration Mutators
    fun updateDraftPinchConfig(transform: (SmartPinchConfig) -> SmartPinchConfig) {
        updateDraftConfig { draft ->
            draft.copy(pinchConfig = transform(draft.pinchConfig).sanitized())
        }
    }

    fun updateDraftScrollConfig(transform: (AirScrollConfig) -> AirScrollConfig) {
        updateDraftConfig { draft ->
            draft.copy(scrollConfig = transform(draft.scrollConfig).sanitized())
        }
    }

    fun updateDraftLikeConfig(transform: (SmartLikeConfig) -> SmartLikeConfig) {
        updateDraftConfig { draft ->
            draft.copy(likeConfig = transform(draft.likeConfig).sanitized())
        }
    }

    fun updateDraftSystemGesturesConfig(transform: (SystemGesturesConfig) -> SystemGesturesConfig) {
        updateDraftConfig { draft ->
            draft.copy(systemGesturesConfig = transform(draft.systemGesturesConfig))
        }
    }

    fun updateDraftOtherAppLikeAction(action: GestureAction) {
        updateDraftConfig { draft ->
            draft.copy(defaultOtherAppLikeAction = action)
        }
    }

    fun updateDraftAppRule(
        ruleId: String,
        transform: (AppGestureRule) -> AppGestureRule
    ) {
        updateDraftConfig { draft ->
            draft.copy(
                appRules = draft.appRules.map { rule ->
                    if (rule.id == ruleId) transform(rule) else rule
                }
            )
        }
    }

    fun addOrUpdateCustomAppRule(
        packageName: String,
        label: String,
        action: GestureAction
    ) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty()) return
        val cleanLabel = label.trim().ifEmpty { cleanPkg.substringAfterLast('.') }
        updateDraftConfig { draft ->
            val existing = draft.appRules.firstOrNull {
                it.packageName.equals(cleanPkg, ignoreCase = true)
            }
            val updatedRules = if (existing != null) {
                draft.appRules.map {
                    if (it.id == existing.id) it.copy(label = cleanLabel, smartLikeAction = action) else it
                }
            } else {
                draft.appRules + AppGestureRule(
                    id = "custom_${cleanPkg.lowercase()}",
                    packageName = cleanPkg,
                    category = AppContextCategory.fromPackageName(cleanPkg),
                    label = cleanLabel,
                    smartLikeAction = action,
                    airScrollEnabled = true
                )
            }
            draft.copy(appRules = updatedRules)
        }
    }

    fun saveDraftGestureConfig() {
        val toSave = _uiState.value.draftGestureConfig.sanitized()
        viewModelScope.launch {
            settingsRepository.updateGestureConfig(toSave)
            _uiState.update { current ->
                current.copy(
                    savedGestureConfig = toSave,
                    draftGestureConfig = toSave,
                    hasUnsavedGestureChanges = false
                )
            }
        }
    }

    fun revertDraftGestureConfig() {
        _uiState.update { current ->
            current.copy(
                draftGestureConfig = current.savedGestureConfig,
                hasUnsavedGestureChanges = false
            )
        }
    }

    fun resetGestureDefaultsToDraft() {
        val defaults = ContextAwareGestureConfig()
        _uiState.update { current ->
            current.copy(
                draftGestureConfig = defaults,
                hasUnsavedGestureChanges = defaults != current.savedGestureConfig
            )
        }
    }

    private fun updateDraftConfig(transform: (ContextAwareGestureConfig) -> ContextAwareGestureConfig) {
        _uiState.update { current ->
            val nextDraft = transform(current.draftGestureConfig).sanitized()
            current.copy(
                draftGestureConfig = nextDraft,
                hasUnsavedGestureChanges = nextDraft != current.savedGestureConfig
            )
        }
    }

    fun resetCursorToCenter() {
        diagnosticCursorFilter.resetToCenter()
        _uiState.update { it.copy(cursorPosition = NormalizedPoint(0.5f, 0.5f)) }
    }

    fun dismissCameraRationaleBanner() {
        _uiState.update { it.copy(showCameraRationaleBanner = false) }
    }

    fun dismissAccessibilityPromptBanner() {
        _uiState.update { it.copy(showAccessibilityPromptBanner = false) }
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

    fun updateCursorStyle(style: CursorStyle) {
        viewModelScope.launch {
            settingsRepository.updateCursorStyle(style)
        }
    }

    fun updateCustomCursorUri(uri: String?) {
        viewModelScope.launch {
            settingsRepository.updateCustomCursorUri(uri)
        }
    }

    fun updateVisualEffectEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateVisualEffectEnabled(enabled)
        }
    }

    fun updateFavoriteAppPackage(packageName: String?) {
        viewModelScope.launch {
            settingsRepository.updateFavoriteAppPackage(packageName)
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

    private fun activateDiagnosticPreview() {
        _uiState.update { current ->
            current.copy(
                airMouseStatus = AirMouseStatus.ACTIVE_PREVIEW,
                showCameraRationaleBanner = false
            )
        }
    }

    private fun stopDiagnosticPreview() {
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
