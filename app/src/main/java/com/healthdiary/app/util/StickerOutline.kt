package com.healthdiary.app.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Color as AndroidColor
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * 食物贴纸的**白色描边**。
 *
 * ## 为什么单独一个东西
 *
 * 描边必须**由主体蒙版算出来**，不能拿原照片去描一圈——那样描的是「照片的矩形边」，
 * 而且会把背景残色一起框进去。所以这里只吃 [Bitmap] 的 **alpha 通道**：
 * 先把食物抠成一个纯白剪影，再把它向外扩一圈。
 *
 * ## 怎么扩（为什么不是逐像素膨胀）
 *
 * 逐像素做形态学膨胀（或距离变换）在 Kotlin 里要手写 O(W·H·R) 的循环，
 * 720px 的图上半径 16 就是上亿次操作，手机上要几百毫秒到秒级——而这一步在「拍照 → 确认」
 * 的主链路上，用户是在等的。
 *
 * 这里改用**画布盖印**：把白色剪影沿着半径为 R 的圆周盖 N 次，取并集。
 * 数学上等价于用一个**半径为 R 的圆盘**做膨胀，但计算全交给 Canvas 的硬件合成，
 * 一次盖印只是一次位图绘制。N 取 32：R=40px 时相邻两次的弦高差也只有 0.19px，
 * 肉眼和抗锯齿都看不出来（外缘的平滑还白拿 Canvas 的抗锯齿）。
 *
 * ## ⚠️ 已知边界
 *
 * 圆盘膨胀会把**比 2R 还窄的缝**填掉。面条之间、勺柄和碗沿之间的细缝会粘连——
 * 这是任何膨胀都躲不掉的，只能靠把 R 调小。**R 跟着输出宽度等比缩放**
 * （[BASE_OUTLINE_PX] 是 720 基准），所以小尺寸缩略图上的白边不会相对变粗。
 */
object StickerOutline {

    /**
     * 描边宽度，720 基准像素。
     *
     * 16px / 720 ≈ 2.2%：在日历格子（缩到 128px 时约 2.8px）上仍然看得见，
     * 又不会把食物本身挤小。**改这一个数就能整体调粗细**。
     */
    const val BASE_OUTLINE_PX = 16f

    /** 圆周盖印的次数。见类注释里为什么是 32。 */
    private const val STAMPS = 32

    /**
     * 生成白边图层：尺寸 = 食物 + 四周各 [radiusPx]，白边已画好，其余透明。
     *
     * 调用方把它**垫在食物下面**画即可——食物会盖住内侧的重叠部分，
     * 留下的正好是一圈贴着实体的白边（不会出现白边与食物之间的缝，
     * 也不会盖住食物本身的纹理）。
     */
    fun ring(food: Bitmap, radiusPx: Float): Bitmap {
        val safeR = radiusPx.coerceAtLeast(0f)
        val pad = ceil(safeR).toInt() + 1
        val out = Bitmap.createBitmap(
            food.width + pad * 2,
            food.height + pad * 2,
            Bitmap.Config.ARGB_8888
        )
        if (safeR <= 0f) return out

        val sil = whiteSilhouette(food)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }

        // 中心那一份**必须**先盖：只盖圆周的话，细长结构（勺柄、面条）的中间会漏出透明
        canvas.drawBitmap(sil, pad.toFloat(), pad.toFloat(), paint)
        for (i in 0 until STAMPS) {
            val t = i * 2.0 * Math.PI / STAMPS
            canvas.drawBitmap(
                sil,
                pad + (cos(t) * safeR).toFloat(),
                pad + (sin(t) * safeR).toFloat(),
                paint
            )
        }
        drawPaperDots(canvas, out, sil, pad, safeR)
        sil.recycle()
        return out
    }

    /** Fine gray paper grain belongs only to the white band, never the subject or transparent canvas. */
    private fun drawPaperDots(canvas: Canvas, border: Bitmap, subject: Bitmap, pad: Int, width: Float) {
        if (width < 2f) return
        val alpha = IntArray(border.width * border.height)
        border.getPixels(alpha, 0, border.width, 0, 0, border.width, border.height)
        val core = IntArray(subject.width * subject.height)
        subject.getPixels(core, 0, subject.width, 0, 0, subject.width, subject.height)
        val radius = (width * .085f).coerceAtLeast(.45f)
        val spacing = (width * .43f).coerceAtLeast(2.5f)
        val clearance = ceil(radius + .75f).toInt()
        fun touchesSubject(x: Int, y: Int): Boolean {
            for (dy in -1..1) for (dx in -1..1) {
                val sx = x - pad + dx * clearance
                val sy = y - pad + dy * clearance
                if (sx in 0 until subject.width && sy in 0 until subject.height && core[sy * subject.width + sx] ushr 24 > 8) return true
            }
            return false
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD9DADD.toInt()
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        var row = 0
        var y = spacing * .5f
        while (y < border.height) {
            var x = spacing * (if (row % 2 == 0) .5f else 1f)
            while (x < border.width) {
                val ix = x.toInt(); val iy = y.toInt()
                if (alpha[iy * border.width + ix] ushr 24 >= 240 && !touchesSubject(ix, iy))
                    canvas.drawCircle(x, y, radius, paint)
                x += spacing
            }
            y += spacing; row++
        }
    }

    /**
     * 食物和容器的整体剪影：只描外轮廓，不沿内部透明缺口再描一圈。
     *
     * 阈值取 8 而不是 0：抠图输出在半透明边缘上有一圈 alpha 个位数的噪点，
     * 不滤掉的话白边外侧会多出一层极淡的毛边。
     */
    private fun whiteSilhouette(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val px = IntArray(src.width * src.height)
        src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
        val alpha = IntArray(px.size) { AndroidColor.alpha(px[it]) }
        val solid = SubjectMaskRefinement.fillInterior(alpha, src.width, src.height)
        for (i in px.indices) {
            val a = solid[i]
            px[i] = if (a > 8) (a shl 24) or 0x00FFFFFF else 0
        }
        out.setPixels(px, 0, src.width, 0, 0, src.width, src.height)
        return out
    }
}
