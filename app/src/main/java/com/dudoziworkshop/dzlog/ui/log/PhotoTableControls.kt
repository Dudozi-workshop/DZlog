package com.dudoziworkshop.dzlog.ui.log

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dudoziworkshop.dzlog.domain.model.*
import com.dudoziworkshop.dzlog.feature.table.policy.*
import com.dudoziworkshop.dzlog.ui.camera.controls.CameraQuickAutoValueEditor
import com.dudoziworkshop.dzlog.ui.camera.controls.CameraQuickPhraseConflictDialog
import com.dudoziworkshop.dzlog.ui.common.input.decimalInputOrPrevious
import com.dudoziworkshop.dzlog.ui.table.mock.TableEditorStylePanel
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun PhotoTablePreview(
    photo: PhotoSource, scene: PhotoTableScene, history: PhotoHistory,
    modifier: Modifier, select: (String) -> Unit,
) {
    val currentScene by rememberUpdatedState(scene)
    val currentSelect by rememberUpdatedState(select)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(photo.width.toFloat() / photo.height)) {
            Image(remember(photo) { photo.bitmap.asImageBitmap() }, "사진", Modifier.matchParentSize(),
                contentScale = ContentScale.FillBounds)
            Canvas(Modifier.matchParentSize()
                .pointerInput(photo) {
                    detectTapGestures { point ->
                        currentScene.cellAt(point.x * photo.width / size.width,
                            point.y * photo.height / size.height)?.let(currentSelect)
                    }
                }
                .pointerInput(photo) {
                    // The gesture detector handles touch slop so an ordinary cell tap stays a tap.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        history.finishGesture()
                        do {
                            val event = awaitPointerEvent()
                        } while (event.changes.any { it.pressed })
                        history.finishGesture()
                    }
                }
                .pointerInput(photo) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val rect = currentScene.bounds
                        val freeX = size.width * (1f - rect.width() / photo.width)
                        val freeY = size.height * (1f - rect.height() / photo.height)
                        val draft = history.current
                        history.change(draft.copy(placement = draft.placement.move(
                            pan.x / freeX.coerceAtLeast(1f),
                            pan.y / freeY.coerceAtLeast(1f), zoom,
                        )), "drag")
                    }
                }) {
                val canvas = drawContext.canvas.nativeCanvas
                val saved = canvas.save()
                try {
                    canvas.scale(size.width / scene.width, size.height / scene.height)
                    scene.draw(canvas)
                } finally { canvas.restoreToCount(saved) }
            }
        }
    }
}

@Composable
internal fun PhotoTableControls(
    history: PhotoHistory, tab: Int, cell: TableCellState?, cells: List<TableCellState>,
    time: Date, modifier: Modifier, select: (String) -> Unit,
) {
    val draft = history.current
    if (tab == 2) {
        TableEditorStylePanel(draft.style, { history.change(history.current.copy(style = it)) }, modifier)
        return
    }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 4.dp)) {
        if (tab == 1) {
            val place = draft.placement
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("표 크기", fontSize = 13.sp)
                Slider(value = place.scale, valueRange = .15f.. .95f, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    onValueChange = { scale ->
                        history.change(history.current.copy(placement = place.copy(scale = scale)), "size")
                    }, onValueChangeFinished = history::finishGesture)
                Text("${(place.scale * 100).roundToInt()}%", fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("좌상" to (0f to 0f), "우상" to (1f to 0f), "중앙" to (.5f to .5f),
                    "좌하" to (0f to 1f), "우하" to (1f to 1f)).forEach { (label, xy) ->
                    TextButton(modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp),
                        onClick = { history.change(draft.copy(placement = place.copy(x = xy.first, y = xy.second))) }) {
                        Text(label, color = DDZColor.SelectedDark)
                    }
                }
            }
            Text("사진 위에서 표를 끌거나 두 손가락으로 크기를 조절하세요.",
                color = DDZColor.TextSecondary, fontSize = 12.sp)
        } else if (cell != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { adjacentQuickCellId(cells, cell.cellId, -1)?.let(select) },
                    enabled = cells.size > 1) { Icon(Icons.Default.KeyboardArrowLeft, "이전 셀") }
                Box(Modifier.weight(1f), Alignment.Center) {
                    Text(quickCellPosition(cell) + "  ·  " + (cells.indexOf(cell) + 1) + " / " + cells.size,
                        fontSize = 13.sp, color = DDZColor.TextSecondary)
                }
                IconButton(onClick = { adjacentQuickCellId(cells, cell.cellId, 1)?.let(select) },
                    enabled = cells.size > 1) { Icon(Icons.Default.KeyboardArrowRight, "다음 셀") }
            }
            key(cell.cellId, cell.dataType) {
                when (cell.dataType) {
                    TableCellDataType.TEXT, TableCellDataType.NUMBER -> {
                        val number = cell.dataType == TableCellDataType.NUMBER
                        val value = if (number) cell.numberDraft ?: cell.rawText else cell.rawText
                        OutlinedTextField(value, onValueChange = { text ->
                            val accepted = if (number) decimalInputOrPrevious(text, value) else text
                            val current = history.current
                            history.change(current.copy(table = updateQuickCellValues(current.table,
                                mapOf(cell.cellId to accepted))), "input-" + cell.cellId)
                        }, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
                            label = { Text(if (number) "숫자" else "텍스트") }, maxLines = 3)
                    }
                    TableCellDataType.COUNTER -> Text("이 사진의 번호는 저장설정에서 바꿀 수 있어요.",
                        fontSize = 13.sp, color = DDZColor.TextSecondary)
                    else -> PhotoAutoCell(cell, draft.table, time) { table -> history.change(draft.copy(table = table)) }
                }
            }
        }
    }
}

@Composable
private fun PhotoAutoCell(cell: TableCellState, table: TableTemplateState, time: Date, apply: (TableTemplateState) -> Unit) {
    var pending by remember { mutableStateOf<QuickPhrasePeriodEdit?>(null) }
    val id = cell.cellId
    CameraQuickAutoValueEditor(cell, table, time, true,
        onDateFormat = { apply(updateQuickDateFormat(table, id, it)) },
        onPhraseSet = { apply(selectQuickPhraseSet(table, id, it)) },
        onPhraseProgress = { index, completed -> apply(updateQuickPhraseProgress(table, id, index, completed)) },
        onPhrasePeriodChange = { useSet, every ->
            val edit = QuickPhrasePeriodEdit(id, useSet, every)
            previewQuickPhrasePeriodEdit(table, edit)?.let {
                if (quickPhrasePeriodConflicts(table, it).isEmpty()) applyQuickPhrasePeriodEdit(table, edit)?.let(apply)
                else pending = edit
            }
        })
    pending?.let { edit ->
        previewQuickPhrasePeriodEdit(table, edit)?.let { proposed ->
            CameraQuickPhraseConflictDialog(proposed = proposed, conflicts = quickPhrasePeriodConflicts(table, proposed),
                onDismiss = { pending = null }, onApply = { resolutions ->
                    applyQuickPhrasePeriodEdit(table, edit, resolutions)?.let(apply)
                    pending = null
                })
        }
    }
}
