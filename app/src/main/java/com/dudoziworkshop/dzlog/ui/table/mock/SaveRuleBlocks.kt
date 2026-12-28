package com.dudoziworkshop.dzlog.ui.table.mock

/** While the counter is synchronizing a final numeric component can be a date, time or manual text. */
internal fun ruleCounterLabel(displayName: String, usedCounter: Int?): String {
    if (usedCounter == null) return "…"
    val suffix = displayName.substringBeforeLast('.').substringAfterLast('_', "")
    return if (suffix.toIntOrNull() == usedCounter) suffix else usedCounter.toString()
}

/** Visible positions are compact, one-based, and refer to a cell ID, never the displayed text. */
internal fun linkedPositions(items: List<MockRuleItem>, id: String?): List<Int> =
    if (id.isNullOrBlank()) emptyList() else items.mapIndexedNotNull { index, item ->
        (index + 1).takeIf { item.sourceType == MockRuleSourceType.CELL && item.cellId == id }
    }

internal fun toggleRuleCell(
    items: List<MockRuleItem>, cell: TableEditorCellUiModel?, capacity: Int,
): List<MockRuleItem> {
    val linked = linkedRuleItemFromCell(cell) ?: return items
    val existing = linkedPositions(items, linked.cellId).lastOrNull()
    return when {
        existing != null -> items.filterIndexed { i, _ -> i != existing - 1 }
        items.size < capacity -> items + linked
        else -> items
    }
}

/** For both a pending preview and confirmation. Index == size appends a new component. */
internal fun updateRuleSlots(
    slots: List<MockRuleItem?>, index: Int, item: MockRuleItem,
): List<MockRuleItem?> {
    val items = slots.filterNotNull()
    if (index !in slots.indices || index > items.size) return slots
    return List(slots.size) { if (it == index) item else items.getOrNull(it) }
}

internal fun moveRule(items: List<MockRuleItem>, from: Int, to: Int): List<MockRuleItem> {
    if (from !in items.indices || to !in items.indices || from == to) return items
    return items.toMutableList().apply { add(to, removeAt(from)) }
}

internal fun appendSelectedRules(
    items: List<MockRuleItem>, source: List<MockRuleItem>, indices: List<Int>,
    capacity: Int, validCellIds: Set<String>,
): List<MockRuleItem> {
    if (indices.size + items.size > capacity || indices.distinct().size != indices.size) return items
    val copied = indices.map { index ->
        val item = source.getOrNull(index) ?: return items
        if (item.sourceType == MockRuleSourceType.CELL && item.cellId !in validCellIds) return items
        item
    }
    return items + copied
}
