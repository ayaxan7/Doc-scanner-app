package com.chirag.scanapp.presentation.scanner.camera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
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
class CameraController(private val context: Context) {

    val imageCapture: ImageCapture = ImageCapture.Builder().build()

    private val mainExecutor: Executor get() = ContextCompat.getMainExecutor(context)

    private var camera: Camera? = null
    private var providerFuture: ListenableFuture<ProcessCameraProvider>? = null
    private var disposed = false
    private var torchRequested = false

    fun bindTo(lifecycleOwner: androidx.lifecycle.LifecycleOwner, previewView: PreviewView) {
        disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        providerFuture = future
        future.addListener({
            if (disposed) return@addListener
            val provider = future.get()
            val preview = Preview.Builder().build().also {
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
