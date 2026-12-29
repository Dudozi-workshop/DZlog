package com.dudoziworkshop.dzlog.feature.capture.policy

import com.dudoziworkshop.dzlog.domain.model.RotatingPhraseSet
import com.dudoziworkshop.dzlog.domain.phrase.CellPhraseProgressPolicy
import com.dudoziworkshop.dzlog.domain.phrase.ManualCaptureStepPolicy
import com.dudoziworkshop.dzlog.domain.table.TablePatch
import com.dudoziworkshop.dzlog.domain.table.applyPatch
import com.dudoziworkshop.dzlog.domain.model.TableCellDataType
import com.dudoziworkshop.dzlog.domain.model.TableCellState
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.ui.camera.CameraUndoWarningState
import com.dudoziworkshop.dzlog.ui.camera.PendingCameraUndoPathWarning
import org.junit.Assert.*
import org.junit.Test

class CapturePhraseUndoHistoryTest {
    private val set = RotatingPhraseSet("set", "Treatment", listOf("A", "B"), defaultEvery = 12)
    private fun template(index: Int = 0, shots: Int = 0) = TableTemplateState(
        rows = 1, cols = 1,
        cells = listOf(TableCellState(0, 0, cellId = "cell",
            dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = set.id,
            phraseIndex = index, phraseCompletedShots = shots)),
        phraseSets = listOf(set),
    )

    @Test fun manualCountCaptureUndoRestoresBeforeAdjustmentForEveryRotatingCell() {
        // Simulates a baseline next photo (e.g. 104) adjusted back three
        // steps for a single shot (101). The journal must restore the stored
        // pre-adjustment template, not the manually shifted preview (101).
        val original = TableTemplateState(
            rows = 1, cols = 2,
            cells = listOf(
                TableCellState(
                    rowIndex = 0, colIndex = 0, cellId = "a",
                    dataType = TableCellDataType.ROTATING_TEXT,
                    phraseSetId = "set-a", phraseIndex = 1, phraseCompletedShots = 2,
                ),
                TableCellState(
                    rowIndex = 0, colIndex = 1, cellId = "b",
                    dataType = TableCellDataType.ROTATING_TEXT,
                    phraseSetId = "set-b", phraseIndex = 0, phraseCompletedShots = 1,
                ),
            ),
            phraseSets = listOf(
                RotatingPhraseSet("set-a", "A", listOf("A1", "A2"), defaultEvery = 3),
                RotatingPhraseSet("set-b", "B", listOf("B1", "B2"), defaultEvery = 2),
            ),
        )
        val adjusted = ManualCaptureStepPolicy.offsetTemplate(original, -3)
        val afterCapture = original.applyPatch(TablePatch(
            updatesByCellId = emptyMap(),
            phraseProgressByCellId = CellPhraseProgressPolicy.captureUpdates(
                adjusted.cells, adjusted.phraseSets,
            ),
        ))
        assertNotEquals(original.cells, afterCapture.cells)
        // The capture snapshot records before=original and after=adjusted shot
        // committed. Undo should not re-apply the manual -3 offset.
        val journal = CapturePhraseUndoHistory()
        journal.record("template-1", listOf("shot-original", "shot-watermark"),
            before = original, after = afterCapture)
        assertNull(journal.deleted(listOf("shot-original")))
        val entry = requireNotNull(journal.deleted(listOf("shot-watermark")))
        val restored = journal.restore(afterCapture, entry)
        assertEquals(original, restored)
        journal.acknowledgeRestored(entry)
    }

    @Test fun `undo last of twelve restores previous phrase`() {
        val journal = CapturePhraseUndoHistory()
        val before = template(shots = 11)
        val after = template(index = 1)
        journal.record("template-1", listOf("uri1"), before, after)
        val entry = requireNotNull(journal.deleted(listOf("uri1")))
        assertEquals(before.cells[0].phraseCompletedShots, journal.restore(after, entry)?.cells?.get(0)?.phraseCompletedShots)
        assertEquals(before.cells[0].phraseIndex, journal.restore(after, entry)?.cells?.get(0)?.phraseIndex)
        journal.acknowledgeRestored(entry)
    }

    @Test fun `multiple output capture requires full delete`() {
        val journal = CapturePhraseUndoHistory()
        journal.record("template-1", listOf("watermark", "original"), template(shots = 10), template(shots = 11))
        assertNull(journal.deleted(listOf("watermark")))
        assertTrue(journal.hasIncompleteDeletion())
        val entry = requireNotNull(journal.deleted(listOf("original")))
        assertFalse(journal.hasIncompleteDeletion())
        assertEquals(10, journal.restore(template(shots = 11), entry)?.cells?.single()?.phraseCompletedShots)
    }

