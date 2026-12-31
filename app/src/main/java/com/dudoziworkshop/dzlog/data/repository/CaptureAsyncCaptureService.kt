package com.dudoziworkshop.dzlog.data.repository

import android.content.Context
import androidx.camera.core.ImageCapture
import com.dudoziworkshop.dzlog.data.project.CaptureRecordRoomStore
import com.dudoziworkshop.dzlog.domain.model.LogEntry
import com.dudoziworkshop.dzlog.feature.capture.policy.CaptureReservation
import com.dudoziworkshop.dzlog.feature.capture.policy.CapturePendingProjection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Data-layer bridge between CameraX staging and the serial save worker.
 *
 * The host must own [applicationScope] for the entire application lifetime.
 * CameraScreen uses this service in all preview modes. Durable receipts are
 * reconciled with the bound template and Undo before journal acknowledgement.
 */
internal class CaptureAsyncCaptureService(
    context: Context,
    repository: DzlogRepositoryImpl,
    applicationScope: CoroutineScope,
    commitProgress: suspend (CapturePendingStore.PendingCapture, LogEntry) -> Unit,
) {
    private val appContext = context.applicationContext
    /** Projection survives camera Composable recreation within this process. */
    internal val pendingProjection = CapturePendingProjection()
    val steps = CameraStepMemory(appContext)
    private val stagingIds = mutableSetOf<String>()
    private val stagingLock = Any()
    private val mutableStateVersion = MutableStateFlow(0L)
    /** A durable, conflated wake-up signal: completion cannot be lost on screen re-entry. */
    internal val stateVersion = mutableStateVersion.asStateFlow()
    private fun signalChange() { mutableStateVersion.update { it + 1 } }
    private val store = CapturePendingStore(appContext)
    private val projects = com.dudoziworkshop.dzlog.data.project.CaptureProjectStore(appContext)
    private val recordStore = CaptureRecordRoomStore(appContext)
    private val gateway = CaptureStagedCameraGateway(appContext, store, applicationScope)
    private val mutableEvents =
        MutableSharedFlow<CaptureQueueCoordinator.Event>(extraBufferCapacity = 32)
    val events = mutableEvents.asSharedFlow()
    private val queue = CaptureQueueCoordinator(
        store = store,
        process = { staged -> repository.saveStagedCapture(appContext, staged) },
        commitProgress = commitProgress,
        scope = applicationScope,
        onEvent = { event ->
            mutableEvents.tryEmit(event)
            signalChange()
        },
    )

    internal data class CaptureCallbacks(
        val onCaptureStarted: () -> Unit = {},
        val onImageCaptured: () -> Unit = {},
        val onStaged: () -> Unit,
        val onQueued: (CapturePendingStore.PendingCapture) -> Unit,
        /** The JPEG is safe, but the bounded worker could not accept it yet. */
        val onQueuedLater: (CapturePendingStore.PendingCapture) -> Unit,
        val onFailure: (Throwable) -> Unit,
    )

    fun captureReserved(
        requestedAt: Long,
        imageCapture: ImageCapture,
        reservation: CaptureReservation,
        snapshot: CaptureJobSnapshot,
        callbacks: CaptureCallbacks,
    ) {
        pendingProjection.beginStaging(reservation.id)
        synchronized(stagingLock) { stagingIds += reservation.id }
        fun releaseStaging() {
            synchronized(stagingLock) { stagingIds -= reservation.id }
            pendingProjection.endStaging(reservation.id)
        }
        gateway.capture(
            requestedAt = requestedAt,
            imageCapture = imageCapture,
            reservation = reservation,
            snapshot = snapshot,
            callbacks = CaptureStagedCameraGateway.Callbacks(
                onCaptureStarted = callbacks.onCaptureStarted,
                onImageCaptured = callbacks.onImageCaptured,
                onStagedReady = stagedReady@{ staged ->
                    // Preserve staging ownership until the queue accepts or rejects
                    // this ID; a reconnecting observer must never see an unowned
                    // READY job in the hand-off window.
                    try {
                        callbacks.onStaged()
                    } catch (error: Exception) {
                        releaseStaging()
                        callbacks.onFailure(error)
                        signalChange()
                        return@stagedReady
                    }
                    val queued = queue.submit(staged.reservation.id)
                    releaseStaging()
                    if (queued) callbacks.onQueued(staged)
                    else callbacks.onQueuedLater(staged)
                    signalChange()
                },
                onFailure = { error ->
                    releaseStaging()
                    callbacks.onFailure(error)
                    signalChange()
                },
            ),
        )
    }

    /** Store shutter-bound URI receipts before deleting the recovery journal. */
    suspend fun persistCommittedCapture(receipt: CapturePendingStore.PendingCapture): Boolean {
        val record = CaptureRecordReceiptMapper.fromCompleted(receipt)
        val previous = recordStore.findById(record.captureId)
        val target = record.projectId ?: if (previous != null) previous.projectId else
            receipt.snapshot.day?.let { projects.ensureDay(it, record.capturedAtMillis, record.templateId) }
        return recordStore.appendCommitted(record.copy(
            projectId = target,
            autoCounter = if (previous == null) receipt.reservation.counter else previous.autoCounter,
        ))
    }

    fun acknowledgeTemplateApplied(id: String) = store.acknowledgeTemplateApplied(id)

    fun outstandingCount(): Int = queue.outstandingCount()

    /** Active CameraX staging and queue IDs; persisted but orphaned work is excluded. */
    internal fun activeIds(): Set<String> =
        synchronized(stagingLock) { stagingIds.toSet() } + queue.activeIds()

    /**
     * Restart only SHA-verified READY jobs. MediaStore writes begin after a
     * durable READY -> PROCESSING transition, so READY can be resumed without
     * duplicating an already committed capture. Uncertain statuses are not
     * automatically resumed or deleted.
     */
    internal fun resumeVerifiedReadyCaptures(activeTemplateId: String): Int {
        val report = inspectRecovery()
        val active = activeIds()
        if (report.corruptJournals.isNotEmpty() || report.orphanFiles.isNotEmpty() ||
            report.needsReview.any {
                it.status == CapturePendingStore.Status.NEEDS_REVIEW ||
                    it.reservation.id !in active
            }
        ) return 0

        var accepted = 0
        // Recovery must never silently continue another saved template's
        // sequence. Legacy records without template identity stay quarantined
        // until an explicit review flow is available.
        report.ready.filter {
            it.reservation.id !in active && it.snapshot.templateId == activeTemplateId
        }.forEach { record ->
            if (!queue.submit(record.reservation.id)) return@forEach
            accepted++
        }
        if (accepted > 0) signalChange()
        return accepted
    }

    fun inspectRecovery(): CapturePendingStore.RecoveryInventory {
        val report = store.inspectRecovery()
        if (report.orphanFiles.isEmpty()) return report
        // A concurrent camera write can finish before the journal. Hide only the
        // exact incoming file while it has a live owner. A crash clears all owners.
        val owned = synchronized(stagingLock) { stagingIds.map { "$it.camera.jpg.part" }.toSet() }
        return report.copy(orphanFiles = report.orphanFiles.filterNot(owned::contains))
    }
}
