package com.dudoziworkshop.dzlog.qa

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.dudoziworkshop.dzlog.domain.model.PhotoQualityMode
import com.dudoziworkshop.dzlog.domain.model.WatermarkTableAnchor
import com.dudoziworkshop.dzlog.domain.watermark.WatermarkBuilder
import com.dudoziworkshop.dzlog.watermark.WatermarkRendererImpl
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidRenderParityTest {
    @Test
    fun renderComparisonImages() {
        val fixture = RenderParityFixture
        val source = fixture.sourceJpeg()
        val bitmap = checkNotNull(BitmapFactory.decodeByteArray(source, 0, source.size))
        assertEquals(fixture.width, bitmap.width)
        assertEquals(fixture.height, bitmap.height)
        fixture.emit("source", source)
        val renderer = WatermarkRendererImpl()
        for (case in fixture.cases()) {
            val template = case.template
            val style = case.style
            val result = renderer.renderTable(
                originalBmp = bitmap,
                cells = WatermarkBuilder.buildTableCells(case.resolvedCells),
                templateCells = template.cells,
                rows = template.rows,
                cols = template.cols,
                rowWeights = template.rowWeights,
                colWeights = template.colWeights,
                anchor = WatermarkTableAnchor.CUSTOM,
                offsetXRatio = fixture.offsetXPercent,
                offsetYRatio = fixture.offsetYPercent,
                boundsOffsetX10000 = fixture.offsetXPercent * 100,
                boundsOffsetY10000 = fixture.offsetYPercent * 100,
                tableHeightRatio = fixture.heightRatio,
                tableWidthRatio = fixture.widthRatio,
                bgAlpha = style.bgAlpha,
                valueScale = style.valueScale,
                textColorMode = style.textColorMode,
                manualTextColor = style.manualTextColor,
                textAlign = style.textAlign,
                bgStyle = style.bgStyle,
                drawGrid = style.gridEnabled,
                rotationCwDeg = case.rotation,
            )
            val jpg = ByteArrayOutputStream()
            assertTrue(result.compress(Bitmap.CompressFormat.JPEG,
                PhotoQualityMode.from(fixture.quality).jpegQuality, jpg))
            fixture.emit(case.name, jpg.toByteArray())
        }
    }
}
