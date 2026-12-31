package com.dudoziworkshop.dzlog.data.repository

import android.content.Context
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import com.dudoziworkshop.dzlog.feature.capture.policy.CaptureReservation
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * CameraX -> persistent JPEG staging boundary.
 *
 * Keep this object application-scoped: staging continues when the camera Composable
 * leaves composition. Never release the next-shot gate until onStagedReady fires.
 * A crash leaves the incoming JPEG in filesDir for manual recovery inspection.
 */
internal class CaptureStagedCameraGateway(
    context: Context,
    private val pendingStore: CapturePendingStore,
    private val applicationScope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val incomingDir = File(appContext.filesDir, "capture-pending-v2").also {
        check(it.isDirectory || it.mkdirs()) { "Cannot create capture staging directory" }
    }

    internal data class Callbacks(
        val onCaptureStarted: () -> Unit = {},
        val onImageCaptured: () -> Unit = {},
        val onStagedReady: (CapturePendingStore.PendingCapture) -> Unit,
        val onFailure: (Throwable) -> Unit,
    )

    fun capture(
        requestedAt: Long,
        imageCapture: ImageCapture,
        reservation: CaptureReservation,
        snapshot: CaptureJobSnapshot,
        callbacks: Callbacks,
    ) {
        val source = File(incomingDir, "${reservation.id}.camera.jpg.part")
        // Avoid file creation, directory scans, JSON and fsync on the shutter thread.
        // CameraX owns the UUID path. A JPEG alone can never enter the save queue.
        val journal = applicationScope.async(Dispatchers.IO) {
            pendingStore.persistShutter(reservation, snapshot)
        }
        fun fail(error: Throwable) {
            applicationScope.launch(Dispatchers.Main) {
                journal.join()
                callbacks.onFailure(error)
            }
        }

        try {
            val metadata = ImageCapture.Metadata().apply {
                isReversedHorizontal = false
                isReversedVertical = false
            }
            val options = ImageCapture.OutputFileOptions.Builder(source)
                .setMetadata(metadata)
                .build()
            val submittedAt = android.os.SystemClock.elapsedRealtimeNanos()
            imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(appContext),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onCaptureStarted() {
                        val startedAt = android.os.SystemClock.elapsedRealtimeNanos()
                        if (com.dudoziworkshop.dzlog.BuildConfig.DEBUG) {
                            // Callback delivery includes main-thread scheduling. It is not a sensor timestamp.
                            Log.d("DZlogShutter", "requestedNs=$requestedAt submitUs=${(submittedAt - requestedAt) / 1000} " +
                                "callbackUs=${(startedAt - requestedAt) / 1000} " +
                                "mode=${imageCapture.captureMode} flash=${imageCapture.flashMode}")
                        }
                        runCatching { callbacks.onCaptureStarted() }
                            .onFailure { Log.w(TAG, "Capture-start observer failed", it) }
                    }

                    override fun onImageSaved(
                        outputFileResults: ImageCapture.OutputFileResults,
                    ) {
                        runCatching { callbacks.onImageCaptured() }
                            .onFailure { Log.w(TAG, "JPEG observer failed", it) }
                        applicationScope.launch(Dispatchers.IO) {
                            val staged = runCatching {
                                val durable = journal.await()
                                pendingStore.stageJpeg(durable.reservation.id, source)
                            }
                            // The fast-path consumes CameraX's source via rename.
                            // The copy fallback still leaves an incoming source.
                            if (staged.isSuccess && source.exists() && !source.delete()) {
                                Log.w(TAG, "Incoming JPEG cleanup deferred")
                            }
                            withContext(Dispatchers.Main) {
                                staged
                                    .onSuccess(callbacks.onStagedReady)
                                    .onFailure(callbacks.onFailure)
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        // Keep a partial image for inspection; do not discard the
                        // reserved journal or permit silent counter reuse.
                        fail(exception)
                    }
                }
            )
        } catch (error: Exception) {
            fail(error)
        }
    }

    private companion object {
        const val TAG = "DZlogCaptureStage"
    }
}
