package com.dudoziworkshop.dzlog.domain.phrase

import com.dudoziworkshop.dzlog.domain.model.RotatingCounterProgressMode
import com.dudoziworkshop.dzlog.domain.model.RotatingPhraseSet
import com.dudoziworkshop.dzlog.domain.model.TableCellState
import com.dudoziworkshop.dzlog.domain.model.FILE_NAME_SLOT_COUNT
import com.dudoziworkshop.dzlog.domain.naming.resolveRotatingFileNameCell
import com.dudoziworkshop.dzlog.domain.table.ResolvedCell
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState

/**
 * A camera-only preview cursor. This never changes stored template progress or
 * MediaStore, and never pretends that a photo was saved.
 *
 * A negative offset walks backwards through per-phrase intervals. The current
 * value describes the NEXT exposure; it is not the number of saved photos.
 */
internal object ManualCaptureStepPolicy {
    fun adjustNextCounter(next: Int, offset: Int): Int =
        (next.toLong() + offset.toLong()).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()

    fun canStepBack(next: Int, offset: Int): Boolean =
        next.toLong() + offset.toLong() > 1L

    // With several per-phrase fields, the current combination started at
    // the most recent field boundary. Its age is the smallest completed count.
    fun phraseShotNumber(template: TableTemplateState, cells: List<ResolvedCell>): Int? {
        val roots = CellPhraseProgressPolicy.rotatingRoots(template.cells).map { it.cellId }.toSet()
        val rotating = cells.filter { it.id in roots && it.rotatingPhraseSet?.items?.isNotEmpty() == true }
        val slots = template.fileNameSlotDrafts.take(FILE_NAME_SLOT_COUNT) + template.pathSlotDrafts
        val named = slots.mapNotNull { draft ->
            when {
                draft?.kind.equals("CELL", true) -> rotating.firstOrNull { it.id == draft?.cellId }
                draft?.kind.equals("FORMAT", true) && draft?.formatType.equals("ROTATING_TEXT", true) ->
                    resolveRotatingFileNameCell(cells)?.takeIf { it in rotating }
                else -> null
            }
        }
        return named.ifEmpty { rotating }.mapNotNull { cell ->
            val set = cell.rotatingPhraseSet ?: return@mapNotNull null
            val raw = cell.raw ?: return@mapNotNull null
            if (set.counterProgressMode == RotatingCounterProgressMode.PER_PHRASE)
                CellPhraseProgressPolicy.current(raw, set).completedShots + 1
            else null
        }.minOrNull()
    }

    fun offsetTemplate(template: TableTemplateState, steps: Int): TableTemplateState {
        if (steps == 0) return template
        val sets = template.phraseSets.associateBy { it.id }
        val roots = CellPhraseProgressPolicy.rotatingRoots(template.cells).map { it.cellId }.toSet()
        var changed = false
        val nextCells = template.cells.map { cell ->
            val set = sets[cell.phraseSetId]
            if (cell.cellId !in roots || set == null || set.items.isEmpty()) cell
            else {
                val adjusted = move(cell, set, steps)
                if (adjusted != cell) changed = true
                adjusted
            }
        }
        return if (changed) template.copy(cells = nextCells) else template
    }

    private fun move(
        cell: TableCellState,
        set: RotatingPhraseSet,
        steps: Int,
    ): TableCellState {
        val sizes = set.items.indices.map { index ->
            CellPhraseProgressPolicy.everyFor(cell, set, index).toLong()
        }
        val cycle = sizes.sum().coerceAtLeast(1L)
        val current = CellPhraseProgressPolicy.current(cell, set)
        val position = sizes.take(current.index).sum() + current.completedShots
        val normalized = Math.floorMod(position + steps.toLong(), cycle)
        var remainder = normalized
        sizes.forEachIndexed { index, length ->
            if (remainder < length) {
                return cell.copy(
                    phraseIndex = index,
                    phraseCompletedShots = remainder.toInt(),
                )
            }
            remainder -= length
        }
        return cell // unreachable with a valid non-empty set
    }
}
