package com.dudoziworkshop.dzlog.ui.log

import com.dudoziworkshop.dzlog.data.counter.parseCounterForPolicy
import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.domain.model.*
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import com.dudoziworkshop.dzlog.feature.table.policy.*
import com.dudoziworkshop.dzlog.ui.table.mock.TableEditorV2SessionState
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class PhotoTableDraftTest {
    private val blank = newBlankTableTemplateState(2, 2)
    private val original = PhotoTableDraft("a", "기본", blank, TableStyleState(), 7, 3, true, true)

    @Test fun copyAndDuplicatesNeverAdvanceAnyCameraStream() {
        val name = tableCopyName("현장_007.jpg")
        assertEquals("현장_007_표.jpg", name)
        val existing = setOf(name, "현장_007_표 (1).jpg")
        val duplicate = uniqueTableCopyName(name, existing)
        assertEquals("현장_007_표 (2).jpg", duplicate)
        assertEquals(7, parseCounterForPolicy("현장_007.jpg", "*", "_"))
        for (filename in existing + duplicate) {
            for (prefix in listOf("현장", "현장_007", "*", "")) {
                assertNull(parseCounterForPolicy(filename, prefix, "_"))
            }
            assertEquals(7, sourceNumber(filename))
        }
    }

    @Test fun unrelatedPhotoNamesDoNotUseTheCameraCounter() {
        assertEquals(1, sourceNumber("산책.jpeg"))
        assertEquals(1, sourceNumber("A_000.jpg"))
        assertEquals(1, sourceNumber("A_4294967295.jpg"))
        assertEquals(19, sourceNumber("기록_019.JPG"))
    }

    @Test fun contentAndFilenameUseTheSamePhotoClockAndLocalNumber() {
        val id = blank.cells[0].cellId
        val dated = changeQuickCellType(blank, id, TableCellDataType.DATE)
        val numbered = changeQuickCellType(dated, blank.cells[1].cellId, TableCellDataType.COUNTER)
        val rules = numbered.copy(fileNameSlotDrafts = listOf(TableEditorSlotDraft("CELL", "날짜", id)))
        val time = Calendar.getInstance().apply { set(2024, 2, 9, 11, 21, 0) }.time
        val preview = original.copy(table = rules).resolve(time, 0)
        assertEquals("20240309", preview.plan.resolvedCells[0].resolvedText)
        assertEquals("007", preview.plan.resolvedCells[1].resolvedText)
        assertEquals("20240309_007_표.jpg", tableCopyName(preview.previewNaming.displayName))
        assertEquals(TableCellDataType.TEXT, original.table.cells.first().dataType)
    }

    @Test fun placementAndDetailUndoIndependentlyWithoutTouchingTheOriginal() {
        val h = PhotoHistory(original)
        h.change(original.copy(placement = PhotoPlacement(.3f)), "drag")
        h.change(original.copy(placement = PhotoPlacement(.7f)), "drag")
        h.finishGesture()
        h.change(h.current.copy(counter = 20, digits = 4, style = TableStyleState(gridEnabled = false)))
        h.undo()
        assertEquals(.7f, h.current.placement.x)
        assertEquals(7, h.current.counter)
        h.undo()
        assertFalse(h.dirty)
        assertFalse(h.canUndo)
        h.redo()
        assertEquals(.7f, h.current.placement.x)
        h.change(h.current.copy(counter = 11))
        assertFalse(h.canRedo)
        assertEquals(7, original.counter)
    }

    @Test fun dragAndPinchClampToThePhoto() {
        assertEquals(PhotoPlacement(0f, 1f, .95f), PhotoPlacement().move(-4f, 2f, 10f))
        assertEquals(PhotoPlacement(1f, 0f, .15f), PhotoPlacement().move(4f, -2f, .05f))
    }

    @Test fun photoNumberSurvivesDetailChangesAndUndoButStandardTemplateStillResyncs() {
        for (photo in listOf(true, false)) {
            val s = TableEditorV2SessionState(blank, original.style, true, true, photoOnly = photo)
            s.initializeCounterState(17, false)
            s.commitTemplateChange(updateQuickCellValues(blank, mapOf(blank.cells.first().cellId to "사본")))
            assertEquals(if (photo) 17 else null, s.draftNextCounter)
            s.undo()
            assertEquals(17, s.draftNextCounter)
            assertEquals("", s.draftTemplateState.cells.first().rawText)
        }
    }
}
