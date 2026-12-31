package com.dudoziworkshop.dzlog.feature.capture.policy

import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.table.TablePatch
import com.dudoziworkshop.dzlog.domain.table.applyPatch

/**
 * Session projection for photos whose media commit has not completed.
 *
 * The source template remains unchanged until a save is committed.
 * Preview computation reads this projected template so rotating text and
 * counter cells advance for the NEXT exposure, not at save completion.
 *
 * The caller must persist a reservation before adding it here, and apply a
 * completed patch to the actual template before acknowledging its token.
 */
internal class CapturePendingProjection {
    internal data class Shot(
        val id: String,
        val scope: CaptureReservationScope,
        val counter: Int,
        val templatePatch: TablePatch,
        val followedPhraseBefore: Boolean = false,
        val displayName: String? = null,
        val outputPaths: List<String> = emptyList(),
    )

    private val pending = linkedMapOf<String, Shot>()

    // Hold the template while CameraX and the journal are running, without
    // publishing a new counter or advancing a phrase on a failed exposure.
    private var stagingId: String? = null

    @Synchronized
    fun beginStaging(id: String) {
        check(stagingId == null) { "Camera capture already in progress" }
        stagingId = id
    }

    @Synchronized
    fun endStaging(id: String) {
        if (stagingId == id) stagingId = null
    }

    // Catalog state may arrive one Compose frame after durable persistence.
    // Keep committed progression until that catalog update is observed.
    private var latestCommittedTemplate: TableTemplateState? = null

    private var boundTemplateId: String? = null
    private var boundProjectId: String? = null

    // Follow the selected position across camera recreation and catalog normalization.
    // The template already owns the actual phrase indices and completed counts.
    @Volatile
    var followsPhraseCounter = false
        private set

    @Synchronized
    fun restoreFollow(follow: Boolean) {
        if (pending.isEmpty()) followsPhraseCounter = follow
    }

    @Synchronized
    fun resetPhraseCounter() {
        followsPhraseCounter = false
    }

    /**
     * A session projection must never carry an old template's committed cache
     * into a different quick template. A switch during pending shots is unsafe.
     */
    @Synchronized
    fun bindTemplate(id: String?, projectId: String? = null): Boolean {
        if (boundTemplateId == id && boundProjectId == projectId) return true
        if (stagingId != null || pending.isNotEmpty()) return false
        latestCommittedTemplate = null
        boundTemplateId = id
        boundProjectId = projectId
        followsPhraseCounter = false
        return true
    }

    @Synchronized
    fun committedBase(catalogTemplate: TableTemplateState): TableTemplateState {
        val committed = latestCommittedTemplate ?: return catalogTemplate
        if (committed == catalogTemplate) {
            latestCommittedTemplate = null
            return catalogTemplate
        }
        return committed
    }

    @Synchronized
    fun recordCommittedTemplate(template: TableTemplateState) {
        latestCommittedTemplate = template
    }
    /**
     * A saved table edit may replace the same template while this service survives
     * camera navigation. Outstanding capture patches still own their original base.
     * Reject editing that template until those captures have been reconciled.
     */
    @Synchronized
    fun canSaveEditedTemplate(templateId: String): Boolean =
        (stagingId == null && pending.isEmpty()) || (boundTemplateId != null && boundTemplateId != templateId)

    /**
     * Called only after a successful external table-editor save.
     * The saved catalog is now authoritative; the prior capture-progress cache
     * must not shadow newly edited phrases or cell progress.
     */
    @Synchronized
    fun invalidateCommittedAfterExternalEdit(templateId: String): Boolean {
        if (boundTemplateId != templateId || stagingId != null || pending.isNotEmpty()) return false
        latestCommittedTemplate = null
        followsPhraseCounter = false
        return true
    }

    @Synchronized
    fun add(shot: Shot, followPhraseAfterCapture: Boolean = false) {
        require(shot.counter > 0)
        require(!pending.containsKey(shot.id)) { "Duplicate pending capture: ${shot.id}" }
        check(pending.values.none { it.scope == shot.scope && it.counter == shot.counter }) {
            "Duplicate counter reservation in the same capture stream"
        }
        pending[shot.id] = shot.copy(followedPhraseBefore = followsPhraseCounter)
        followsPhraseCounter = followPhraseAfterCapture
    }

    @Synchronized
    fun recordUndo(restored: TableTemplateState, entry: CapturePhraseUndoHistory.Entry) {
        latestCommittedTemplate = restored
        followsPhraseCounter = entry.followedPhraseBefore && entry.templateId == boundTemplateId &&
            entry.projectId == boundProjectId
    }

    @Synchronized
    fun previewTemplate(base: TableTemplateState): TableTemplateState =
        pending.values.fold(committedBase(base)) { current, shot ->
            current.applyPatch(shot.templatePatch)
        }

    // The journal still reserves the number until acknowledgement finishes,
    // even after completeFirst has released it from the preview queue.
    @Synchronized
    fun blocksPhraseReservation(scope: CaptureReservationScope, number: Int, acknowledging: Boolean): Boolean =
        followsPhraseCounter && (acknowledging || (pending.isNotEmpty() && nextCounter(scope, number) != number))

    @Synchronized
    fun nextCounter(scope: CaptureReservationScope, nextFromMediaStore: Int): Int =
        CaptureReservationPolicy.nextCounter(
            scope,
            nextFromMediaStore,
            pending.values.map {
                CaptureReservation(
                    id = it.id,
                    scope = it.scope,
                    counter = it.counter,
                    createdAtMillis = 0L,
                )
            },
        )

    /**
     * Successful saves complete in FIFO order. No speculative removal on
     * failures: the pending image may already be present in MediaStore.
     */
    @Synchronized
    fun completeFirst(id: String): TablePatch {
        val first = pending.values.firstOrNull()
            ?: error("No pending captures to commit")
        check(first.id == id) { "Out-of-order capture commit" }
        pending.remove(id)
        return first.templatePatch
    }

    @Synchronized
    fun reservedNames(paths: List<String>): Set<String> =
        pending.values.mapNotNullTo(mutableSetOf()) { shot ->
            shot.displayName?.takeIf { shot.outputPaths.any(paths::contains) }
        }

    @Synchronized
    fun pendingCount(): Int = pending.size

    @Synchronized
    fun hasPending(): Boolean = pending.isNotEmpty()

    @Synchronized
    fun snapshot(): List<Shot> = pending.values.toList()
}
