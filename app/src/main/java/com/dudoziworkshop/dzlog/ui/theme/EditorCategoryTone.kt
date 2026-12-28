package com.dudoziworkshop.dzlog.ui.theme

import androidx.compose.ui.graphics.Color
import com.dudoziworkshop.dzlog.domain.model.TableCellDataType

/** Editor controls only. These colors do not belong to the rendered watermark or saved style. */
internal enum class EditorCategoryTone(val surface: Color, val ink: Color, val border: Color) {
    LINK(Color(0xFFE6F0DF), Color(0xFF335832), Color(0xFFC5D9BB)),
    TEXT(Color(0xFFF8ECDA), Color(0xFF825625), Color(0xFFEAD3B1)),
    DATE(Color(0xFFE2EEFB), Color(0xFF295886), Color(0xFFC1D8EF)),
    TIME(Color(0xFFEFE8FA), Color(0xFF69468C), Color(0xFFD7C9E9)),
    NEUTRAL(Color(0xFFEFEFED), Color(0xFF565952), Color(0xFFDADCD6)),
}

internal fun TableCellDataType.editorTone() = when (this) {
    TableCellDataType.TEXT -> EditorCategoryTone.TEXT
    TableCellDataType.DATE -> EditorCategoryTone.DATE
    TableCellDataType.TIME -> EditorCategoryTone.TIME
    else -> EditorCategoryTone.NEUTRAL
}
