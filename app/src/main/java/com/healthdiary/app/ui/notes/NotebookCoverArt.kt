package com.healthdiary.app.ui.notes

import android.content.Context
import android.graphics.*
import com.healthdiary.app.data.fonts.BundledFonts
import kotlin.math.*

/** The shelf, turning cover and PDF all draw this same original monthly artwork. */
internal object NotebookCoverArt {
    private class Edition(val title: String, hex: String) {
        val inks = hex.split(" ").map { Color.parseColor("#$it") }
    }

    // Cloth, sky, distance, foreground, foil
    private val editions = listOf(
        Edition("初雪", "243956 C1DCEB 789CB9 345371 FFE4AA"),
        Edition("花信", "723D55 FADDD7 DD8F9C 9C4C68 FFD8A6"),
        Edition("春汀", "215C52 D9EDD4 83B599 397967 FFEBAD"),
        Edition("雨幕", "394E69 C4DBE6 87ADBE 486686 FFE5C3"),
        Edition("麦田", "556033 FBF0C8 D5B35B 848746 FFE3A3"),
        Edition("潮汐", "115568 B8E5DF 52A7B1 19748B FFF0BE"),
        Edition("长夏", "943E30 FFDBA4 F58A57 AD4D34 FFF2BF"),
        Edition("星河", "302C5C 787DB6 545490 363565 FAE6BB"),
        Edition("满月", "654B39 F4D7A3 C29660 795245 FFE5AF"),
        Edition("枫径", "823626 FFD6A1 E28249 A4472E FFE4B0"),
        Edition("暮山", "493749 E8C3BA B88489 67465A FFE1BB"),
        Edition("松间", "193E40 B2D1CE 689696 27585A FFE8C4"),
        Edition("岁序", "202B43 E9C995 B67D57 594351 FFE6A6")
    )

