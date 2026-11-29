package com.dudoziworkshop.dzlog.qa

import com.dudoziworkshop.dzlog.domain.counter.CounterScope
import com.dudoziworkshop.dzlog.domain.preview.FinalCapturePreview
import com.dudoziworkshop.dzlog.domain.table.TablePatch
import com.dudoziworkshop.dzlog.poc.IosCaptureResultRenderer
import com.dudoziworkshop.dzlog.poc.IosTableAnchor
import com.dudoziworkshop.dzlog.poc.IosTableOverlayRenderer
import com.dudoziworkshop.dzlog.poc.uprightIosImage
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertEquals

class IosRenderParityTest {
    @Test
    fun renderComparisonImages() {
        val fixture = RenderParityFixture
        val source = fixture.sourceJpeg()
        val upright = uprightIosImage(source)
        val image = Image.makeFromEncoded(upright)
        assertEquals(fixture.width, image.width)
        assertEquals(fixture.height, image.height)
        fixture.emit("source", source)
        for (case in fixture.cases()) {
            val path = "Pictures/DZlog/"
            val preview = FinalCapturePreview(
                resolvedCells = case.resolvedCells,
                tablePatch = TablePatch.EMPTY,
                displayName = "${case.name}.jpg",
                usedCounter = 1,
                nextPhraseProgressCursor = 0,
                counterScope = CounterScope(path, "", 1, false),
                relativePathPreview = path,
            )
            val overlay = IosTableOverlayRenderer.renderAndroidAnchoredPng(
                imageWidth = image.width,
                imageHeight = image.height,
                template = case.template,
                preview = preview,
                style = case.style,
                anchor = IosTableAnchor.CUSTOM,
                offsetXPercent = fixture.offsetXPercent,
                offsetYPercent = fixture.offsetYPercent,
                widthRatio = fixture.widthRatio,
                heightRatio = fixture.heightRatio,
                rotationCwDeg = case.rotation,
            )
            fixture.emit(case.name, IosCaptureResultRenderer.compositeJpeg(upright, overlay, fixture.quality))
        }
    }
}
