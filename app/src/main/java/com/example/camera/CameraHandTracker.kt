package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.CameraTrackingState
import com.example.data.HandTrackingFrame
import com.example.tracking.HandLandmarkerProcessor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared CameraX + MediaPipe HandLandmarker controller.
 * - When [previewView] is non-null: binds Preview + ImageAnalysis (in-app diagnostic mode).
 * - When [previewView] is null: binds ImageAnalysis only (headless system-wide tracking service).
 */
class CameraHandTracker(
    context: Context,
    private val onTrackingStateChanged: (CameraTrackingState) -> Unit,
    private val onFrameProcessed: (HandTrackingFrame) -> Unit
) {
    private val appContext = context.applicationContext
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val isStarted = AtomicBoolean(false)
    private val isStopped = AtomicBoolean(false)

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var landmarkerProcessor: HandLandmarkerProcessor? = null

    @Volatile
    private var twoHandModeEnabled: Boolean = false

    fun setTwoHandMode(enabled: Boolean) {
        twoHandModeEnabled = enabled
        if (!isStopped.get()) {
            analysisExecutor.execute {
                landmarkerProcessor?.setTwoHandEnabled(enabled)
            }
        }
    }

    fun start(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView? = null,
        initialTargetRotation: Int? = null
    ) {
        if (isStopped.get() || !isStarted.compareAndSet(false, true)) return
        onTrackingStateChanged(CameraTrackingState.Initializing)

        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        providerFuture.addListener({
            if (isStopped.get()) return@addListener
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val cameraSelector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                        CameraSelector.DEFAULT_BACK_CAMERA
                    else -> {
                        onTrackingStateChanged(
                            CameraTrackingState.Error("No camera hardware available")
                        )
                        return@addListener
                    }
                }
                val isFrontCamera = cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA

                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(480, 640),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val previewUseCase: Preview? = previewView?.let { pv ->
                    Preview.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .build()
                        .also { it.surfaceProvider = pv.surfaceProvider }
                }

                if (landmarkerProcessor == null) {
                    landmarkerProcessor = HandLandmarkerProcessor(
                        context = appContext,
                        initialTwoHandMode = twoHandModeEnabled
                    )
                }

                val analysisBuilder = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)

                if (initialTargetRotation != null) {
                    analysisBuilder.setTargetRotation(initialTargetRotation)
                }

                val analysis = analysisBuilder.build()
                imageAnalysis = analysis

                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    if (isStopped.get()) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    try {
                        val rawBitmap = imageProxy.toBitmap()
                        val uprightBitmap = transformToUprightMirrored(
                            source = rawBitmap,
                            rotationDegrees = imageProxy.imageInfo.rotationDegrees,
                            mirrorHorizontal = isFrontCamera
                        )
                        if (uprightBitmap !== rawBitmap) {
                            rawBitmap.recycle()
                        }

                        val frame = landmarkerProcessor?.processBitmap(uprightBitmap)
                        uprightBitmap.recycle()

                        if (frame != null && !isStopped.get()) {
                            onFrameProcessed(frame)
                        }
                    } catch (t: Throwable) {
                        if (!isStopped.get()) {
                            onTrackingStateChanged(
                                CameraTrackingState.Error(t.message ?: "Hand analysis error")
                            )
                        }
                    } finally {
                        imageProxy.close()
                    }
                }

                val useCases = mutableListOf<UseCase>(analysis)
                if (previewUseCase != null) {
                    useCases.add(0, previewUseCase)
                }

                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    *useCases.toTypedArray()
                )
                onTrackingStateChanged(CameraTrackingState.Running)
            } catch (t: Throwable) {
                onTrackingStateChanged(
                    CameraTrackingState.Error(t.message ?: "Unable to open camera")
                )
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun updateTargetRotation(rotation: Int) {
        imageAnalysis?.targetRotation = rotation
    }

    fun stop() {
        if (!isStopped.compareAndSet(false, true)) return
        try {
            imageAnalysis?.clearAnalyzer()
            cameraProvider?.unbindAll()
        } catch (_: Throwable) {
            // Ignore cleanup exceptions during teardown
        }
        imageAnalysis = null
        cameraProvider = null

        analysisExecutor.execute {
            try {
                landmarkerProcessor?.close()
            } catch (_: Throwable) {
            } finally {
                landmarkerProcessor = null
            }
        }
        analysisExecutor.shutdown()
        onTrackingStateChanged(CameraTrackingState.Paused)
    }

    private fun transformToUprightMirrored(
        source: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontal: Boolean
    ): Bitmap {
        if (rotationDegrees == 0 && !mirrorHorizontal) return source
        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            if (mirrorHorizontal) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(
            source,
            0,
            0,
            source.width,
            source.height,
            matrix,
            true
        )
    }
}
