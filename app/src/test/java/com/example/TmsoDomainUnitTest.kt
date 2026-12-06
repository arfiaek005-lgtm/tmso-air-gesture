package com.example

import com.example.accessibility.AccessibilityStatusHelper
import com.example.camera.V01CameraSessionStub
import com.example.cursor.CursorConfigController
import com.example.data.AccessibilityStatus
import com.example.data.AirMouseStatus
import com.example.data.CameraPermissionStatus
import com.example.data.CursorConfig
import com.example.data.GestureAvailability
import com.example.data.InMemoryTmsoSettingsRepository
import com.example.gestures.GestureCatalog
import com.example.ui.TmsoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TmsoDomainUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `cursor config controller clamps diameter and sensitivity`() {
        val sanitized = CursorConfigController.sanitize(
            diameterDp = 120,
            sensitivity = 9.4f
        )
        assertEquals(CursorConfig.MAX_CURSOR_DIAMETER_DP, sanitized.diameterDp)
        assertEquals(CursorConfig.MAX_SENSITIVITY, sanitized.sensitivityMultiplier, 0.001f)

        val low = CursorConfigController.sanitize(
            diameterDp = 2,
            sensitivity = 0.1f
        )
        assertEquals(CursorConfig.MIN_CURSOR_DIAMETER_DP, low.diameterDp)
        assertEquals(CursorConfig.MIN_SENSITIVITY, low.sensitivityMultiplier, 0.001f)
    }

    @Test
    fun `gesture catalog marks all V01 mappings as unavailable or coming soon`() {
        val mappings = GestureCatalog.getPlannedMappings()
        assertTrue(mappings.isNotEmpty())
        assertTrue(
            mappings.all {
                it.availability == GestureAvailability.COMING_SOON ||
                    it.availability == GestureAvailability.UNAVAILABLE_IN_V01
            }
        )
    }

    @Test
    fun `camera stub never activates hardware capture in V01`() {
        val stub = V01CameraSessionStub()
        assertFalse(stub.isHardwareCaptureActive)
        assertEquals(AccessibilityStatus.NOT_CONFIGURED_V01, AccessibilityStatusHelper.getStatus())
    }

    @Test
    fun `viewmodel requests camera permission only on start and transitions state cleanly`() = runTest {
        val repo = InMemoryTmsoSettingsRepository()
        val viewModel = TmsoViewModel(settingsRepository = repo)
        advanceUntilIdle()

        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)
        assertEquals(CameraPermissionStatus.NOT_GRANTED, viewModel.uiState.value.cameraPermissionStatus)

        var permissionRequested = false
        viewModel.onStartStopClicked { permissionRequested = true }

        assertTrue(permissionRequested)
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)

        // User declines permission
        viewModel.onCameraPermissionResult(granted = false)
        assertEquals(CameraPermissionStatus.DENIED_AFTER_PROMPT, viewModel.uiState.value.cameraPermissionStatus)
        assertTrue(viewModel.uiState.value.showCameraRationaleBanner)
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)

        // User grants permission
        viewModel.onCameraPermissionResult(granted = true)
        assertEquals(CameraPermissionStatus.GRANTED, viewModel.uiState.value.cameraPermissionStatus)
        assertFalse(viewModel.uiState.value.showCameraRationaleBanner)
        assertEquals(AirMouseStatus.PREVIEW_ACTIVE, viewModel.uiState.value.airMouseStatus)

        // User stops Air Mouse
        viewModel.onStartStopClicked { }
        assertEquals(AirMouseStatus.STANDBY, viewModel.uiState.value.airMouseStatus)

        // Cursor settings update
        viewModel.updateCursorDiameter(48)
        viewModel.updateSensitivity(1.8f)
        advanceUntilIdle()
        assertEquals(48, viewModel.uiState.value.cursorConfig.diameterDp)
        assertEquals(1.8f, viewModel.uiState.value.cursorConfig.sensitivityMultiplier, 0.001f)
    }
}
