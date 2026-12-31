package com.dudoziworkshop.dzlog.ui.camera.controller

import android.hardware.camera2.CaptureRequest
import android.view.Surface
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.ImageCapture
import com.dudoziworkshop.dzlog.domain.model.PhotoQualityMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class StillCaptureTest {
    @Test fun eachModeRequestsANewStillWithItsOriginalJpegAndSizePolicy() {
        for (mode in PhotoQualityMode.entries) {
            val capture = buildStillCapture(mode, Surface.ROTATION_90, true, true)
            assertEquals(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY, capture.captureMode)
            assertEquals(Surface.ROTATION_90, capture.targetRotation)
            assertEquals(if (mode == PhotoQualityMode.QUALITY) 100 else 95, capture.jpegQuality)
            assertEquals(listOf(88, 94, 99)[mode.v], mode.jpegQuality)
            assertEquals(if (mode == PhotoQualityMode.SPEED) 1800 else null, mode.maxLongEdgePx)
            val options = CaptureRequestOptions.Builder.from(capture.currentConfig).build()
            assertEquals(false, options.getCaptureRequestOption(CaptureRequest.CONTROL_ENABLE_ZSL))
            assertNull(options.getCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE))
            assertNull(options.getCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK))
            assertNull(options.getCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME))
        }
    }

    @Test fun noHardwareZslKeyStillUsesFreshCameraXCapture() {
        val capture = buildStillCapture(PhotoQualityMode.QUALITY, Surface.ROTATION_0, false, false)
        val options = CaptureRequestOptions.Builder.from(capture.currentConfig).build()
        assertNull(options.getCaptureRequestOption(CaptureRequest.CONTROL_ENABLE_ZSL))
        assertEquals(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY, capture.captureMode)
        assertEquals(100, capture.jpegQuality)
    }
}
