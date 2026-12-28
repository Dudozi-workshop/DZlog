package com.dudoziworkshop.dzlog.ui.table.mock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialDemoProgress
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialLocation
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import com.dudoziworkshop.dzlog.feature.help.ui.tutorialTarget
import com.dudoziworkshop.dzlog.ui.common.DDZCellTypeIcons
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import com.dudoziworkshop.dzlog.ui.theme.DDZTypography
import com.dudoziworkshop.dzlog.ui.theme.EditorCategoryTone

internal val MockRuleSourceType.tone get() = when (this) {
    MockRuleSourceType.CELL -> EditorCategoryTone.LINK
    MockRuleSourceType.MANUAL -> EditorCategoryTone.TEXT
    MockRuleSourceType.DATE -> EditorCategoryTone.DATE
    MockRuleSourceType.TIME -> EditorCategoryTone.TIME
    MockRuleSourceType.ROTATING_TEXT -> EditorCategoryTone.NEUTRAL
}

internal val MockRuleSourceType.icon get() = when (this) {
    MockRuleSourceType.CELL -> Icons.Filled.GridView
    MockRuleSourceType.MANUAL -> DDZCellTypeIcons.Text
    MockRuleSourceType.DATE -> DDZCellTypeIcons.Date
    MockRuleSourceType.TIME -> DDZCellTypeIcons.Time
    MockRuleSourceType.ROTATING_TEXT -> DDZCellTypeIcons.RotatingText
}

