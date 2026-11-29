package com.dudoziworkshop.dzlog.feature.table.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OverlayTextFitTest {
    private fun fit(value: String, width: Float, height: Float = 80f) =
        fitOverlayText(value, 20f, width, height, { text, size -> text.length * size }, { it })

    @Test fun keepsSizeWhenWholeValueFits() {
        val value = "블루베리 3번"
        val plan = fit(value, 240f)
        assertEquals(20f, plan.fontSizePx)
        assertEquals(listOf(value), plan.lines)
    }

    @Test fun shrinksAfterTheAvailableWidthIsExhaustedWithoutChangingText() {
        val value = "블루베리 3번 처리구"
        val plan = fit(value, 50f)
        assertEquals(listOf(value), plan.lines)
        assertTrue(plan.fontSizePx < 20f && value.length * plan.fontSizePx <= 50f)
    }

    @Test fun onlyExplicitLineBreaksIncludingBlankLinesArePreserved() {
        val plan = fit("블루베리\r\n\r\n3번 처리구\n", 400f, 40f)
        assertEquals(listOf("블루베리", "", "3번 처리구", ""), plan.lines)
        assertEquals(10f, plan.fontSizePx)
    }
    @Test fun growsTableBeforeShrinkingTheFont() {
        val layout = fitContentDrivenLayout(
            ContentDrivenLayout(listOf(60f, 60f), listOf(40f), 120f, 40f),
            null, null, null, null, allowUpscaleToFit = false,
        )
        val value = "123456"
        val cell = ContentDrivenLayoutCell(0, 0, 1, 1, value, false)
        val grown = expandCameraOverlayForText(layout, listOf(cell), 240f, 40f, 100,
            { text, size -> text.length * size }, { it })
        val width = grown.scaledColWidthsPx.sum()
        val cellWidth = grown.scaledColWidthsPx.first()
        val preferred = overlayPreferredFontPx(width, 40f, 1, 2, 100)
        val fit = fitOverlayText(value, preferred, cellWidth - 2f * overlayCellHorizontalInset(cellWidth, 40f),
            38f, { text, size -> text.length * size }, { it })
        assertTrue(width > 120f && width < 240f)
        assertEquals(preferred, fit.fontSizePx)
        assertEquals(listOf(value), fit.lines)
    }

    @Test fun stopsGrowingAtTheConfiguredLimit() {
        val layout = fitContentDrivenLayout(
            ContentDrivenLayout(listOf(60f, 60f), listOf(40f), 120f, 40f),
            null, null, null, null, allowUpscaleToFit = false,
        )
        val visible = ContentDrivenLayoutCell(0, 0, 1, 2, "긴 문자열".repeat(100), false)
        val covered = ContentDrivenLayoutCell(0, 1, 1, 1, "숨겨진 글".repeat(200), true)
        val grown = expandCameraOverlayForText(layout, listOf(visible, covered), 130f, 40f, 100,
            { text, size -> text.length * size }, { it })
        assertEquals(130f, grown.scaledColWidthsPx.sum())
        assertEquals(40f, grown.scaledRowHeightsPx.sum())
    }
    @Test fun longCellDoesNotFlattenTableOrChangeTheRestingFont() {
        val normal = fitContentDrivenLayout(ContentDrivenLayout(listOf(72f, 72f), listOf(48f, 48f), 144f, 96f),
            null, null, 240f, 100f, true)
        val long = fitContentDrivenLayout(ContentDrivenLayout(listOf(1000f, 72f), listOf(48f, 48f), 1072f, 96f),
            null, null, 240f, 100f, true)
        assertTrue(long.scaledRowHeightsPx.sum() < 30f)
        val shortBase = preserveCameraOverlayBase(normal, null, null, 240f, 100f, 100)
        val longBase = preserveCameraOverlayBase(long, null, null, 240f, 100f, 100)
        assertEquals(shortBase.scaledRowHeightsPx.sum(), longBase.scaledRowHeightsPx.sum())
        assertEquals(shortBase.cameraPreferredFontPx, longBase.cameraPreferredFontPx)
        assertEquals(240f, longBase.scaledColWidthsPx.sum(), 0.001f)
        assertTrue(longBase.scaledColWidthsPx.last() >= shortBase.scaledColWidthsPx.last())
    }
}
