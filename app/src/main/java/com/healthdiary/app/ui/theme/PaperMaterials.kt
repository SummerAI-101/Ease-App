package com.healthdiary.app.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.*
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Original procedural, seamlessly repeated materials. No third-party resource licensing. */
enum class BgTexture(val id: String, val label: String, val paperColor: Color) {
    NONE("none", "无", Color(0xFFF7F5EE)), XUAN("xuan", "宣纸", Color(0xFFF7F4EA)),
    COTTON("cotton", "棉纸", Color(0xFFFBF8F0)), LINEN("linen", "亚麻", Color(0xFFF0E9DB)),
    SAND("sand", "细砂", Color(0xFFEFEBE5)), KRAFT("kraft", "牛皮", Color(0xFFF0DAB7));
    val isPaper get() = this != NONE
    companion object {
        val themeEntries = listOf(NONE, XUAN, COTTON)
        fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: NONE
        fun forTheme(id: String) = when (val texture = fromId(id)) {
            LINEN, KRAFT, SAND -> COTTON
            else -> texture
        }
    }
}
enum class PaperStrength(val id: String, val label: String, val amount: Float) {
    SOFT("soft", "轻柔", .55f), STANDARD("standard", "标准", 1f), VIVID("vivid", "鲜明", 1.55f);
    companion object { fun fromId(id: String) = entries.firstOrNull { it.id == id } ?: STANDARD }
}
val LocalPaperStrength = staticCompositionLocalOf { PaperStrength.STANDARD }

/** Tile scale stays at 192dp across densities, with bounded bitmap allocation. */
@Composable
fun rememberBgTextureBrush(texture: BgTexture, color: Color): Brush? {
    val density = LocalDensity.current.density
    val strength = LocalPaperStrength.current
    val brush by produceState<Brush?>(null, texture, color, strength, density) {
        value = if (texture == BgTexture.NONE) null else withContext(Dispatchers.Default) {
            val pixels = (192 * density).roundToInt().coerceIn(192, 768)
            val bitmap = materialTile(texture, color, pixels, strength, false)
            val shader = android.graphics.BitmapShader(bitmap, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
            shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(192f * density / pixels, 192f * density / pixels) })
            ShaderBrush(shader)
        }
    }
    return brush
}

fun renderTexturePreview(texture: BgTexture, color: Color, sidePx: Int,
    strength: PaperStrength = PaperStrength.STANDARD): ImageBitmap =
    materialTile(texture, color, sidePx, strength, true).asImageBitmap()

