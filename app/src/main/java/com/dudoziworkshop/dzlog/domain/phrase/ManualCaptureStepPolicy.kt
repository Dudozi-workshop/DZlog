package com.dudoziworkshop.dzlog.domain.phrase

import com.dudoziworkshop.dzlog.domain.model.RotatingCounterProgressMode
import com.dudoziworkshop.dzlog.domain.model.RotatingPhraseSet
import com.dudoziworkshop.dzlog.domain.model.TableCellDataType
import com.dudoziworkshop.dzlog.domain.model.TableCellState
import com.dudoziworkshop.dzlog.domain.model.FILE_NAME_SLOT_COUNT
import com.dudoziworkshop.dzlog.domain.model.TableEditorSlotDraft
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

    /**
     * The floating controls move to a phrase-local position when the filename
     * uses PER_PHRASE progress. A global numeric offset must not leak into the
     * next phrase (A-1, A-2, B-1 rather than A-1, A-2, B-3).
     *
     * The persisted MediaStore counter and manual override are left untouched.
     * This only projects the NEXT shot. Existing filename collision handling
     * remains responsible if a user deliberately revisits a saved name.
     */
    fun previewNextCounter(
        storedNext: Int,
        offset: Int,
        source: ResolvedCell?,
        target: ResolvedCell?,
    ): Int {
        val targetCell = target?.raw
        val set = target?.rotatingPhraseSet
        if (targetCell == null || set == null || set.items.isEmpty() ||
            set.counterProgressMode == RotatingCounterProgressMode.CONTINUOUS
        ) return adjustNextCounter(storedNext, offset)

        val after = CellPhraseProgressPolicy.current(targetCell, set)
        val sourceCell = source?.raw
        if (sourceCell == null || sourceCell.cellId != targetCell.cellId) return after.completedShots + 1
        val before = CellPhraseProgressPolicy.current(sourceCell, set)
        return if (before.index == after.index) {
            adjustNextCounter(storedNext, after.completedShots - before.completedShots)
        } else {
            after.completedShots + 1
        }
    }

    fun canNavigatePhrase(cell: ResolvedCell?): Boolean {
        val set = cell?.rotatingPhraseSet ?: return false
        return set.items.isNotEmpty() && set.counterProgressMode == RotatingCounterProgressMode.PER_PHRASE
    }

    fun filenamePhraseCell(drafts: List<TableEditorSlotDraft?>, cells: List<ResolvedCell>): ResolvedCell? =
        drafts.take(FILE_NAME_SLOT_COUNT).firstNotNullOfOrNull { draft ->
            when {
                draft?.kind.equals("CELL", ignoreCase = true) ->
                    cells.firstOrNull { it.id == draft?.cellId && it.type == TableCellDataType.ROTATING_TEXT }
                draft?.kind.equals("FORMAT", ignoreCase = true) &&
                    draft?.formatType.equals("ROTATING_TEXT", ignoreCase = true) ->
                    resolveRotatingFileNameCell(cells)
                else -> null
            }
        }

    fun offsetTemplate(template: TableTemplateState, steps: Int): TableTemplateState {
        if (steps == 0) return template
        val sets = template.phraseSets.associateBy { it.id }
        val roots = template.cells.filter { cell ->
            cell.dataType == TableCellDataType.ROTATING_TEXT &&
                template.cells.none { root ->
                    root.cellId != cell.cellId &&
                        cell.rowIndex in root.rowIndex until (root.rowIndex + root.rowSpan) &&
                        cell.colIndex in root.colIndex until (root.colIndex + root.colSpan)
                }
        }.map { it.cellId }.toSet()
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
