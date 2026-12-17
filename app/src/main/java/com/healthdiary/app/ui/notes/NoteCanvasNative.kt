package com.healthdiary.app.ui.notes

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.healthdiary.app.data.fonts.FontRepository

internal object NoteCanvasNative {
    fun pageCount(context: Context,document: NoteCanvasDocument,photos: List<NotePhotoEntry> = emptyList()): Int {
        val width=680f;val height=width/NoteCanvasDocument.ASPECT
        val bottom=document.texts.maxOfOrNull { node ->
            val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize=16f*node.scale*width/340f
                typeface=noteFace(context, node.fontId)
            }
            val layout=StaticLayout.Builder.obtain(node.text,0,node.text.length,paint,(width*(node.width*node.scale).coerceIn(.12f,.96f)).toInt().coerceAtLeast(1)).setIncludePad(false).setLineSpacing(paint.textSize*.5f,1f).build()
            node.y*height+layout.height+24f
        } ?: height
        val photoBottom=photos.mapIndexed { index,raw ->
            val o=photoLayout(NoteCanvasDocument.photo(raw,index))
            height*o.optDouble("py",.24).toFloat()+
                minOf(height*.95f,width*o.optDouble("w",.46).toFloat()/NotePhotoCache.ratio(context,raw.path))
        }.maxOrNull() ?: 0f
        return kotlin.math.ceil(maxOf(bottom,photoBottom)/height).toInt().coerceIn(1,40)
    }
    fun draw(context: Context,canvas: Canvas,document: NoteCanvasDocument,photos: List<NotePhotoEntry>,
        left: Float,top: Float,width: Float,page: Int=0) {
        val height=width/NoteCanvasDocument.ASPECT
        canvas.save();canvas.clipRect(left,top,left+width,top+height*(if(page<0) pageCount(context,document,photos) else 1));canvas.translate(0f,-height*page.coerceAtLeast(0))
        photos.forEachIndexed { index,raw ->
            val entry=NoteCanvasDocument.photo(raw,index);val o=photoLayout(entry)
            val pw=width*o.optDouble("w",.46).toFloat().coerceIn(.12f,.95f)
            val ph=minOf(height*.95f,pw/NotePhotoCache.ratio(context,entry.path))
            val x=left+width*o.optDouble("px",.25).toFloat();val y=top+height*o.optDouble("py",.24).toFloat()
            canvas.save();canvas.rotate(o.optDouble("rotation",0.0).toFloat(),x+pw/2,y+ph/2)
            NotePhotoCanvas.drawPrint(context,canvas,entry.path,RectF(x,y,x+pw,y+ph),"",index);canvas.restore()
        }
        document.texts.filter { it.text.isNotBlank() }.forEach { node ->
            val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=if(node.color==0L) 0xFF403D37.toInt() else node.color.toInt();textSize=16f*node.scale*width/340f;typeface=noteFace(context, node.fontId) }
            val textWidth=(width*(node.width*node.scale).coerceIn(.12f,.96f)).toInt().coerceAtLeast(1)
            val layout=StaticLayout.Builder.obtain(node.text,0,node.text.length,paint,textWidth)
                .setIncludePad(false).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(paint.textSize*.5f,1f).build()
            val frameWidth = maxOf(layout.getLineWidth(0), width * 84f / 340f)
            val frameHeight = maxOf(layout.height.toFloat(), width * 48f / 340f)
            canvas.save();canvas.translate(left+width*node.x,top+height*node.y);canvas.rotate(node.rotation,frameWidth/2,frameHeight/2);layout.draw(canvas);canvas.restore()
        }
        canvas.restore()
    }
    fun preview(context: Context,note: com.healthdiary.app.data.entity.NoteEntity,page: Int=0): Bitmap {
        val image=Bitmap.createBitmap(680,(680/NoteCanvasDocument.ASPECT).toInt(),Bitmap.Config.ARGB_8888)
        val doc=NoteCanvasDocument.read(note.photosJson) ?: NoteCanvasDocument.fromLegacy(note.content,NotePhotos.entries(note.photosJson))
        draw(context,Canvas(image),doc,NotePhotos.entries(note.photosJson),0f,0f,680f,page)
        return image
    }

    internal fun noteFace(context: Context, id: String): Typeface {
        val fonts = FontRepository.get(context)
        return fonts.loadCached(id.ifBlank { FontRepository.interfaceFontId })
            ?: fonts.loadCached(FontRepository.interfaceFontId) ?: Typeface.DEFAULT
    }
}
