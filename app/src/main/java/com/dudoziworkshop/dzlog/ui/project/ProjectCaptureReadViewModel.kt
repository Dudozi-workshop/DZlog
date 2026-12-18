package com.dudoziworkshop.dzlog.ui.project

import android.app.Application
import com.dudoziworkshop.dzlog.domain.project.*
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.dudoziworkshop.dzlog.data.mediastore.DzlogMediaStoreReader
import com.dudoziworkshop.dzlog.data.project.CaptureRecordRoomStore
import com.dudoziworkshop.dzlog.data.project.CaptureMediaPresenceReader
import com.dudoziworkshop.dzlog.data.project.LegacyCaptureMigration
import com.dudoziworkshop.dzlog.data.project.LegacyCapturePhoto
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.domain.project.CaptureProjectRegistry
import com.dudoziworkshop.dzlog.domain.project.CaptureRecord
import com.dudoziworkshop.dzlog.domain.project.ProjectCaptureReadPolicy
import com.dudoziworkshop.dzlog.domain.project.VisibleProjectCaptures
import com.dudoziworkshop.dzlog.domain.quickresults.QuickResultCapture
import com.dudoziworkshop.dzlog.domain.quickresults.QuickResultPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.withContext

/** Shared read result for the Home preview and accumulated project results. */
internal data class ProjectCaptureReadResult(
    val visible: VisibleProjectCaptures,
    val captures: List<QuickResultCapture>,
    val photos: List<MediaImageItem>,
    val latestPhoto: MediaImageItem?,
    val groupByUri: Map<String, String>,
) {
    fun filtered(title: String?) = if (title == null) captures else
        captures.filter { groupByUri[it.displayedPhoto.uri] == title }
}

/** One indexed project summary. Images are verified through a single MediaStore scan. */
internal data class ProjectCaptureSummary(
    val captureCount: Int = 0,
    val work: List<ProjectWork> = emptyList(),
    val lastCapturedAtMillis: Long? = null,
    val recentPhotos: List<MediaImageItem> = emptyList(),
)

/**
 * One MediaStore scan per requested entry/refresh. Legacy v1 import is safe to
 * repeat, does not delete the source DataStore, and cannot claim another
 * project's already indexed media.
 */
