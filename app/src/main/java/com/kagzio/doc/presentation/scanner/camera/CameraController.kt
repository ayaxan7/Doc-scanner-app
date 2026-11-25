package com.kagzio.doc.presentation.scanner.camera

import android.content.Context
import android.hardware.camera2.CaptureRequest
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.MeteringPointFactory
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.util.concurrent.Executor

/**
 * Owns the CameraX objects for one scanner screen: provider binding, torch and
 * flash state, and photo capture. The Compose layer only drives this class, so
 * no CameraX wiring lives in a composable.
 */
@ExperimentalCamera2Interop
class CameraController(private val context: Context) {

    @OptIn(ExperimentalCamera2Interop::class)
    val imageCapture: ImageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(
            ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .setAllowedResolutionMode(ResolutionSelector.PREFER_HIGHER_RESOLUTION_OVER_CAPTURE_RATE)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()
        )
        .setJpegQuality(100)
        .also { builder ->
            Camera2Interop.Extender(builder).apply {
                setCaptureRequestOption(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY,
                )
                setCaptureRequestOption(
                    CaptureRequest.EDGE_MODE,
                    CaptureRequest.EDGE_MODE_HIGH_QUALITY,
                )
                setCaptureRequestOption(
                    CaptureRequest.COLOR_CORRECTION_MODE,
                    CaptureRequest.COLOR_CORRECTION_MODE_HIGH_QUALITY,
                )
                setCaptureRequestOption(
                    CaptureRequest.SHADING_MODE,
                    CaptureRequest.SHADING_MODE_HIGH_QUALITY,
                )
                setCaptureRequestOption(
                    CaptureRequest.HOT_PIXEL_MODE,
                    CaptureRequest.HOT_PIXEL_MODE_HIGH_QUALITY,
                )
            }
        }
        .build()

    private val mainExecutor: Executor get() = ContextCompat.getMainExecutor(context)

    private var camera: Camera? = null
    private var providerFuture: ListenableFuture<ProcessCameraProvider>? = null
    private var disposed = false
    private var torchRequested = false
    private var meteringPointFactory: MeteringPointFactory? = null

    fun bindTo(lifecycleOwner: androidx.lifecycle.LifecycleOwner, previewView: PreviewView) {
        meteringPointFactory = previewView.meteringPointFactory
        disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        providerFuture = future
        future.addListener({
            if (disposed) return@addListener
            val provider = future.get()
            val preview = Preview.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        // 16:9 matches tall phone screens so the preview fills the display
                        // without black bars. ImageCapture stays at 4:3 for maximum quality —
                        // the two streams are independent in CameraX.
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                        .build()
                )
                .build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageCapture,
            )
            applyTorch()
        }, mainExecutor)
    }

    fun unbind() {
        meteringPointFactory = null
        disposed = true
        val future = providerFuture
        if (future != null && future.isDone) future.get().unbindAll()
        camera = null
    }

    fun setTorch(enabled: Boolean) {
        torchRequested = enabled
        applyTorch()
    }

    fun setFlashMode(enabled: Boolean) {
        imageCapture.flashMode =
            if (enabled) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
    }

    /**
     * Sets the camera zoom level as a linear ratio from 0f (minimum zoom) to 1f (maximum zoom).
     * CameraX maps this to the camera's actual optical/digital zoom range.
     * No-op if the camera is not yet bound.
     */
    fun setLinearZoom(zoomRatio: Float) {
        camera?.cameraControl?.setLinearZoom(zoomRatio.coerceIn(0f, 1f))
    }

    /**
     * Starts auto-focus and metering at the given pixel coordinates on the preview surface.
     * Uses [PreviewView.meteringPointFactory] when available to correctly account for aspect
     * ratio scaling and rotation. No-op if the camera is not yet bound.
     */
    fun startFocusAndMetering(x: Float, y: Float, previewWidth: Int = 0, previewHeight: Int = 0) {
        camera?.let { cam ->
            val factory = meteringPointFactory ?: if (previewWidth > 0 && previewHeight > 0) {
                SurfaceOrientedMeteringPointFactory(previewWidth.toFloat(), previewHeight.toFloat())
            } else {
                SurfaceOrientedMeteringPointFactory(1f, 1f)
            }
            val point = factory.createPoint(x, y)
            val action = FocusMeteringAction.Builder(point).build()
            cam.cameraControl.startFocusAndMetering(action)
        }
    }

    fun capture(file: File, onResult: (Boolean) -> Unit) {
        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
        imageCapture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    onResult(true)
                }

                override fun onError(exception: ImageCaptureException) {
                    onResult(false)
                }
            },
        )
    }

    private fun applyTorch() {
        camera?.cameraControl?.enableTorch(torchRequested)
    }
}
