package com.dudoziworkshop.dzlog.ui.camera.state

import com.dudoziworkshop.dzlog.domain.model.*
import com.dudoziworkshop.dzlog.domain.table.applyPatch
import com.dudoziworkshop.dzlog.domain.table.TableResolver
import com.dudoziworkshop.dzlog.feature.counter.core.CounterRequest
import com.dudoziworkshop.dzlog.feature.counter.core.CounterRequestResolver
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.util.Date

class CameraDerivedStateTest {
    private val now = Date.from(Instant.parse("2026-10-09T13:05:00Z"))
    private val template = TableTemplateState(1, 1, listOf(TableCellState(0, 0, rawText = "오징어")),
        fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
            if (it == 0) TableEditorSlotDraft("MANUAL", "이름", manualText = "T1") else null
        }, pathSlotDrafts = listOf(TableEditorSlotDraft("MANUAL", "폴더", manualText = "실험")))

    private fun state(t: TableTemplateState = template, mode: SaveMode = SaveMode.BOTH,
        request: CounterRequest? = null, next: Int? = 42, time: Date = now,
        pathScope: Boolean = true, nameScope: Boolean = true, cursor: Int = 1) = computeCameraDerivedState(
        tableTemplateState = t, now = time, counterDigits = 0, phraseProgressCounter = cursor,
        includePathInCounterScope = pathScope, includeFilenameInCounterScope = nameScope,
        saveMode = mode, syncedNextCounter = next, syncedRequest = request,
        tableResolver = TableResolver())

    private fun request(t: TableTemplateState = template, mode: SaveMode = SaveMode.BOTH,
        time: Date = now, pathScope: Boolean = true, nameScope: Boolean = true, cursor: Int = 1): CounterRequest {
        val pre = state(t, mode, time = time, pathScope = pathScope, nameScope = nameScope, cursor = cursor).captureScopeState
        return CounterRequestResolver.fromCamera(mode, pre.counterScope.relativePathKey,
            pre.counterScope.streamPrefix, pre.scanPrefix, pathScope, nameScope)
    }

    @Test fun floatingManualCountChangesPreviewWithoutMutatingStoredState() {
        val base = state(request = request(), next = 104)
        val previous = computeCameraManualStepPreview(
            base = base, template = template, offset = -2, now = now,
            counterDigits = 0, phraseProgressCounter = 1,
            includePathInCounterScope = true, includeFilenameInCounterScope = true,
            saveMode = SaveMode.BOTH, tableResolver = TableResolver(),
        )
        assertEquals(102, previous.displayCounter)
        assertEquals("T1_102.jpg", previous.topDisplayName)
        assertEquals(104, base.displayCounter)
        assertEquals("T1_104.jpg", base.topDisplayName)
        assertSame(base, computeCameraManualStepPreview(
            base = base, template = template, offset = 0, now = now,
            counterDigits = 0, phraseProgressCounter = 1,
            includePathInCounterScope = true, includeFilenameInCounterScope = true,
            saveMode = SaveMode.BOTH, tableResolver = TableResolver(),
        ))
    }

    @Test fun floatingCountRecomputesPhraseBasedFolderAndFilenameInOneSnapshot() {
        val cell = TableCellState(0, 0, cellId = "phrase-1",
            dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = "p")
        val phrases = template.copy(
            cells = listOf(cell),
            phraseSets = listOf(RotatingPhraseSet("p", "시험", listOf("A", "B"), defaultEvery = 1)),
            fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
                if (it == 0) TableEditorSlotDraft("CELL", "시료", cellId = cell.cellId) else null
            },
            pathSlotDrafts = listOf(TableEditorSlotDraft("CELL", "시료", cellId = cell.cellId)),
        )
        val base = state(phrases, request = request(phrases), next = 104)
        val shifted = computeCameraManualStepPreview(
            base = base, template = phrases, offset = -1, now = now,
            counterDigits = 0, phraseProgressCounter = 1,
            includePathInCounterScope = true, includeFilenameInCounterScope = true,
            saveMode = SaveMode.BOTH, tableResolver = TableResolver(),
        )
        assertEquals("B_1.jpg", shifted.finalCapturePreview!!.displayName)
        assertEquals(1, shifted.displayCounter)
        assertEquals("Pictures/DZlog/B/", shifted.finalCapturePreview!!.relativePathPreview)
        assertEquals("A_104.jpg", base.topDisplayName)
        assertEquals(0, shifted.finalCapturePreview!!.tablePatch.phraseProgressByCellId["phrase-1"]?.index)
        assertEquals(0, phrases.cells.single().phraseIndex)
    }

    @Test fun manualStepsAndReservedShotsFollowPhraseInFilenameFolderOrTable() {
        val cell = TableCellState(0, 0, cellId = "phrase", dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = "p")
        val phrases = template.copy(cells = listOf(cell),
            phraseSets = listOf(RotatingPhraseSet("p", "시료", listOf("아", "오", "이"), defaultEvery = 2)))
        val slot = TableEditorSlotDraft("CELL", "문구", cellId = cell.cellId)
        fun preview(t: TableTemplateState, offset: Int, follow: Boolean = false) =
            computeCameraManualStepPreview(state(t, request = request(t), next = 7), t, offset, now,
                0, 1, true, true, SaveMode.BOTH, TableResolver(), follow).finalCapturePreview!!
        for (t in listOf(phrases, phrases.copy(pathSlotDrafts = listOf(slot)), phrases.copy(fileNameSlotDrafts = listOf(slot)))) {
            val reversed = preview(t.copy(cells = listOf(cell.copy(phraseIndex = 1))), -1)
            assertEquals("아", reversed.resolvedCells.single().resolvedText)
            assertEquals(2, reversed.usedCounter)
            val shot = preview(t, 2)
            assertEquals("오", shot.resolvedCells.single().resolvedText)
            assertEquals(1, shot.usedCounter)
            assertTrue(shot.displayName.endsWith("_1.jpg"))
            if (t.pathSlotDrafts == listOf(slot)) assertEquals("Pictures/DZlog/오/", shot.relativePathPreview)
            if (t.fileNameSlotDrafts == listOf(slot)) assertEquals("오_1.jpg", shot.displayName)
            val after = t.applyPatch(shot.tablePatch)
            val second = preview(after, 0, follow = true)
            assertEquals("오", second.resolvedCells.single().resolvedText)
            assertEquals(2, second.usedCounter)
            val third = preview(after.applyPatch(second.tablePatch), 0, follow = true)
            assertEquals("이", third.resolvedCells.single().resolvedText)
            assertEquals(1, third.usedCounter)
            assertEquals(1, preview(t, 6).usedCounter)
            assertEquals(2, preview(t, -1).usedCounter)
            assertEquals(7, preview(t, 0).usedCounter)
        }
    }

    @Test fun secondPhraseBoundaryAlsoRestartsCounterAndContinuousModeKeepsCounting() {
        val slow = TableCellState(0, 0, cellId = "slow", dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = "slow")
        val fast = slow.copy(colIndex = 1, cellId = "fast", phraseSetId = "fast")
        val t = template.copy(cols = 2, cells = listOf(slow, fast),
            phraseSets = listOf(RotatingPhraseSet("slow", "", listOf("X", "Y"), defaultEvery = 4),
                RotatingPhraseSet("fast", "", listOf("아", "오", "이"), defaultEvery = 2)),
            fileNameSlotDrafts = listOf(slow, fast).map { TableEditorSlotDraft("CELL", "문구", cellId = it.cellId) })
        fun name(t: TableTemplateState, offset: Int) = computeCameraManualStepPreview(
            state(t, request = request(t), next = 1), t, offset, now, 0, 1, true, true, SaveMode.BOTH, TableResolver()
        ).topDisplayName
        assertEquals("X_오_1.jpg", name(t, 2))
        assertEquals("X_아_2.jpg", name(t, 1))
        val continuous = t.copy(phraseSets = t.phraseSets.map {
            it.copy(counterProgressMode = RotatingCounterProgressMode.CONTINUOUS)
        })
        assertEquals("X_오_3.jpg", name(continuous, 2))
    }

    @Test fun mixedIntervalsKeepCounterWatermarkAndNameInStepAcrossBothDirections() {
        val phrase = TableCellState(0, 0, cellId = "p", dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = "p")
        val counter = TableCellState(0, 1, cellId = "n", dataType = TableCellDataType.COUNTER)
        val t = template.copy(cols = 2, cells = listOf(phrase, counter),
            phraseSets = listOf(RotatingPhraseSet("p", "시료", listOf("아", "오", "이"),
                itemEveryOverrides = listOf(2, 3, 1))),
            fileNameSlotDrafts = listOf(TableEditorSlotDraft("CELL", "문구", cellId = "p")))
        val expected = listOf("아_1", "아_2", "오_1", "오_2", "오_3", "이_1")
        val base = state(t, request = request(t), next = 9)
        for (step in -12..12) {
            if (step == 0) continue
            val result = computeCameraManualStepPreview(base, t, step, now, 0, 1, true, true,
                SaveMode.BOTH, TableResolver()).finalCapturePreview!!
            val name = expected[Math.floorMod(step, expected.size)]
            assertEquals("$name.jpg", result.displayName)
            assertEquals(name.substringAfter("_"), result.resolvedCells.single { it.id == "n" }.resolvedText)
            assertEquals(result.usedCounter + 1, result.tablePatch.updatesByCellId["n"]?.toInt())
        }
        assertEquals(9, base.displayCounter)
    }

    @Test fun matchingReadEnablesFinalNameAndCounter() {
        val result = state(request = request())
        assertEquals(42, result.displayCounter)
        assertEquals("T1_42.jpg", result.topDisplayName)
        assertEquals("Pictures/DZlog/실험/", result.finalCapturePreview!!.relativePathPreview)
    }

    @Test fun pendingReadCannotUseOldCounter() {
        assertNull(state().finalCapturePreview)
        assertEquals("T1.jpg", state().topDisplayName)
        assertNull(state(request = request(), next = null).finalCapturePreview)
    }

    @Test fun folderChangeWaitsForItsOwnRead() {
        val changed = template.copy(pathSlotDrafts = listOf(TableEditorSlotDraft("MANUAL", "폴더", manualText = "새폴더")))
        assertNull(state(changed, request = request()).finalCapturePreview)
        assertEquals("Pictures/DZlog/새폴더/", state(changed, request = request(changed)).finalCapturePreview!!.relativePathPreview)
    }

    @Test fun filenameChangeWaitsForItsOwnRead() {
        val changed = template.copy(fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
            if (it == 0) TableEditorSlotDraft("MANUAL", "이름", manualText = "T2") else null
        })
        assertNull(state(changed, request = request()).finalCapturePreview)
        assertEquals("T2_42.jpg", state(changed, request = request(changed)).topDisplayName)
    }

    @Test fun everySaveModeChangeWaitsForItsOwnRead() {
        for (old in SaveMode.entries) for (new in SaveMode.entries) {
            val result = state(mode = new, request = request(mode = old))
            if (old == new) assertNotNull(result.finalCapturePreview) else assertNull(result.finalCapturePreview)
        }
    }

    @Test fun scopeOptionChangeCannotUsePreviousRead() {
        assertNull(state(request = request(), pathScope = false).finalCapturePreview)
        assertNull(state(request = request(), nameScope = false).finalCapturePreview)
    }

    @Test fun timeFormatSlotBoundaryWaitsForNewRead() {
        val timed = template.copy(fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
            if (it == 0) TableEditorSlotDraft("FORMAT", "시간", formatType = "TIME", formatPattern = "HHmm") else null
        })
        val later = Date(now.time + 60_000L)
        assertNull(state(timed, request = request(timed), time = later).finalCapturePreview)
        assertNotNull(state(timed, request = request(timed, time = later), time = later).finalCapturePreview)
    }

    @Test fun sameRequestKeepsOptimisticAdvanceAndUndoReadback() {
        val read = request()
        assertEquals(43, state(request = read, next = 43).displayCounter)
        assertEquals(42, state(request = read, next = 42).displayCounter)
    }

    @Test fun rotatingPhraseChangeWaitsAndKeepsTableNameAndPathTogether() {
        val phrase = TableCellState(0, 0, dataType = TableCellDataType.ROTATING_TEXT, phraseSetId = "phrases")
        val phrases = template.copy(cells = listOf(phrase),
            phraseSets = listOf(RotatingPhraseSet("phrases", "시료", listOf("오징어", "새우"))),
            fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
                if (it == 0) TableEditorSlotDraft("CELL", "시료", cellId = phrase.cellId) else null
            }, pathSlotDrafts = listOf(TableEditorSlotDraft("CELL", "시료", cellId = phrase.cellId)))
        val changed = phrases.copy(cells = listOf(phrase.copy(phraseIndex = 1)))
        assertNull(state(changed, request = request(phrases)).finalCapturePreview)
        val result = state(changed, request = request(changed), cursor = 2).finalCapturePreview!!
        assertEquals("새우", result.resolvedCells.single().resolvedText)
        assertEquals("새우_42.jpg", result.displayName)
        assertEquals("Pictures/DZlog/새우/", result.relativePathPreview)
        assertEquals(2, result.nextPhraseProgressCursor)
    }

    @Test fun dateFormatSlotChangeWaitsForTheNewDayRead() {
        val dated = template.copy(fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
            if (it == 0) TableEditorSlotDraft("FORMAT", "날짜", formatType = "DATE", formatPattern = "yyyyMMdd") else null
        })
        val later = Date(now.time + 86_400_000L)
        assertNull(state(dated, request = request(dated), time = later).finalCapturePreview)
        val result = state(dated, request = request(dated, time = later), time = later).finalCapturePreview!!
        assertTrue(result.displayName.endsWith("_42.jpg"))
        assertNotEquals(state(dated, request = request(dated)).topDisplayName, result.displayName)
    }

    @Test fun quickDraftEditsKeepCameraSnapshotAndRequireTheDraftsOwnCounterRead() {
        val sourceCell = template.cells.single()
        val linked = template.copy(
            fileNameSlotDrafts = List(FILE_NAME_SLOT_COUNT) {
                if (it == 0) TableEditorSlotDraft("CELL", "셀", cellId = sourceCell.cellId) else null
            },
            pathSlotDrafts = listOf(TableEditorSlotDraft("CELL", "셀", cellId = sourceCell.cellId)))
        val cameraRequest = request(linked)
        val original = state(linked, request = cameraRequest)
        val draft = com.dudoziworkshop.dzlog.feature.table.policy.updateQuickCellValues(
            linked, mapOf(sourceCell.cellId to "새우"))
        assertNull(state(draft, request = cameraRequest).displayCounter)
        val preview = state(draft, request = request(draft), next = 7)
        assertEquals("새우_7.jpg", preview.topDisplayName)
        assertEquals("Pictures/DZlog/새우/", preview.finalCapturePreview!!.relativePathPreview)
        assertEquals(original.topDisplayName, state(linked, request = cameraRequest).topDisplayName)
        assertEquals(original.displayCounter, state(linked, request = cameraRequest).displayCounter)
        assertEquals("오징어", linked.cells.single().rawText)
    }
}
