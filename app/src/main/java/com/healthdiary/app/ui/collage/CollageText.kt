package com.healthdiary.app.ui.collage

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import kotlin.math.max

/** One geometry and font pipeline for editing previews and exported artwork. */
internal fun collageTextPaint(item: CollageItem, density: Float, marker: Typeface?): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = item.textColor.toInt()
        alpha = (android.graphics.Color.alpha(item.textColor.toInt()) * item.textOpacity.coerceIn(0f,1f)).toInt()
        letterSpacing = item.letterSpacing
        textSize = item.fontSize * density
        textAlign = Paint.Align.CENTER
        val family = if (item.fontId != "legacy") marker ?: Typeface.DEFAULT else when (item.fontFamilyIndex) {
            0 -> marker ?: Typeface.DEFAULT
            2 -> Typeface.SERIF
            3 -> Typeface.create("cursive", Typeface.NORMAL)
            4 -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        typeface = Typeface.create(family, when {
            item.fontWeight >= 700 && item.italic -> Typeface.BOLD_ITALIC
            item.fontWeight >= 700 -> Typeface.BOLD
            item.italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        })
    }

private fun shapedText(item: CollageItem) = item.text.replace('\n', ' ')
private fun radius(item: CollageItem, paint: TextPaint): Float {
    if (item.arcRadius > 0f) return item.arcRadius
    val radians = if (item.textShape == 3) Math.toRadians(300.0).toFloat() else Math.toRadians(120.0).toFloat()
    return max(paint.textSize * 2f, paint.measureText(shapedText(item)) / radians)
}

private fun artPaths(item: CollageItem, paint: TextPaint): Pair<List<Path>, RectF> {
    val lines=item.text.split('\n')
    val r=radius(item,paint)
    val bounds=RectF()
    val paths=lines.mapIndexed { index,line ->
        val rr=if(item.textShape==3) r+index*paint.fontSpacing*item.lineSpacing else r
        val sweep=if(item.textShape==3) 300f else (paint.measureText(line)/rr*180f/Math.PI.toFloat()).coerceIn(1f,150f)
        Path().apply {
            val dy=if(item.textShape==3) 0f else index*paint.fontSpacing*item.lineSpacing
            when(item.textShape) {
                1 -> addArc(RectF(-rr,dy,rr,dy+2*rr),270f-sweep/2,sweep)
                2 -> addArc(RectF(-rr,dy-2*rr,rr,dy),90f+sweep/2,-sweep)
                else -> addArc(RectF(-rr,-rr,rr,rr),-240f,300f)
            }
            val lineBounds=RectF();computeBounds(lineBounds,true)
            lineBounds.inset(-paint.textSize*.55f,-paint.textSize*.65f)
            if(index==0) bounds.set(lineBounds) else bounds.union(lineBounds)
        }
    }
    return paths to bounds
}

internal fun textBounds(item: CollageItem, paint: TextPaint): Pair<Float,Float> {
    if(item.textShape!=0) return artPaths(item,paint).second.let { it.width() to it.height() }
    val lines=item.text.split('\n');val pad=paint.textSize*.6f
    return max(lines.maxOfOrNull { paint.measureText(it) } ?: 0f,paint.textSize)+pad to
        (lines.size*paint.fontSpacing*item.lineSpacing+pad)
}

internal fun drawCollageText(canvas: Canvas,item: CollageItem,paint: TextPaint) {
    val geometry=if(item.textShape==0) null else artPaths(item,paint)
    fun draw() {
        if (geometry != null) {
            paint.textAlign=Paint.Align.LEFT
            canvas.save();canvas.translate(-geometry.second.centerX(),-geometry.second.centerY())
            item.text.split('\n').forEachIndexed { index,line ->
                val path=geometry.first[index]
                val length=PathMeasure(path,false).length
                canvas.drawTextOnPath(line,path,max(0f,(length-paint.measureText(line))/2),0f,paint)
            }
            canvas.restore()
        } else {
            paint.textAlign = Paint.Align.CENTER
            val lines = item.text.split('\n')
            val baseline = -(paint.fontMetrics.ascent + paint.fontMetrics.descent) / 2f - (lines.size - 1) * paint.fontSpacing * item.lineSpacing / 2f
            val width = lines.maxOfOrNull { paint.measureText(it) } ?: 0f
            paint.textAlign = when (item.textAlignIndex) { 0 -> Paint.Align.LEFT; 2 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
            val x = when (item.textAlignIndex) { 0 -> -width / 2; 2 -> width / 2; else -> 0f }
            lines.forEachIndexed { index, line -> canvas.drawText(line, x, baseline + index * paint.fontSpacing * item.lineSpacing, paint) }
        }
    }
    val ink = paint.color
    if (item.textEffect == 1) {
        paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = paint.textSize * .12f
        paint.color = android.graphics.Color.WHITE
        draw()
        paint.style = Paint.Style.FILL
        paint.color = ink
    } else if (item.textEffect == 2) {
        paint.setShadowLayer(paint.textSize * .09f, 0f, paint.textSize * .06f, 0x55000000)
    }
    draw()
    paint.clearShadowLayer()
}
