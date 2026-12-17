package com.healthdiary.app.ui.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.healthdiary.app.ui.collage.*

/** Match the preview's centered document coordinates, scaling and rotation, from front to back. */
internal fun hitLifeItem(canvas: LifeCanvas, x: Float, y: Float, previewWidth: Float): Int {
    if (previewWidth <= 0f) return -1
    val docX = x * 600f / previewWidth - 300f
    val docY = y * 600f / previewWidth - 300f / canvas.aspect
    return canvas.items.indices.reversed().firstOrNull { index ->
        val item = canvas.items[index]
        if (item.type == ItemType.SHAPE) return@firstOrNull false
        val bounds = if (item.type == ItemType.TEXT) textBounds(item, collageTextPaint(item, 1f, null)) else 120f to 120f
        val angle = -item.rotation * kotlin.math.PI / 180
        val dx = docX - item.offsetX; val dy = docY - item.offsetY
        val localX = dx * kotlin.math.cos(angle) - dy * kotlin.math.sin(angle)
        val localY = dx * kotlin.math.sin(angle) + dy * kotlin.math.cos(angle)
        kotlin.math.abs(localX) <= maxOf(24f, bounds.first * item.scale / 2) &&
            kotlin.math.abs(localY) <= maxOf(24f, bounds.second * item.scale / 2)
    } ?: -1
}

@Composable
internal fun LifeSelectionOutline(canvas: LifeCanvas, index: Int) {
    val item = canvas.items.getOrNull(index) ?: return
    val bounds = when (item.type) {
        ItemType.TEXT -> textBounds(item, collageTextPaint(item, 1f, null))
        ItemType.SHAPE -> item.artWidth to item.artHeight
        else -> 120f to 120f
    }
    Canvas(Modifier.fillMaxWidth().aspectRatio(canvas.aspect)) {
        val factor = size.width / 600f
        val center = Offset(size.width / 2 + item.offsetX * factor, size.height / 2 + item.offsetY * factor)
        val w = (bounds.first * item.scale * factor).coerceAtLeast(16f)
        val h = (bounds.second * item.scale * factor).coerceAtLeast(16f)
        rotate(item.rotation, center) { drawRect(Color(0xFF5577E8), Offset(center.x-w/2,center.y-h/2), Size(w,h), style = Stroke(2f)) }
    }
}
