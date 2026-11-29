package com.dudoziworkshop.dzlog.feature.log.policy

import com.dudoziworkshop.dzlog.domain.model.FILE_NAME_SLOT_COUNT
import java.io.Serializable

internal enum class SlotAction { Replace, Remove, InsertBefore, InsertAfter }

internal data class GallerySlotEdit(
    val action: SlotAction,
    val index: Int,
    val source: String,
    val value: String = "",
    // Remember the reviewed text as well as the photo. Earlier edits may change this slot.
    val included: Map<Long, String> = emptyMap(),
) : Serializable

internal data class SlotDifference(
    val step: Int,
    val photoId: Long,
    val actual: String,
    val target: String?,
)

internal data class EditedSlots(val parts: List<String>, val differences: List<SlotDifference>, val missingSlot: Boolean)

internal fun editGallerySlots(parts: List<String>, edits: List<GallerySlotEdit>, photoId: Long?): EditedSlots {
    val current = parts.toMutableList()
    val differences = mutableListOf<SlotDifference>()
    var missingSlot = false
    edits.forEachIndexed { step, edit ->
        val at = current.getOrNull(edit.index)
        if (edit.action == SlotAction.Replace && edit.source in current) {
            current.indices.filter { current[it] == edit.source }.forEach { current[it] = edit.value }
            return@forEachIndexed
        }
        if (at == null) {
            missingSlot = true
            return@forEachIndexed
        }
        when (edit.action) {
            SlotAction.InsertBefore, SlotAction.InsertAfter -> {
                require(current.size < FILE_NAME_SLOT_COUNT) { "파일명은 최대 ${FILE_NAME_SLOT_COUNT}칸입니다." }
                current.add(edit.index + if (edit.action == SlotAction.InsertAfter) 1 else 0, edit.value)
            }
            SlotAction.Remove, SlotAction.Replace -> {
                val remove = edit.action == SlotAction.Remove
                if (!remove && at == edit.value) return@forEachIndexed
                if (at != edit.source) {
                    if (photoId == null || (remove && current.size == 1)) return@forEachIndexed
                    differences += SlotDifference(step, photoId, at, if (remove) null else edit.value)
                    if (edit.included[photoId] != at) return@forEachIndexed
                }
                if (remove) {
                    require(current.size > 1) { "파일명에 한 칸 이상 남겨 주세요." }
                    current.removeAt(edit.index)
                } else current[edit.index] = edit.value
            }
        }
    }
    return EditedSlots(current, differences, missingSlot)
}

internal class SlotReview(val rows: List<SlotDifference>, private val edits: List<GallerySlotEdit>) {
    val selectedIds = rows.groupBy { it.photoId }.filterValues { changes ->
        changes.all { edits[it.step].included[it.photoId] == it.actual }
    }.keys

    fun apply(selection: Set<Long>): List<GallerySlotEdit> {
        val changed = rows.filter { (it.photoId in selectedIds) != (it.photoId in selection) }
        val byStep = changed.groupBy { it.step }
        return edits.mapIndexed { index, edit ->
            val changes = byStep[index] ?: return@mapIndexed edit
            val included = edit.included.toMutableMap()
            changes.forEach { row ->
                if (row.photoId in selection) included[row.photoId] = row.actual
                else included.remove(row.photoId)
            }
            edit.copy(included = included)
        }
    }
}
