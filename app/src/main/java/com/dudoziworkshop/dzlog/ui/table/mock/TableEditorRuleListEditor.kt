package com.dudoziworkshop.dzlog.ui.table.mock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dudoziworkshop.dzlog.domain.naming.NamingSlotPreview
import com.dudoziworkshop.dzlog.domain.naming.sanitizeFilePart
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialLocation
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import com.dudoziworkshop.dzlog.feature.help.ui.tutorialTarget
import com.dudoziworkshop.dzlog.ui.common.DDZBottomSheet
import com.dudoziworkshop.dzlog.ui.common.DDZButton
import com.dudoziworkshop.dzlog.ui.common.DDZButtonStyle
import com.dudoziworkshop.dzlog.ui.common.DDZTextField
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import com.dudoziworkshop.dzlog.ui.theme.DDZTypography

private enum class RuleSheet { BLOCK, TYPE, CELL, MANUAL, DATE, TIME, IMPORT, PREVIEW }

@Composable
internal fun TableEditorRuleListEditor(
    isFileName: Boolean,
    items: List<MockRuleItem?>,
    otherItems: List<MockRuleItem>,
    fileNamePreview: String,
    pathPreview: String,
    counter: String,
    cells: List<TableEditorCellUiModel>,
    rows: Int,
    cols: Int,
    onSelectTab: (Boolean) -> Unit,
    onOpenCounter: () -> Unit,
    canReplace: Boolean,
    onReplace: () -> Unit,
    resolve: (Boolean, MockRuleItem) -> String,
    onManualPreview: (Boolean, Int, String) -> NamingSlotPreview,
    onItemsChange: (List<MockRuleItem?>) -> Unit,
    photoOnly: Boolean = false,
) {
    val parts = items.filterNotNull()
    val values = parts.map { resolve(isFileName, it) }
    val full = parts.size >= items.size
    val guide = LocalTutorialLocation.current
    val tutorial = LocalTutorialReadOnly.current && guide?.areaId == "saving"
    val validIds = cells.mapNotNull { linkedRuleItemFromCell(it)?.cellId }.toSet()
    var sheet by remember { mutableStateOf<RuleSheet?>(null) }
    var index by remember { mutableIntStateOf(0) }
    var manualDraft by remember { mutableStateOf("") }
    val active = parts.getOrNull(index)
    val otherLabel = if (isFileName) "폴더" else "파일명"

    fun emit(next: List<MockRuleItem>) {
        if (next.size > items.size || tutorial) return
        if (next != parts) onItemsChange(List(items.size) { next.getOrNull(it) })
        sheet = null
    }
    fun setItem(item: MockRuleItem) {
        if (tutorial) return
        onItemsChange(updateRuleSlots(items, index, item))
        sheet = null
    }
    fun choose(type: MockRuleSourceType) {
        when (type) {
            MockRuleSourceType.CELL -> sheet = RuleSheet.CELL
            MockRuleSourceType.MANUAL -> {
                manualDraft = parts.getOrNull(index)?.takeIf { it.sourceType == type }?.value.orEmpty()
                sheet = RuleSheet.MANUAL
            }
            MockRuleSourceType.DATE -> {
                if (parts.getOrNull(index)?.sourceType == type) sheet = RuleSheet.DATE
                else setItem(MockRuleItem(type, "", formatPattern = "yyyyMMdd"))
            }
            MockRuleSourceType.TIME -> {
                if (parts.getOrNull(index)?.sourceType == type) sheet = RuleSheet.TIME
                else setItem(MockRuleItem(type, "", formatPattern = "HHmm"))
            }
            MockRuleSourceType.ROTATING_TEXT -> Unit // legacy rule, selectable through a linked cell
        }
    }

    LaunchedEffect(guide?.pageId) {
        if (tutorial) {
            index = 0
            sheet = when (guide?.pageId) {
                "filename/edit", "filename/remove" -> if (parts.isNotEmpty()) RuleSheet.BLOCK else null
                "filename/preview" -> RuleSheet.PREVIEW
                else -> null
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RuleTabs(isFileName, parts.size, items.size, otherItems.isNotEmpty(), onSelectTab) {
            sheet = RuleSheet.IMPORT
        }
        RuleBlocks(parts, values, isFileName, counter, photoOnly = photoOnly,
            onEdit = { index = it; sheet = RuleSheet.BLOCK },
            onMove = { from, to -> emit(moveRule(parts, from, to)) },
            onCounter = onOpenCounter)
    }

    Column(Modifier.fillMaxWidth().padding(top = 14.dp).tutorialTarget("saving.add"),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("표에서 추가", style = DDZTypography.Secondary, color = DDZColor.TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(if (full) "구성요소를 빼면 추가할 수 있어요" else "한 번 더 누르면 해제",
                style = DDZTypography.Caption, color = DDZColor.TextSecondary)
        }
        RuleCellGrid(cells, rows, cols, parts, items.size) {
            emit(toggleRuleCell(parts, it, items.size))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            saveRuleSourceChoices.filterNot { it == MockRuleSourceType.CELL }.forEach { type ->
                RuleChip(type.label, type.tone, type.icon,
                    Modifier.weight(if (type == MockRuleSourceType.MANUAL) 1.36f else 1f), enabled = !full) {
                    index = parts.size
                    choose(type)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            if (isFileName) {
                Text("자동번호  $counter  ›", Modifier.clickable(onClick = onOpenCounter).padding(vertical = 13.dp),
                    style = DDZTypography.Secondary, color = DDZColor.TextPrimary)
            } else {
                Text("각 항목은 하위 폴더가 돼요.", Modifier.weight(1f),
                    style = DDZTypography.Caption, color = DDZColor.TextSecondary)
            }
            Text("전체 보기", Modifier.clickable { sheet = RuleSheet.PREVIEW }.padding(vertical = 13.dp),
                style = DDZTypography.Secondary, color = DDZColor.SelectionEmphasis, fontWeight = FontWeight.Bold)
        }
    }

    val dismiss = { sheet = null }
    when (sheet) {
        null -> Unit
        RuleSheet.BLOCK -> if (active != null) {
            val cell = cells.firstOrNull { it.domainCellId == active.cellId && active.cellId != null }
            val source = if (cell == null) active.sourceType.label
                else "셀 · ${cell.rowIndex + 1}행 ${cell.colIndex + 1}열"
            DDZBottomSheet(title = "구성요소 편집", onDismiss = dismiss) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tone = active.sourceType.tone
                    Column(Modifier.fillMaxWidth().background(tone.surface, RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Text(source, style = DDZTypography.Caption, color = tone.ink)
                        Text(values[index].ifBlank { "빈 값" }, style = DDZTypography.SettingLabel, color = tone.ink)
                    }
                    val valueLabel = when (active.sourceType) {
                        MockRuleSourceType.CELL -> "셀 선택"
                        MockRuleSourceType.MANUAL -> "문구 수정"
                        MockRuleSourceType.DATE -> "날짜 형식"
                        MockRuleSourceType.TIME -> "시간 형식"
                        MockRuleSourceType.ROTATING_TEXT -> "셀에 연결"
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DDZButton(text = valueLabel, modifier = Modifier.weight(1f), style = DDZButtonStyle.Secondary,
                            onClick = { if (active.sourceType == MockRuleSourceType.ROTATING_TEXT) sheet = RuleSheet.CELL
                                else choose(active.sourceType) })
                        DDZButton(text = "종류 변경", modifier = Modifier.weight(1f), style = DDZButtonStyle.Secondary,
                            onClick = { sheet = RuleSheet.TYPE })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DDZButton(text = "앞으로", modifier = Modifier.weight(1f), style = DDZButtonStyle.Secondary,
                            enabled = index > 0, onClick = { emit(moveRule(parts, index, index - 1)) })
                        DDZButton(text = "뒤로", modifier = Modifier.weight(1f), style = DDZButtonStyle.Secondary,
                            enabled = index < parts.lastIndex, onClick = { emit(moveRule(parts, index, index + 1)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DDZButton(text = "복제", modifier = Modifier.weight(1f), style = DDZButtonStyle.Secondary,
                            enabled = !full, onClick = { emit(parts + active) })
                        DDZButton(text = "삭제", modifier = Modifier.weight(1f), style = DDZButtonStyle.Destructive,
                            onClick = { emit(parts.filterIndexed { i, _ -> i != index }) })
                    }
                }
            }
        }
        RuleSheet.TYPE -> DDZBottomSheet(title = "종류 변경", onDismiss = dismiss) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                saveRuleSourceChoices.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { type ->
                            val current = type == active?.sourceType
                            RuleChip(type.label, type.tone, type.icon,
                                Modifier.weight(1f).semantics { selected = current }, highlight = current) { choose(type) }
                        }
                    }
                }
            }
        }
        RuleSheet.CELL -> DDZBottomSheet(title = "셀 선택", onDismiss = dismiss) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RuleCellGrid(cells, rows, cols, parts, items.size, replacing = true) { cell ->
                    linkedRuleItemFromCell(cell)?.let { setItem(it) }
                }
            }
        }
        RuleSheet.DATE -> TableEditorDateFormatSheet(
            selectedPattern = active?.formatPattern ?: "yyyyMMdd", onDismiss = dismiss,
            onSelect = { pattern -> setItem(MockRuleItem(MockRuleSourceType.DATE, "", formatPattern = pattern)) },
        )
        RuleSheet.TIME -> DDZBottomSheet(title = "시간 형식", onDismiss = dismiss) {
            DDZButton(text = "시 · 분  (HHmm)", modifier = Modifier.fillMaxWidth(),
                onClick = { setItem(MockRuleItem(MockRuleSourceType.TIME, "", formatPattern = "HHmm")) })
        }
        RuleSheet.PREVIEW -> DDZBottomSheet(title = "저장 미리보기", onDismiss = dismiss) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("파일명", color = DDZColor.TextSecondary, style = DDZTypography.Caption)
                Text(fileNamePreview, color = DDZColor.TextPrimary, style = DDZTypography.Body)
                Text("저장 위치", color = DDZColor.TextSecondary, style = DDZTypography.Caption)
                Text(pathPreview, color = DDZColor.TextPrimary, style = DDZTypography.Body)
                DDZButton(text = "닫기", modifier = Modifier.fillMaxWidth(), onClick = dismiss)
            }
        }
        RuleSheet.IMPORT -> DDZBottomSheet(title = "${otherLabel}에서 가져오기", onDismiss = dismiss) {
            var picks by remember { mutableStateOf(emptyList<Int>()) }
            val available = items.size - parts.size
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (available == 0) "빈칸이 없어 전체 교체만 가능해요." else "선택한 순서로 최대 ${available}개까지 추가해요.",
                    style = DDZTypography.Secondary, color = DDZColor.TextSecondary)
                otherItems.forEachIndexed { i, item ->
                    val picked = i in picks
                    val valid = item.sourceType != MockRuleSourceType.CELL || item.cellId in validIds
                    val order = if (picked) "${picks.indexOf(i) + 1}  ·  " else ""
                    val value = resolve(isFileName, item).ifBlank { "빈 값" }
                    RuleChip(order + value, item.sourceType.tone, item.sourceType.icon,
                        Modifier.fillMaxWidth().semantics { selected = picked }, highlight = picked,
                        enabled = valid && (picked || picks.size < available)) {
                        picks = if (picked) picks - i else picks + i
                    }
                }
                if (available > 0) DDZButton(text = if (picks.isEmpty()) "선택 항목 추가" else "${picks.size}개 추가",
                    modifier = Modifier.fillMaxWidth(), enabled = picks.isNotEmpty(),
                    onClick = { emit(appendSelectedRules(parts, otherItems, picks, items.size, validIds)) })
                DDZButton(text = "전체 구성으로 교체", modifier = Modifier.fillMaxWidth(),
                    enabled = canReplace, style = DDZButtonStyle.Secondary, onClick = { dismiss(); onReplace() })
            }
        }
        RuleSheet.MANUAL -> {
            DDZBottomSheet(
                title = if (isFileName) "직접 입력" else "폴더명 입력",
                onDismiss = dismiss,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DDZTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = manualDraft,
                        onValueChange = { manualDraft = it },
                        label = if (isFileName) "파일명 값" else "폴더명",
                    )
                    val pendingPreview = onManualPreview(isFileName, index, manualDraft)
                    if (manualDraft.isNotBlank()) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .background(DDZColor.SurfaceSoft, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("미리보기", style = DDZTypography.Caption, color = DDZColor.TextSecondary)
                            Text(
                                buildAnnotatedString {
                                    append(pendingPreview.text)
                                    if (pendingPreview.highlightStart >= 0 &&
                                        pendingPreview.highlightEnd > pendingPreview.highlightStart &&
                                        pendingPreview.highlightEnd <= pendingPreview.text.length
                                    ) {
                                        addStyle(
                                            SpanStyle(color = DDZColor.SelectedDark, fontWeight = FontWeight.Bold),
                                            pendingPreview.highlightStart,
                                            pendingPreview.highlightEnd,
                                        )
                                    }
                                },
                                style = DDZTypography.Body,
                                color = DDZColor.TextPrimary,
                            )
                        }
                    }
                    DDZButton(
                        text = "확인",
                        modifier = Modifier.fillMaxWidth(),
                        enabled = sanitizeFilePart(manualDraft).isNotBlank(),
                        onClick = {
                            setItem(MockRuleItem(MockRuleSourceType.MANUAL, manualDraft.trim()))
                        },
                    )
                }
            }
        }
    }
}
