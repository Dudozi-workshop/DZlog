package com.dudoziworkshop.dzlog.ui.table.mock

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import com.dudoziworkshop.dzlog.feature.help.ui.tutorialTarget
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialLocation
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dudoziworkshop.dzlog.ui.common.DDZCellTypeIcons
import com.dudoziworkshop.dzlog.domain.model.SaveMode
import com.dudoziworkshop.dzlog.ui.theme.DDZColor

internal enum class TableEditorSaveDetail {
    FILE_NAME,
    SAVE_PATH,
    SAVE_MODE,
    AUTO_NUMBER,
    AUTO_NUMBER_ADVANCED,
}

@Composable
internal fun TableEditorSaveSettingsPanel(
    draft: MockSaveRulesDraft,
    fileNamePreview: String,
    pathPreview: String,
    counterPadding: Int,
    nextCounter: Int,
    onOpenDetail: (TableEditorSaveDetail) -> Unit,
    modifier: Modifier = Modifier,
    photoOnly: Boolean = false,
) {
    val showSavingExample = LocalTutorialReadOnly.current &&
        LocalTutorialLocation.current?.areaId == "saving"
    Column(
        modifier = modifier
            .fillMaxWidth().tutorialTarget("saving.menu")
            .background(DDZColor.Surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().tutorialTarget("saving.menu.filename")) { TableEditorSettingRow(
            label = if (showSavingExample) "예시 파일명" else "파일명",
            leadingIcon = Icons.Filled.Description,
            value = fileNamePreview,
            onClick = { onOpenDetail(TableEditorSaveDetail.FILE_NAME) },
            compact = true,
        ) }
        Box(Modifier.fillMaxWidth().tutorialTarget("saving.menu.folder")) { TableEditorSettingRow(
            label = if (showSavingExample) "예시 저장경로" else "저장경로",
            leadingIcon = Icons.Filled.Folder,
            value = pathPreview,
            onClick = { onOpenDetail(TableEditorSaveDetail.SAVE_PATH) },
            compact = true,
        ) }
        Box(Modifier.fillMaxWidth().tutorialTarget("saving.menu.counter")) { TableEditorSettingRow(
            label = "자동번호",
            leadingIcon = DDZCellTypeIcons.AutoNumber,
            value = (if (photoOnly) "이 사진 " else "다음 ") + "${formatMockCounter(nextCounter, counterPadding)} · ${counterPaddingLabel(counterPadding)}",
            onClick = { onOpenDetail(TableEditorSaveDetail.AUTO_NUMBER) },
            compact = true,
        ) }
    }
}

internal fun saveModeLabel(mode: SaveMode): String =
    when (mode) {
        SaveMode.WATERMARK_ONLY -> "결과사진만"
        SaveMode.ORIGINAL_ONLY -> "원본만"
        SaveMode.BOTH -> "원본 + 결과사진"
    }

internal fun counterPaddingLabel(counterPadding: Int): String =
    "${counterPadding.coerceIn(1, 4)}자리"

internal fun formatMockCounter(value: Int, counterPadding: Int): String {
    val normalized = value.coerceAtLeast(1).toString()
    return if (counterPadding > 0) {
        normalized.padStart(counterPadding.coerceIn(1, 4), '0')
    } else {
        normalized
    }
}



// Three two-line menu entries, 4dp between rows and 8dp outer vertical padding.
// Scale height with system font size while retaining a comfortable tap target.
internal fun saveMenuRowHeight(fontScale: Float) = (52f * fontScale.coerceAtLeast(1f)).dp
internal fun saveMenuPanelHeight(fontScale: Float) = saveMenuRowHeight(fontScale) * 3 + 24.dp
