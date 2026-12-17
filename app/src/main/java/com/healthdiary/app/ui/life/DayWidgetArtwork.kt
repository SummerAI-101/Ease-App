package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.sin

internal fun widgetTitleLayout(text: String, paint: TextPaint, width: Int, height: Float): StaticLayout {
    fun build() = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setLineSpacing(0f, 1.08f).build()
    var layout = build()
    while (layout.height > height && paint.textSize > 4f) {
        paint.textSize -= 1f
        layout = build()
    }
    return layout
}

internal data class DayBackdropStyle(
    val id: String,
    val label: String,
    val previewTop: Long,
    val previewBottom: Long
)

internal val DayBackdropStyles = listOf(
    DayBackdropStyle("wood", "暖木纹", 0xFFE3C99FL, 0xFFCFA976L),
    DayBackdropStyle("sky", "晴空蓝", 0xFFD9E9FBL, 0xFFEEF5FDL),
    DayBackdropStyle("grid", "奶白格", 0xFFFBF9F3L, 0xFFF2EFE6L),
    DayBackdropStyle("sage", "森系绿", 0xFFDCECE2L, 0xFFF0F7F2L),
    DayBackdropStyle("blush", "暮光粉", 0xFFF7E2E7L, 0xFFFDF2F5L)
)

internal fun dayBackdropKey(dayId: String) = "day_bg_$dayId"

internal fun dayBackdropId(store: LifeStore, dayId: String): String =
    store.preferences().optString(dayBackdropKey(dayId), "wood").ifBlank { "wood" }

internal fun dayAccent(color: Long): Int = when (color) {
    0xFFE8EEF8L -> 0xFF4B83D8.toInt() // 经典蓝
    0xFFFAF5E9L -> 0xFFDF7E43.toInt() // 暖阳橙
    0xFFE4F0E8L -> 0xFF448E6D.toInt() // 森系绿
    0xFFFBECEFL -> 0xFFD96883.toInt() // 樱花粉
    0xFFF3EEFAL -> 0xFF7C63BA.toInt() // 暮色紫
    else -> ColorUtils.blendARGB(color.toInt(), 0xFF2B5292.toInt(), .55f)
}

internal fun dayBannerText(day: ImportantDay, today: LocalDate = LocalDate.now()): String {
    val name = day.title.ifBlank { "重要日子" }
    val (caption, distance) = day.caption(today)
    return when {
        distance == 0L -> "$name · 就是今天"
        caption == "还有" -> "${name}还有"
        else -> "${name}已经"
    }
}

internal fun dayTargetLine(day: ImportantDay, today: LocalDate = LocalDate.now()): String {
    val parsed = runCatching { LocalDate.parse(day.date) }.getOrElse { today }
    val formatted = parsed.format(DateTimeFormatter.ofPattern("yyyy-M-d EEEE", Locale.CHINA))
    val prefix = if (day.mode == "since" || parsed.isBefore(today)) "起始日：" else "目标日："
    return "$prefix$formatted"
}

internal fun dayBackdropIsDark(styleId: String, hasPhoto: Boolean): Boolean = hasPhoto

