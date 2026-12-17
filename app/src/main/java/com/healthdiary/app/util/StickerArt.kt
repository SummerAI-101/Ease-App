package com.healthdiary.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/** 在透明背景上绘制食物主体、白色包边和可选的热量与名称。 */
object StickerArt {
    private const val BASE_WIDTH = 720f

    /**
     * 完整贴纸：食物主体、白边和食物正下方的名称与热量。
     * 用于保存到相册、餐食日记等需要一眼看清是什么、多少热量的场景。
     */
    fun renderSticker(
        cutout: Bitmap?,
        name: String,
        kcal: String,
        targetWidth: Int = 720
    ): Bitmap = render(cutout, name, kcal, targetWidth)

    /**
     * 纯主体缩略图：只有食物本身，无阴影、无文字。
     * 用于食物本缩略图、日历格、饮食记录小图标等尺寸很小的场景——
     * 这些地方放文字是糊的，阴影也只是白白占像素。
     */
    fun renderThumb(cutout: Bitmap?, targetWidth: Int = 720): Bitmap =
        render(cutout, null, null, targetWidth)

    /** Retain the photographed detail; a tall bottle must not be squeezed into 684px. */
    fun renderMaster(cutout: Bitmap,name: String? = null,kcal: String? = null): Bitmap {
        val subject = SubjectBitmap.trim(cutout)
        return try {
            val width = maxOf(subject.width / .94f, subject.height / .95f).roundToInt().coerceIn(720, 2560)
            render(subject,name,kcal,width)
        } finally { if (subject !== cutout) subject.recycle() }
    }

    private fun render(
        cutout: Bitmap?,
        name: String?,
        kcal: String?,
        targetWidth: Int
    ): Bitmap {
        if (cutout == null || cutout.width <= 0 || cutout.height <= 0 || targetWidth <= 0) {
            // 无主体时给 1×1 全透明图，避免产出 0 高度位图导致后续 compress 失败
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }
        val subject = SubjectBitmap.trim(cutout)
        if (subject !== cutout) {
            return try { render(subject, name, kcal, targetWidth) }
            finally { subject.recycle() }
        }

        val withText = name != null || kcal != null
        val w = targetWidth.toFloat()
        val s = w / BASE_WIDTH
        // 白边宽度跟着输出宽度等比缩放。不这么做的话，同一个贴纸在 128px 的日历格上
        // 白边会占掉一大块、在 720px 的大图上又细得像没画
        val outlinePx = StickerOutline.BASE_OUTLINE_PX * s
        val padTop = 6f * s + outlinePx
        val padBottom = (if (withText) 12f else 6f) * s + outlinePx
        val foodGap = 6f * s   // 食物与文字之间的间距
        val textGap = 2f * s   // 热量与名称之间

        // 文字画笔：黑色、无衬底
        val kcalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF17181B.toInt()
            textSize = 58f * s
            typeface = com.healthdiary.app.data.fonts.FontRepository.getExportTypeface(com.healthdiary.app.data.fonts.BundledFonts.MILK) ?: Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = kcalPaint.typeface
            color = 0xFF17181B.toInt()
            textSize = 32f * s
            textAlign = Paint.Align.CENTER
        }
        val kcalFm = kcalPaint.fontMetrics
        val nameFm = namePaint.fontMetrics
        val kcalLineH = kcalFm.bottom - kcalFm.top
        val nameLineH = nameFm.bottom - nameFm.top

        // 食物图实际显示尺寸（贴合内容，不留大片空白）
        // 两侧各让出 outlinePx：白边是**画在食物外面**的，不留位置就会被画布裁掉
        val foodMaxW = w - 12f * s - outlinePx * 2
        val foodMaxH = w * 0.95f
        val scale = min(foodMaxW / cutout.width, foodMaxH / cutout.height)
        val dw = (cutout.width * scale).toInt().coerceAtLeast(1)
        val dh = (cutout.height * scale).toInt().coerceAtLeast(1)

        val textBlockH = if (withText) kcalLineH + textGap + nameLineH else 0f
        val contentH = padTop + dh.toFloat() + (if (withText) foodGap + textBlockH else 0f) + padBottom