    fun draw(context: Context, c: Canvas, key: String, width: Float, height: Float, locked: Boolean = false) {
        val annual = NoteBooks.isYear(key)
        val index = if (annual) 12 else monthNumber(key) - 1
        val edition = editions[index]
        val (cloth, sky, hill, near, gold) = edition.inks
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val random = java.util.Random(index + 31L)
        fun dot(x: Float, y: Float, r: Float, color: Int) {
            p.color = color
            c.drawCircle(x, y, r, p)
        }
        fun line(x: Float, y: Float, u: Float, v: Float, color: Int, weight: Float = 1f) {
            p.color = color
            p.strokeWidth = weight
            c.drawLine(x, y, u, v, p)
        }
        fun label(value: String, y: Float, size: Float, font: String) {
            p.color = gold
            p.typeface = BundledFonts.typeface(context, font)
            p.textSize = size
            p.textAlign = Paint.Align.CENTER
            c.drawText(value, 158f, y, p)
        }
        c.save()
        c.scale(width / 300f, height / 420f)
        p.color = cloth
        c.drawRect(0f, 0f, 300f, 420f, p)
        repeat(150) { line(it * 2f, 0f, it * 2f, 420f, 0x09FFFFFF) }
        line(9f, 0f, 9f, 420f, 0x35000000, 18f)
        line(21f, 0f, 21f, 420f, 0x33FFFFFF, 2f)
        val arch = Path().apply {
            moveTo(55f, 276f)
            lineTo(55f, 148f)
            arcTo(RectF(55f, 45f, 261f, 251f), 180f, 180f)
            lineTo(261f, 276f)
            close()
        }
        c.save()
        c.clipPath(arch)
        p.alpha = if (index in listOf(7, 11, 12)) 70 else 148
        p.shader = LinearGradient(0f, 48f, 0f, 243f, sky, gold, Shader.TileMode.CLAMP)
        c.drawRect(54f, 44f, 262f, 277f, p)
        p.shader = null
        val sunX = if (annual || index == 8) 158f else 106f + index * 37 % 101
        dot(sunX, 121f, if (index == 8) 48f else 26f, gold)
        if (index == 7) dot(sunX + 10f, 113f, 24f, sky)
        if (annual) repeat(24) {
            val angle = Math.PI * it / 12
            val x = cos(angle).toFloat()
            val y = sin(angle).toFloat()
            line(158 + 33*x, 121 + 33*y, 158 + 56*x, 121 + 56*y, cloth)
        }
        for (layer in 0..2) {
            val ridge = Path().apply {
                moveTo(52f, 282f)
                for (x in 52..266 step 2) {
                    val phase = x * .026 + layer * 2.1 + index
                    val y = 174 + 34 * layer + sin(phase) * 18 + cos(phase * 1.7) * 7
                    lineTo(x.toFloat(), y.toFloat())
                }
                lineTo(266f, 282f)
                close()
            }
            p.color = when (layer) { 0 -> hill; 1 -> near; else -> cloth }
            c.drawPath(ridge, p)
        }
        when (index) {
            0, 3, 7 -> repeat(52) {
                val x = 55 + random.nextFloat() * 206
                val y = 45 + random.nextFloat() * 224
                if (index == 3) line(x, y, x - 5, y + 12, 0x99FFFFFF.toInt())
                else {
                    dot(x, y, 1 + random.nextFloat(), Color.WHITE)
                    if (index == 7 && it % 5 == 0) line(x, y - 5, x, y + 5, gold)
                }
            }
            1 -> repeat(18) {
                val x = 54 + random.nextFloat() * 204
                val y = 155 + random.nextFloat() * 121
                val size = 4 + random.nextFloat() * 5
                for (petal in 0..4) {
                    val angle = petal * Math.PI * .4
                    dot(x + cos(angle).toFloat() * size, y + sin(angle).toFloat() * size,
                        size * .72f, 0xFFFFE0E0.toInt())
                }
                dot(x, y, size * .36f, gold)
            }
            9 -> repeat(22) {
                c.save()
                c.translate(52 + random.nextFloat() * 216, 129 + random.nextFloat() * 150)
                c.rotate(random.nextFloat() * 180)
                p.color = if (it % 2 == 0) gold else near
                c.drawPath(Path().apply {
                    moveTo(0f, -12f)
                    quadTo(13f, 0f, 0f, 12f)
                    quadTo(-13f, 0f, 0f, -12f)
                }, p)
                line(0f, -6f, 0f, 12f, cloth)
                c.restore()
            }
            2, 4 -> repeat(13) {
                val x = 55 + it * 17f
                val y = 169 + random.nextFloat() * 81
                line(x, 280f, x + 10, y, gold, 1.5f)
                repeat(6) { n ->
                    c.save()
                    c.translate(x + 10 - n, y + n * 6)
                    c.rotate(if (n % 2 == 0) -48f else 48f)
                    p.color = gold
                    if (index == 2) c.drawOval(-5f, -19f, 5f, 0f, p) else c.drawOval(-3f, -14f, 3f, 0f, p)
                    c.restore()
                }
            }
            5, 6, 8 -> {
                repeat(40) {
                    val x = 55 + random.nextFloat() * 190
                    val y = 205 + random.nextFloat() * 70
                    line(x, y, x + 14, y, 0x80FFFFFF.toInt(), 1.6f)
                }
                val mast = if (index == 5) 120f else 192f
                p.color = gold
                c.drawPath(Path().apply {
                    moveTo(mast, 151f); lineTo(mast, 202f); lineTo(mast - 28, 202f); close()
                    moveTo(mast + 4, 167f); lineTo(mast + 4, 202f); lineTo(mast + 23, 202f); close()
                }, p)
                line(mast - 30, 207f, mast + 25, 207f, cloth, 6f)
            }
            else -> repeat(11) {
                val x = 55 + it * 21f
                val y = 149 + random.nextFloat() * 92
                p.color = cloth
                c.drawPath(Path().apply {
                    moveTo(x, y); lineTo(x - 18, 276f); lineTo(x + 18, 276f); close()
                }, p)
            }
        }
        c.restore()
        p.style = Paint.Style.STROKE
        p.color = gold
        p.strokeWidth = 2f
        c.drawPath(arch, p)
        p.style = Paint.Style.FILL
        label(edition.title.toList().joinToString("  "), 332f, 34f, BundledFonts.GUFENG)
        line(82f, 353f, 234f, 353f, gold)
        val year = key.take(4)
        label(if (annual) "$year   年度合订本" else "$year   /   ${(index+1).toString().padStart(2, '0')}", 380f, 17f, BundledFonts.MILK)
        if (locked) {
            p.color = 0x88FFFFFF.toInt()
            c.drawRect(0f, 0f, 300f, 420f, p)
        }
        c.restore()
    }
}
