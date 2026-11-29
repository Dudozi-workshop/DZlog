package com.dudoziworkshop.dzlog.feature.table.render

data class OverlayTextFit(val lines: List<String>, val fontSizePx: Float)

fun overlayExplicitLines(value: String): List<String> =
    value.replace("\r\n", "\n").replace('\r', '\n').split('\n')

/**
 * Fit an existing block inside its allocated cell. Only user-entered line
 * breaks split a value. Never insert an ellipsis or replace the input.
 */
fun fitOverlayText(
    value: String,
    preferredSizePx: Float,
    availableWidthPx: Float,
    availableHeightPx: Float,
    measureWidth: (String, Float) -> Float,
    measureLineHeight: (Float) -> Float,
): OverlayTextFit {
    val lines = overlayExplicitLines(value)
    require(preferredSizePx > 0f && availableWidthPx > 0f && availableHeightPx > 0f)
    fun fits(size: Float) =
        measureLineHeight(size) * lines.size <= availableHeightPx &&
            lines.all { measureWidth(it, size) <= availableWidthPx }
    if (fits(preferredSizePx)) return OverlayTextFit(lines, preferredSizePx)
    var low = 0f
    var high = preferredSizePx
    repeat(26) {
        val middle = (low + high) / 2f
        if (fits(middle)) low = middle else high = middle
    }
    // A truly unrenderable font/cell is not permission to silently drop text.
    check(low > 0f) { "Table cell has no renderable text size." }
    return OverlayTextFit(lines, low)
}

fun overlayPreferredFontPx(width: Float, height: Float, rows: Int, cols: Int, valueScale: Int): Float =
    ((minOf(width / cols, height / rows) * 0.36f).coerceAtLeast(1f) * valueScale / 100f)
        .coerceAtLeast(1f)

fun overlayCellHorizontalInset(cellWidth: Float, tableHeight: Float): Float =
    minOf((tableHeight * 0.08f).coerceIn(8f, 20f), cellWidth * 0.15f)

fun overlayCellVerticalInset(cellHeight: Float): Float = minOf(1f, cellHeight * 0.10f)

/** Prevent one extremely long cell from flattening the whole camera table.
 * Derive the resting size and base font only from structure and the viewport.
 */
fun preserveCameraOverlayBase(
    layout: ResolvedRenderLayout,
    rowWeights: List<Float>?,
    colWeights: List<Float>?,
    maxWidthPx: Float,
    maxHeightPx: Float,
    valueScale: Int,
): ResolvedRenderLayout {
    val rows = layout.finalRowWeights.size
    val cols = layout.finalColWeights.size
    if (rows == 0 || cols == 0) return layout
    val base = fitContentDrivenLayout(
        ContentDrivenLayout(List(cols) { 72f }, List(rows) { 48f }, cols * 72f, rows * 48f),
        rowWeights, colWeights, maxWidthPx, maxHeightPx, allowUpscaleToFit = true,
    )
    val baseWidth = base.scaledColWidthsPx.sum()
    val baseHeight = base.scaledRowHeightsPx.sum()
    val width = maxOf(baseWidth, layout.scaledColWidthsPx.sum()).coerceAtMost(maxWidthPx)
    val height = maxOf(baseHeight, layout.scaledRowHeightsPx.sum()).coerceAtMost(maxHeightPx)
    fun preserveTracks(floors: List<Float>, requested: List<Float>, extent: Float): List<Float> {
        val floorSum = floors.sum()
        if (extent <= floorSum) return floors.map { it / floorSum * extent }
        val extra = extent - floorSum
        val demand = requested.mapIndexed { i, fraction -> (fraction * extent - floors[i]).coerceAtLeast(0f) }
        val demandSum = demand.sum()
        return floors.mapIndexed { i, floor ->
            floor + extra * (if (demandSum > 0f) demand[i] / demandSum else floor / floorSum)
        }
    }
    val widths = preserveTracks(base.scaledColWidthsPx, layout.finalColWeights, width)
    val heights = preserveTracks(base.scaledRowHeightsPx, layout.finalRowWeights, height)
    return layout.copy(
        scaledColWidthsPx = widths,
        scaledRowHeightsPx = heights,
        finalColWeights = toRelativeWeights(widths),
        finalRowWeights = toRelativeWeights(heights),
        cameraPreferredFontPx = overlayPreferredFontPx(baseWidth, baseHeight, rows, cols, valueScale),
    )
}

/** Grow the current layout before the painter is allowed to shrink any text. */
fun expandCameraOverlayForText(
    layout: ResolvedRenderLayout,
    visibleCells: List<ContentDrivenLayoutCell>,
    maxWidthPx: Float,
    maxHeightPx: Float,
    valueScale: Int,
    measureWidth: (String, Float) -> Float,
    measureLineHeight: (Float) -> Float,
): ResolvedRenderLayout {
    val currentWidth = layout.scaledColWidthsPx.sum()
    val currentHeight = layout.scaledRowHeightsPx.sum()
    val rows = layout.finalRowWeights.size
    val cols = layout.finalColWeights.size
    if (rows == 0 || cols == 0) return layout
    val maximumSize = layout.cameraPreferredFontPx ?: overlayPreferredFontPx(maxWidthPx, maxHeightPx, rows, cols, valueScale)
    var width = currentWidth
    var height = currentHeight
    val maxPadding = (maxHeightPx * 0.08f).coerceIn(8f, 20f)
    val activeCells = visibleCells.filter { !it.isCovered && it.displayText.isNotEmpty() }
    // Growing one axis may raise the preferred font and expose another limit.
    // Recheck both axes. Each requested extent is bounded and uses maximumSize,
    // so no cell can ask to grow the same axis repeatedly at different sizes.
    for (pass in 0 until 3) {
        val currentSize = layout.cameraPreferredFontPx ?: overlayPreferredFontPx(width, height, rows, cols, valueScale)
        var nextWidth = width
        var nextHeight = height
        for (cell in activeCells) {
            val colFraction = layout.finalColWeights.drop(cell.colIndex).take(cell.colSpan).sum()
            val rowFraction = layout.finalRowWeights.drop(cell.rowIndex).take(cell.rowSpan).sum()
            if (colFraction <= 0f || rowFraction <= 0f) continue
            val lines = overlayExplicitLines(cell.displayText)
            val cellWidth = width * colFraction
            val cellHeight = height * rowFraction
            if (lines.maxOf { measureWidth(it, currentSize) } >
                cellWidth - 2 * overlayCellHorizontalInset(cellWidth, height)) {
                val textWidth = lines.maxOf { measureWidth(it, maximumSize) }
                val required = minOf(textWidth + 2 * maxPadding, textWidth / 0.70f)
                nextWidth = maxOf(nextWidth, minOf(required / colFraction, maxWidthPx))
            }
            if (measureLineHeight(currentSize) * lines.size >
                cellHeight - 2 * overlayCellVerticalInset(cellHeight)) {
                val textHeight = measureLineHeight(maximumSize) * lines.size
                val required = minOf(textHeight + 2f, textHeight / 0.80f)
                nextHeight = maxOf(nextHeight, minOf(required / rowFraction, maxHeightPx))
            }
        }
        if (nextWidth == width && nextHeight == height) break
        width = nextWidth
        height = nextHeight
    }
    if (width == currentWidth && height == currentHeight) return layout
    return layout.copy(
        scaledColWidthsPx = layout.finalColWeights.map { it * minOf(width, maxWidthPx) },
        scaledRowHeightsPx = layout.finalRowWeights.map { it * minOf(height, maxHeightPx) },
    )
}
