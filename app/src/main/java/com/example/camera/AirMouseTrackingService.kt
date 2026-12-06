package com.example.camera

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.MainActivity
import com.example.R
import com.example.data.AirMouseRuntimeBridge
import com.example.data.CameraPermissionStatus
import com.example.data.CameraTrackingState
import com.example.data.ContextAwareGestureConfig
import com.example.data.CursorConfig
import com.example.data.DataStoreTmsoSettingsRepository
import com.example.data.HandTrackingFrame
import com.example.data.LocaleHelper
import com.example.data.SmartLikeTrigger
import com.example.data.SystemCursorState
import com.example.data.SystemTrackingState
import com.example.gestures.ContextAwareGestureEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground camera service (foregroundServiceType="camera") that runs headless on-device
 * hand tracking while the user interacts with other Android apps.
 */
class AirMouseTrackingService : Service(), LifecycleOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gestureEngine = ContextAwareGestureEngine()

    @Volatile
    private var currentCursorConfig = CursorConfig()

    @Volatile
    private var currentGestureConfig = ContextAwareGestureConfig()

    private var cameraHandTracker: CameraHandTracker? = null
    private var displayManager: DisplayManager? = null
    private var isForegroundStarted = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                val rotation = currentDisplayRotation()
                if (rotation != null) {
                    cameraHandTracker?.updateTargetRotation(rotation)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        createNotificationChannel()

        displayManager = getSystemService(DISPLAY_SERVICE) as? DisplayManager
        displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))

        val settingsRepo = DataStoreTmsoSettingsRepository(applicationContext)
        serviceScope.launch {
            settingsRepo.userPreferences.collect { prefs ->
                currentCursorConfig = prefs.cursorConfig
                currentGestureConfig = prefs.gestureConfig
                val needsTwoHands = prefs.gestureConfig.likeConfig.enabled &&
                    prefs.gestureConfig.likeConfig.trigger == SmartLikeTrigger.TWO_HAND_HEART
                cameraHandTracker?.setTwoHandMode(needsTwoHands)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TRACKING -> {
                stopTrackingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START_TRACKING, null -> {
                startTrackingSession()
                return START_NOT_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cleanupTrackingResources()
        displayManager?.unregisterDisplayListener(displayListener)
        displayManager = null
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    private fun startTrackingSession() {
        if (CameraPermissionHelper.getCurrentStatus(this) != CameraPermissionStatus.GRANTED) {
            AirMouseRuntimeBridge.setTrackingState(
                SystemTrackingState.Error("Camera permission is required")
            )
            stopSelf()
            return
        }

        AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Starting)

        try {
            if (!isForegroundStarted) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    buildPersistentNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                )
                isForegroundStarted = true
            }
        } catch (t: Throwable) {
            AirMouseRuntimeBridge.setTrackingState(
                SystemTrackingState.Error(t.message ?: "Unable to start foreground service")
            )
            stopSelf()
            return
        }

        if (cameraHandTracker != null) {
            return
        }

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        gestureEngine.resetAll()

        val tracker = CameraHandTracker(
            context = applicationContext,
            onTrackingStateChanged = { state ->
                when (state) {
                    is CameraTrackingState.Initializing -> {
                        AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Starting)
                    }
                    is CameraTrackingState.Running -> {
                        AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Active)
                    }
                    is CameraTrackingState.Error -> {
                        AirMouseRuntimeBridge.setTrackingState(
                            SystemTrackingState.Error(state.reason)
                        )
                        stopTrackingAndSelf()
                    }
                    is CameraTrackingState.Paused -> {
                        if (AirMouseRuntimeBridge.systemTrackingState.value !is SystemTrackingState.Error) {
                            AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Stopped)
                        }
                    }
                }
            },
            onFrameProcessed = { frame ->
                processTrackedFrame(frame)
            }
        )
        cameraHandTracker = tracker
        val needsTwoHands = currentGestureConfig.likeConfig.enabled &&
            currentGestureConfig.likeConfig.trigger == SmartLikeTrigger.TWO_HAND_HEART
        tracker.setTwoHandMode(needsTwoHands)
        tracker.start(
            lifecycleOwner = this,
            previewView = null,
            initialTargetRotation = currentDisplayRotation()
        )
    }

    private fun processTrackedFrame(frame: HandTrackingFrame) {
        val cursorCfg = currentCursorConfig
        val gestureCfg = currentGestureConfig
        val activePkg = AirMouseRuntimeBridge.activePackageName.value
        val nowMs = SystemClock.uptimeMillis()

        val result = gestureEngine.processFrame(
            frame = frame,
            timestampMs = nowMs,
            cursorConfig = cursorCfg,
            gestureConfig = gestureCfg,
            activePackageName = activePkg,
            alreadyMirrored = true
        )

        AirMouseRuntimeBridge.updateCursorState(
            SystemCursorState(
                visible = true,
                normalizedX = result.cursorPosition.x,
                normalizedY = result.cursorPosition.y,
                handDetected = result.handDetected,
                isPinching = result.isPinching,
                isDragging = result.isDragging,
                gestureMode = result.gestureMode,
                gestureState = result.gestureState,
                cursorDiameterDp = cursorCfg.diameterDp
            )
        )

        result.tapPoint?.let { AirMouseRuntimeBridge.emitTap(it) }
        result.dragEvent?.let { AirMouseRuntimeBridge.emitDrag(it) }
        result.scrollEvent?.let { AirMouseRuntimeBridge.emitScroll(it) }
        result.likeRequest?.let { AirMouseRuntimeBridge.emitLike(it) }
        result.systemGestureEvent?.let { AirMouseRuntimeBridge.emitSystemGesture(it) }
    }

    private fun stopTrackingAndSelf() {
        cleanupTrackingResources()
        if (isForegroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
        stopSelf()
    }

    private fun cleanupTrackingResources() {
        cameraHandTracker?.stop()
        cameraHandTracker = null
        gestureEngine.resetAll()
        if (AirMouseRuntimeBridge.systemTrackingState.value !is SystemTrackingState.Error) {
            AirMouseRuntimeBridge.setTrackingState(SystemTrackingState.Stopped)
        } else {
            AirMouseRuntimeBridge.updateCursorState(SystemCursorState(visible = false))
        }
    }

    private fun currentDisplayRotation(): Int? {
        @Suppress("DEPRECATION")
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val localized = localizedServiceContext()
            val channel = NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localized.getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildPersistentNotification(): Notification {
        val localized = localizedServiceContext()

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AirMouseTrackingService::class.java).apply {
            action = ACTION_STOP_TRACKING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            REQ_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(localized.getString(R.string.notification_tracking_title))
            .setContentText(localized.getString(R.string.notification_tracking_body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(
                0,
                localized.getString(R.string.notification_action_stop),
                stopPendingIntent
            )
            .build()
    }

    private fun localizedServiceContext(): Context {
        val lang = LocaleHelper.getCachedOrDefaultLanguage(this)
        return LocaleHelper.applyLanguageContext(this, lang)
    }

    companion object {
        const val ACTION_START_TRACKING = "com.example.tmso.action.START_TRACKING"
        const val ACTION_STOP_TRACKING = "com.example.tmso.action.STOP_TRACKING"

        private const val CHANNEL_ID = "tmso_air_mouse_tracking"
        private const val NOTIFICATION_ID = 3001
        private const val REQ_OPEN_APP = 100
        private const val REQ_STOP_SERVICE = 101

        fun start(context: Context) {
            val intent = Intent(context, AirMouseTrackingService::class.java).apply {
                action = ACTION_START_TRACKING
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, AirMouseTrackingService::class.java).apply {
                action = ACTION_STOP_TRACKING
            }
            context.startService(intent)
        }
    }
}
