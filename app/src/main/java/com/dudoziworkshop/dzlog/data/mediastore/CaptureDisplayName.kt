package com.dudoziworkshop.dzlog.data.mediastore

import android.content.ContentResolver
import android.provider.MediaStore
import com.dudoziworkshop.dzlog.domain.naming.duplicateFileName
import com.dudoziworkshop.dzlog.domain.naming.splitFileName

/** Preview and writer choose a single name across ALL physical outputs, including queued shots. */
internal fun resolveCaptureDisplayName(
    resolver: ContentResolver,
    relativePaths: List<String>,
    displayName: String,
    reservedNames: Set<String> = emptySet(),
): String {
    require(relativePaths.isNotEmpty() && displayName.isNotBlank())
    val (stem, extension) = splitFileName(displayName)
    val occupied = sortedSetOf(String.CASE_INSENSITIVE_ORDER).apply { addAll(reservedNames) }
    val column = MediaStore.Images.Media.DISPLAY_NAME
    // One lookup per directory even after many retakes. LIKE may match extra
    // characters (e.g. an underscore), so check actual names in the set below.
    for (path in relativePaths.distinct()) {
        val where = MediaStoreQueryPolicy.whereExactRelativePath(path)
        val rows = resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(column),
            "${where.selection} AND ($column LIKE ? OR $column LIKE ?)",
            arrayOf(*where.selectionArgs, displayName, "$stem (%)$extension"),
            null,
        ) ?: error("저장 폴더의 파일명을 확인할 수 없습니다.")
        rows.use { cursor ->
            val index = cursor.getColumnIndexOrThrow(column)
            while (cursor.moveToNext()) cursor.getString(index)?.let(occupied::add)
        }
    }
    var next = displayName
    var number = 2
    while (next in occupied) next = duplicateFileName(displayName, number++)
    return next
}
