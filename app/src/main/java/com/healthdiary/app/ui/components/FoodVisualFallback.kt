package com.healthdiary.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.healthdiary.app.util.FoodStickers

/** 页面、日历和分享共用的组合示意；没有专图时画带菜名的中性餐盘，不借用别的菜。 */
internal fun renderFoodVisual(parts: List<FoodStickers.VisualPart>, dim: Int, load: (String) -> Bitmap?): Bitmap {
    val size = dim.coerceIn(64, 640)
    val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val count = parts.size.coerceAtLeast(1)
    val cell = when (count) { 1 -> size.toFloat(); 2 -> size * .62f; else -> size * .54f }
    parts.forEachIndexed { index, part ->
        val left = when { count == 1 -> 0f; count == 2 -> (size-cell)*index; index == 2 -> size*.23f; else -> size*.46f*index }
        val top = when { count == 1 -> 0f; count == 2 -> size*(.06f+.30f*index); index == 2 -> size*.46f; else -> 0f }
        val bitmap = part.asset?.let(load)
        if (bitmap != null) {
            val scale = cell / maxOf(bitmap.width, bitmap.height)
            val w = bitmap.width * scale; val h = bitmap.height * scale
            canvas.drawBitmap(bitmap, null, RectF(left + (cell-w)/2, top + (cell-h)/2, left + (cell+w)/2, top + (cell+h)/2), paint)
        } else {
            canvas.save()
            canvas.translate(left, top)
            val cx = cell/2; val cy = cell*.49f
            paint.style = Paint.Style.FILL
            // A neutral ceramic dish keeps the food name readable at thumbnail sizes.
            paint.shader = android.graphics.RadialGradient(cx, cell*.54f, cell*.47f,
                intArrayOf(Color.argb(28,66,61,50),Color.TRANSPARENT),
                floatArrayOf(.74f,1f),android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(cx,cell*.54f,cell*.47f,paint)
            paint.shader = android.graphics.LinearGradient(0f,0f,cell,cell,
                intArrayOf(Color.rgb(255,255,252),Color.rgb(249,248,240),Color.rgb(218,218,205)),
                null,android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, cell*.44f, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = cell*.004f
            paint.color = Color.rgb(184,194,176)
            canvas.drawCircle(cx,cy,cell*.418f,paint)
            paint.strokeWidth = cell*.011f
            paint.color = Color.rgb(238,239,228)
            canvas.drawCircle(cx,cy,cell*.356f,paint)
            paint.style = Paint.Style.FILL
            paint.shader = android.graphics.RadialGradient(cx,cy,cell*.34f,
                intArrayOf(Color.rgb(255,255,250),Color.rgb(244,245,235),Color.rgb(231,234,220)),
                floatArrayOf(0f,.83f,1f),android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(cx,cy,cell*.344f,paint)
            paint.shader = null
            paint.color = Color.rgb(76,86,72)
            paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            paint.textAlign = Paint.Align.CENTER; paint.textSize = cell*.105f
            val label = part.label.trim().ifBlank { "食物" }
            fun wrap(): List<String> {
                val result = mutableListOf<String>()
                var start = 0
                while (start < label.length) {
                    val count = paint.breakText(label, start, label.length, true, cell*.55f, null).coerceAtLeast(1)
                    result += label.substring(start, start+count)
                    start += count
                }
                return result
            }
            var lines = wrap()
            while (lines.size * paint.textSize * 1.22f > cell*.27f && paint.textSize > cell*.035f) {
                paint.textSize *= .9f
                lines = wrap()
            }
            lines.forEachIndexed { i, line ->
                val baseline = cy - (paint.fontMetrics.ascent+paint.fontMetrics.descent)/2 + (i-(lines.size-1)/2f)*paint.textSize*1.22f
                canvas.drawText(line, cx, baseline, paint)
            }
            canvas.restore()
        }
    }
    return result
}
