package com.healthdiary.app.ui.theme

import androidx.compose.ui.geometry.Rect
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

data class OpenWallpaperContrast(val lightInk: Boolean, val outline: Boolean = false)

/** Compare typical luminance, not a single dark pixel somewhere in the section. */
fun openWallpaperContrast(region: WallpaperCell): OpenWallpaperContrast {
    val darkInkLuminance = .0087f // #101820
    val darkRatio = (region.luminance + .05f) / (darkInkLuminance + .05f)
    val lightRatio = 1.05f / (region.luminance + .05f)
    val light = lightRatio > darkRatio
    // A subpixel glyph outline is allowed for mixed texture; no backdrop is drawn.
    return OpenWallpaperContrast(light,
        region.complexity > .40f || max(darkRatio, lightRatio) < 4.5f)
}

/** Reuses the decoded image's 8x12 grid. No bitmap processing, drawing or Compose state. */
class BackgroundContrastManager(val appearance: CustomWallpaperAppearance) {
    private data class Key(val left: Int, val top: Int, val right: Int, val bottom: Int, val margin: Boolean)
    private val cache = object : LinkedHashMap<Key, OpenWallpaperContrast>(128, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, OpenWallpaperContrast>?) = size > 128
    }
    internal var sampleCount = 0
        private set
    val initial = openWallpaperContrast(appearance.analysis.region(0f, 0f, 1f, 1f))

    fun contrast(bounds: Rect, viewport: WallpaperViewport): OpenWallpaperContrast {
        val vw = viewport.logicalWidth
        val vh = viewport.logicalHeight
        if (vw <= 0 || vh <= 0 || viewport.bounds.width <= 0 || viewport.bounds.height <= 0 ||
            appearance.imageWidth <= 0 || appearance.imageHeight <= 0) return initial
        val x = (bounds.left - viewport.bounds.left) * vw / viewport.bounds.width
        val y = (bounds.top - viewport.bounds.top) * vh / viewport.bounds.height
        val width = bounds.width * vw / viewport.bounds.width
        val height = bounds.height * vh / viewport.bounds.height
        val scale = if (appearance.fitInside) minOf(1f, vw / appearance.imageWidth, vh / appearance.imageHeight)
            else max(vw / appearance.imageWidth, vh / appearance.imageHeight)
        val iw = appearance.imageWidth * scale
        val ih = appearance.imageHeight * scale
        val left = (vw - iw) * if (appearance.fitInside) .5f else appearance.alignmentX
        val top = (vh - ih) * if (appearance.fitInside) .5f else appearance.alignmentY
        if (x + width <= left || x >= left + iw || y + height <= top || y >= top + ih)
            return openWallpaperContrast(WallpaperCell(if (appearance.analysis.dark) .018f else .96f, 0f))
        val columns = appearance.analysis.columns
        val rows = appearance.analysis.rows
        val key = Key(floor((x - left) / iw * columns).toInt().coerceIn(0, columns - 1),
            floor((y - top) / ih * rows).toInt().coerceIn(0, rows - 1),
            (ceil((x + width - left) / iw * columns).toInt() - 1).coerceIn(0, columns - 1),
            (ceil((y + height - top) / ih * rows).toInt() - 1).coerceIn(0, rows - 1),
            x < left || y < top || x + width > left + iw || y + height > top + ih)
        return cache.getOrPut(key) {
            sampleCount++
            openWallpaperContrast(appearance.visibleRegion(x, y, width, height, vw, vh))
        }
    }
}
