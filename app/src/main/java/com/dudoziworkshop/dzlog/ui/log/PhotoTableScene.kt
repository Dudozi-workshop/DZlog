package com.dudoziworkshop.dzlog.ui.log

import android.graphics.Canvas
import android.graphics.RectF
import com.dudoziworkshop.dzlog.domain.preview.PreviewState
import com.dudoziworkshop.dzlog.domain.watermark.WatermarkBuilder
import com.dudoziworkshop.dzlog.feature.table.render.*
import kotlin.math.roundToInt

/** Image pixels, including the hit areas, are shared by the scaled preview and the full JPEG. */
internal class PhotoTableScene(
    val width: Int,
    val height: Int,
    draft: PhotoTableDraft,
    preview: PreviewState,
) {
    private val table = draft.table
    private val cells = WatermarkBuilder.buildTableCells(preview.plan.resolvedCells)
    private val payload = TableRenderPayload(table.rows, table.cols, table.rowWeights, table.colWeights, cells)
    private val style = with(draft.style) {
        TableRenderStyle(bgStyle = bgStyle, bgAlpha = bgAlpha, valueScale = valueScale,
            textColorMode = textColorMode, manualTextColor = manualTextColor, textAlign = textAlign,
            drawGrid = gridEnabled)
    }
    private val scene: RenderedTableScene
    val bounds: RectF get() = scene.tableRect

    init {
        require(width > 0 && height > 0)
        val photo = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val scale = (draft.placement.scale * 100).roundToInt()
        val aspectHeight = (height.toFloat() / width * scale).roundToInt().coerceIn(10, 200)
        val fitted = buildContentDrivenRenderedSceneFromPlacement(
            bounds = photo, placement = TableRenderPlacement(tableWidthRatio = scale, tableHeightRatio = aspectHeight),
            cells = cells, templateCells = table.cells, rows = table.rows, cols = table.cols,
            valueScale = style.valueScale, baseScaleRatio = scale, rowWeights = table.rowWeights,
            colWeights = table.colWeights, allowUpscaleToFit = true,
        )
        val rect = fitted.scene.tableRect
        scene = moveCameraTableSceneToVisibleBounds(fitted, photo, 0,
            draft.placement.x * (width - rect.width()), draft.placement.y * (height - rect.height()),
            table.cells, table.rows, table.cols).scene
    }

    fun draw(canvas: Canvas) = TableRenderAdapter.drawScene(canvas, scene, payload, style)

    fun cellAt(x: Float, y: Float): String? {
        val localX = x - bounds.left
        val localY = y - bounds.top
        return scene.rootRects.firstOrNull {
            localX in it.left..it.right && localY in it.top..it.bottom
        }?.cellId
    }
}
