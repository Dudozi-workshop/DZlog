package com.dudoziworkshop.dzlog.ui.camera.controller

import android.content.Context
import android.view.Surface
import androidx.lifecycle.Lifecycle
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.MeteringPoint
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.dudoziworkshop.dzlog.domain.model.PhotoQualityMode
import java.util.concurrent.TimeUnit

/**
 * CameraXController
 * - UI에서 직접 다루기 번거로운 CameraX 바인딩/포커스 유틸을 한 파일로 모음
 * - 리팩터링 중 동작 불변을 위해 기존 구현을 기계적으로 이동함
 */
@androidx.annotation.OptIn(androidx.camera.core.ExperimentalZeroShutterLag::class)
internal fun bindCamera(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    photoQualityMode: PhotoQualityMode,
    onBound: (imageCapture: ImageCapture?, camera: Camera?) -> Unit
) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    cameraProviderFuture.addListener({
        // A camera provider future can complete after navigation or resize has
        // detached this preview. Never bind that stale view or read its display.
        if (!previewView.isAttachedToWindow ||
            lifecycleOwner.lifecycle.currentState == Lifecycle.State.DESTROYED
        ) return@addListener

        val cameraProvider = cameraProviderFuture.get()
        val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

        val selector = CameraSelector.DEFAULT_BACK_CAMERA
        val normal = photoQualityMode.toCaptureMode()
        val zsl = normal == ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY && runCatching {
            selector.filter(cameraProvider.availableCameraInfos).firstOrNull()?.isZslSupported == true
        }.getOrDefault(false)

        fun bind(mode: Int): Pair<ImageCapture, Camera> {
            val preview = Preview.Builder()
                .setTargetRotation(rotation)
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build().apply { surfaceProvider = previewView.surfaceProvider }
            val capture = ImageCapture.Builder()
                .setCaptureMode(mode)
                .setTargetRotation(rotation)
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build()
            cameraProvider.unbindAll()
            return capture to cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
        }

        // CameraX suspends ZSL for flash AUTO/ON and resumes it on OFF. Retry only
        // binding, never a shutter request (which could have exposed a photo).
        val bound = try {
            if (zsl) {
                try {
                    bind(ImageCapture.CAPTURE_MODE_ZERO_SHUTTER_LAG)
                } catch (unsupported: Exception) {
                    android.util.Log.w("DZlogCamera", "Falling back to standard capture", unsupported)
                    bind(normal)
                }
            } else bind(normal)
        } catch (error: Exception) {
            android.util.Log.e("DZlogCamera", "Unable to bind camera", error)
            null
        }
        onBound(bound?.first, bound?.second)
    }, ContextCompat.getMainExecutor(context))
}

internal fun startTapToFocus(
    context: Context,
    camera: Camera,
    previewView: PreviewView,
    xPx: Float,
    yPx: Float,
    locked: Boolean = false,
    onResult: (Boolean) -> Unit
) {
    val factory = previewView.meteringPointFactory
    val point: MeteringPoint = factory.createPoint(xPx, yPx)

    // While AE is locked, move only the AF point. Keep the exposure metering
    // region and held exposure unchanged when the user taps a new subject.
    val flags = if (locked) FocusMeteringAction.FLAG_AF
        else FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
    val builder = FocusMeteringAction.Builder(point, flags)
    if (locked) builder.disableAutoCancel()
    else builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
    val action = builder.build()

    val future = camera.cameraControl.startFocusAndMetering(action)
    future.addListener(
        {
            try {
                val result = future.get()
                onResult(result.isFocusSuccessful)
            } catch (_: Exception) {
                onResult(false)
            }
        },
        ContextCompat.getMainExecutor(context)
    )
}
