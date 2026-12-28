package com.dudoziworkshop.dzlog.ui.table.mock

import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import com.dudoziworkshop.dzlog.ui.theme.EditorCategoryTone
import org.junit.Assert.*
import org.junit.Test

class SaveRuleBlocksTest {
    private val manual = MockRuleItem(MockRuleSourceType.MANUAL, "고무나무")
    private val cell = TableEditorCellUiModel(id = 1, value = "고무나무", domainCellId = "plant")
    private val linked = checkNotNull(linkedRuleItemFromCell(cell))
    private val date = MockRuleItem(MockRuleSourceType.DATE, "", formatPattern = "yyMMdd")

    @Test fun blockActionUndoRedoIsSharedAcrossTabsAndPreservesDateAndLink() {
        val template = newBlankTableTemplateState(2, 2)
        val session = TableEditorV2SessionState(template, TableStyleState(), true, false)
        val link = linked.copy(cellId = template.cells.first().cellId)
        val initial = session.saveRulesDraft
        val file = listOf(link, manual, date)
        val fileDraft = initial.copy(fileNameItems = List(initial.fileNameItems.size) { file.getOrNull(it) })
        session.commitSaveRulesChange(fileDraft)
        val pathDraft = fileDraft.copy(pathItems = List(initial.pathItems.size) { file.reversed().getOrNull(it) })
        session.commitSaveRulesChange(pathDraft)
        val end = session.finalTemplateForSave()
        assertEquals("yyMMdd", end.pathSlotDrafts.first()?.formatPattern)
        assertEquals(link.cellId, end.fileNameSlotDrafts.first()?.cellId)
        assertEquals(manual.value, end.pathSlotDrafts[1]?.manualText)
        assertTrue(session.undo())
        assertEquals(initial.pathItems, session.saveRulesDraft.pathItems)
        assertTrue(session.redo())
        assertEquals(end.fileNameSlotDrafts, session.finalTemplateForSave().fileNameSlotDrafts)
        assertEquals(end.pathSlotDrafts, session.finalTemplateForSave().pathSlotDrafts)
        assertEquals(template.cells, session.finalTemplateForSave().cells)
        assertFalse(session.saveRulesDraft.includeFilenameInScope)
    }

    @Test fun numericComponentsNeverStandInForAnUnsyncedCounter() {
        assertEquals("…", ruleCounterLabel("고무나무_1030.jpg", null))
        assertEquals("007", ruleCounterLabel("고무나무_1030_007.jpg", 7))
        assertEquals("17", ruleCounterLabel("DZlog_17.jpg", 17))
    }

    @Test fun categoryChangesOnlyAffectPresentation() {
        assertEquals(EditorCategoryTone.LINK, linked.sourceType.tone)
        assertNotEquals(manual.sourceType.tone, linked.sourceType.tone)
        assertNotEquals(MockRuleSourceType.DATE.tone, MockRuleSourceType.TIME.tone)
        assertEquals("FORMAT", date.toDomainDraft()?.kind)
        assertEquals("yyMMdd", date.toDomainDraft()?.formatPattern)
    }

    @Test fun sameTextIsNotSameSourceAndOnlyLastDuplicateIsRemoved() {
        val items = listOf(manual, linked, linked, date)
        assertEquals(listOf(2, 3), linkedPositions(items, "plant"))
        assertEquals(listOf(manual, linked, date), toggleRuleCell(items, cell, 4))
        assertEquals(listOf(manual, linked), toggleRuleCell(listOf(manual), cell, 2))
        assertTrue(linkedPositions(items, null).isEmpty())
    }

    @Test fun fullDraftAllowsRemovalButRejectsNewCellsAndInvalidReferences() {
        val full = listOf(manual, linked)
        assertEquals(listOf(manual), toggleRuleCell(full, cell, 2))
        assertEquals(full, toggleRuleCell(full, cell.copy(domainCellId = "new"), 2))
        listOf(cell.copy(type = TableEditorCellType.COUNTER), cell.copy(isCovered = true),
            cell.copy(domainCellId = ""), null).forEach {
            assertEquals(full, toggleRuleCell(full, it, 5))
        }
    }

    @Test fun pendingManualDoesNotInheritCellIdOrCommitAnEmptyRule() {
        val slots = listOf(null, linked, null, date, null)
        val next = updateRuleSlots(slots, 0, manual)
        assertEquals(listOf(manual, date, null, null, null), next)
        assertNull(next.first()?.cellId)
        assertEquals(listOf(linked, date, manual, null, null), updateRuleSlots(slots, 2, manual))
        assertEquals(slots, updateRuleSlots(slots, 3, manual))
        assertEquals(listOf(linked), updateRuleSlots(listOf(linked), 1, manual))
    }

    @Test fun movingAcrossRowsPreservesSourceAndFormat() {
        val items = listOf(linked, manual, date)
        val moved = moveRule(items, 2, 0)
        assertEquals(listOf(date, linked, manual), moved)
        assertEquals(items, moveRule(moved, 0, 2))
        assertEquals(items, moveRule(items, 0, -1))
    }

    @Test fun partialCopyFollowsSelectionOrderWithoutOverwritingOrTruncating() {
        val source = listOf(manual, linked, date)
        val to = listOf(manual)
        val ids = setOf("plant")
        fun copied(vararg indices: Int) = appendSelectedRules(to, source, indices.toList(), 3, ids)
        assertEquals(listOf(manual, date, linked), copied(2, 1))
        assertEquals(to, copied(1, 2, 0))
        assertEquals(to, copied(4))
        assertEquals(to, copied(0, 0))
        assertEquals(to, appendSelectedRules(to, source, listOf(1), 3, emptySet()))
        assertEquals(listOf(manual, date), appendSelectedRules(to, source, listOf(2), 3, emptySet()))
    }
}
