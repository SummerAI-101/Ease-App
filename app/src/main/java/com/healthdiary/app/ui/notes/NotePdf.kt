package com.healthdiary.app.ui.notes

import androidx.compose.ui.graphics.toArgb
import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.healthdiary.app.R
import com.healthdiary.app.data.entity.NoteEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 把一本本子导成 A5 的 PDF。
 *
 * ## 为什么用 `PdfDocument` 而不是「截图再拼」
 *
 * PDF 里是**真文字**：能选中、能搜索、放大不糊，文件也只有几十 KB。
 * 走位图的话同样一本要好几 MB，而且中文一放大就是糊的。
 *
 * ## 字体
 *
 * 断行测量和 PDF 绘制使用同一款字体。
 *
 * ## 分页口径和屏幕上**共用同一套**
 *
 * 行断句用 [wrapTextLines]（`StaticLayout`），分页用 `NoteBookPager.paginate`，
 * 导出沿用阅读器的分页算法，并按分享字体的实际字宽重新断行。
 * 唯一的差别是纸张尺寸不同，所以每页能放几行要各自算。
 */
object NotePdf {

    /** A5 = 148×210mm，在 PDF 的 72dpi 坐标系里约 420×595 pt */
    const val PAGE_W = 420
    const val PAGE_H = 595

    private const val MARGIN = 40f
    private const val HEADER_H = 76f
    private const val FOOTER_H = 70f
    private const val LINE_H = 19f

    /** PDF 里的字号（pt）。正文 12pt 在 A5 上约等于纸质书的正文字号 */
    private const val SIZE_BODY = 12f
    private const val SIZE_HEAD = 10f
    private const val SIZE_HEADER = 13f
    private const val SIZE_FOOTER = 9f
    private const val SIZE_COVER_MONTH = 30f
    private const val SIZE_COVER_COUNT = 12f

    /** 奶油纸的底色，和屏幕上 `NoteTemplateCard` 的纸条模板同一支色 */
    private const val PAPER = 0xFFFBF5E6.toInt()
    private const val INK = 0xFF4A4131.toInt()
    private const val FAINT = 0xFF9A8F76.toInt()
    private const val RULE = 0xFFD9CDAE.toInt()

    /** 正文左右各留一点缩进，让日期行看起来像挂在页眉下面 */
    private const val BODY_INDENT = 14f

    /** 一页正文区能放几行 */
    private fun linesPerPage(): Int {
        val contentH = PAGE_H - MARGIN - HEADER_H - FOOTER_H - MARGIN
        return (contentH / LINE_H).toInt().coerceAtLeast(NoteBookPager.MIN_KEEP)
    }

    /**
     * PDF 里要印的字。**都从资源里取好再传进来**，这个类只认字面量 ——
     * 它会在 IO 线程上被调用，那里没有 `CompositionLocal`、拿不到 `stringResource`。
     *
     * [pageFormat] 是**模板串**（形如 `%1$d / %2$d`），页码在画的时候用 `String.format` 填。
     * 之所以不传一个 `(Int, Int) -> String` 的 lambda：那个 lambda 里就得调 `stringResource`，
     * 而它只能在组合里跑。
     */
    data class Texts(
        val monthLabel: String,   // 页眉那个「10月」
        val headerLabel: String,  // 「Notes」
        val fileName: String,
        val coverCount: String,   // 「共 11 篇」
        val pageFormat: String
    )

