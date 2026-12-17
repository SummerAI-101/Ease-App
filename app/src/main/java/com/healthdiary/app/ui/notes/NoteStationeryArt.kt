package com.healthdiary.app.ui.notes

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb

/** Draw in a common 400 × 600 space for the editor, gallery thumbnails, image and PDF. */
internal fun drawNoteStationery(canvas: Canvas, id: Int, width: Float, height: Float) {
    val tone = stationeryTone(id)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val faint = tone.rule.toArgb()
    val ink = tone.faint.toArgb()
    fun rect(left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        paint.color = color
        canvas.drawRect(left, top, right, bottom, paint)
    }
    fun line(x: Float, y: Float, toX: Float, toY: Float, color: Int, stroke: Float = 1f) {
        paint.color = color
        paint.strokeWidth = stroke
        canvas.drawLine(x, y, toX, toY, paint)
    }
    fun circle(x: Float, y: Float, radius: Float, color: Int) {
        paint.color = color
        canvas.drawCircle(x, y, radius, paint)
    }

    val checkpoint = canvas.save()
    try {
        canvas.clipRect(0f, 0f, width, height)
        canvas.scale(width / 400f, height / 600f)
        canvas.drawColor(tone.fill.toArgb())
        when (id) {
            100 -> Unit
            101 -> {
                rect(0f, 0f, 400f, 60f, 0xFF315577.toInt())
                for (x in 22..378 step 16) line(x.toFloat(), 79f, x.toFloat(), 569f, faint, .5f)
                for (y in 79..569 step 16) line(22f, y.toFloat(), 378f, y.toFloat(), faint, .5f)
                line(24f, 37f, 104f, 37f, 0xFFD4E8FC.toInt(), 1.5f)
                for (x in 296..376 step 8) line(x.toFloat(), 32f, x.toFloat(), 42f, 0xFFD4E8FC.toInt())
            }
            102 -> {
                paint.shader = LinearGradient(0f, 0f, 400f, 90f,
                    0xFFF5AE4F.toInt(), 0xFFF98768.toInt(), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, 400f, 88f, paint)
                paint.shader = null
                circle(324f, 41f, 31f, 0xFFFFDB88.toInt())
                circle(365f, 49f, 20f, 0xFFF78856.toInt())
                rect(25f, 34f, 113f, 41f, 0xFF9D472B.toInt())
                rect(25f, 49f, 74f, 53f, 0xFF9D472B.toInt())
            }
            103 -> {
                rect(0f, 0f, 45f, 600f, 0xFFE0EDE2.toInt())
                line(25f, 30f, 25f, 570f, faint, 2f)
                for (y in 42..570 step 66) {
                    circle(25f, y.toFloat(), 5f, ink)
                    line(31f, y.toFloat(), 43f, y.toFloat(), faint)
                }
            }
            104 -> {
                for (x in -12..400 step 24) {
                    val color = if (x % 48 == 12) 0xFF4E7295.toInt() else 0xFFC7686C.toInt()
                    line(x.toFloat(), 11f, x + 12f, 0f, color, 6f)
                    line(x.toFloat(), 600f, x + 12f, 589f, color, 6f)
                }
                paint.color = faint
                paint.strokeWidth = 1f
                paint.style = Paint.Style.STROKE
                canvas.drawRect(315f, 25f, 366f, 65f, paint)
                canvas.drawCircle(339f, 45f, 12f, paint)
                paint.style = Paint.Style.FILL
                for (y in 36..54 step 9) line(272f, y.toFloat(), 307f, y.toFloat(), faint)
            }
            105 -> {
                for (band in 0..2) {
                    val p = Path().apply {
                        moveTo(0f, 551f + band * 8)
                        cubicTo(95f, 527f + band * 8, 145f, 603f, 250f, 561f + band * 8)
                        cubicTo(325f, 532f + band * 8, 380f, 557f + band * 8, 400f, 548f + band * 8)
                        lineTo(400f, 600f)
                        lineTo(0f, 600f)
                        close()
                    }
                    paint.color = listOf(0xFFC9E8E5, 0xFFACDCD7, 0xFF8DCAC5)[band].toInt()
                    canvas.drawPath(p, paint)
                }
                circle(357f, 36f, 18f, 0xFFDAEFEC.toInt())
                line(341f, 50f, 375f, 50f, faint)
            }
            106 -> {
                for (x in 30..375 step 11) for (y in 62..574 step 11) {
                    circle(x.toFloat(), y.toFloat(), .75f, faint)
                }
                for (x in 26..68 step 14) circle(x.toFloat(), 31f, 2.2f, ink)
            }
            107 -> {
                rect(0f, 0f, 400f, 74f, 0xFF262724.toInt())
                rect(28f, 25f, 171f, 32f, 0xFFF8F8F4.toInt())
                rect(28f, 42f, 108f, 45f, 0xFFBDBDB8.toInt())
                line(28f, 568f, 372f, 568f, ink, 2f)
                line(28f, 573f, 372f, 573f, faint)
            }
            108 -> {
                line(29f, 39f, 372f, 39f, faint)
                line(29f, 567f, 372f, 567f, faint)
                for ((x, y) in listOf(345f to 34f, 366f to 44f, 46f to 567f)) {
                    for ((dx, dy) in listOf(0f to -7f, 6f to -2f, 4f to 5f, -4f to 5f, -6f to -2f)) {
                        circle(x + dx, y + dy, 4.2f, 0xFFF0B8CD.toInt())
                    }
                    circle(x, y, 2.8f, 0xFFD59872.toInt())
                }
            }
        }
    } finally {
        canvas.restoreToCount(checkpoint)
    }
}
