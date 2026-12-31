package com.dudoziworkshop.dzlog.ui.camera.controller

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.view.Surface
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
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
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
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
        // Query only at bind time. Some devices do not expose a ZSL switch.
        val characteristics = runCatching {
            val info = selector.filter(cameraProvider.availableCameraInfos).first()
            val id = Camera2CameraInfo.from(info).cameraId
            context.getSystemService(CameraManager::class.java)?.getCameraCharacteristics(id)
        }.getOrNull()
        val disableDeviceZsl = Build.VERSION.SDK_INT >= 26 && runCatching {
            characteristics?.availableCaptureRequestKeys?.contains(CaptureRequest.CONTROL_ENABLE_ZSL) == true
        }.getOrDefault(false)
        val realtime = characteristics?.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE) ==
            CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME

        val bound = try {
            val preview = Preview.Builder()
                .setTargetRotation(rotation)
                .setTargetAspectRatio(AspectRatio.RATIO_4_3)
                .build().apply { surfaceProvider = previewView.surfaceProvider }
            val capture = buildStillCapture(photoQualityMode, rotation, disableDeviceZsl, realtime)
            cameraProvider.unbindAll()
            capture to cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
        } catch (error: Exception) {
            android.util.Log.e("DZlogCamera", "Unable to bind camera", error)
            null
        }
        onBound(bound?.first, bound?.second)
    }, ContextCompat.getMainExecutor(context))
}

/**
 * Use the running preview's AF/AE instead of adding a quality-mode 3A wait on
 * release. Never pull a cached CameraX frame from the preceding labelled subject.
 * Do not change manual focus, exposure lock, flash or the selected resolution.
 */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
internal fun buildStillCapture(
    quality: PhotoQualityMode,
    rotation: Int,
    disableDeviceZsl: Boolean,
    realtime: Boolean,
): ImageCapture {
    val builder = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .setJpegQuality(quality.sourceJpegQuality)
        .setTargetRotation(rotation)
        .setTargetAspectRatio(AspectRatio.RATIO_4_3)
    val interop = Camera2Interop.Extender(builder)
    if (Build.VERSION.SDK_INT >= 26 && disableDeviceZsl) {
        interop.setCaptureRequestOption(CaptureRequest.CONTROL_ENABLE_ZSL, false)
    }
    if (com.dudoziworkshop.dzlog.BuildConfig.DEBUG) {
        interop.setSessionCaptureCallback(StillTimingCallback(realtime))
    }
    return builder.build()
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