internal class ProjectCaptureReadViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val records = CaptureRecordRoomStore(context)
    private val presence = CaptureMediaPresenceReader(context.contentResolver)
    private val migration = LegacyCaptureMigration(records)

    fun observeProject(projectId: String): Flow<List<CaptureRecord>> =
        records.observeProject(projectId)

    fun detailChanges(projectId: String): Flow<Unit> {
        val media = callbackFlow<Unit> {
            val observer = object : android.database.ContentObserver(null) {
                override fun onChange(selfChange: Boolean) { trySend(Unit) }
            }
            val resolver = context.contentResolver
            resolver.registerContentObserver(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true, observer)
            trySend(Unit)
            awaitClose { resolver.unregisterContentObserver(observer) }
        }
        return combine(observeProject(projectId).distinctUntilChanged(), media) { _, _ -> Unit }
    }

    /** Only confirmed deleted MediaStore IDs, never a requested move. */
    suspend fun afterVerifiedMediaDeletion(deletedUris: Set<String>): Int =
        withContext(Dispatchers.IO) {
            records.afterVerifiedDeletion(deletedUris)
        }

    /**
     * Camera-only lightweight refresh: Room already owns the ordered captures.
     * Query individual saved media URIs for the latest readable thumbnail,
     * avoiding a full Pictures/DZlog scan for every shutter press.
     */
    suspend fun latestIndexedProjectPhoto(records: List<CaptureRecord>): MediaImageItem? =
        withContext(Dispatchers.IO) {
            val uriGroups = records.asReversed().map { record ->
                listOfNotNull(record.resultUri, record.originalUri).map(Uri::parse)
            }
            DzlogMediaStoreReader(context.contentResolver).loadLatestImageInSession(uriGroups)
        }

    /**
     * Called only when Home, project list/detail or Quick Results is entered.
     * External moves keep capture ownership; only confirmed-absent media
     * references are removed. Unknown (inaccessible) photos are preserved.
     */
    private suspend fun reconcileIndexed(
        projectId: String,
        dzlogPhotos: List<MediaImageItem>,
    ): List<MediaImageItem> {
        val indexed = records.forProject(projectId)
        val inspected = presence.inspect(
            indexed.flatMapTo(mutableSetOf()) { it.mediaUris },
            dzlogPhotos,
        )
        records.reconcileProjectMedia(projectId, inspected.observations)
        return dzlogPhotos + inspected.found
    }

    /** One scan for the whole management list, not a scan per project row. */
    suspend fun readSummaries(
        registry: CaptureProjectRegistry,
        detailId: String? = null,
    ): Map<String, ProjectCaptureSummary> = withContext(Dispatchers.IO) {
        val photos = DzlogMediaStoreReader(context.contentResolver)
            .loadImagesUnderPrefix("Pictures/DZlog/")
        val report = migration.importAvailable(
            registry,
            photos.map { photo ->
                LegacyCapturePhoto(
                    uri = photo.uri.toString(),
                    relativePath = photo.relativePath,
                    dateAddedSeconds = photo.dateAddedSeconds,
                )
            },
        )
        if (report.conflicts.isNotEmpty()) {
            Log.w("DZlogProjectRead", "Legacy media conflicts: ${report.conflicts.size}")
        }
        registry.projects.filter { detailId == null || it.id == detailId }.associate { project ->
            val visiblePhotos = reconcileIndexed(project.id, photos)
            val byUri = visiblePhotos.associateBy { it.uri.toString() }
            val indexed = records.forProject(project.id)
            val found = indexed.mapNotNull { record ->
                val photo = record.resultUri?.let(byUri::get) ?: record.originalUri?.let(byUri::get)
                photo?.let { record.capturedAtMillis to it }
            }
            project.id to ProjectCaptureSummary(
                captureCount = found.size,
                work = if (detailId != null) projectWork(workShots(indexed, byUri)) else emptyList(),
                lastCapturedAtMillis = found.firstOrNull()?.first,
                recentPhotos = found.take(3).map { it.second },
            )
        }
    }

    suspend fun readProject(
        registry: CaptureProjectRegistry,
        projectId: String,
    ): ProjectCaptureReadResult = withContext(Dispatchers.IO) {
        check(registry.find(projectId) != null) { "Unknown project" }
        val photos = DzlogMediaStoreReader(context.contentResolver)
            .loadImagesUnderPrefix("Pictures/DZlog/")
        val report = migration.importAvailable(
            registry,
            photos.map { photo ->
                LegacyCapturePhoto(
                    uri = photo.uri.toString(),
                    relativePath = photo.relativePath,
                    dateAddedSeconds = photo.dateAddedSeconds,
                )
            },
        )
        if (report.conflicts.isNotEmpty()) {
            Log.w("DZlogProjectRead", "Legacy media ownership conflicts: " + report.conflicts.size)
        }
        // Exact per-URI checks include media moved outside Pictures/DZlog.
        // No inference from folder absence; only observed photos are displayed.
        val visiblePhotos = reconcileIndexed(projectId, photos)
        val byUri = visiblePhotos.associateBy { it.uri.toString() }
        val indexedRecords = records.forProject(projectId)
        val visible = ProjectCaptureReadPolicy.visible(
            records = indexedRecords,
            availableUris = byUri.keys,
        )
        // Keep immutable original/result roles when a photo moves between folders.
        val captures = ProjectCaptureReadPolicy.quickResults(
            records = indexedRecords,
            availablePhotos = visiblePhotos.map { photo ->
                QuickResultPhoto(
                    uri = photo.uri.toString(),
                    displayName = photo.displayName,
                    relativePath = photo.relativePath,
                )
            },
        )
        ProjectCaptureReadResult(
            visible = visible,
            groupByUri = workShots(indexedRecords, byUri).associate { it.uri to it.groupName() },
            captures = captures,
            photos = visiblePhotos,
            latestPhoto = visible.latestUri?.let(byUri::get),
        )
    }
}

private fun workShots(records: List<CaptureRecord>, media: Map<String, MediaImageItem>) =
    records.mapNotNull { record ->
        val photo = record.resultUri?.let(media::get) ?: record.originalUri?.let(media::get)
        photo?.let { WorkShot(it.uri.toString(), it.displayName, record.capturedAtMillis, record.autoCounter) }
    }
