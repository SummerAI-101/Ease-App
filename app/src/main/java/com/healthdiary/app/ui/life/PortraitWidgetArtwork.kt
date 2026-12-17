package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import com.healthdiary.app.R
import java.time.LocalDate

/** Photograph-backed desktop widgets with crisp dark editorial scrim and modern bold typography. */
internal object PortraitWidgetArtwork {
    private val paint get() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val mediumFace = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val boldFace = Typeface.create("sans-serif", Typeface.BOLD)

    fun base(context: Context, c: Canvas, style: Int, w: Float, h: Float, kind: String) {
        PaperWidgetArtwork.base(c, w, h, style)
    }

    fun photo(c: Canvas, image: Bitmap, w: Float, h: Float, focus: Float, entire: Boolean, cachedSoft: Bitmap? = null) {
        val fill = maxOf(w / image.width, h / image.height)
        val fit = minOf(w / image.width, h / image.height)
        val fullW = image.width * fill
        val fullH = image.height * fill
        if (entire) {
            val blurred = cachedSoft ?: Bitmap.createScaledBitmap(image, 24, 24, true)
            c.drawBitmap(blurred, null, RectF(0f, 0f, w, h), paint)
            val iw = image.width * fit
            val ih = image.height * fit
            c.drawBitmap(image, null, RectF((w - iw) / 2, (h - ih) * focus, (w + iw) / 2, (h - ih) * focus + ih), paint)
            if (cachedSoft == null) blurred.recycle()
        } else {
            c.drawBitmap(image, null, RectF((w - fullW) / 2, (h - fullH) * focus, (w + fullW) / 2, (h - fullH) * focus + fullH), paint)
        }
    }