@Composable
internal fun RuleChip(
    label: String, tone: EditorCategoryTone, icon: ImageVector, modifier: Modifier = Modifier,
    enabled: Boolean = true, highlight: Boolean = false, description: String = label,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val ink = if (enabled) tone.ink else DDZColor.TextDisabled
    Row(
        modifier = modifier.clip(shape)
            .background(if (enabled) tone.surface else DDZColor.Background)
            .border(BorderStroke(if (highlight) 2.dp else 1.dp, if (highlight) tone.ink else tone.border), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description }
            .heightIn(min = 42.dp).padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = ink)
        Text(label, color = ink, style = DDZTypography.Secondary, fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun RuleTabs(
    file: Boolean, count: Int, capacity: Int, canImport: Boolean,
    onTab: (Boolean) -> Unit, onImport: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().background(DDZColor.SurfaceSoft, RoundedCornerShape(13.dp)).padding(3.dp)) {
        listOf(true, false).forEach { tab ->
            val active = file == tab
            val ink = if (active) DDZColor.SelectionEmphasis else DDZColor.TextSecondary
            Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                .background(if (active) DDZColor.Surface else DDZColor.SurfaceSoft)
                .semantics { selected = active }
                .clickable { if (!active) onTab(tab) }.heightIn(min = 42.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Icon(if (tab) Icons.Filled.Description else Icons.Filled.Folder, null, Modifier.size(16.dp), tint = ink)
                Text(if (tab) "파일명" else "폴더", style = DDZTypography.Secondary, color = ink,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text((if (file) "파일명 구성" else "폴더 구성") + "  $count / $capacity",
            Modifier.weight(1f), style = DDZTypography.Secondary, fontWeight = FontWeight.SemiBold,
            color = DDZColor.TextPrimary)
        Row(Modifier.clickable(enabled = canImport, onClick = onImport).heightIn(min = 42.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val ink = if (canImport) DDZColor.SelectionEmphasis else DDZColor.TextDisabled
            Icon(Icons.Filled.ContentCopy, null, Modifier.size(15.dp), tint = ink)
            Text(if (file) "폴더에서 가져오기" else "파일명에서 가져오기", style = DDZTypography.Caption, color = ink)
        }
    }
}

/** Bounds stay fixed for the gesture. Commit a single history entry when the user drops. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleBlocks(
    items: List<MockRuleItem>, values: List<String>, file: Boolean, counter: String,
    photoOnly: Boolean = false,
    onEdit: (Int) -> Unit, onMove: (Int, Int) -> Unit, onCounter: () -> Unit,
) {
    val bounds = remember(items) { mutableMapOf<Int, Rect>() }
    val guide = LocalTutorialLocation.current
    val demo = LocalTutorialReadOnly.current && guide?.areaId == "saving" &&
        guide.pageId == "filename/order" && items.size > 1
    val wave = if (demo) kotlin.math.sin(LocalTutorialDemoProgress.current * kotlin.math.PI).toFloat() else 0f
    var dragging by remember(items) { mutableIntStateOf(-1) }
    var target by remember(items) { mutableIntStateOf(-1) }
    var delta by remember(items) { mutableStateOf(Offset.Zero) }
    val move by rememberUpdatedState(onMove)
    val shape = RoundedCornerShape(16.dp)
    val previewKey = if (file) "saving.preview.현재 파일명" else "saving.preview.현재 저장 위치"
    BoxWithConstraints(Modifier.fillMaxWidth().tutorialTarget(previewKey)
        .background(DDZColor.Surface, shape).border(1.dp, DDZColor.Border, shape).padding(11.dp)) {
        val compact = maxWidth < 300.dp
        val maxChip = maxWidth - 15.dp
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!file) Text("Pictures/DZlog/", style = DDZTypography.Caption, color = DDZColor.TextSecondary)
            FlowRow(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (items.isEmpty()) Text(if (file) "DZlog_" else "기본 폴더에 저장돼요.",
                    Modifier.padding(vertical = 10.dp), style = DDZTypography.Secondary, color = DDZColor.TextSecondary)
                items.forEachIndexed { index, item ->
                    val type = item.sourceType
                    val value = values[index].ifBlank { "빈 값" }
                    val first = index == 0
                    Row(Modifier.zIndex(if (dragging == index) 1f else 0f),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.onGloballyPositioned { bounds[index] = it.boundsInRoot() }
                            .then(if (first) Modifier.tutorialTarget("saving.rules.first") else Modifier)) {
                            RuleChip(value, type.tone, type.icon,
                                modifier = Modifier.widthIn(max = maxChip)
                                    .then(if (first) Modifier.tutorialTarget("saving.rules.handle") else Modifier)
                                    .pointerInput(items, index) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                dragging = index
                                                target = index
                                                delta = Offset.Zero
                                            },
                                            onDragCancel = { dragging = -1; target = -1 },
                                            onDragEnd = {
                                                val end = target
                                                dragging = -1
                                                target = -1
                                                if (end >= 0 && end != index) move(index, end)
                                            },
                                        ) { change, amount ->
                                            change.consume()
                                            delta += amount
                                            val center = bounds[index]?.center ?: return@detectDragGesturesAfterLongPress
                                            target = bounds.minByOrNull {
                                                (it.value.center - center - delta).getDistanceSquared()
                                            }?.key ?: index
                                        }
                                    }.graphicsLayer {
                                        val movement = when {
                                            dragging == index -> delta
                                            demo && index < 2 -> {
                                                val from = bounds[index]?.center
                                                val to = bounds[1 - index]?.center
                                                if (from != null && to != null) (to - from) * wave else Offset.Zero
                                            }
                                            else -> Offset.Zero
                                        }
                                        translationX = movement.x
                                        translationY = movement.y
                                        alpha = if (dragging == index) 0.82f else 1f
                                    },
                                highlight = target == index,
                                description = "${index + 1}번째 · ${type.label} · $value",
                            ) { onEdit(index) }
                        }
                        if (file || index < items.lastIndex) Text(if (file) "_" else "/",
                            Modifier.padding(horizontal = if (compact) 1.dp else 3.dp),
                            style = DDZTypography.Caption, color = DDZColor.TextSecondary)
                    }
                }
                if (file) Row(verticalAlignment = Alignment.CenterVertically) {
                    RuleChip(counter, EditorCategoryTone.NEUTRAL, DDZCellTypeIcons.AutoNumber,
                        description = "자동번호 $counter", onClick = onCounter)
                    Text(if (photoOnly) "_표.jpg" else ".jpg", style = DDZTypography.Caption, color = DDZColor.TextSecondary)
                }
            }
        }
    }
    Text(if (items.isEmpty()) "아래 표에서 원하는 순서로 셀을 눌러요." else "블록을 눌러 편집하고 길게 끌어 순서를 바꿔요.",
        color = DDZColor.TextSecondary, style = DDZTypography.Caption)
}

// The anchor cell of a merge spans its columns. Covered cells never become references.
@Composable
internal fun RuleCellGrid(
    cells: List<TableEditorCellUiModel>, rows: Int, cols: Int,
    items: List<MockRuleItem>, capacity: Int, replacing: Boolean = false,
    onCell: (TableEditorCellUiModel) -> Unit,
) {
    val link = EditorCategoryTone.LINK
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, DDZColor.Border, shape)
        .background(DDZColor.Border).padding(1.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                var col = 0
                while (col < cols) {
                    val cell = cells.getOrNull(row * cols + col)
                    val span = if (cell == null || cell.isCovered) 1 else cell.colSpan.coerceIn(1, cols - col)
                    val positions = linkedPositions(items, cell?.domainCellId)
                    val active = positions.isNotEmpty()
                    val enabled = linkedRuleItemFromCell(cell) != null && (replacing || active || items.size < capacity)
                    val label = when {
                        cell == null || cell.isCovered -> ""
                        else -> (cell.previewValue ?: cell.value).ifBlank { "빈 셀" }
                    }
                    val description = "${row + 1}행 ${col + 1}열 $label" +
                        if (active) " · 연결 순서 " + positions.joinToString(", ") else ""
                    Row(Modifier.weight(span.toFloat()).fillMaxHeight().heightIn(min = 42.dp)
                        .background(when {
                            active -> link.surface
                            !enabled -> DDZColor.SurfaceSoft
                            else -> DDZColor.Surface
                        })
                        .clickable(enabled = enabled) { cell?.let(onCell) }
                        .semantics { selected = active; contentDescription = description }
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(label, Modifier.weight(1f), style = DDZTypography.Secondary,
                            color = when {
                                active -> link.ink
                                enabled -> DDZColor.TextPrimary
                                else -> DDZColor.TextSecondary
                            }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (active) Text(positions.joinToString("·"),
                            Modifier.background(link.ink, RoundedCornerShape(5.dp)).padding(horizontal = 4.dp),
                            style = DDZTypography.Caption, fontSize = 11.sp, color = DDZColor.Surface)
                    }
                    col += span
                }
            }
        }
    }
}