/** Procedural crisp curated backdrop (warm natural wood planks, stationery grid, soft skies). */
internal fun drawDayBackdrop(canvas: Canvas, w: Float, h: Float, styleId: String) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (styleId) {
        "wood" -> {
            // Warm Scandinavian oak plank texture inspired by classic calendar desk boards
            paint.shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0xFFE5CCA2.toInt(), 0xFFDABB8B.toInt(), 0xFFD0AE7B.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            val plankCount = 7
            val plankW = w / plankCount
            val tones = intArrayOf(
                0xFFE3C79A.toInt(), 0xFFDDBE8F.toInt(), 0xFFE6CD9F.toInt(),
                0xFFD8B785.toInt(), 0xFFE2C697.toInt(), 0xFFDABA8A.toInt(), 0xFFE0C293.toInt()
            )
            for (i in 0 until plankCount) {
                val left = i * plankW
                val right = left + plankW
                paint.color = tones[i % tones.size]
                paint.alpha = 155
                canvas.drawRect(left, 0f, right, h, paint)

                // Plank seam hairline
                if (i > 0) {
                    paint.color = 0xFF9F7A48.toInt()
                    paint.alpha = 46
                    paint.strokeWidth = maxOf(1f, w * 0.0022f)
                    canvas.drawLine(left, 0f, left, h, paint)
                    paint.color = 0xFFFFF3DC.toInt()
                    paint.alpha = 42
                    canvas.drawLine(left + paint.strokeWidth, 0f, left + paint.strokeWidth, h, paint)
                }

                // Subtle vertical wood grain veins inside each plank
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = maxOf(1f, w * 0.0028f)
                val grainPath = Path()
                val veins = 5
                for (v in 0 until veins) {
                    val baseX = left + plankW * ((v + 0.6f) / (veins + 0.2f))
                    val phase = i * 1.7f + v * 0.9f
                    val amp = plankW * (0.045f + (v % 2) * 0.025f)
                    grainPath.rewind()
                    val steps = 16
                    for (s in 0..steps) {
                        val py = h * s / steps
                        val px = baseX + sin((py / h * 5.2f + phase).toDouble()).toFloat() * amp
                        if (s == 0) grainPath.moveTo(px, py) else grainPath.lineTo(px, py)
                    }
                    paint.color = if (v % 2 == 0) 0xFFA47E4C.toInt() else 0xFFF5DFB8.toInt()
                    paint.alpha = if (v % 2 == 0) 26 else 30
                    canvas.drawPath(grainPath, paint)
                }
                paint.style = Paint.Style.FILL
            }
            // Soft warm ambient vignette
            paint.shader = RadialGradient(
                w * 0.5f, h * 0.42f, maxOf(w, h) * 0.85f,
                intArrayOf(0x14FFF8EA, 0x00000000, 0x246F4D24),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }
        "grid" -> {
            paint.shader = LinearGradient(0f, 0f, 0f, h, 0xFFFDFBF6.toInt(), 0xFFF3EFE6.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.color = 0xFFD9D1C3.toInt()
            paint.alpha = 95
            paint.strokeWidth = maxOf(1f, minOf(w, h) * 0.0018f)
            val step = minOf(w, h) / 14f
            var x = step
            while (x < w) {
                canvas.drawLine(x, 0f, x, h, paint)
                x += step
            }
            var y = step
            while (y < h) {
                canvas.drawLine(0f, y, w, y, paint)
                y += step
            }
        }
        "sky" -> {
            paint.shader = LinearGradient(
                0f, 0f, w * 0.4f, h,
                intArrayOf(0xFFCEE3FA.toInt(), 0xFFE5F0FC.toInt(), 0xFFF4F8FE.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = 80
            canvas.drawCircle(w * 0.16f, h * 0.18f, minOf(w, h) * 0.28f, paint)
            canvas.drawCircle(w * 0.86f, h * 0.82f, minOf(w, h) * 0.34f, paint)
        }
        "sage" -> {
            paint.shader = LinearGradient(
                0f, 0f, w * 0.5f, h,
                intArrayOf(0xFFD2E6DA.toInt(), 0xFFE6F2EB.toInt(), 0xFFF4FAF6.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = 72
            canvas.drawCircle(w * 0.84f, h * 0.20f, minOf(w, h) * 0.26f, paint)
        }
        "blush" -> {
            paint.shader = LinearGradient(
                0f, 0f, w * 0.5f, h,
                intArrayOf(0xFFF4D9E1.toInt(), 0xFFFAEBEE.toInt(), 0xFFFDF6F8.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
            paint.color = 0xFFFFFFFF.toInt()
            paint.alpha = 76
            canvas.drawCircle(w * 0.18f, h * 0.80f, minOf(w, h) * 0.30f, paint)
        }
        else -> {
            drawDayBackdrop(canvas, w, h, "wood")
        }
    }
}

/**
 * Classic Days Matter inspired flip-calendar card drawn into [cardRect].
 * Top solid header bar + pure white giant bold numeral + soft gray dashed footer strip.
 */
internal fun drawFlipCalendarCard(
    canvas: Canvas,
    cardRect: RectF,
    headerText: String,
    numberText: String,
    footerText: String,
    accentColor: Int,
    withShadow: Boolean = true
) {
    val cw = cardRect.width()
    val ch = cardRect.height()
    val unit = minOf(cw, ch)
    val radius = unit * 0.068f
    val headerH = ch * 0.225f
    val footerH = ch * 0.195f

    if (withShadow) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x28000000
            setShadowLayer(unit * 0.055f, 0f, unit * 0.025f, 0x36000000)
        }
        canvas.drawRoundRect(cardRect, radius, radius, shadowPaint)
    }

    val saved = canvas.save()
    try {
        val clipPath = Path().apply { addRoundRect(cardRect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(clipPath)

        // 1. Crisp pure white card body
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRect(cardRect, bgPaint)

        // 2. Top colored header band with subtle vertical depth
        val headerBottom = cardRect.top + headerH
        val headerLight = ColorUtils.blendARGB(accentColor, Color.WHITE, 0.08f)
        val headerDark = ColorUtils.blendARGB(accentColor, Color.BLACK, 0.06f)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left, cardRect.top, cardRect.left, headerBottom,
                headerLight, headerDark, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect.left, cardRect.top, cardRect.right, headerBottom, headerPaint)

        // Header centered white bold text
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (headerH * 0.42f).coerceIn(11f, cw * 0.095f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fittedHeader = TextUtils.ellipsize(
            headerText,
            headerTextPaint,
            (cw - unit * 0.12f).coerceAtLeast(1f),
            TextUtils.TruncateAt.END
        ).toString()
        val headerFm = headerTextPaint.fontMetrics
        val headerBaseline = cardRect.top + headerH / 2f - (headerFm.ascent + headerFm.descent) / 2f
        canvas.drawText(fittedHeader, cardRect.centerX(), headerBaseline, headerTextPaint)

        // 3. Soft light-gray footer strip + delicate dashed hairline divider
        val footerTop = cardRect.bottom - footerH
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F6F8.toInt() }
        canvas.drawRect(cardRect.left, footerTop, cardRect.right, cardRect.bottom, footerPaint)

        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E5EA.toInt()
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, unit * 0.0045f)
            pathEffect = DashPathEffect(floatArrayOf(unit * 0.022f, unit * 0.016f), 0f)
        }
        val dashPath = Path().apply {
            moveTo(cardRect.left, footerTop)
            lineTo(cardRect.right, footerTop)
        }
        canvas.drawPath(dashPath, dashPaint)

        // Footer centered date text
        val footerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF7B828D.toInt()
            textSize = (footerH * 0.34f).coerceIn(9.5f, cw * 0.068f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val fittedFooter = TextUtils.ellipsize(
            footerText,
            footerTextPaint,
            (cw - unit * 0.10f).coerceAtLeast(1f),
            TextUtils.TruncateAt.END
        ).toString()
        val footerFm = footerTextPaint.fontMetrics
        val footerBaseline = footerTop + footerH / 2f - (footerFm.ascent + footerFm.descent) / 2f
        canvas.drawText(fittedFooter, cardRect.centerX(), footerBaseline, footerTextPaint)

        // 4. Giant ultra-bold centered day number in the white body
        val bodyCenterY = headerBottom + (footerTop - headerBottom) / 2f
        val bodyH = footerTop - headerBottom
        val isWord = numberText.any { !it.isDigit() }
        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF22252A.toInt()
            textSize = if (isWord) bodyH * 0.42f else bodyH * 0.68f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val maxNumWidth = cw * 0.84f
        while (numPaint.measureText(numberText) > maxNumWidth && numPaint.textSize > 12f) {
            numPaint.textSize *= 0.92f
        }
        val numFm = numPaint.fontMetrics
        val numBaseline = bodyCenterY - (numFm.ascent + numFm.descent) / 2f
        canvas.drawText(numberText, cardRect.centerX(), numBaseline, numPaint)

        // Crisp subtle hairline border around the card
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x16000000
            style = Paint.Style.STROKE
            strokeWidth = maxOf(1f, unit * 0.004f)
        }
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint)
    } finally {
        canvas.restoreToCount(saved)
    }
}

/** One card face shared by list previews, exports and native desktop widgets. */
internal fun dayWidgetArtwork(context: Context, store: LifeStore, day: ImportantDay?, width: Int, height: Int): Bitmap =
    designedDayArtwork(context, store, day, width, height)

/** High-res 3:4 share poster: full-bleed backdrop/photo + floating Days Matter flip-calendar card. */
internal fun dayPosterArtwork(context: Context, store: LifeStore, day: ImportantDay): Bitmap =
    dayCardArtwork(context, store, day, 1080, 1440, showWatermark = true)

/** Renders the event's curated backdrop (or custom photo) with the floating Days Matter calendar card. */
internal fun dayCardArtwork(
    context: Context,
    store: LifeStore,
    day: ImportantDay,
    width: Int,
    height: Int,
    today: LocalDate = LocalDate.now(),
    showWatermark: Boolean = false
): Bitmap {
    val result = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val w = width.toFloat()
    val h = height.toFloat()
    val bgStyle = dayBackdropId(store, day.id)

    val image = day.photo.takeIf { it.isNotBlank() }
        ?.let { runCatching { com.healthdiary.app.ui.collage.decodeFile(store.resolve(it), 1440, context) }.getOrNull() }
    if (image != null) {
        try {
            PortraitWidgetArtwork.photo(canvas, image, w, h, 0.5f, false)
            // Soft cinematic tint scrim so the floating calendar card pops cleanly
            val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(0x30000000, 0x18000000, 0x42000000),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w, h, scrim)
        } finally {
            image.recycle()
        }
    } else {
        drawDayBackdrop(canvas, w, h, bgStyle)
    }

    val (_, distance) = day.caption(today)
    val headerText = dayBannerText(day, today)
    val numberText = if (distance == 0L) "今天" else distance.toString()
    val footerText = dayTargetLine(day, today)
    val accent = dayAccent(day.color)

    val cardW = if (h >= w) w * 0.82f else w * 0.72f
    val cardH = if (h >= w) minOf(cardW * 0.94f, h * 0.60f) else h * 0.78f
    val left = (w - cardW) / 2f
    val top = if (showWatermark) (h - cardH) * 0.44f else (h - cardH) / 2f
    drawFlipCalendarCard(
        canvas = canvas,
        cardRect = RectF(left, top, left + cardW, top + cardH),
        headerText = headerText,
        numberText = numberText,
        footerText = footerText,
        accentColor = accent,
        withShadow = true
    )

    if (showWatermark) {
        val wmPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (image != null) 0xCCFFFFFF.toInt() else 0x8A5D4B37.toInt()
            textSize = w * 0.032f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText("Ease · 纪念日与倒数", w / 2f, h - h * 0.055f, wmPaint)
    }

    return result
}