        val width = w.roundToInt()
        val height = contentH.roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Keep the main subject plus substantial secondary dishes/drinks while stripping tiny specks.
        // Keep the photographed color and alpha of every retained pixel without recoloring it.
        val scaled = Bitmap.createScaledBitmap(cutout, dw, dh, true)
        val pixels = IntArray(dw * dh)
        scaled.getPixels(pixels, 0, dw, 0, 0, dw, dh)
        val visibleMask = IntArray(pixels.size) { if (AndroidColor.alpha(pixels[it]) > 10) 255 else 0 }
        val main = SubjectPromptPlan.mainComponent(visibleMask, dw, dh)
        val mainArea = main.count { it }
        val kept = keepSubstantialComponents(visibleMask, main, dw, dh, mainArea)
        for (i in pixels.indices) if (!kept[i]) pixels[i] = 0
        val food = Bitmap.createBitmap(pixels, dw, dh, Bitmap.Config.ARGB_8888)
        if (scaled !== cutout) scaled.recycle()
        val left = ((w - dw) / 2).toInt()
        val top = padTop.toInt()
        val foodRect = Rect(left, top, left + dw, top + dh)

        // 食物主体：背景透明，不铺底色。
        // 画布初始即全透明，未覆盖到的区域就是透明背景——**绝不调用 drawColor**。
        //
        // 白边**先画**（垫在食物下面）：食物随后盖住内侧的重叠部分，
        // 留下的正好是一圈贴着实体的白边——既不和食物之间留缝，也不盖住食物纹理。
        // 顺序反过来的话，白边会被压在食物上，边缘那一圈纹理就被糊掉了。
        val ring = StickerOutline.ring(food, outlinePx)
        val ringPad = (ring.width - food.width) / 2f

        canvas.drawBitmap(ring, (left - ringPad), (top - ringPad), null)
        ring.recycle()
        canvas.drawBitmap(food, null, foodRect, null)

        // 名称与热量：紧贴食物正下方，无衬底色块
        if (withText) {
            val blockTop = padTop + dh.toFloat() + foodGap
            kcal?.let {
                canvas.drawText((it.ifBlank { "0" }) + " kcal", w / 2f, blockTop - kcalFm.top, kcalPaint)
            }
            name?.let {
                canvas.drawText(it.ifBlank { "餐食" }, w / 2f,
                    blockTop + kcalLineH + textGap - nameFm.top, namePaint)
            }
        }
        food.recycle()
        return bmp
    }

    /** Preserve main dish plus meaningful secondary dishes/drinks while stripping tiny specks. */
    private fun keepSubstantialComponents(
        mask: IntArray,
        primary: BooleanArray,
        w: Int,
        h: Int,
        mainArea: Int
    ): BooleanArray {
        val minKeep = maxOf(w * h / 200, mainArea / 14, 16)
        val keep = BooleanArray(mask.size) { primary[it] }
        val seen = BooleanArray(mask.size) { primary[it] }
        val queue = IntArray(mask.size)
        for (start in mask.indices) {
            if (seen[start] || mask[start] < 128) continue
            var head = 0
            var tail = 1
            queue[0] = start
            seen[start] = true
            while (head < tail) {
                val i = queue[head++]
                val x = i % w
                val y = i / w
                fun visit(j: Int) {
                    if (!seen[j] && mask[j] >= 128) {
                        seen[j] = true
                        queue[tail++] = j
                    }
                }
                if (x > 0) visit(i - 1)
                if (x + 1 < w) visit(i + 1)
                if (y > 0) visit(i - w)
                if (y + 1 < h) visit(i + w)
            }
            if (tail >= minKeep) {
                for (k in 0 until tail) keep[queue[k]] = true
            }
        }
        return keep
    }

    /** 保存贴纸位图为透明 PNG 到内部存储，返回路径（失败返回 null） */
    fun savePng(context: Context, bitmap: Bitmap, dirName: String, fileName: String): String? = try {
        val dir = File(context.filesDir, dirName).apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        file.absolutePath
    } catch (_: Exception) {
        null
    }
}