    private fun surface(width: Int, height: Int): Triple<Bitmap, Canvas, Pair<Float, Float>> {
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = minOf(width.coerceAtLeast(1) / 220f, height.coerceAtLeast(1) / 160f)
        canvas.scale(scale, scale)
        val w = width / scale
        val h = height / scale
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, h), 18f, 18f, Path.Direction.CW) })
        return Triple(bitmap, canvas, w to h)
    }

    private fun darkScrim(c: Canvas, w: Float, h: Float, topRatio: Float = 0.35f) {
        c.drawRect(0f, 0f, w, h, paint.apply {
            shader = LinearGradient(
                0f, h * topRatio, 0f, h,
                intArrayOf(Color.TRANSPARENT, 0x6610141C, 0xCC0D1118.toInt()),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        })
    }

    private fun text(
        c: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        max: Float,
        alpha: Int = 255,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.alpha = alpha
            textSize = size
            typeface = if (bold) boldFace else mediumFace
            textAlign = align
            setShadowLayer(4f, 0f, 1.5f, 0x55000000)
        }
        val fitted = TextUtils.ellipsize(value, p, max.coerceAtLeast(1f), TextUtils.TruncateAt.END).toString()
        c.drawText(fitted, x, y, p)
        return p.measureText(fitted)
    }

    private fun icon(context: Context, c: Canvas, kind: String, x: Float, y: Float, size: Int = 18) {
        val id = when (kind) {
            "food" -> R.drawable.widget_food_line
            "exercise" -> R.drawable.widget_shoe_cream
            "agenda", "day" -> R.drawable.widget_calendar_line
            else -> R.drawable.widget_chat_line
        }
        c.save()
        c.translate(x, y)
        context.getDrawable(id)?.mutate()?.apply {
            setTint(Color.WHITE)
            setBounds(0, 0, size, size)
            draw(c)
        }
        c.restore()
    }

    fun render(
        context: Context,
        store: LifeStore,
        kind: String,
        width: Int,
        height: Int,
        data: DesktopContent? = null,
        day: ImportantDay? = null,
        style: Int = widgetDesign(store)
    ): Bitmap {
        val appearance = widgetAppearance(store, kind, day)
        val photo = if (appearance.optString("background", "default") == "photo") appearance.optString("photo") else day?.photo.orEmpty()
        if (photo.isBlank()) return PaperWidgetArtwork.render(context, store, kind, width, height, data, day, style)

        val (image, canvas, size) = surface(width, height)
        val (w, h) = size
        if (!widgetBackdrop(context, canvas, store, kind, day, w, h, style)) {
            image.recycle()
            return PaperWidgetArtwork.render(context, store, kind, width, height, data, day, style)
        }

        if (kind == "life") {
            darkScrim(canvas, w, h, 0.30f)
            val labels = listOf("饮食", "运动", "行程", "小易")
            listOf("food", "exercise", "agenda", "ai").forEachIndexed { i, target ->
                val x = w * (i + 0.5f) / 4f
                val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3DFFFFFF }
                canvas.drawRoundRect(RectF(x - 19f, h - 54f, x + 19f, h - 18f), 11f, 11f, pill)
                icon(context, canvas, target, x - 9f, h - 45f, 18)
                text(canvas, labels[i], x, h - 6f, 10f, w / 4f - 6f, 235, false, Paint.Align.CENTER)
            }
            return image
        }

        if (kind == "day") {
            darkScrim(canvas, w, h, 0.18f)
            val today = LocalDate.now()
            val visible = day != null && !day.privateDisplay
            val accent = if (day != null) dayAccent(day.color) else widgetPalette(style).accent

            if (visible && day != null) {
                val (caption, distance) = day.caption(today)
                // Top-left frosted accent badge
                val pillText = if (distance == 0L) "就是今天" else caption
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; typeface = boldFace }
                val pw = tp.measureText(pillText) + 16f
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; alpha = 225 }
                canvas.drawRoundRect(RectF(14f, 14f, 14f + pw, 34f), 10f, 10f, pillPaint)
                text(canvas, pillText, 14f + pw / 2f, 28f, 10.5f, pw, 255, true, Paint.Align.CENTER)

                // Giant crisp white day number above bottom title
                val countStr = if (distance == 0L) "今天" else distance.toString()
                val numW = text(canvas, countStr, 14f, h - 40f, if (distance == 0L) 30f else 42f, w - 58f, 255, true)
                if (distance > 0L) text(canvas, "天", 19f + numW, h - 42f, 14f, 30f, 230, true)

                text(canvas, day.title.ifBlank { "重要日子" }, 14f, h - 22f, 13f, w - 28f, 255, true)
                text(canvas, dayTargetLine(day, today), 14f, h - 9f, 9.5f, w - 28f, 200, false)
            } else {
                text(canvas, "重要日子", 14f, h - 24f, 15f, w - 28f, 255, true)
                text(canvas, "轻触查看详情", 14f, h - 10f, 10.5f, w - 28f, 210, false)
            }
            return image
        }

        val details = data?.takeIf { widgetAppearance(store, kind).optBoolean("details", false) && it.metric.isNotBlank() }
        darkScrim(canvas, w, h, if (details != null) 0.25f else 0.42f)
        val title = when (kind) {
            "food" -> "饮食记录"
            "exercise" -> "运动记录"
            "agenda" -> "今日行程"
            else -> "和小易聊聊"
        }
        if (details != null) {
            val mw = text(canvas, details.metric, 14f, h - 38f, 26f, w * 0.65f, 255, true)
            text(canvas, details.unit, 19f + mw, h - 39f, 11f, w * 0.28f, 220, false)
        }
        icon(context, canvas, kind, 14f, h - 27f, 16)
        text(canvas, title, 35f, h - 14f, 12.5f, w - 58f, 255, true)

        val arrow = paint.apply {
            color = Color.WHITE
            alpha = 210
            strokeWidth = 1.4f
            this.style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(w - 19f, h - 22f, w - 15f, h - 18f, arrow)
        canvas.drawLine(w - 19f, h - 14f, w - 15f, h - 18f, arrow)
        return image
    }
}