    /**
     * 生成并落到本地，返回**可以直接分享的 content uri**。
     *
     * - API 29+：写进系统下载目录（`MediaStore.Downloads`），返回它的 uri；
     * - API 26–28：本 App **没有** `WRITE_EXTERNAL_STORAGE`，写不进公共下载目录，
     *   所以退化成「写进 `cacheDir/notes` 再用 FileProvider 分享」——
     *   文件仍然能发出去，只是不落在「下载」里。这是**有意的降级**，
     *   不是漏写：为两个旧版本申请一个全盘写权限不值得。
     *
     * ⚠️ **耗时，必须在 IO 线程调用**（生成 + 压缩都是大头）。
     */
    fun export(
        context: Context,
        monthKey: String,
        notes: List<NoteEntity>,
        texts: Texts,
        stampStyle: Int = 0
    ): Uri? = try {
        val pages = buildPages(context, notes, NoteBooks.isYear(monthKey))
        val bytes = render(context, monthKey, pages, texts, stampStyle)
        val name = texts.fileName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToDownloads(context, name, bytes) ?: writeToCacheAndShare(context, name, bytes)
        } else {
            writeToCacheAndShare(context, name, bytes)
        }
    } catch (t: Throwable) {
        Log.e("EaseNoteBook", "导出 PDF 失败", t)
        null
    }

    /** 按内容分页。行断句和分页口径见文件头 */
    private fun buildPages(context: Context, notes: List<NoteEntity>,annual: Boolean=false): List<List<BookLine>> {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = com.healthdiary.app.data.fonts.BundledFonts.typeface(context, com.healthdiary.app.data.fonts.BundledFonts.MILK)
            textSize = SIZE_BODY
            color = INK
        }
        val width = (PAGE_W - MARGIN * 2 - BODY_INDENT).toInt()
        val readingNotes=if(annual) notes.map { n -> n.copy(photosJson=NotePhotos.encodeEntries(NotePhotos.entries(n.photosJson).map {it.copy(layout="")})) } else notes
        val blocks = NoteBookPager.blocksOf(readingNotes, photoRows = if(annual) 3 else kotlin.math.ceil(width/NoteCanvasDocument.ASPECT/LINE_H).toInt().coerceIn(1,(linesPerPage()-1).coerceAtLeast(1)), singlePhotoRows = if(annual) 2 else 3,
            canvasPages={ note -> NoteCanvasDocument.read(note.photosJson)?.let { NoteCanvasNative.pageCount(context,it,NotePhotos.entries(note.photosJson)) } ?: 1 },
                        wrapPhoto={ value,fraction -> value.lines().flatMap { wrapTextLines(it,paint,(width*fraction).toInt().coerceAtLeast(1)) } }) { n ->
            // 心情文案那句已经并在 content 里了，这里不用再拼
            val raw = NoteBookPager.trimTrailingBlank(n.content.split("\n"))
            raw.flatMap { wrapTextLines(it, paint, width) }.ifEmpty { listOf("") }
        }
        return NoteBookPager.journalPages(blocks, linesPerPage(),compact=annual).ifEmpty { listOf(emptyList()) }
    }

    private fun render(
        context: Context,
        monthKey: String,
        pages: List<List<BookLine>>,
        texts: Texts,
        stampStyle: Int
    ): ByteArray {
        val doc = PdfDocument()
        var pageNo = 1

        // ---- 封面页 ----
        val cover = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo++).create())
        drawCover(context, cover.canvas, monthKey, texts)
        doc.finishPage(cover)

        // ---- 内容页 ----
        val total = pages.size
        pages.forEachIndexed { i, lines ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo++).create())
            drawContentPage(context, page.canvas, lines, i + 1, total, texts, stampStyle,NoteBooks.isYear(monthKey))
            doc.finishPage(page)
        }

        val out = java.io.ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun drawCover(context: Context, canvas: Canvas, monthKey: String, texts: Texts) {
        canvas.drawColor(Color.WHITE)
        val width=PAGE_W-MARGIN*2
        val height=minOf(PAGE_H-MARGIN*4,width*1.4f)
        canvas.save();canvas.translate(MARGIN,MARGIN*2)
        NotebookCoverArt.draw(context,canvas,monthKey,width,height)
        canvas.restore()
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=FAINT;textSize=10f;textAlign=Paint.Align.CENTER }
        canvas.drawText(texts.coverCount,PAGE_W/2f,MARGIN*2+height+22f,paint)
    }

    private fun drawContentPage(
        context: Context,
        canvas: Canvas,
        lines: List<BookLine>,
        index: Int,
        total: Int,
        texts: Texts,
        stampStyle: Int, annual: Boolean=false
    ) {
        if (lines.isEmpty()) {
            canvas.drawColor(0xFFFFFDF9.toInt())
            return
        }
        canvas.drawColor(PAPER)
        val canvasNote=lines.filterIsInstance<BookLine.Photo>().firstOrNull { NoteCanvasDocument.read(it.note.photosJson)!=null }?.note
        val paperNote=canvasNote ?: lines.filterIsInstance<BookLine.Head>().firstOrNull()?.note
        val template=if(annual) 11 else paperNote?.templateId ?: 0
        val collagePhoto=lines.filterIsInstance<BookLine.Photo>().singleOrNull { NoteCanvasDocument.read(it.note.photosJson)!=null }
        if(!annual && template in ActiveNoteTemplateIds && collagePhoto!=null &&
            lines.none { it is BookLine.Body || (it is BookLine.Head && it.note.id!=collagePhoto.note.id) }) {
            NoteAiPaper.draw(context,canvas,template,PAGE_W.toFloat(),PAGE_H.toFloat())
            val area=collageWritingArea(template)
            val x=PAGE_W*area.left+5f;val y=PAGE_H*area.top+5f
            val width=PAGE_W*area.width()-10f
            val doc=checkNotNull(NoteCanvasDocument.read(collagePhoto.note.photosJson))
            val datePaint=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=FAINT;textSize=10f }
            canvas.drawText(collagePhoto.note.date,x,y+10f,datePaint)
            val availableHeight=PAGE_H*area.height()-34f
            val scale=minOf(1f,availableHeight/(width/NoteCanvasDocument.ASPECT))
            canvas.save();canvas.translate(x,y+24f);canvas.scale(scale,scale)
            NoteCanvasNative.draw(context,canvas,doc,NotePhotos.entries(collagePhoto.note.photosJson),0f,0f,width,page=collagePhoto.canvasPage)
            canvas.restore()
            return
        }
        NoteAiPaper.draw(context,canvas,template,PAGE_W.toFloat(),PAGE_H.toFloat())

        // 页眉：Notes ......... 10月
        val header = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = com.healthdiary.app.data.fonts.BundledFonts.typeface(context, com.healthdiary.app.data.fonts.BundledFonts.MILK)
            textSize = SIZE_HEADER
            color = FAINT
        }
        canvas.drawText(texts.headerLabel, MARGIN, MARGIN + 22f, header)
        val headerRight = Paint(header).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(texts.monthLabel, PAGE_W - MARGIN, MARGIN + 22f, headerRight)

        // 正文
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = com.healthdiary.app.data.fonts.BundledFonts.typeface(context, com.healthdiary.app.data.fonts.BundledFonts.MILK)
            textSize = SIZE_BODY
            color = INK
        }
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = com.healthdiary.app.data.fonts.BundledFonts.typeface(context, com.healthdiary.app.data.fonts.BundledFonts.MILK)
            textSize = SIZE_HEAD
            color = FAINT
        }
        val iconSize = (SIZE_HEAD * 1.5f).toInt()

        var photosRemaining=lines.count { it is BookLine.Photo }
        val photoGap=if(photosRemaining>1) ((linesPerPage()-lines.sumOf { it.units })*LINE_H).coerceAtLeast(0f)/(photosRemaining-1) else 0f
        var baseline = MARGIN + HEADER_H + LINE_H * 0.75f
        for (line in lines) {
            when (line) {
                is BookLine.Head -> {
                    canvas.drawText(noteMonthDay(line.note.date), MARGIN + BODY_INDENT, baseline, head)
                    val mood = NoteMood.byLevel(line.note.moodLevel)
                    val icon = ContextCompat.getDrawable(
                        context,
                        mood?.iconRes ?: R.drawable.glyph_blank_mood
                    )
                    if (icon != null) {
                        val x = (MARGIN + BODY_INDENT + head.measureText(noteMonthDay(line.note.date)) + 5f).toInt()
                        val top = (baseline - iconSize * 0.85f).toInt()
                        icon.setBounds(x, top, x + iconSize, top + iconSize)
                        icon.setTint(
                            when (mood) {
                                null -> FAINT
                                else -> Color.argb(0xCC, 0x4A, 0x41, 0x31)
                            }
                        )
                        icon.draw(canvas)
                    }
                }

                is BookLine.Body -> canvas.drawText(line.text, MARGIN + BODY_INDENT, baseline, body)

                is BookLine.Photo -> {
                    val fullW=PAGE_W-MARGIN*2-BODY_INDENT
                    val top=baseline-LINE_H+3
                    val start=MARGIN+BODY_INDENT
                    fun cell(photo: BookLine.Photo,x: Float,width: Float,paired: Boolean) {
                        val doc=NoteCanvasDocument.read(photo.note.photosJson)
                        if(doc!=null) {
                            val scale=minOf(width/680f,LINE_H*photo.units/(680f/NoteCanvasDocument.ASPECT))
                            canvas.save();canvas.translate(x,top);canvas.scale(scale,scale)
                            NoteCanvasNative.draw(context,canvas,doc,NotePhotos.entries(photo.note.photosJson),0f,0f,680f,page=photo.canvasPage)
                            canvas.restore();return
                        }
                        val free=NotePhotos.entries(photo.note.photosJson).firstOrNull { it.path==photo.paths.first() && it.layout.isNotBlank() }
                        if(free!=null) {
                            val scale=minOf(width/680f,LINE_H*photo.units/(680f/.85f))
                            canvas.save();canvas.translate(x,top);canvas.scale(scale,scale)
                            NotePhotoCanvas.drawStory(context,canvas,free,0f,0f,680f,android.text.TextPaint(body),photo.note.date,0)
                            canvas.restore();return
                        }
                        val index=NotePhotos.paths(photo.note.photosJson).indexOf(photo.paths.first())
                        val right=index%2!=0
                        val captionCenter=x+width*(if(paired) .5f else if(right) .60f else .40f)
                        photo.topLines.forEachIndexed { i,text -> canvas.drawText(text,captionCenter-body.measureText(text)/2,baseline+i*LINE_H,body) }
                        val photoTop=top+photo.topLines.size*LINE_H
                        val left=x+if(paired) 0f else width*(if(right) .38f else .18f)
                        val photoW=if(paired) width else width*.44f
                        fun side(values: List<String>,sx: Float) {
                            val y=photoTop+(LINE_H*photo.printRows-values.size*LINE_H)/2+SIZE_BODY
                            values.forEachIndexed { i,text -> canvas.drawText(text,sx,y+i*LINE_H,body) }
                        }
                        side(photo.leftLines,x);side(photo.rightLines,left+photoW)
                        NotePhotoCanvas.drawPrint(context,canvas,photo.paths.first(),RectF(left,photoTop,left+photoW,photoTop+LINE_H*photo.printRows-3),photo.note.date,index,uniform=true)
                        photo.bottomLines.forEachIndexed { i,text -> canvas.drawText(text,captionCenter-body.measureText(text)/2,baseline+(photo.topLines.size+photo.printRows+i)*LINE_H,body) }
                    }
                    if(line.cells.isEmpty()) cell(line,start,fullW,false)
                    else line.cells.forEachIndexed { index,photo -> cell(photo,start+index*(fullW+8)/2,(fullW-8)/2,true) }

                }
                is BookLine.Gap -> Unit
            }
            baseline += LINE_H * line.units
            if(line is BookLine.Photo && --photosRemaining>0) baseline+=photoGap
        }

        // 页脚页码
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = com.healthdiary.app.data.fonts.BundledFonts.typeface(context, com.healthdiary.app.data.fonts.BundledFonts.MILK)
            textSize = SIZE_FOOTER
            color = FAINT
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            String.format(texts.pageFormat, index, total),
            PAGE_W / 2f,
            PAGE_H - MARGIN + 6f,
            footer
        )
    }

    // ---------------- 落盘 / 分享 ----------------

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(context: Context, name: String, bytes: ByteArray): Uri? = try {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            null
        } else {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }
    } catch (t: Throwable) {
        Log.e("EaseNoteBook", "写入下载目录失败", t)
        null
    }

    /** API 26–28 的退路：缓存放一份，用 FileProvider 给出去 */
    private fun writeToCacheAndShare(context: Context, name: String, bytes: ByteArray): Uri? = try {
        val dir = File(context.cacheDir, "notes").apply { mkdirs() }
        val file = File(dir, name)
        file.writeBytes(bytes)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (t: Throwable) {
        Log.e("EaseNoteBook", "写入缓存失败", t)
        null
    }

    /**
     * 生成 + 分享，一步到位。
     *
     * ⚠️ 生成放 IO、`startActivity` 回主线程 —— 所以要 `suspend`，
     * 而不是让调用方自己记得切线程（上面 [export] 的注释里那条纪律，
     * 散在三处调用点上迟早有一处忘）。
     */
    suspend fun exportAndShare(
        context: Context,
        monthKey: String,
        notes: List<NoteEntity>,
        texts: Texts,
        stampStyle: Int = 0
    ): Boolean {
        val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            export(context, monthKey, notes, texts, stampStyle)
        } ?: return false
        return share(context, uri)
    }

    /** 系统分享面板。`type` 用 `application/pdf`，接收方才知道该用什么打开 */
    fun share(context: Context, uri: Uri): Boolean = try {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = android.content.Intent.createChooser(send, null).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    } catch (t: Throwable) {
        Log.e("EaseNoteBook", "分享 PDF 失败", t)
        false
    }
}

/**
 * 用 `StaticLayout` 断行。
 *
 * ⚠️ 必须在**同一个宽度和同一个 TextPaint** 下断，断出来的行才会和屏幕上一致；
 * 屏幕上那一侧渲染时用 `maxLines = 1, softWrap = false`，不会再折一次行。
 */
fun wrapTextLines(text: String, paint: TextPaint, widthPx: Int): List<String> {
    if (text.isEmpty()) return listOf("")
    val layout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1f)
        .setIncludePad(false)
        .build()
    val out = ArrayList<String>(layout.lineCount)
    for (i in 0 until layout.lineCount) {
        out += text.substring(layout.getLineStart(i), layout.getLineEnd(i)).trimEnd('\n')
    }
    return out.ifEmpty { listOf("") }
}

/**
 * 「10/08」。翻开页和 PDF 共用同一个写法。
 *
 * ⚠️ **不要**改用 `DateUtils.display`：那个给的是「10月8日」，比行首能放下的宽度长，
 * 而且翻开页上日期是行首的一个小标记，越短越好。
 */
internal fun noteMonthDay(date: String): String = try {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).parse(date) ?: return date
    SimpleDateFormat("MM/dd", Locale.getDefault()).format(d)
} catch (_: Exception) {
    date
}

