package com.healthdiary.app.ui.collage

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.DashPathEffect
import kotlin.math.*

internal fun drawCollageShape(canvas: Canvas, item: CollageItem, cx: Float, cy: Float, doodleProgress: Float = 1f) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = item.textColor.toInt(); alpha = (android.graphics.Color.alpha(item.textColor.toInt()) * item.textOpacity.coerceIn(0f,1f)).toInt()
        style = Paint.Style.STROKE; strokeWidth = 1.5f; strokeCap = Paint.Cap.ROUND
    }
    val w = item.artWidth; val h = item.artHeight
    when (item.shapeKind) {
        "doodle" -> drawDoodle(canvas, item, cx, cy, doodleProgress)
        "ring" -> { paint.pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f); canvas.drawOval(cx-w/2+2,cy-h/2+2,cx+w/2-2,cy+h/2-2,paint) }
        "arrow" -> {
            val dx=item.arrowDx; val dy=item.arrowDy
            canvas.drawLine(cx-dx/2,cy-dy/2,cx+dx/2,cy+dy/2,paint)
            val angle=atan2(dy,dx); val fork=minOf(8f,hypot(dx,dy)*.2f)
            for (a in listOf(angle+.45f,angle-.45f)) canvas.drawLine(cx+dx/2,cy+dy/2,cx+dx/2-cos(a)*fork,cy+dy/2-sin(a)*fork,paint)
        }
        "foodSparkle" -> {
            paint.strokeWidth = minOf(w,h)*.045f
            val path = android.graphics.Path().apply {
                moveTo(cx,cy-h*.4f)
                quadTo(cx+w*.05f,cy-h*.05f,cx+w*.30f,cy)
                quadTo(cx+w*.05f,cy+h*.05f,cx,cy+h*.4f)
                quadTo(cx-w*.05f,cy+h*.05f,cx-w*.30f,cy)
                quadTo(cx-w*.05f,cy-h*.05f,cx,cy-h*.4f)
                close()
            }
            canvas.drawPath(path,paint)
            canvas.drawLine(cx+w*.38f,cy-h*.30f,cx+w*.45f,cy-h*.42f,paint)
        }
        "foodCurlLeft", "foodCurlRight" -> {
            fun x(v: Float) = cx + ((if(item.shapeKind == "foodCurlLeft") v else 1-v)-.5f)*w
            fun y(v: Float) = cy + (v-.5f)*h
            paint.strokeWidth = (minOf(w,h)*.042f).coerceAtLeast(1f)
            val path = android.graphics.Path().apply {
                moveTo(x(.92f),y(.12f))
                cubicTo(x(.88f),y(.66f),x(.48f),y(.86f),x(.10f),y(.70f))
            }
            canvas.drawPath(path,paint)
            canvas.drawLine(x(.10f),y(.70f),x(.23f),y(.57f),paint)
            canvas.drawLine(x(.10f),y(.70f),x(.20f),y(.88f),paint)
        }
        "foodPointer" -> {
            // An open hand-drawn circle, followed by a curling leader to the caption.
            // Normalized geometry is shared by template, free editor and image export.
            fun x(value: Float) = cx + (value - .5f) * w
            fun y(value: Float) = cy + (value - .5f) * h
            paint.strokeWidth = minOf(w, h) * .009f
            paint.pathEffect = DashPathEffect(floatArrayOf(w * .025f, w * .022f), 0f)
            canvas.drawArc(x(.06f), y(.04f), x(.91f), y(.82f), 52f, 310f, false, paint)
            paint.pathEffect = null
            val path = android.graphics.Path().apply {
                moveTo(x(.90f), y(.48f))
                cubicTo(x(1f), y(.52f), x(.98f), y(.79f), x(.85f), y(.78f))
                cubicTo(x(.72f), y(.77f), x(.87f), y(.62f), x(.91f), y(.79f))
                cubicTo(x(.93f), y(.89f), x(.73f), y(.91f), x(.62f), y(.96f))
            }
            canvas.drawPath(path, paint)
            val direction = atan2(.05f * h, -.11f * w)
            val fork = minOf(w, h) * .055f
            for (a in listOf(direction + .48f, direction - .48f)) {
                canvas.drawLine(x(.62f), y(.96f), x(.62f) - cos(a) * fork, y(.96f) - sin(a) * fork, paint)
            }
        }
        else -> { paint.style=Paint.Style.FILL; canvas.drawRect(cx-w/2,cy-h/2,cx+w/2,cy+h/2,paint) }
    }
}