    @Test fun `stale progress never overwrites newer capture`() {
        val journal = CapturePhraseUndoHistory()
        journal.record("template-1", listOf("uri1"), template(shots = 10), template(shots = 11))
        val entry = requireNotNull(journal.deleted(listOf("uri1")))
        assertNull(journal.restore(template(index = 1, shots = 0), entry))
        assertFalse(journal.canUndo(listOf("another"), "different-template", null, template(shots = 11)))
        assertFalse(journal.canUndo(listOf("uri1"), "template-1", null, template(shots = 11)))
    }

    @Test fun undoRequiresOneLiveShotAndItsOriginalTemplateAndProject() {
        val journal = CapturePhraseUndoHistory()
        val pair = listOf("original", "result")
        val after = template(shots = 1)
        journal.record("a", listOf("prior"), template(), template(), projectId = "p1")
        journal.record("a", pair, template(), after, projectId = "p1")
        assertFalse(journal.canUndo(emptyList(), "a", "p1", after))
        assertFalse(journal.canUndo(listOf(""), "a", "p1", after))
        assertFalse(journal.canUndo(listOf("unknown"), "a", "p1", after))
        assertFalse(journal.canUndo(pair + "prior", "a", "p1", after))
        assertFalse(journal.canUndo(pair + "unknown", "a", "p1", after))
        assertFalse(journal.canUndo(pair, "b", "p1", after))
        assertFalse(journal.canUndo(pair, "a", "p2", after))
        assertFalse(journal.canUndo(pair, "a", null, after))
        assertTrue(journal.canUndo(pair, "a", "p1", after))
        journal.clear()
        assertFalse(journal.canUndo(pair, "a", "p1", after))
    }

    @Test fun changingProgressOrPhraseRulesFailsBeforeDeletingEitherOutput() {
        val journal = CapturePhraseUndoHistory()
        val pair = listOf("original", "result")
        val after = template(shots = 1)
        val cell = after.cells.single()
        journal.record("a", pair, template(), after)
        val edits = listOf(
            template(shots = 2),
            template(index = 1, shots = 1),
            after.copy(cells = emptyList()),
            after.copy(cells = listOf(cell.copy(dataType = TableCellDataType.TEXT))),
            after.copy(cells = listOf(cell.copy(phraseSetId = "other"))),
            after.copy(cells = listOf(cell.copy(everyOverride = 4))),
            after.copy(phraseSets = emptyList()),
            after.copy(phraseSets = listOf(set.copy(defaultEvery = 3))),
            after.copy(phraseSets = listOf(set.copy(items = listOf("B", "A")))),
            after.copy(phraseSets = listOf(set.copy(itemEveryOverrides = listOf(3, 4)))),
        )
        for (edit in edits) {
            assertFalse(journal.canUndo(pair, "a", null, edit))
            assertFalse(journal.hasIncompleteDeletion())
        }
        assertTrue(journal.canUndo(pair, "a", null, after))
    }

    @Test fun unrelatedEditsSurviveUndoAndPartialRetriesOnlyRemoveRemainingFiles() {
        val journal = CapturePhraseUndoHistory()
        val pair = listOf("original", "result")
        val label = TableCellState(0, 1, cellId = "label", rawText = "old")
        val before = template().copy(cols = 2, cells = template().cells + label)
        val after = before.copy(cells = template(shots = 1).cells + label)
        journal.record("a", pair, before, after)
        val current = after.copy(cells = after.cells.dropLast(1) + label.copy(rawText = "new"))
        assertTrue(journal.canUndo(pair, "a", null, current))
        assertNull(journal.deleted(listOf("original")))
        assertFalse(journal.canUndo(pair, "a", null, current))
        assertFalse(journal.canUndo(listOf("original"), "a", null, current))
        assertTrue(journal.canUndo(listOf("result"), "a", null, current))
        val entry = requireNotNull(journal.deleted(listOf("result")))
        assertFalse(journal.canUndo(listOf("result"), "a", null, current))
        val restored = requireNotNull(journal.restore(current, entry))
        assertEquals("new", restored.cells.last().rawText)
        assertEquals(0, restored.cells.first().phraseCompletedShots)
    }

    @Test fun folderChangesOnlyAffectTheExactFolderAndItsChildren() {
        val journal = CapturePhraseUndoHistory()
        val after = template(shots = 1)
        for (name in listOf("A", "A/detail", "AB")) {
            journal.record("a", listOf(name), template(), after, "Pictures/DZlog/$name/")
        }
        journal.invalidateMovedFolder("Pictures/DZlog/A")
        assertFalse(journal.canUndo(listOf("A"), "a", null, after))
        assertFalse(journal.canUndo(listOf("A/detail"), "a", null, after))
        assertTrue(journal.canUndo(listOf("AB"), "a", null, after))
    }

