package com.dudoziworkshop.dzlog.feature.capture.policy

import com.dudoziworkshop.dzlog.domain.model.RotatingPhraseSet
import com.dudoziworkshop.dzlog.domain.model.TableCellDataType
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.phrase.CellPhraseProgress

/**
 * In-session undo journal. A capture may own several MediaStore outputs, but its
 * phrase progress must roll back exactly once after ALL outputs are deleted.
 * The journal never changes photographs or counter state.
 */
class CapturePhraseUndoHistory {
    data class Entry(
        val templateId: String,
        val captureRelativePath: String?,
        val initialUris: Set<String>,
        val before: Map<String, CellPhraseProgress>,
        val after: Map<String, CellPhraseProgress>,
        val phraseSetIds: Map<String, String?>,
        val followedPhraseBefore: Boolean = false,
        val projectId: String? = null,
        val everyOverrides: Map<String, Int?> = emptyMap(),
        val phraseSets: Map<String, RotatingPhraseSet> = emptyMap(),
    )

    private class Tracked(val entry: Entry) {
        val remainingUris = entry.initialUris.toMutableSet()
    }

    private val entries = mutableListOf<Tracked>()

    /** Invalidate just the affected shots. A gallery edit never rewinds the counter. */
    @Synchronized
    fun invalidateUndoForExistingCaptures(uris: Collection<String>) {
        if (uris.isEmpty()) return
        val changed = uris.toSet()
        entries.removeAll { tracked -> tracked.entry.initialUris.any(changed::contains) }
    }

    /** A folder relocation can preserve every MediaStore ID while changing its path. */
    @Synchronized
    fun invalidateMovedFolder(oldPath: String) {
        val folder = oldPath.trimEnd('/')
        if (folder.isBlank()) return
        entries.removeAll { tracked ->
            val path = tracked.entry.captureRelativePath?.trimEnd('/') ?: return@removeAll false
            path == folder || path.startsWith("$folder/")
        }
    }

    @Synchronized
    fun record(
        templateId: String?,
        uris: Collection<String>,
        before: TableTemplateState,
        after: TableTemplateState,
        captureRelativePath: String? = null,
        followedPhraseBefore: Boolean = false,
        projectId: String? = null,
    ) {
        if (templateId.isNullOrBlank()) return
        val normalized = uris.filter { it.isNotBlank() }.toSet()
        if (normalized.isEmpty()) return
        val beforeCells = before.cells.associateBy { it.cellId }
        val afterCells = after.cells.associateBy { it.cellId }
        val keys = afterCells.keys.filter { id ->
            afterCells[id]?.dataType == TableCellDataType.ROTATING_TEXT &&
                beforeCells[id]?.dataType == TableCellDataType.ROTATING_TEXT
        }
        fun states(cells: Map<String, com.dudoziworkshop.dzlog.domain.model.TableCellState>) =
            keys.associateWith { id ->
                val cell = requireNotNull(cells[id])
                CellPhraseProgress(cell.phraseIndex, cell.phraseCompletedShots)
            }

        val setIds = keys.associateWith { afterCells[it]?.phraseSetId }
        val referenced = setIds.values.filterNotNull().toSet()
        entries.removeAll { it.entry.initialUris.any(normalized::contains) }
        entries.add(Tracked(Entry(
            templateId = templateId,
            captureRelativePath = captureRelativePath,
            followedPhraseBefore = followedPhraseBefore,
            projectId = projectId,
            initialUris = normalized,
            before = states(beforeCells),
            after = states(afterCells),
            phraseSetIds = setIds,
            everyOverrides = keys.associateWith { afterCells[it]?.everyOverride },
            phraseSets = after.phraseSets.filter { it.id in referenced }.associateBy { it.id },
        )))
        // A camera session retains at most a bounded number of undoable shots.
        if (entries.size > 256) entries.removeAt(0)
    }

    // Android 10 may retry a single output after a partial permission grant.
    // Every URI in a retry must still belong to the same live capture.
    private fun trackedFor(uris: Collection<String>): Tracked? {
        if (uris.isEmpty() || uris.any(String::isBlank)) return null
        return entries.lastOrNull { it.remainingUris.containsAll(uris) }
    }

    @Synchronized
    fun pathForUndo(uris: Collection<String>): String? =
        trackedFor(uris)?.entry?.captureRelativePath

    @Synchronized
    fun canUndo(uris: Collection<String>, activeTemplateId: String?): Boolean =
        activeTemplateId != null && trackedFor(uris)?.entry?.templateId == activeTemplateId

    /** Check the current catalog before asking MediaStore to delete any output. */
    @Synchronized
    fun canUndo(
        uris: Collection<String>,
        activeTemplateId: String?,
        activeProjectId: String?,
        current: TableTemplateState,
    ): Boolean {
        val entry = trackedFor(uris)?.entry ?: return false
        return entry.templateId == activeTemplateId && entry.projectId == activeProjectId &&
            matchesProgress(current, entry)
    }

    /**
     * Called for confirmed deleted URIs. Partial deletion keeps the original
     * phrase progress and the record until every output has been removed.
     */
    @Synchronized
    fun deleted(uris: Collection<String>): Entry? {
        val tracked = trackedFor(uris) ?: return null
        tracked.remainingUris.removeAll(uris.toSet())
        return tracked.entry.takeIf { tracked.remainingUris.isEmpty() }
    }

    /** A partially deleted capture cannot safely advance to another shutter. */
    @Synchronized
    fun hasIncompleteDeletion(): Boolean =
        entries.any { it.remainingUris.size < it.entry.initialUris.size && it.remainingUris.isNotEmpty() }

    private fun matchesProgress(current: TableTemplateState, entry: Entry): Boolean {
        val cellMap = current.cells.associateBy { it.cellId }
        val sets = current.phraseSets.associateBy { it.id }
        return entry.after.all { (id, expected) ->
            val cell = cellMap[id] ?: return@all false
            val setId = entry.phraseSetIds[id]
            cell.dataType == TableCellDataType.ROTATING_TEXT &&
                cell.phraseSetId == setId &&
                cell.everyOverride == entry.everyOverrides[id] &&
                (setId == null || sets[setId] == entry.phraseSets[setId]) &&
                cell.phraseIndex == expected.index &&
                cell.phraseCompletedShots == expected.completedShots
        }
    }

    /** Restore only phrase cells; do not overwrite the latest filename/counter/template settings. */
    fun restore(current: TableTemplateState, entry: Entry): TableTemplateState? {
        if (!matchesProgress(current, entry)) return null
        return current.copy(cells = current.cells.map { cell ->
            val previous = entry.before[cell.cellId]
            if (previous == null) cell else cell.copy(
                phraseIndex = previous.index,
                phraseCompletedShots = previous.completedShots,
            )
        })
    }

    @Synchronized
    fun acknowledgeRestored(entry: Entry) {
        entries.removeAll { it.entry === entry }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
