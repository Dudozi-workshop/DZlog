package com.dudoziworkshop.dzlog.ui.log

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dudoziworkshop.dzlog.data.datastore.AppSettings
import com.dudoziworkshop.dzlog.data.template.SavedTableTemplate
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.domain.model.SaveMode
import com.dudoziworkshop.dzlog.feature.table.policy.*
import com.dudoziworkshop.dzlog.ui.common.DDZButton
import com.dudoziworkshop.dzlog.ui.common.DDZConfirmDialog
import com.dudoziworkshop.dzlog.ui.table.mock.TableEditorTemplatePicker
import com.dudoziworkshop.dzlog.ui.table.mock.TableEditorV2Screen
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import kotlinx.coroutines.*

private enum class PhotoDetail { TABLE, SAVING }

@Composable
internal fun GalleryPhotoTableEditor(
    item: MediaImageItem,
    initial: SavedTableTemplate,
    templates: List<SavedTableTemplate>,
    settings: AppSettings,
    tier: SaveRuleTier?,
    done: (MediaImageItem?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val history = remember(item.uri) { PhotoHistory(PhotoTableDraft.from(initial, settings, item.displayName)) }
    val draft = history.current
    var source by remember(item.uri) { mutableStateOf<PhotoSource?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var confirmName by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<PhotoDetail?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    fun close() {
        if (busy) return
        if (history.dirty) discard = true else done(null)
    }
    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    BackHandler(enabled = detail == null) { close() }
    LaunchedEffect(item.uri) {
        try {
            source = loadTablePhoto(context, item)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loadFailed = true
        } catch (_: OutOfMemoryError) {
            loadFailed = true
        }
    }
    val photo = source
    if (photo == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            if (loadFailed) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("사진을 열 수 없습니다. 파일과 접근 권한을 확인해 주세요.", color = Color.White)
                    TextButton(onClick = { done(null) }) { Text("돌아가기", color = Color.White) }
                }
            } else CircularProgressIndicator()
        }
        return
    }
    if (detail != null) {
        TableEditorV2Screen(
            templateState = draft.table,
            templateName = draft.templateName,
            templateId = draft.templateId,
            includePathInCounterScope = draft.pathScope,
            includeFilenameInCounterScope = draft.fileScope,
            counterPadding = draft.digits,
            saveMode = SaveMode.WATERMARK_ONLY,
            styleState = draft.style,
            photoTime = photo.taken,
            photoNumber = draft.counter,
            openSaveSettingsInitially = detail == PhotoDetail.SAVING,
            onBack = { detail = null },
            onSave = { table, style, pathScope, fileScope, _, digits, number, _ ->
                history.change(draft.copy(table = table, style = style, digits = digits,
                    pathScope = pathScope, fileScope = fileScope, counter = number ?: draft.counter))
                true
            },
        )
        return
    }
    val preview = remember(draft.table, draft.digits, draft.counter, draft.pathScope, draft.fileScope,
        photo.taken, settings.phraseProgressCursor) { draft.resolve(photo.taken, settings.phraseProgressCursor) }
    val scene = remember(draft, preview) { PhotoTableScene(photo.width, photo.height, draft, preview) }
    val name = tableCopyName(preview.previewNaming.displayName)
    val path = preview.previewNaming.relativePath
    val cells = remember(draft.table) { quickNavigableCells(draft.table) }
    val cell = cells.firstOrNull { it.cellId == selected } ?: cells.firstOrNull()
    fun checkDestination() {
        if (busy) return
        focus.clearFocus()
        val allowed = MonetizationRolloutPolicy.evaluate(draft.table, templates.size,
            TemplateCollectionAction.VIEW, verifiedTier = tier).canCaptureWithTemplate
        if (!allowed) {
            notify("저장설정에서 파일명과 경로의 항목 수를 확인해 주세요.")
            return
        }
        busy = true
        scope.launch {
            try {
                confirmName = withContext(Dispatchers.IO) { resolveCopyDestination(context.contentResolver, path, name) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notify("저장 경로를 확인하지 못했습니다. 폴더와 접근 권한을 확인해 주세요.")
            } finally {
                busy = false
            }
        }
    }
    fun saveCopy() {
        if (busy) return
        busy = true
        confirmName = null
        scope.launch {
            try {
                val saved = saveTablePhoto(context, item, photo, scene, name, path)
                notify("사본 저장 완료\n${saved.relativePath.trimEnd('/')}/${saved.displayName}")
                done(saved)
            } catch (e: CancellationException) {
                throw e
            } catch (_: OutOfMemoryError) {
                notify("원본 해상도로 저장할 메모리가 부족합니다. 편집 내용은 유지됩니다.")
            } catch (_: Exception) {
                notify("사본을 저장하지 못했습니다. 저장 공간과 권한을 확인해 주세요.")
            } finally {
                busy = false
            }
        }
    }
    Surface(color = Color(0xFF141619), contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { close() }) { Icon(Icons.Default.Close, "닫기") }
                Column(Modifier.weight(1f).clickable(enabled = templates.any { it.id != draft.templateId }) {
                    focus.clearFocus()
                    picker = true
                }) {
                    Text("표 합성", fontSize = 16.sp, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(draft.templateName, color = Color.LightGray, fontSize = 12.sp,
                            modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (templates.any { it.id != draft.templateId })
                            Icon(Icons.Default.KeyboardArrowDown, "템플릿 교체", Modifier.size(16.dp))
                    }
                }
                IconButton(enabled = history.canUndo, onClick = { focus.clearFocus(); history.undo() }) {
                    Icon(Icons.AutoMirrored.Filled.Undo, "실행 취소")
                }
                IconButton(enabled = history.canRedo, onClick = { focus.clearFocus(); history.redo() }) {
                    Icon(Icons.AutoMirrored.Filled.Redo, "다시 실행")
                }
                DDZButton("사본 저장", onClick = { checkDestination() }, minHeight = 40.dp,
                    horizontalPadding = 10.dp, enabled = !busy)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val wide = maxWidth >= 600.dp && maxWidth > maxHeight
                val picture: @Composable (Modifier) -> Unit = { modifier ->
                    PhotoTablePreview(photo, scene, history, modifier) {
                        focus.clearFocus()
                        selected = it
                        tab = 0
                    }
                }
                val panel: @Composable (Modifier) -> Unit = { modifier ->
                    Surface(color = DDZColor.Surface, contentColor = DDZColor.TextPrimary, modifier = modifier) {
                        Column {
                            Row(Modifier.fillMaxWidth().clickable {
                                focus.clearFocus()
                                detail = PhotoDetail.SAVING
                            }.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Folder, null, Modifier.size(18.dp), tint = DDZColor.TextSecondary)
                                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    Text(name, maxLines = 1, fontSize = 13.sp, overflow = TextOverflow.Ellipsis)
                                    Text(path, maxLines = 1, fontSize = 11.sp, color = DDZColor.TextSecondary,
                                        overflow = TextOverflow.Ellipsis)
                                }
                                Text("저장설정", color = DDZColor.SelectedDark, fontSize = 12.sp)
                                Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp))
                            }
                            HorizontalDivider(color = DDZColor.Border)
                            PhotoTableControls(history, tab, cell, cells, photo.taken, Modifier.weight(1f)) {
                                focus.clearFocus()
                                selected = it
                            }
                            HorizontalDivider(color = DDZColor.Border)
                            Row(Modifier.fillMaxWidth()) {
                                listOf("내용", "배치", "스타일", "상세편집").forEachIndexed { index, label ->
                                    val active = tab == index
                                    Box(Modifier.weight(1f).height(46.dp)
                                        .background(if (active) DDZColor.SelectedSoft else DDZColor.Surface)
                                        .clickable {
                                            focus.clearFocus()
                                            history.finishGesture()
                                            if (index == 3) detail = PhotoDetail.TABLE else tab = index
                                        }, contentAlignment = Alignment.Center) {
                                        Text(label, fontSize = 14.sp,
                                            color = if (active || index == 3) DDZColor.SelectedDark else DDZColor.TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
                if (wide) Row(Modifier.fillMaxSize()) {
                    picture(Modifier.weight(1f).fillMaxHeight())
                    panel(Modifier.fillMaxWidth(.52f).fillMaxHeight())
                } else Column(Modifier.fillMaxSize()) {
                    picture(Modifier.weight(1f).fillMaxWidth())
                    panel(Modifier.fillMaxWidth().height(minOf(this@BoxWithConstraints.maxHeight * .75f, if (tab == 2) 305.dp else 245.dp)))
                }
            }
        }
        if (busy) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .58f))
                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null) {}, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
    if (picker) TableEditorTemplatePicker(templates, draft.templateId, onDismiss = { picker = false },
        onSelect = { id ->
            templates.firstOrNull { it.id == id && it.id != draft.templateId }?.let { history.change(draft.switchTo(it)) }
            picker = false
        }, photoOnly = true)
    if (discard) DDZConfirmDialog("편집을 종료할까요?", "이 사진에 적용한 편집 내용이 사라집니다.",
        "편집 종료", onConfirm = { done(null) }, onDismiss = { discard = false }, destructive = true)
    confirmName?.let { destination ->
        val empty = cells.count { root ->
            preview.plan.resolvedCells.firstOrNull { it.id == root.cellId }?.resolvedText.isNullOrBlank()
        }
        DDZConfirmDialog("표를 합성한 사본을 저장할까요?", buildString {
            append(path.trimEnd('/') + "/\n" + destination)
            if (empty > 0) append("\n\n비어 있는 셀이 ${empty}개 있습니다.")
            if (photo.fallbackTime) append("\n촬영 시각이 없어 사진 등록 시각 또는 현재 시각을 사용합니다.")
            append("\n\n원본 사진과 템플릿, 촬영 순번은 그대로 유지됩니다.")
        }, "사본 저장", onConfirm = { saveCopy() }, onDismiss = { confirmName = null })
    }
}
