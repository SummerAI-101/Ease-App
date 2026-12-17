package com.healthdiary.app.ui.theme

import kotlin.math.pow

/** Immutable analysis in source-image coordinates. No pixel work occurs while scrolling. */
data class WallpaperCell(val luminance: Float, val complexity: Float,
    val minimum: Float = luminance, val maximum: Float = luminance)
data class WallpaperAnalysis(val columns: Int, val rows: Int, val cells: List<WallpaperCell>) {
    // Analysis is immutable: card/text sampling must not sort the photo grid on every scroll frame.
    val dark: Boolean = cells.map { it.luminance }.sorted()[cells.size / 2] < .30f
    fun region(x: Float, y: Float, width: Float, height: Float): WallpaperCell {
        // Intersect cells rather than checking their centres: even a small label gets a local sample.
        val left = x.coerceIn(0f, .9999f); val top = y.coerceIn(0f, .9999f)
        val right = (x + width).coerceIn(left + .00001f, 1f)
        val bottom = (y + height).coerceIn(top + .00001f, 1f)
        var sum = 0.0
        var count = 0
        var complexity = Float.NEGATIVE_INFINITY
        var minimum = Float.POSITIVE_INFINITY
        var maximum = Float.NEGATIVE_INFINITY
        for (row in 0 until rows) {
            if ((row + 1f) / rows <= top || row.toFloat() / rows >= bottom) continue
            for (column in 0 until columns) {
                if ((column + 1f) / columns <= left || column.toFloat() / columns >= right) continue
                val cell = cells[row * columns + column]
                sum += cell.luminance
                count++
                complexity = maxOf(complexity, cell.complexity)
                minimum = minOf(minimum, cell.minimum)
                maximum = maxOf(maximum, cell.maximum)
            }
        }
        return WallpaperCell((sum / count).toFloat(), complexity, minimum, maximum)
    }
}

/** Includes the user's image opacity and black overlay in readability decisions. */
fun WallpaperAnalysis.displayed(opacity: Float, overlay: Float): WallpaperAnalysis {
    val underlay = if (dark) .145f else .985f
    fun transform(value: Float): Float {
        val s = if (value <= .0031308f) value * 12.92f else (1.055 * value.toDouble().pow(1.0 / 2.4) - .055).toFloat()
        val mixed = (s * opacity.coerceIn(0f,1f) + underlay * (1f - opacity.coerceIn(0f,1f))) * (1f - overlay.coerceIn(0f,1f))
        return if (mixed <= .04045f) mixed / 12.92f else ((mixed + .055f) / 1.055f).toDouble().pow(2.4).toFloat()
    }
    return copy(cells = cells.map { cell ->
        val low = transform(cell.minimum); val high = transform(cell.maximum)
        WallpaperCell(transform(cell.luminance), high - low, low, high)
    })
}

/** Accounts for both centre-crop and letterboxed fit-inside placement. */
fun WallpaperAnalysis.screenRegion(x: Float, y: Float, width: Float, height: Float,
    screenAspect: Float, imageAspect: Float, inside: Boolean, underlay: Float,
    fitWidth: Float? = null, fitHeight: Float? = null): WallpaperCell {
    if (!inside) {
        val w = minOf(1f, screenAspect / imageAspect); val h = minOf(1f, imageAspect / screenAspect)
        return region(.5f + (x - .5f) * w, .5f + (y - .5f) * h, width * w, height * h)
    }
    val w = fitWidth ?: minOf(1f, imageAspect / screenAspect)
    val h = fitHeight ?: minOf(1f, screenAspect / imageAspect)
    val left = (1f - w) / 2; val top = (1f - h) / 2
    if (x + width <= left || x >= left + w || y + height <= top || y >= top + h) return WallpaperCell(underlay, 0f)
    val sample = region((x - left) / w, (y - top) / h, width / w, height / h)
    return if (x < left || x + width > left + w || y < top || y + height > top + h)
        sample.copy(minimum = minOf(sample.minimum, underlay), maximum = maxOf(sample.maximum, underlay),
            complexity = maxOf(sample.complexity, kotlin.math.abs(sample.luminance - underlay))) else sample
}
fun analyzeWallpaperPixels(pixels: IntArray, width: Int, height: Int): WallpaperAnalysis {
    require(width > 0 && height > 0 && pixels.size == width * height)
    fun light(c: Int): Float {
        fun linear(v: Int): Double { val s = v / 255.0; return if (s <= .04045) s / 12.92 else ((s + .055) / 1.055).pow(2.4) }
        return (.2126 * linear(c shr 16 and 255) + .7152 * linear(c shr 8 and 255) + .0722 * linear(c and 255)).toFloat()
    }
    val cols = 8; val rows = 12
    val cells = List(cols * rows) { i ->
        val samples = mutableListOf<Float>()
        for (y in (i / cols * height / rows) until ((i / cols + 1) * height / rows))
            for (x in (i % cols * width / cols) until ((i % cols + 1) * width / cols)) samples += light(pixels[y * width + x])
        val mean = samples.average().toFloat().takeIf { it.isFinite() } ?: .5f
        WallpaperCell(mean, if (samples.isEmpty()) 0f else (samples.max() - samples.min()).coerceIn(0f, 1f),
            samples.minOrNull() ?: mean, samples.maxOrNull() ?: mean)
    }
    return WallpaperAnalysis(cols, rows, cells)
}