/** A periodic field of paper pulp and grain, with surface details drawn at a fixed scale. */
private fun materialTile(texture: BgTexture, ink: Color, side: Int, strength: PaperStrength, base: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    if (base) canvas.drawColor(texture.paperColor.toArgb())
    if (!texture.isPaper) return bitmap

    val random = Random(texture.id.hashCode())
    val grain = FloatArray(side * side)
    val pulp = when (texture) {
        BgTexture.XUAN -> .040f
        BgTexture.COTTON -> .024f
        BgTexture.LINEN -> .026f
        BgTexture.SAND -> .012f
        BgTexture.KRAFT -> .048f
        BgTexture.NONE -> 0f
    }
    addPaperNoise(grain, side, 8, pulp, random)
    addPaperNoise(grain, side, 31, pulp * .8f, random)
    addPaperNoise(grain, side, 112, if (texture == BgTexture.SAND) .14f else .070f, random)

    val pigment = ink.toArgb() and 0x00ffffff
    val pixels = IntArray(grain.size) { i ->
        val value = grain[i] + (random.nextFloat() - .5f) * .075f
        val opacity = (abs(value) * strength.amount * 255).roundToInt().coerceIn(0, 80)
        (opacity shl 24) or if (value < 0) pigment else 0x00ffffff
    }
    val stipple = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
    canvas.drawBitmap(stipple, 0f, 0f, null)
    stipple.recycle()

    val scale = side / 384f
    canvas.scale(scale, scale)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val fiber = android.graphics.Path()
    fun tone(opacity: Float, bright: Boolean) {
        paint.color = if (bright) android.graphics.Color.WHITE else ink.toArgb()
        paint.alpha = (opacity * strength.amount * 255).roundToInt().coerceIn(0, 80)
    }
    fun fibers(count: Int, length: Float, width: Float, opacity: Float) {
        repeat(count) {
            val x = random.nextFloat() * 384f
            val y = random.nextFloat() * 384f
            val angle = random.nextFloat() * (2 * PI).toFloat()
            val span = length * (.34f + random.nextFloat() * .66f)
            val dx = cos(angle) * span
            val dy = sin(angle) * span
            tone(opacity * (.45f + random.nextFloat()), random.nextInt(4) == 0)
            paint.strokeWidth = width * (.55f + random.nextFloat() * .65f)
            fiber.rewind()
            fiber.moveTo(x, y)
            fiber.quadTo(x + dx * .6f + dy * .10f, y + dy * .6f - dx * .10f, x + dx, y + dy)
            canvas.drawPath(fiber, paint)
            val wrapX = when {
                min(x, x + dx) < 1f -> 384f
                max(x, x + dx) > 383f -> -384f
                else -> 0f
            }
            val wrapY = when {
                min(y, y + dy) < 1f -> 384f
                max(y, y + dy) > 383f -> -384f
                else -> 0f
            }
            if (wrapX != 0f) {
                canvas.save()
                canvas.translate(wrapX, 0f)
                canvas.drawPath(fiber, paint)
                canvas.restore()
            }
            if (wrapY != 0f) {
                canvas.save()
                canvas.translate(0f, wrapY)
                canvas.drawPath(fiber, paint)
                if (wrapX != 0f) {
                    canvas.translate(wrapX, 0f)
                    canvas.drawPath(fiber, paint)
                }
                canvas.restore()
            }
        }
    }
    when (texture) {
        BgTexture.XUAN -> {
            fibers(220, 18f, .67f, .13f)
            fibers(380, 7f, .45f, .08f)
        }
        BgTexture.COTTON -> fibers(1460, 5f, .65f, .085f)
        BgTexture.LINEN -> {
            // Uneven warp widths and broken highlights give the weave a softer rhythm.
            for (i in 0 until 48) {
                val thread = i * 8f + 2f + random.nextFloat() * 3f
                paint.strokeWidth = 1.2f + random.nextFloat() * 1.6f
                tone(.085f + random.nextFloat() * .085f, false)
                canvas.drawLine(thread, 0f, thread, 384f, paint)
                tone(.075f + random.nextFloat() * .065f, false)
                canvas.drawLine(0f, thread, 384f, thread, paint)
                paint.strokeWidth = .7f
                tone(.21f, true)
                for (j in 0 until 48 step 2) {
                    val crossing = (j + i % 2) * 8f + 2f
                    canvas.drawLine(thread - .7f, crossing, thread - .7f, crossing + 5f, paint)
                    canvas.drawLine(crossing, thread - .7f, crossing + 5f, thread - .7f, paint)
                }
            }
            fibers(370, 4f, .55f, .065f)
        }
        BgTexture.KRAFT -> {
            fibers(1240, 6f, .9f, .15f)
            fibers(280, 12f, .7f, .16f)
        }
        BgTexture.SAND, BgTexture.NONE -> Unit
    }
    return bitmap
}

private fun addPaperNoise(field: FloatArray, side: Int, grid: Int, weight: Float, random: Random) {
    val values = FloatArray(grid * grid) { random.nextFloat() * 2f - 1f }
    val cells = IntArray(side) { it * grid / side }
    val fractions = FloatArray(side) {
        val fraction = it * grid / side.toFloat() - cells[it]
        fraction * fraction * (3f - 2f * fraction)
    }
    for (y in 0 until side) {
        val top = cells[y] * grid
        val bottom = ((cells[y] + 1) % grid) * grid
        val v = fractions[y]
        for (x in 0 until side) {
            val left = cells[x]
            val right = (left + 1) % grid
            val u = fractions[x]
            val a = values[top + left] + (values[top + right] - values[top + left]) * u
            val b = values[bottom + left] + (values[bottom + right] - values[bottom + left]) * u
            field[y * side + x] += (a + (b - a) * v) * weight
        }
    }
}
