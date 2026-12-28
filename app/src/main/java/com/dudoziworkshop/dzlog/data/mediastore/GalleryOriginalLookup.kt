package com.dudoziworkshop.dzlog.data.mediastore

import android.content.Context
import com.dudoziworkshop.dzlog.data.project.CaptureRecordRoomStore
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.domain.project.CaptureRecord
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoMovePolicy

/** Room indexes both URI columns. Limit each IN clause to 400 entries (800 bindings). */
internal suspend fun loadGalleryOriginals(
    context: Context,
    selected: List<MediaImageItem>,
    photos: List<MediaImageItem>,
): List<MediaImageItem> {
    val store = CaptureRecordRoomStore(context.applicationContext)
    suspend fun records(uris: List<String>) = uris.flatMap { uri ->
        val canonical = canonicalMediaUri(uri)
        listOf(canonical, canonical.replace(EXTERNAL, PRIMARY))
    }.distinct().chunked(400).flatMap { store.findByMediaUris(it) }

    val results = records(selected.map { it.uri.toString() })
    // Check both ends. A second owner under an alias makes that pair ambiguous.
    val originals = records(results.mapNotNull { it.originalUri })
    return verifiedGalleryOriginals(selected, photos, (results + originals).distinctBy { it.captureId })
}

private const val EXTERNAL = "content://media/external/images/media/"
private const val PRIMARY = "content://media/external_primary/images/media/"
private fun canonicalMediaUri(uri: String) = if (uri.startsWith(PRIMARY))
    EXTERNAL + uri.removePrefix(PRIMARY) else uri

/** Only the two roles in a single shutter record can authorize adding an unselected photo. */
internal fun verifiedGalleryOriginals(
    selected: List<MediaImageItem>,
    photos: List<MediaImageItem>,
    records: List<CaptureRecord>,
): List<MediaImageItem> {
    val byUri = photos.groupBy { canonicalMediaUri(it.uri.toString()) }
    val owners = records.flatMap { record -> record.mediaUris.map { canonicalMediaUri(it) to record } }
        .groupBy({ it.first }, { it.second })
    return selected.mapNotNull { result ->
        val key = canonicalMediaUri(result.uri.toString())
        if (byUri[key]?.singleOrNull() != result || GalleryPhotoMovePolicy.isOriginalPath(result.relativePath))
            return@mapNotNull null
        val record = owners[key]?.singleOrNull() ?: return@mapNotNull null
        if (record.resultUri?.let(::canonicalMediaUri) != key) return@mapNotNull null
        val originalKey = record.originalUri?.let(::canonicalMediaUri) ?: return@mapNotNull null
        if (owners[originalKey]?.singleOrNull() != record) return@mapNotNull null
        val original = byUri[originalKey]?.singleOrNull() ?: return@mapNotNull null
        original.takeIf {
            it.id != result.id &&
                it.relativePath.trimEnd('/') == result.relativePath.trimEnd('/') + "/original"
        }
    }.distinctBy { it.id }
}