    @Test fun galleryEditingOneOutputRetiresItsWholeShotWithoutLockingLaterCaptures() {
        val journal = CapturePhraseUndoHistory()
        val after = template(shots = 1)
        journal.record("a", listOf("original", "result"), template(), after)
        journal.invalidateUndoForExistingCaptures(listOf("other"))
        assertTrue(journal.canUndo(listOf("original", "result"), "a", null, after))
        journal.invalidateUndoForExistingCaptures(listOf("result"))
        assertFalse(journal.canUndo(listOf("original"), "a", null, after))
        assertNull(journal.deleted(listOf("original")))
        journal.record("a", listOf("next-original", "next-result"), after, template(shots = 2))
        assertNull(journal.deleted(listOf("next-result")))
        assertTrue(journal.hasIncompleteDeletion())
        journal.invalidateUndoForExistingCaptures(listOf("next-original"))
        assertFalse(journal.hasIncompleteDeletion())
    }

    @Test fun `gallery mutation blocks old camera undo without blocking a new shot`() {
        val journal = CapturePhraseUndoHistory()
        journal.record("template-1", listOf("result-1", "original-1"), template(), template(shots = 1))
        journal.invalidateUndoForExistingCaptures(listOf("result-1", "original-1"))
        assertFalse(journal.canUndo(listOf("result-1", "original-1"), "template-1", null, template(shots = 1)))
        // Gallery changes never call deleted(), so phrase progress is untouched.
        assertFalse(journal.hasIncompleteDeletion())
        journal.record("template-1", listOf("result-2"), template(shots = 1), template(shots = 2))
        assertTrue(journal.canUndo(listOf("result-2"), "template-1", null, template(shots = 2)))
        assertFalse(journal.canUndo(listOf("original-1"), "template-1", null, template(shots = 1)))
        journal.clear()
        assertFalse(journal.canUndo(listOf("original-1"), "template-1", null, template(shots = 1)))
    }

    @Test fun `undo path stays associated with the exact shot`() {
        val journal = CapturePhraseUndoHistory()
        journal.record("template-1", listOf("shot-1-result", "shot-1-original"),
            template(), template(shots = 1), captureRelativePath = "Pictures/DZlog/FolderA/")
        journal.record("template-1", listOf("shot-2"),
            template(shots = 1), template(shots = 2), captureRelativePath = "Pictures/DZlog/FolderB/")
        assertEquals("Pictures/DZlog/FolderA/",
            journal.pathForUndo(listOf("shot-1-result", "shot-1-original")))
        assertEquals("Pictures/DZlog/FolderB/", journal.pathForUndo(listOf("shot-2")))
        assertNull(journal.pathForUndo(listOf("untracked")))
    }

    @Test fun cancelledOrStaleDialogCannotDeleteEvenAfterReopeningForTheSameShot() {
        val journal = CapturePhraseUndoHistory()
        val state = CameraUndoWarningState()
        val after = template(shots = 1)
        val pair = listOf("photo", "original")
        val path = "Pictures/DZlog/A/"
        journal.record("t", pair, template(), after, path)
        journal.record("t", listOf("other"), template(), after, path)
        val deletions = mutableListOf<List<String>>()
        var rejected = 0
        fun request(
            confirmation: PendingCameraUndoPathWarning? = null,
            uris: List<String> = pair,
            current: TableTemplateState = after,
        ) {
            state.request(
                uris = uris,
                savedPath = journal.pathForUndo(uris),
                currentPath = "Pictures/DZlog/B/",
                warningsEnabled = true,
                confirmed = confirmation,
                ready = { state.pending == null },
                canRestore = { journal.canUndo(uris, "t", null, current) },
                onChanged = { rejected++ },
                delete = { deletions.add(uris) },
            )
        }

        request()
        val cancelled = requireNotNull(state.pending)
        state.cancel(cancelled)
        assertNull(state.pending)
        assertTrue(journal.canUndo(pair, "t", null, after))
        request()
        val reopened = requireNotNull(state.pending)
        request(cancelled)
        assertSame(reopened, state.pending)
        request(reopened, uris = listOf("other"))
        assertEquals(1, rejected)
        request()
        request(requireNotNull(state.pending), current = template(shots = 2))
        assertEquals(2, rejected)
        assertTrue(deletions.isEmpty())

        request()
        val valid = requireNotNull(state.pending)
        request(valid)
        request(valid)
        assertEquals(listOf(pair), deletions)
        assertNull(state.pending)
        assertFalse(journal.hasIncompleteDeletion())
    }
}
