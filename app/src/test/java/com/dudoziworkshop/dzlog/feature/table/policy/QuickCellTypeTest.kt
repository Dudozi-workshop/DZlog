package com.dudoziworkshop.dzlog.feature.table.policy

import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.domain.model.*
import com.dudoziworkshop.dzlog.ui.camera.controls.QuickValueDraft
import com.dudoziworkshop.dzlog.ui.table.mock.applyTableEditorCellType
import com.dudoziworkshop.dzlog.ui.table.mock.toTableEditorCellType
import org.junit.Assert.*
import org.junit.Test

class QuickCellTypeTest {
    private val blank = newBlankTableTemplateState(1, 2)
    private val id = blank.cells.first().cellId

    @Test fun allSixTypesUseTheSameCellAndKeepNeighbours() {
        var t = blank
        for (type in TableCellDataType.entries) {
            t = changeQuickCellType(t, id, type)
            assertEquals(type, t.cells.first().dataType)
            assertEquals(id, t.cells.first().cellId)
            assertSame(blank.cells.last(), t.cells.last())
            assertSame(t, changeQuickCellType(t, id, type))
        }
    }

    @Test fun typeChangesRestoreTextNumberAndDateSeparately() {
        var t = updateQuickCellValues(blank, mapOf(id to "첫 기록"))
        t = changeQuickCellType(t, id, TableCellDataType.NUMBER)
        t = updateQuickCellValues(t, mapOf(id to "12.5"))
        t = changeQuickCellType(t, id, TableCellDataType.DATE)
        t = updateQuickDateFormat(t, id, "MMdd")
        t = changeQuickCellType(t, id, TableCellDataType.TIME)
        assertEquals("HHmm", t.cells.first().formatPattern)
        t = changeQuickCellType(t, id, TableCellDataType.TEXT)
        assertEquals("첫 기록", t.cells.first().rawText)
        t = changeQuickCellType(t, id, TableCellDataType.NUMBER)
        assertEquals("12.5", t.cells.first().numberDraft)
        t = changeQuickCellType(t, id, TableCellDataType.DATE)
        assertEquals("MMdd", t.cells.first().formatPattern)
    }

    @Test fun lockedDraftSurvivesAndCommitsOnceWhenEditingResumes() {
        val edited = updateQuickCellValues(blank, mapOf(id to "다음 기록"))
        val draft = QuickValueDraft(blank).apply {
            template = edited
            dirty = true
        }
        val commits = mutableListOf<TableTemplateState>()
        fun finish(unlocked: Boolean, switching: Boolean = false) =
            draft.commit(false, switching, { unlocked }) { commits.add(it) }

        assertFalse(finish(unlocked = false))
        assertFalse(finish(unlocked = true, switching = true))
        assertTrue(draft.dirty)
        assertTrue(commits.isEmpty())
        assertSame(edited, draft.template)
        assertTrue(finish(unlocked = true))
        assertTrue(finish(unlocked = true)) // disposal after completing
        assertFalse(draft.dirty)
        assertEquals(listOf(edited), commits)
    }

    @Test fun detailedAndQuickEditorsEnforceTheSameLinkRestrictions() {
        val slot = TableEditorSlotDraft("CELL", "항목", id)
        for (file in listOf(false, true)) for (path in listOf(false, true)) {
            val t = blank.copy(
                fileNameSlotDrafts = if (file) listOf(slot) else emptyList(),
                pathSlotDrafts = if (path) listOf(slot) else emptyList(),
            )
            val reason = quickCellLinks(t, id).counterDisabledReason
            assertEquals(file || path, reason != null)
            for (type in TableCellDataType.entries) {
                val quick = changeQuickCellType(t, id, type)
                val detailed = applyTableEditorCellType(t, id, type.toTableEditorCellType())
                for (edited in listOf(quick, detailed)) {
                    if (type == TableCellDataType.COUNTER && (file || path)) {
                        assertSame(t, edited)
                    } else {
                        assertEquals(type, edited.cells.first().dataType)
                    }
                    assertEquals(t.fileNameSlotDrafts, edited.fileNameSlotDrafts)
                    assertEquals(t.pathSlotDrafts, edited.pathSlotDrafts)
                }
            }
        }
    }

    @Test fun coveredOrUnknownCellCannotBeEdited() {
        val t = blank.copy(cells = listOf(blank.cells.first().copy(colSpan = 2), blank.cells.last()))
        assertSame(t, changeQuickCellType(t, t.cells.last().cellId, TableCellDataType.TIME))
        assertSame(t, changeQuickCellType(t, "missing", TableCellDataType.NUMBER))
    }
}
