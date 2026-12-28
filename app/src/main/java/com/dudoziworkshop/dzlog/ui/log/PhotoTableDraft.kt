package com.dudoziworkshop.dzlog.ui.log

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.dudoziworkshop.dzlog.data.datastore.AppSettings
import com.dudoziworkshop.dzlog.data.template.SavedTableTemplate
import com.dudoziworkshop.dzlog.domain.model.SaveMode
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.naming.NamingFormatDefaults
import com.dudoziworkshop.dzlog.domain.naming.duplicateFileName
import com.dudoziworkshop.dzlog.domain.preview.PreviewInput
import com.dudoziworkshop.dzlog.domain.preview.buildPreview
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import java.util.Date

/** Never end a gallery copy with a counter token, even in a wildcard camera stream. */
internal fun tableCopyName(displayName: String): String =
    displayName.substringBeforeLast('.') + "_표.jpg"

internal fun uniqueTableCopyName(requested: String, existing: Set<String>): String {
    if (requested !in existing) return requested
    var n = 1
    while (true) {
        val next = duplicateFileName(requested, n++)
        if (next !in existing) return next
    }
}

internal fun sourceNumber(displayName: String): Int {
    val stem = displayName.substringBeforeLast('.').replace(Regex(" \\(\\d+\\)$"), "").removeSuffix("_표")
    return stem.substringAfterLast('_', "").toIntOrNull()?.takeIf { it in 1..999999999 } ?: 1
}

internal data class PhotoPlacement(val x: Float = .06f, val y: Float = .96f, val scale: Float = .46f) {
    fun move(dx: Float, dy: Float, zoom: Float = 1f) = copy(
        x = (x + dx).coerceIn(0f, 1f),
        y = (y + dy).coerceIn(0f, 1f),
        scale = (scale * zoom).coerceIn(.15f, .95f),
    )
}

/** Immutable local snapshot. No camera session, repository or capture commit callback. */
internal data class PhotoTableDraft(
    val templateId: String,
    val templateName: String,
    val table: TableTemplateState,
    val style: TableStyleState,
    val counter: Int,
    val digits: Int,
    val pathScope: Boolean,
    val fileScope: Boolean,
    val placement: PhotoPlacement = PhotoPlacement(),
) {
    fun switchTo(other: SavedTableTemplate) = copy(
        templateId = other.id, templateName = other.name,
        table = other.templateState, style = other.styleState,
    )

    fun resolve(timestamp: Date, phraseCursor: Int) = buildPreview(
        PreviewInput(table, timestamp, digits, NamingFormatDefaults.DATE_FORMAT_DEFAULT,
            NamingFormatDefaults.TIME_FORMAT_PREVIEW_COMPACT, NamingFormatDefaults.FILE_NAME_DELIMITER,
            pathScope, fileScope, SaveMode.WATERMARK_ONLY, counter, phraseCursor)
    )

    companion object {
        fun from(template: SavedTableTemplate, settings: AppSettings, sourceName: String) = PhotoTableDraft(
            template.id, template.name, template.templateState, template.styleState, sourceNumber(sourceName),
            settings.counterPadding.coerceIn(0, 4), settings.includePathInCounterScope, settings.includeFilenameInCounterScope,
        )
    }
}

internal class PhotoHistory(first: PhotoTableDraft) {
    private val original = first
    private val undo = ArrayDeque<PhotoTableDraft>()
    private val redo = ArrayDeque<PhotoTableDraft>()
    private var group: String? = null
    var current by androidx.compose.runtime.mutableStateOf(first)
        private set
    val dirty get() = current != original
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    fun change(next: PhotoTableDraft, continuous: String? = null) {
        if (next == current) return
        if (continuous == null || group != continuous) {
            undo.addLast(current)
            if (undo.size > 60) undo.removeFirst()
        }
        group = continuous
        redo.clear()
        current = next
    }

    fun finishGesture() { group = null }
    fun undo() {
        if (undo.isEmpty()) return
        group = null
        redo.addLast(current)
        current = undo.removeLast()
    }
    fun redo() {
        if (redo.isEmpty()) return
        group = null
        undo.addLast(current)
        current = redo.removeLast()
    }
}
