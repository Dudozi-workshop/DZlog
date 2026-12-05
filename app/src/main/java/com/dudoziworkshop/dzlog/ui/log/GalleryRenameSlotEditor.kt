package com.dudoziworkshop.dzlog.ui.log

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import coil.compose.AsyncImage
import com.dudoziworkshop.dzlog.domain.model.FILE_NAME_SLOT_COUNT
import com.dudoziworkshop.dzlog.domain.naming.splitFileName
import com.dudoziworkshop.dzlog.feature.log.policy.*
import com.dudoziworkshop.dzlog.ui.theme.LocalDDZSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GalleryRenameSlotEditor(
    groups: List<GalleryPhotoRenameGroup>, edits: List<GallerySlotEdit>, initialId: Long?,
    onPhoto: (Long) -> Unit, onEdits: (List<GallerySlotEdit>) -> Unit,
    onFiles: () -> Unit, onAdvanced: () -> Unit, validation: String?,
) {
    val pager = rememberPagerState(initialPage = groups.indexOfFirst { it.id == initialId }.coerceAtLeast(0)) { groups.size }
    val group = groups[pager.currentPage.coerceIn(groups.indices)]
    LaunchedEffect(group.id) { onPhoto(group.id) }
    val original = remember(group) { GalleryPhotoName.parse(group.oldName) }
    val parts = original.components
    var field by rememberSaveable(group.id) { mutableIntStateOf(-1) }
    var anchor by rememberSaveable(group.id) { mutableIntStateOf(-1) }
    var base by rememberSaveable(group.id) { mutableStateOf(ArrayList<GallerySlotEdit>()) }
    var action by rememberSaveable(group.id) { mutableStateOf(SlotAction.Replace) }
    var source by rememberSaveable(group.id) { mutableStateOf("") }
    val current = parts?.let { runCatching { editGallerySlots(it, edits, group.id).parts }.getOrNull() }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val spacing = LocalDDZSpacing.current
    fun begin(index: Int, kind: SlotAction) {
        val text = current?.getOrNull(index) ?: return
        base = ArrayList(edits)
        anchor = index
        source = text
        action = kind
        field = index + if (kind == SlotAction.InsertAfter) 1 else 0
        if (kind != SlotAction.Replace) onEdits(base + GallerySlotEdit(kind, index, text))
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(spacing.controlGap)) {
        HorizontalPager(pager, modifier = Modifier.fillMaxWidth().aspectRatio(2.5f)) { index ->
            AsyncImage(model = groups[index].photos.first().uri, contentDescription = "사진 ${index + 1}",
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        Text("변경 전  ·  ${pager.currentPage + 1} / ${groups.size}장", style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = onFiles, modifier = Modifier.fillMaxWidth()) {
            val highlight = MaterialTheme.colorScheme.primary
            Text(buildAnnotatedString {
                if (parts == null || current == null) append(splitFileName(group.oldName).first)
                else {
                    val remaining = current.toMutableList()
                    parts.forEachIndexed { index, part ->
                        if (index > 0) append("_")
                        if (remaining.remove(part)) append(part)
                        else withStyle(SpanStyle(color = highlight, fontWeight = FontWeight.Bold)) { append(part) }
                    }
                    append(original.counter + original.duplicate)
                }
                append("  ▾")
            })
        }
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(spacing.itemGap), verticalArrangement = Arrangement.spacedBy(spacing.controlGap)) {
                Text("변경 후", style = MaterialTheme.typography.titleMedium)
                if (current != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.controlGap)) {
                        current.forEachIndexed { index, value ->
                            if (field == index) {
                                LaunchedEffect(group.id, index) { focus.requestFocus(); keyboard?.show() }
                                OutlinedTextField(value, { next ->
                                    val change = GallerySlotEdit(action, anchor, source, next)
                                    onEdits(if (action == SlotAction.Replace && next == source) base else base + change)
                                }, modifier = Modifier.focusRequester(focus), singleLine = true,
                                    label = { Text("${index + 1}번째 칸") })
                            } else FilterChip(false, { begin(index, SlotAction.Replace) }, label = { Text(value) })
                        }
                        val suffix = original.counter + original.duplicate
                        if (suffix.isNotEmpty()) Text(suffix)
                    }
                    FlowRow {
                        val index = field.takeIf { it in current.indices } ?: current.lastIndex
                        TextButton(enabled = current.size < FILE_NAME_SLOT_COUNT && validation == null,
                            onClick = { begin(index, SlotAction.InsertBefore) }) { Text("앞에 추가") }
                        TextButton(enabled = current.size < FILE_NAME_SLOT_COUNT && validation == null,
                            onClick = { begin(index, SlotAction.InsertAfter) }) { Text("뒤에 추가") }
                        TextButton(enabled = field in current.indices && current.size > 1, onClick = {
                            if (action != SlotAction.Replace && current[field].isEmpty()) onEdits(base)
                            else onEdits(edits + GallerySlotEdit(SlotAction.Remove, field, current[field]))
                            field = -1
                        }) { Text("칸 삭제") }
                        if (edits.isNotEmpty()) TextButton(onClick = {
                            onEdits(edits.dropLast(1)); field = -1
                        }) { Text("되돌리기") }
                    }
                } else Text("파일명 구성을 확인해 주세요. 상세 변경에서 직접 입력할 수 있어요.")
                validation?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        TextButton(onClick = onAdvanced) { Text("상세 변경") }
    }
}
