package com.dudoziworkshop.dzlog.ui.table.mock

import com.dudoziworkshop.dzlog.ui.theme.editorTone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dudoziworkshop.dzlog.ui.common.DDZCellTypeIcons
import com.dudoziworkshop.dzlog.ui.common.DDZBottomSheet
import com.dudoziworkshop.dzlog.ui.common.DDZButton
import com.dudoziworkshop.dzlog.ui.common.DDZButtonStyle
import com.dudoziworkshop.dzlog.ui.theme.DDZColor

@Composable
internal fun TableEditorCellTypeSheet(
    selectedType: TableEditorCellType,
    onSelect: (TableEditorCellType) -> Unit,
    counterDisabledReason: String? = null,
    onDismiss: () -> Unit,
) {
    DDZBottomSheet(title = "셀 종류", onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TableEditorCellType.entries.chunked(2).forEach { types ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    types.forEach { type ->
                        val isSelected = type == selectedType
                        DDZButton(
                            text = type.label + if (isSelected) " ✓" else "",
                        enabled = type != TableEditorCellType.COUNTER || counterDisabledReason == null,
                            leadingIcon = type.choiceIcon(),
                            modifier = Modifier.weight(1f).semantics { selected = isSelected },
                            minHeight = 52.dp,
                            horizontalPadding = 8.dp,
                            leadingIconSize = 18.dp,
                            leadingIconSpacing = 6.dp,
                            style = DDZButtonStyle.Secondary,
                            containerColorOverride = if (isSelected) type.toDomainDataType().editorTone().surface else DDZColor.Surface,
                            onClick = { onSelect(type) },
                        )
                    }
                }
            }
            if (counterDisabledReason != null) {
                androidx.compose.material3.Text(counterDisabledReason,
                    color = DDZColor.TextSecondary,
                    style = com.dudoziworkshop.dzlog.ui.theme.DDZTypography.Secondary)
            }
        }
    }
}

internal fun TableEditorCellType.choiceIcon(): ImageVector = when (this) {
    TableEditorCellType.TEXT -> DDZCellTypeIcons.Text
    TableEditorCellType.NUMBER -> DDZCellTypeIcons.Number
    TableEditorCellType.COUNTER -> DDZCellTypeIcons.AutoNumber
    TableEditorCellType.DATE -> DDZCellTypeIcons.Date
    TableEditorCellType.TIME -> DDZCellTypeIcons.Time
    TableEditorCellType.ROTATING_TEXT -> DDZCellTypeIcons.RotatingText
}
