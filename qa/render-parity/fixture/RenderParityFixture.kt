package com.dudoziworkshop.dzlog.qa

import com.dudoziworkshop.dzlog.domain.model.TableCellState
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.table.ResolvedCell
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal data class RenderParityCase(
    val name: String,
    val template: TableTemplateState,
    val resolvedCells: List<ResolvedCell>,
    val style: TableStyleState,
    val rotation: Int,
)

@OptIn(ExperimentalEncodingApi::class)
internal object RenderParityFixture {
    const val width = 240
    const val height = 320
    const val widthRatio = 74
    const val heightRatio = 34
    const val offsetXPercent = 72
    const val offsetYPercent = 68
    const val quality = 1

    // Synthetic upright 3:4 JPEG with two asymmetric corner markers.
    fun sourceJpeg(): ByteArray = Base64.decode("""
        /9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAMCAgICAgMCAgIDAwMDBAYEBAQEBAgGBgUGCQgKCgkICQkKDA8MCgsOCw
        kJDRENDg8QEBEQCgwSExIQEw8QEBD/2wBDAQMDAwQDBAgEBAgQCwkLEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQ
        EBAQEBAQEBAQEBAQEBAQEBAQEBAQEBD/wAARCAFAAPADAREAAhEBAxEB/8QAFwABAQEBAAAAAAAAAAAAAAAAAAYHBP
        /EABQQAQAAAAAAAAAAAAAAAAAAAAD/xAAXAQEBAQEAAAAAAAAAAAAAAAAABwUG/8QAFBEBAAAAAAAAAAAAAAAAAAAA
        AP/aAAwDAQACEQMRAD8A606VUAAABSqgi4AAAAAAAAAAAAAAAAAAAAAAACaS9aAAAAFKqCLgAAAAAAAAAAAAAAAAAA
        AAAAAJpL1oAAAAUqoIuAAAAAAAAAAAAAAAAAAAAAAAAmkvWgAAABSqgi4AAAAAAAAAAAAAAAAAAAAAAACaS9aAAAAF
        KqCLgAAAAAAAAAAAAAAAAAAAAAAAJpL1oAAAAUqoIuAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
        AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAwp0DNAAAAbq59pAAAAAAAAAAAAAAAAAAAAAAAAMKdAzQAAAG6ufaQAAAAAA
        AAAAAAAAAAAAAAAAADCnQM0AAABurn2kAAAAAAAAAAAAAAAAAAAAAAAAwp0DNAAAAbq59pAAAAAAAAAAAAAAAAAAAA
        AAAAMKdAzQAAAG6ufaQAAAAAAAAAAAAAAAAAAAAAAADCnQM0AAAB/9k=
    """.filterNot(Char::isWhitespace))

    fun cases(): List<RenderParityCase> = listOf(
        makeCase("plain-text", listOf("잎눈", "Draper", "07", "꽃눈", "처리 A", "03"),
            style = TableStyleState(bgAlpha = 180, textAlign = 1)),
        makeCase("merged-grid", List(6) { "" }, merged = true,
            style = TableStyleState(bgStyle = 1, bgAlpha = 255)),
        makeCase("merged-rotated-text", listOf("블루베리 A", "COVERED-A", "12", "잎눈", "처리 B", "COVERED-B"),
            merged = true, rotation = 90,
            style = TableStyleState(bgStyle = 2, textColorMode = 1, manualTextColor = 0,
                textAlign = 2, valueScale = 125)),
        makeCase("text-fit-short", listOf("표 끝 A7", "", "12", "", "", ""),
            merged = true, rotation = 90, style = TableStyleState(bgAlpha = 220)),
        makeCase("text-fit-medium", listOf("블루베리 처리 기록 끝 A7", "", "12", "", "", ""),
            merged = true, rotation = 90, style = TableStyleState(bgAlpha = 220)),
        makeCase("text-fit-long", listOf("블루베리 처리 기록 ".repeat(5) + "끝 A7", "", "12", "", "", ""),
            merged = true, rotation = 90, style = TableStyleState(bgAlpha = 220)),
        makeCase("text-fit-explicit-break", listOf("블루베리 처리\n기록 끝 A7", "", "12", "", "", ""),
            merged = true, rotation = 90, style = TableStyleState(bgAlpha = 220)),
    )

    private fun makeCase(
        name: String,
        texts: List<String>,
        style: TableStyleState,
        merged: Boolean = false,
        rotation: Int = 0,
    ): RenderParityCase {
        val colCount = 3
        val cells = texts.mapIndexed { index, value ->
            TableCellState(
                rowIndex = index / colCount,
                colIndex = index % colCount,
                cellId = "cell-$index",
                rawText = value,
                colSpan = if (merged && (index == 0 || index == 4)) 2 else 1,
            )
        }
        val template = TableTemplateState(
            rows = 2,
            cols = colCount,
            cells = cells,
            rowWeights = if (rotation == 90) listOf(1f, 1.7f) else null,
            colWeights = if (rotation == 90) listOf(1f, 1.4f, 0.8f) else null,
        )
        val resolved = cells.map { cell ->
            ResolvedCell(cell.cellId, cell.dataType, cell, cell.rawText, cell.rawText.isEmpty())
        }
        return RenderParityCase(name, template, resolved, style, rotation)
    }

    fun emit(name: String, jpeg: ByteArray) {
        // Short records survive line length limits in native test logging.
        val chunks = Base64.encode(jpeg).chunked(512)
        chunks.forEachIndexed { index, chunk ->
            println("DZLOG_RENDER_PARITY $name ${index + 1}/${chunks.size} $chunk")
        }
    }
}
