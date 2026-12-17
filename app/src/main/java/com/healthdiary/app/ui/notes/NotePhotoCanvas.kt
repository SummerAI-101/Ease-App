package com.healthdiary.app.ui.notes

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Native counterpart of the small paper print, used by both PDF and image export. */
internal object NotePhotoCanvas {
    fun drawPrint(context: Context, canvas: Canvas, path: String, area: RectF, date: String, index: Int, uniform: Boolean = false) {
        val image=BitmapFactory.decodeFile(NotePhotos.file(context,path).absolutePath,BitmapFactory.Options().apply { inSampleSize=2 }) ?: return
        try {
            val fit=minOf(area.width()/image.width,area.height()/image.height)
            val w=image.width*fit;val h=image.height*fit
            val target=RectF(area.centerX()-w/2,area.centerY()-h/2,area.centerX()+w/2,area.centerY()+h/2)
            canvas.drawBitmap(image,null,target,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } finally { image.recycle() }
    }
    private fun layout(text: String,width: Float,paint: TextPaint): StaticLayout =
        StaticLayout.Builder.obtain(text,0,text.length,paint,width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(paint.textSize*.4f,1f).build()
    private fun printHeight(context: Context,path: String,width: Float): Float {
        return width*.44f+24f
    }
    fun storyHeight(context: Context,entry: NotePhotoEntry,width: Float,paint: TextPaint): Float {
        if(entry.layout.isNotBlank()) return width/.85f
        val side=width*.24f
        val top=if(entry.top.isBlank()) 0 else layout(entry.top,width,paint).height
        val bottom=if(entry.bottom.isBlank()) 0 else layout(entry.bottom,width,paint).height
        val sides=maxOf(if(entry.left.isBlank()) 0 else layout(entry.left,side,paint).height,
            if(entry.right.isBlank()) 0 else layout(entry.right,side,paint).height)
        return top+bottom+maxOf(printHeight(context,entry.path,width),sides.toFloat())+48f
    }
    fun drawStory(context: Context,canvas: Canvas,entry: NotePhotoEntry,left: Float,top: Float,width: Float,
        paint: TextPaint,date: String,index: Int) {
        if(entry.layout.isNotBlank()) {
            val o=photoLayout(entry); val height=width/.85f
            canvas.save();canvas.clipRect(left,top,left+width,top+height)
            val x=left+width*o.optDouble("px",.28).toFloat();val y=top+height*o.optDouble("py",.25).toFloat()
            drawPrint(context,canvas,entry.path,RectF(x,y,x+width*o.optDouble("w",.46).toFloat(),y+minOf(height*.9f,width*o.optDouble("w",.46).toFloat()/NotePhotoCache.ratio(context,entry.path))),date,index)
            val textPaint=TextPaint(paint).apply {
                color=o.optLong("color",0xFF51483D).toInt();textSize=o.optDouble("size",16.0).toFloat()*width/340f
                typeface=com.healthdiary.app.data.fonts.BundledFonts.typeface(context,o.optString("font","dymon_hand"))
            }
            listOf("top" to entry.top,"left" to entry.left,"right" to entry.right,"bottom" to entry.bottom).forEachIndexed { i,(key,text) ->
                if(text.isNotBlank()) {
                    val tx=left+width*o.optDouble(key+"x",doubleArrayOf(.05,.02,.73,.05)[i]).toFloat()
                    val ty=top+height*o.optDouble(key+"y",doubleArrayOf(.04,.30,.30,.77)[i]).toFloat()
                    val l=layout(text,width*(if(i==1 || i==2) .25f else .88f),textPaint)
                    canvas.save();canvas.translate(tx,ty);l.draw(canvas);canvas.restore()
                }
            }
            canvas.restore();return
        }
        fun draw(text: String,x: Float,y: Float,w: Float): Float {
            if(text.isBlank()) return 0f
            val layout=layout(text,w,paint)
            canvas.save();canvas.translate(x,y);layout.draw(canvas);canvas.restore()
            return layout.height.toFloat()
        }
        var y=top+draw(entry.top,left,top,width)+12
        val side=width*.24f
        val sideH=maxOf(if(entry.left.isBlank()) 0 else layout(entry.left,side,paint).height,
            if(entry.right.isBlank()) 0 else layout(entry.right,side,paint).height)
        val photoH=printHeight(context,entry.path,width)
        val rowH=maxOf(photoH,sideH.toFloat())
        val leftH=if(entry.left.isBlank()) 0 else layout(entry.left,side,paint).height
        val rightH=if(entry.right.isBlank()) 0 else layout(entry.right,side,paint).height
        draw(entry.left,left,y+(rowH-leftH)/2,side)
        drawPrint(context,canvas,entry.path,RectF(left+side,y+(rowH-photoH)/2,left+width-side,y+(rowH+photoH)/2),date,index,uniform=true)
        draw(entry.right,left+width-side,y+(rowH-rightH)/2,side)
        y+=rowH+12
        draw(entry.bottom,left,y,width)
    }
}
