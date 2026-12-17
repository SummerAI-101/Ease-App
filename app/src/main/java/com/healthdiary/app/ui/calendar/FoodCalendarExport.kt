package com.healthdiary.app.ui.calendar

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.fonts.BundledFonts
import com.healthdiary.app.ui.components.foodStickerTrimmed
import com.healthdiary.app.util.DateUtils
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 「饮食日历」的导出：图片 / PDF / 表格。
 *
 * ## 一份月度饮食档案长什么样
 *
 * ```
 * Ease 饮食记录
 * 2026年10月
 * [月历：每天贴纸]
 * ────
 * 10月7日 周三
 * [贴纸][贴纸]
 * 早餐  鸡蛋、面包      320 kcal
 * ...
 * ```
 *
 * 三种格式**共用同一套坐标和同一批画法**：全都在一个「宽 [DESIGN_W] 的设计坐标系」
 * 里画，再由各自的缩放系数映射过去。图片是一张 360→1080 的长图，
 * PDF 是 A4 分页。这样「图片里长什么样、PDF 里就是什么样」，不会两处各画一遍然后慢慢跑偏。
 *
 * ## 数据和屏幕上同源
 *
 * 传进来的 [records] 就是页面正在显示的那个月的记录，贴纸用的也是同一批图片文件
 * （[foodStickerTrimmed]）。**不重新生成任何贴纸**。
 */
object FoodCalendarExport {

    /** 设计坐标系宽度。所有尺寸都按它写，具体输出再乘缩放系数 */
    private const val DESIGN_W = 360f
    private const val PAD = 20f

    /** 长图的输出倍率：360 × 3 = 1080px 宽 */
    private const val IMAGE_SCALE = 3f

    /** A4 在 PDF 的 72dpi 坐标系里是 595×842 pt */
    private const val PDF_W = 595f
    private const val PDF_H = 842f

    private const val CELL_H = 52f
    private const val WEEK_HEADER_H = 16f
    private const val GRID_STICKER = 21f

    private val INK = Color.rgb(0x23, 0x26, 0x2E)
    private val INK_SOFT = Color.rgb(0x77, 0x7C, 0x88)
    private val ACCENT = Color.rgb(0x3D, 0x6F, 0xE0)
    private val LINE = Color.rgb(0xE0, 0xE3, 0xEA)

    // ---------------- 三种导出 ----------------

    suspend fun exportImage(context: Context, monthStart: String, records: List<FoodRecordEntity>): Boolean =
        runExport(context, "image/png") { ctx, texts -> saveImage(ctx, monthStart, records, texts) }

    suspend fun exportPdf(context: Context, monthStart: String, records: List<FoodRecordEntity>): Boolean =
        runExport(context, "application/pdf") { ctx, texts -> savePdf(ctx, monthStart, records, texts) }

    suspend fun exportCsv(context: Context, monthStart: String, records: List<FoodRecordEntity>): Boolean =
        runExport(context, "text/csv") { ctx, texts -> saveCsv(ctx, monthStart, records, texts) }

    private fun cacheDir(ctx: Context): File = File(ctx.cacheDir, "calendar").apply { mkdirs() }

    private fun saveImage(ctx: Context, monthStart: String, records: List<FoodRecordEntity>, texts: Texts): File? {
        val bmp = renderBitmap(ctx, monthStart, records, texts) ?: return null
        return try {
            val file = File(cacheDir(ctx), "${fileStem(monthStart)}.png")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file
        } catch (t: Throwable) {
            Log.e("EaseFoodCal", "写图片失败", t)
            null
        } finally {
            bmp.recycle()
        }
    }

    private fun savePdf(ctx: Context, monthStart: String, records: List<FoodRecordEntity>, texts: Texts): File? = try {
        val file = File(cacheDir(ctx), "${fileStem(monthStart)}.pdf")
        val doc = PdfDocument()
        drawPdf(ctx, doc, monthStart, records, texts)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        file
    } catch (t: Throwable) {
        Log.e("EaseFoodCal", "写 PDF 失败", t)
        null
    }

    @Suppress("UNUSED_PARAMETER")
    private fun saveCsv(
        ctx: Context,
        monthStart: String,
        records: List<FoodRecordEntity>,
        texts: Texts
    ): File? = try {
        val file = File(cacheDir(ctx), "${fileStem(monthStart)}.csv")
        file.outputStream().use { out ->
            // ⚠️ **带 UTF-8 BOM**：没有它，Excel 打开中文表头是乱码。
            // 这是导给用户看的表格、不是内部数据交换，所以照顾 Excel 优先
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            out.write(csvOf(records).toByteArray(Charsets.UTF_8))
        }
        file
    } catch (t: Throwable) {
        Log.e("EaseFoodCal", "写 CSV 失败", t)
        null
    }

