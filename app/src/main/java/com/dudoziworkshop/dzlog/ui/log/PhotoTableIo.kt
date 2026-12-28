package com.dudoziworkshop.dzlog.ui.log

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.dudoziworkshop.dzlog.data.mediastore.GallerySnapshotMemory
import com.dudoziworkshop.dzlog.data.mediastore.MediaStoreQueryPolicy
import com.dudoziworkshop.dzlog.data.mediastore.MediaStoreSaverImpl
import com.dudoziworkshop.dzlog.data.repository.applyExifOrientation
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Date
import kotlin.coroutines.coroutineContext

internal data class PhotoSource(
    val bitmap: Bitmap, val width: Int, val height: Int, val taken: Date,
    val fallbackTime: Boolean, val exif: ExifInterface?,
)

private fun ContentResolver.decodePhoto(uri: Uri, exif: ExifInterface?, sample: Int): Bitmap {
    val options = BitmapFactory.Options().apply {
        inSampleSize = sample
        inMutable = true
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("사진을 읽을 수 없습니다.")
    val oriented = exif?.let { applyExifOrientation(decoded, it) } ?: decoded
    if (oriented !== decoded) decoded.recycle()
    return oriented
}

internal suspend fun loadTablePhoto(context: Context, item: MediaImageItem): PhotoSource = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0)
    val exif = runCatching { resolver.openInputStream(item.uri)?.use { ExifInterface(it) } }.getOrNull()
    val date = runCatching {
        resolver.query(item.uri, arrayOf(MediaStore.Images.Media.DATE_TAKEN), null, null, null)?.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
        }
    }.getOrNull()?.takeIf { it > 0 }
    val capture = date ?: exif?.dateTimeOriginal?.takeIf { it > 0 }
    val time = capture ?: item.dateAddedSeconds.takeIf { it > 0 }?.times(1000L) ?: System.currentTimeMillis()
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1800) sample *= 2
    val swap = exif?.rotationDegrees in listOf(90, 270)
    val photo = resolver.decodePhoto(item.uri, exif, sample)
    PhotoSource(photo, if (swap) bounds.outHeight else bounds.outWidth,
        if (swap) bounds.outWidth else bounds.outHeight, Date(time), capture == null, exif)
}

/** Keep the duplicate marker after the non-numeric copy suffix. Never open the input URI for writing. */
internal fun resolveCopyDestination(resolver: ContentResolver, path: String, requested: String): String {
    if (Build.VERSION.SDK_INT < 29) return requested
    val where = MediaStoreQueryPolicy.whereExactRelativePath(path)
    val names = mutableSetOf<String>()
    resolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media.DISPLAY_NAME),
        where.selection, where.selectionArgs, null)?.use { cursor ->
        while (cursor.moveToNext()) cursor.getString(0)?.let { names.add(it) }
    } ?: error("저장 폴더를 확인하지 못했습니다.")
    return uniqueTableCopyName(requested, names)
}

internal suspend fun saveTablePhoto(
    context: Context, item: MediaImageItem, source: PhotoSource, scene: PhotoTableScene,
    name: String, path: String,
): MediaImageItem = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val decoded = resolver.decodePhoto(item.uri, source.exif, 1)
    val out = if (decoded.isMutable) decoded else try {
        checkNotNull(decoded.copy(Bitmap.Config.ARGB_8888, true))
    } finally { decoded.recycle() }
    try {
        check(out.width == scene.width && out.height == scene.height)
        scene.draw(Canvas(out))
        val filename = resolveCopyDestination(resolver, path, name)
        coroutineContext.ensureActive()
        val stored = MediaStoreSaverImpl().saveJpeg(context, out, filename, path)
        GallerySnapshotMemory.cache.invalidate()
        MediaImageItem(stored.mediaStoreId, stored.uri, stored.displayName, path, System.currentTimeMillis() / 1000L)
    } finally {
        out.recycle()
    }
}
