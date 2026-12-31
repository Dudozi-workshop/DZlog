package com.dudoziworkshop.dzlog.ui.camera.controller

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Log

/** Debug-only observation. The sensor clock is comparable to elapsedRealtimeNanos
 * only on REALTIME devices. Never use callback arrival as exposure time. */
internal class StillTimingCallback(private val realtime: Boolean) :
    CameraCaptureSession.CaptureCallback() {
    override fun onCaptureCompleted(
        session: CameraCaptureSession,
        request: CaptureRequest,
        result: TotalCaptureResult,
    ) {
        if (request[CaptureRequest.CONTROL_CAPTURE_INTENT] !=
            CaptureRequest.CONTROL_CAPTURE_INTENT_STILL_CAPTURE) return
        val startNs = if (realtime) result[CaptureResult.SENSOR_TIMESTAMP] else null
        Log.d(
            "DZlogShutter",
            "frame=${result.frameNumber} sensorNs=$startNs exposureNs=${result[CaptureResult.SENSOR_EXPOSURE_TIME]} " +
                "af=${result[CaptureResult.CONTROL_AF_STATE]} ae=${result[CaptureResult.CONTROL_AE_STATE]}",
        )
    }
}
