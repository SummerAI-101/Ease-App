package com.healthdiary.app.ui.notes

import androidx.compose.ui.graphics.toArgb
import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.healthdiary.app.data.fonts.BundledFonts

/** Full-height image export, so imported photographs below the editor viewport are included. */
object NoteJournalExport {
    fun render(context: Context, date: String, text: String, paths: List<String>, colorId: Int, templateId: Int = 0, entries: List<NotePhotoEntry> = emptyList(), document: NoteCanvasDocument? = null): Bitmap {
        if (templateId in ActiveNoteTemplateIds) return renderCollage(context,date,text,paths,templateId,entries,document)
        val width=1200
        if(document!=null) {
            val canvasWidth=width-144f;val pageHeight=(canvasWidth/NoteCanvasDocument.ASPECT*NoteCanvasNative.pageCount(context,document,entries)+270).toInt()
            val result=Bitmap.createBitmap(width,pageHeight,Bitmap.Config.ARGB_8888);val c=Canvas(result)
            c.drawColor(stationeryTone(templateId).fill.toArgb())
            NoteAiPaper.draw(context,c,templateId,width.toFloat(),pageHeight.toFloat())
            val header=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=0xFF776453.toInt();textSize=32f;typeface=com.healthdiary.app.data.fonts.BundledFonts.typeface(context,com.healthdiary.app.data.fonts.BundledFonts.shareTitleId) }
            c.drawText(date,72f,100f,header)
            NoteCanvasNative.draw(context,c,document,entries,72f,160f,canvasWidth,page=-1)
            header.typeface=com.healthdiary.app.data.fonts.BundledFonts.typeface(context,com.healthdiary.app.data.fonts.BundledFonts.shareBodyId);header.textSize=25f
            c.drawText("Ease / 把今天留给以后的自己",72f,pageHeight-45f,header)
            return result
        }
        val bodyFace = NoteCanvasNative.noteFace(context, "")
        val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(65,58,45); textSize=40f; typeface=bodyFace }
        val layout=StaticLayout.Builder.obtain(text,0,text.length,paint,width-144).setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(12f,1f).build()
        val captions=paths.map { path -> entries.find { it.path==path } ?: NotePhotoEntry(path) }
        val sizes=captions.map { NotePhotoCanvas.storyHeight(context,it,(width-144).toFloat(),paint).toInt() }
        val height=260+layout.height+sizes.sumOf { it+72 }+120
        require(height<=24000) { "内容较长，请使用本子的 PDF 导出" }
        val image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(image)
            val tone = stationeryTone(templateId)
            canvas.drawColor(tone.fill.toArgb())
            paint.textSize=25f; paint.color=Color.rgb(145,132,110)
            val header = Paint(paint).apply { typeface = BundledFonts.typeface(context, BundledFonts.shareTitleId) }
            canvas.drawText("EASE / ${noteStyleName(normalizeTemplateId(templateId))}",72f,90f,header)
            canvas.drawText(date,72f,140f,header)
            paint.textSize=40f; paint.color=Color.rgb(65,58,45)
            canvas.save(); canvas.translate(72f,200f); layout.draw(canvas); canvas.restore()
            var y=220f+layout.height
            captions.forEachIndexed { index,entry ->
                NotePhotoCanvas.drawStory(context,canvas,entry,72f,y,(width-144).toFloat(),paint,date,index)
                y+=sizes[index]+72
            }
            paint.color=Color.rgb(145,132,110); paint.textSize=24f
            val footer = Paint(paint).apply { typeface = BundledFonts.typeface(context, BundledFonts.shareBodyId) }
            canvas.drawText("把今天，留给以后的自己。",72f,height-54f,footer)
            return image
        } catch (failure: Throwable) { image.recycle(); throw failure }
    }

    private fun renderCollage(context: Context,date: String,text: String,paths: List<String>,template: Int,
        entries: List<NotePhotoEntry>,document: NoteCanvasDocument?): Bitmap {
        val doc=document ?: NoteCanvasDocument.fromLegacy(text,entries.ifEmpty { paths.map { NotePhotoEntry(it) } })
        val photos=entries.ifEmpty { paths.map { NotePhotoEntry(it) } }
        val area=collageWritingArea(template)
        val width=1200
        val innerWidth=width*area.width()-36f
        val pageHeight=((innerWidth/NoteCanvasDocument.ASPECT+110f)/area.height()).toInt()
        val pages=NoteCanvasNative.pageCount(context,doc,photos)
        require(pageHeight.toLong()*pages<=24000) { "内容较长，请使用本子的 PDF 导出" }
        val image=Bitmap.createBitmap(width,pageHeight*pages,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(image)
            val header=Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color=0xFF776453.toInt();textSize=30f
                typeface=BundledFonts.typeface(context, BundledFonts.shareTitleId)
            }
            repeat(pages) { page ->
                canvas.save();canvas.translate(0f,(page*pageHeight).toFloat())
                NoteAiPaper.draw(context,canvas,template,width.toFloat(),pageHeight.toFloat())
                val x=width*area.left+18f;val y=pageHeight*area.top+18f
                canvas.drawText(date,x,y+30f,header)
                NoteCanvasNative.draw(context,canvas,doc,photos,x,y+70f,innerWidth,page=page)
                canvas.restore()
            }
            return image
        } catch(failure: Throwable) { image.recycle();throw failure }
    }
}
