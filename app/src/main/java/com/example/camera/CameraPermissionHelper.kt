package com.example.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.data.CameraPermissionStatus

/**
 * Checks runtime camera authorization without ever activating camera hardware automatically.
 */
object CameraPermissionHelper {

    const val CAMERA_PERMISSION = Manifest.permission.CAMERA

    fun getCurrentStatus(context: Context): CameraPermissionStatus {
        val granted = ContextCompat.checkSelfPermission(
            context,
            CAMERA_PERMISSION
        ) == PackageManager.PERMISSION_GRANTED
        return if (granted) {
            CameraPermissionStatus.GRANTED
        } else {
            CameraPermissionStatus.NOT_GRANTED
        }
    }
}

/**
 * Contract for future CameraX frame analysis in V0.2+.
 * In V0.1, no camera session is opened, no frames are captured, and no background service runs.
 */
interface CameraSessionContract {
    val isHardwareCaptureActive: Boolean
    fun describeSessionState(): String
}

class V01CameraSessionStub : CameraSessionContract {
    override val isHardwareCaptureActive: Boolean = false

    override fun describeSessionState(): String =
        "Camera pipeline offline (V0.1 placeholder — frames are never captured or uploaded)"
}