    /**
     * 三种导出共用的外壳：取文案 → 生成文件 → 分享。
     *
     * 生成放 IO、`startActivity` 回主线程 —— 这条纪律散在三个地方迟早有一处忘，
     * 所以收在这里一处。
     */
    private suspend fun runExport(
        ctx: Context,
        mime: String,
        build: suspend (Context, Texts) -> File?
    ): Boolean {
        val texts = textsOf(ctx)
        val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            build(ctx, texts)
        } ?: return false
        return share(ctx, file, mime, texts)
    }

    private fun share(ctx: Context, file: File, mime: String, texts: Texts): Boolean = try {
        val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, texts.title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(chooser)
        true
    } catch (t: Throwable) {
        Log.e("EaseFoodCal", "分享失败", t)
        false
    }

    // ---------------- 文案 ----------------

    /** 导出文件里要印的字。**都从资源里取好再传进来**（画的时候在 IO 线程，拿不到 stringResource） */
    data class Texts(
        val title: String,
        val weekdayNames: List<String>,
        val mealLabels: Map<String, String>
    )

    private fun textsOf(ctx: Context): Texts = Texts(
        title = ctx.getString(R.string.foodcal_export_title),
        weekdayNames = (1..7).map { DateUtils.weekdayName(it) },
        mealLabels = mapOf(
            "breakfast" to ctx.getString(R.string.meal_breakfast),
            "lunch" to ctx.getString(R.string.meal_lunch),
            "dinner" to ctx.getString(R.string.meal_dinner),
            "snack" to ctx.getString(R.string.meal_snack)
        )
    )

    /** `Ease饮食记录-2026年10月.png` 里的那个后缀 */
    private fun fileStem(monthStart: String): String = "Ease饮食记录-${monthLabelOf(monthStart)}"

    private fun monthLabelOf(monthStart: String): String = try {
        val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA).parse(monthStart)
            ?: return monthStart
        val locale = java.util.Locale.getDefault()
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM")
        java.text.SimpleDateFormat(pattern, locale).format(d)
    } catch (_: Exception) {
        monthStart
    }

    // ---------------- 绘制 ----------------

    private class Paints(context: Context) {
        private val title = BundledFonts.typeface(context, BundledFonts.shareTitleId)
        private val body = BundledFonts.typeface(context, BundledFonts.shareBodyId)
        val h1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = title; textSize = 17f; color = INK }
        val h2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 12f; color = INK_SOFT }
        val day = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 8f; color = INK }
        val week = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 8f; color = INK_SOFT; textAlign = Paint.Align.CENTER }
        val dayHead = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = title; textSize = 12f; color = INK }
        val meal = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 9.5f; color = INK_SOFT }
        val food = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 9.5f; color = INK }
        val kcal = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = body; textSize = 9.5f; color = ACCENT; textAlign = Paint.Align.RIGHT }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE; strokeWidth = 0.8f }
    }

    /** 月历开始画的 y（标题两块之后） */
    private fun gridTop(): Float = PAD + 30f + 22f

    private fun gridRows(monthStart: String): Int {
        val days = DateUtils.daysInMonth(monthStart)
        val leading = DateUtils.dayOfWeek(monthStart) - 1
        return (leading + days + 6) / 7
    }

    private fun gridHeight(monthStart: String): Float = WEEK_HEADER_H + gridRows(monthStart) * CELL_H

    /**
     * 画头部（标题 + 年月）和月历。返回画完的 y。
     *
     * [withTitle] 在 PDF 的后续页上是 false —— 第二页开始不再重复大标题。
     */
    private fun drawHeaderAndGrid(
        context: Context,
        canvas: Canvas,
        p: Paints,
        monthStart: String,
        records: List<FoodRecordEntity>,
        texts: Texts,
        withTitle: Boolean
    ): Float {
        var y = PAD
        if (withTitle) {
            canvas.drawText(texts.title, PAD, y + 17f, p.h1)
            y += 30f
            canvas.drawText(monthLabelOf(monthStart), PAD, y + 12f, p.h2)
            y += 22f
        }

        val colW = (DESIGN_W - PAD * 2) / 7f
        val days = DateUtils.daysInMonth(monthStart)
        val leading = DateUtils.dayOfWeek(monthStart) - 1
        val rows = gridRows(monthStart)
        val byDate = records.groupBy { it.date }
        val today = DateUtils.today()

        // 星期表头
        texts.weekdayNames.forEachIndexed { i, name ->
            canvas.drawText(name, PAD + colW * i + colW / 2f, y + 8f, p.week)
        }
        y += WEEK_HEADER_H

        repeat(rows) { r ->
            repeat(7) { c ->
                val cellDay = r * 7 + c - leading + 1
                if (cellDay !in 1..days) return@repeat
                val date = DateUtils.addDays(monthStart, cellDay - 1)
                val x = PAD + colW * c
                val cy = y + r * CELL_H

                // 今天：把日期数字染成 accent。**不给整格铺底** ——
                // 一屏 42 格全带底就是需求否掉的那种「42 个白方块」
                p.day.color = if (date == today) ACCENT else INK
                canvas.drawText("$cellDay", x + 2f, cy + 11f, p.day)
                p.day.color = INK

                val stickers = byDate[date].orEmpty().sortedBy { it.createdAt }
                    .distinctBy {
                        it.imagePath?.takeIf(String::isNotBlank)
                            ?: com.healthdiary.app.util.FoodStickers.explicitAsset(it.foodName)
                    }
                    .mapNotNull { foodStickerTrimmed(context, it.imagePath, it.foodName, 128) }
                val shown = stickers.take(2)
                if (shown.isNotEmpty()) {
                    val sw = (colW - 4f) / 2f
                    shown.forEachIndexed { i, bmp ->
                        val bx = x + i * (sw + 2f)
                        val by = cy + 14f
                        canvas.drawBitmap(bmp, null, fitRect(bmp, bx, by, sw, sw), null)
                    }
                    val extra = stickers.size - shown.size
                    if (extra > 0) canvas.drawText("+$extra", x + 2f, cy + 14f + sw + 7f, p.day)
                }
            }
        }
        return y + rows * CELL_H
    }

    /** 一条日期块的画法。返回它有多高 */
    private fun dayBlockHeight(records: List<FoodRecordEntity>): Float {
        val stickerRows = (records.size + 7) / 8
        val meals = mealGroups(records).size
        var h = 22f
        h += stickerRows * 40f
        h += meals * 14f
        return h + 10f
    }

    private fun drawDayBlock(
        context: Context,
        canvas: Canvas,
        p: Paints,
        date: String,
        records: List<FoodRecordEntity>,
        y0: Float,
        texts: Texts
    ) {
        var y = y0
        val head = "${DateUtils.display(date)}  ${DateUtils.weekdayShort(date)}"
        canvas.drawText(head, PAD, y + 12f, p.dayHead)
        y += 22f

        records.sortedBy { it.createdAt }
            .mapNotNull { foodStickerTrimmed(context, it.imagePath, it.foodName, 160) }
            .chunked(8).forEach { row ->
            val size = 34f
            row.forEachIndexed { i, bmp ->
                val bx = PAD + i * (size + 6f)
                canvas.drawBitmap(bmp, null, fitRect(bmp, bx, y, size, size), null)
            }
            y += 40f
        }

        mealGroups(records).forEach { (meal, ofMeal) ->
            val names = ofMeal.map { it.foodName }
            val text = if (names.size <= 2) names.joinToString("、")
            else names.take(2).joinToString("、") + " 等 ${names.size} 样"
            val kcal = ofMeal.sumOf { it.kcal.toDouble() }.toFloat()

            canvas.drawText(texts.mealLabels[meal].orEmpty(), PAD, y + 10f, p.meal)
            // 菜名从固定列开始，右边热量右对齐 —— 和屏幕上那张详情表同一个版式
            canvas.drawText(text, PAD + 34f, y + 10f, p.food)
            canvas.drawText("${kcal.roundToInt()} kcal", DESIGN_W - PAD, y + 10f, p.kcal)
            y += 14f
        }
        canvas.drawLine(PAD, y + 5f, DESIGN_W - PAD, y + 5f, p.line)
        y += 10f
    }

    private fun mealGroups(records: List<FoodRecordEntity>): List<Pair<String, List<FoodRecordEntity>>> =
        listOf("breakfast", "lunch", "dinner", "snack").mapNotNull { meal ->
            val of = records.filter { it.mealType == meal }
            if (of.isEmpty()) null else meal to of
        }

    // ---------------- 图片 ----------------

    private fun renderBitmap(
        ctx: Context,
        monthStart: String,
        records: List<FoodRecordEntity>,
        texts: Texts
    ): Bitmap? = try {
        val blocks = records.groupBy { it.date }.toSortedMap().map { (date, rs) -> date to rs }
        var h = gridTop() + gridHeight(monthStart) + 16f
        blocks.forEach { (d, rs) -> h += dayBlockHeight(rs) }
        h += PAD

        val wPx = (DESIGN_W * IMAGE_SCALE).roundToInt()
        val hPx = ceil(h * IMAGE_SCALE).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        canvas.scale(IMAGE_SCALE, IMAGE_SCALE)
        drawAll(ctx, canvas, Paints(ctx), monthStart, records, blocks, texts)
        bmp
    } catch (t: Throwable) {
        Log.e("EaseFoodCal", "渲染长图失败", t)
        null
    }

    // ---------------- PDF ----------------

    private fun drawPdf(
        context: Context,
        doc: PdfDocument,
        monthStart: String,
        records: List<FoodRecordEntity>,
        texts: Texts
    ) {
        val s = PDF_W / DESIGN_W
        val pageH = PDF_H / s          // 一页在设计坐标里有多高
        val blocks = records.groupBy { it.date }.toSortedMap().map { (date, rs) -> date to rs }
        val p = Paints(context)
        // PDF 是矢量输出，字号按设计坐标给就够，但 1.65 倍缩放后线宽会偏细，加粗一档
        p.line.strokeWidth = 0.6f

        var pageNo = 1
        var pending = blocks
        var firstPage = true
        while (firstPage || pending.isNotEmpty()) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PDF_W.toInt(), PDF_H.toInt(), pageNo).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.scale(s, s)
            var y = drawHeaderAndGrid(context, canvas, p, monthStart, records, texts, withTitle = firstPage)

            if (firstPage) {
                y += 16f
                firstPage = false
            }
            val usable = pageH - 16f
            val fit = ArrayList<Pair<String, List<FoodRecordEntity>>>()
            var used = y
            for (b in pending) {
                val h = dayBlockHeight(b.second)
                if (used + h > usable && fit.isNotEmpty()) break
                fit += b
                used += h
            }
            fit.forEach { (d, rs) ->
                drawDayBlock(context, canvas, p, d, rs, y, texts)
                y += dayBlockHeight(rs)
            }
            pending = pending.drop(fit.size)
            doc.finishPage(page)
            pageNo++
        }
    }

    private fun drawAll(
        context: Context,
        canvas: Canvas,
        p: Paints,
        monthStart: String,
        records: List<FoodRecordEntity>,
        blocks: List<Pair<String, List<FoodRecordEntity>>>,
        texts: Texts
    ) {
        var y = drawHeaderAndGrid(context, canvas, p, monthStart, records, texts, withTitle = true)
        y += 16f
        blocks.forEach { (d, rs) ->
            drawDayBlock(context, canvas, p, d, rs, y, texts)
            y += dayBlockHeight(rs)
        }
    }

    // ---------------- CSV ----------------

    /** 一行一条饮食记录。字段顺序和表头一一对应 */
    private fun csvOf(records: List<FoodRecordEntity>): String {
        val sb = StringBuilder()
        sb.append("日期,餐次,食物,克数,热量(kcal),蛋白质(g),碳水(g),脂肪(g)\n")
        records.sortedWith(compareBy({ it.date }, { it.createdAt })).forEach { r ->
            sb.append(csvField(r.date)).append(',')
                .append(csvField(r.mealType)).append(',')
                .append(csvField(r.foodName)).append(',')
                .append(csvField(trimNum(r.grams))).append(',')
                .append(csvField(trimNum(r.kcal))).append(',')
                .append(csvField(trimNum(r.protein))).append(',')
                .append(csvField(trimNum(r.carb))).append(',')
                .append(csvField(trimNum(r.fat))).append('\n')
        }
        return sb.toString()
    }

    private fun trimNum(v: Float): String =
        if (v == v.toLong().toFloat()) v.toLong().toString() else String.format(java.util.Locale.US, "%.1f", v)

    /**
     * 把一张贴纸按真实比例放进 [boxW]×[boxH] 的框里，返回它该占的矩形（居中）。
     *
     * 以前这里是硬塞进正方形：`drawBitmap(bmp, null, RectF(bx, by, bx+sw, by+sw), null)`。
     * 竖着的奶茶杯被压扁、横着的餐盘被拉长，加上四周的透明留白也被一起放大，
     * 食物就只剩中间一小点。
     */
    private fun fitRect(bmp: Bitmap, left: Float, top: Float, boxW: Float, boxH: Float): android.graphics.RectF {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        if (w <= 0f || h <= 0f) return android.graphics.RectF(left, top, left + boxW, top + boxH)
        val s = minOf(boxW / w, boxH / h)
        val dw = w * s
        val dh = h * s
        val dx = left + (boxW - dw) / 2f
        val dy = top + (boxH - dh) / 2f
        return android.graphics.RectF(dx, dy, dx + dw, dy + dh)
    }

    /** CSV 转义：有逗号/引号/换行就包起来，内部引号翻倍 */
    private fun csvField(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
}
