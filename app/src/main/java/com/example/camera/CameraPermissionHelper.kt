package com.example.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.CameraPermissionStatus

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

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
