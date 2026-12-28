package com.dudoziworkshop.dzlog.feature.table.policy

import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.domain.model.*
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

    @Test fun blockedCounterCannotSilentlyStripFileOrPathTokens() {
        val slot = TableEditorSlotDraft("CELL", "항목", id)
        for (t in listOf(blank.copy(fileNameSlotDrafts = listOf(slot)), blank.copy(pathSlotDrafts = listOf(slot)))) {
            assertSame(t, changeQuickCellType(t, id, TableCellDataType.COUNTER))
            val updated = changeQuickCellType(t, id, TableCellDataType.DATE)
            assertEquals(TableCellDataType.DATE, updated.cells.first().dataType)
            assertEquals(t.fileNameSlotDrafts, updated.fileNameSlotDrafts)
            assertEquals(t.pathSlotDrafts, updated.pathSlotDrafts)
        }
    }

    @Test fun coveredOrUnknownCellCannotBeEdited() {
        val t = blank.copy(cells = listOf(blank.cells.first().copy(colSpan = 2), blank.cells.last()))
        assertSame(t, changeQuickCellType(t, t.cells.last().cellId, TableCellDataType.TIME))
        assertSame(t, changeQuickCellType(t, "missing", TableCellDataType.NUMBER))
    }
}
