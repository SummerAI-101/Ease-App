package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import com.healthdiary.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Crisp modern desktop widget renderer shared across launcher sizes, previews and important days. */
internal object PaperWidgetArtwork {
    private val body = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)

    fun base(c: Canvas, w: Float, h: Float, style: Int, colors: WidgetPalette = widgetPalette(style)) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawRect(0f, 0f, w, h, p)
        p.color = ColorUtils.setAlphaComponent(colors.accent, 22)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1f
        c.drawRoundRect(RectF(0.8f, 0.8f, w - 0.8f, h - 0.8f), 17f, 17f, p)
    }

    private fun text(
        c: Canvas,
        value: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        max: Float,
        face: Typeface = body,
        align: Paint.Align = Paint.Align.LEFT
    ): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = face
            textAlign = align
        }
        val fitted = TextUtils.ellipsize(value, p, max.coerceAtLeast(1f), TextUtils.TruncateAt.END).toString()
        c.drawText(fitted, x, y, p)
        return p.measureText(fitted)
    }

    private fun drawVectorIcon(context: Context, c: Canvas, kind: String, x: Float, y: Float, size: Int, tint: Int) {
        val id = when (kind) {
            "food" -> R.drawable.widget_food_line
            "exercise" -> R.drawable.widget_shoe_cream
            "agenda", "day" -> R.drawable.widget_calendar_line
            else -> R.drawable.widget_chat_line
        }
        c.save()
        c.translate(x, y)
        context.getDrawable(id)?.mutate()?.apply {
            setTint(tint)
            setBounds(0, 0, size, size)
            draw(c)
        }
        c.restore()
    }

    private fun drawHeaderBand(
        c: Canvas,
        w: Float,
        bandH: Float,
        accent: Int,
        titleText: String,
        trailingText: String? = null,
        context: Context? = null,
        iconKind: String? = null
    ) {
        val topLight = ColorUtils.blendARGB(accent, Color.WHITE, 0.08f)
        val bottomDark = ColorUtils.blendARGB(accent, Color.BLACK, 0.05f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, bandH, topLight, bottomDark, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w, bandH, p)

        var startX = 16f
        if (context != null && iconKind != null) {
            val iconSize = (bandH * 0.44f).toInt().coerceIn(13, 18)
            drawVectorIcon(context, c, iconKind, startX, (bandH - iconSize) / 2f, iconSize, Color.WHITE)
            startX += iconSize + 7f
        }

        val titleSize = (bandH * 0.38f).coerceIn(11.5f, 15.5f)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = titleSize; typeface = bold }
        val fm = tp.fontMetrics
        val baseline = bandH / 2f - (fm.ascent + fm.descent) / 2f
        val trailingW = if (!trailingText.isNullOrBlank()) {
            val trailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; typeface = medium }
            trailPaint.measureText(trailingText) + 12f
        } else 0f
        text(c, titleText, startX, baseline, titleSize, Color.WHITE, w - startX - 16f - trailingW, bold)
        if (!trailingText.isNullOrBlank()) {
            text(c, trailingText, w - 16f, baseline, 10.5f, 0xE6FFFFFF.toInt(), w * 0.35f, medium, Paint.Align.RIGHT)
        }
    }

    private fun drawFooterBand(c: Canvas, w: Float, h: Float, footerH: Float, label: String, muted: Int) {
        val top = h - footerH
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F6F8.toInt() }
        c.drawRect(0f, top, w, h, bg)

        val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E6EC.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
        }
        val path = Path().apply { moveTo(0f, top); lineTo(w, top) }
        c.drawPath(path, dash)

        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; typeface = medium }
        val fm = tp.fontMetrics
        val baseline = top + footerH / 2f - (fm.ascent + fm.descent) / 2f
        text(c, label, 16f, baseline, 10.5f, muted, w - 48f, medium)

        val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            alpha = 185
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cy = top + footerH / 2f
        val rx = w - 18f
        c.drawLine(rx - 3.5f, cy - 3.5f, rx, cy, arrow)
        c.drawLine(rx - 3.5f, cy + 3.5f, rx, cy, arrow)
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
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val scale = minOf(width.coerceAtLeast(1) / 280f, height.coerceAtLeast(1) / 180f)
        c.scale(scale, scale)
        val w = width / scale
        val h = height / scale
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, w, h), 18f, 18f, Path.Direction.CW) }
        c.clipPath(clip)

        val colors = widgetPalette(style)

        // 1. Important Day widget: crisp full-bleed Days Matter flip-calendar card!
        if (kind == "day") {
            val today = LocalDate.now()
            val accent = if (day != null) dayAccent(day.color) else colors.accent
            val visible = day != null && !day.privateDisplay
            val header = when {
                day == null -> "重要日子"
                visible -> dayBannerText(day, today)
                else -> "重要日子"
            }
            val number = when {
                day == null -> "—"
                visible -> {
                    val (_, dist) = day.caption(today)
                    if (dist == 0L) "今天" else dist.toString()
                }
                else -> "···"
            }
            val footer = when {
                day == null -> "轻触添加一个期待的日子"
                visible -> dayTargetLine(day, today)
                else -> "轻触查看详情"
            }
            drawFlipCalendarCard(
                canvas = c,
                cardRect = RectF(0f, 0f, w, h),
                headerText = header,
                numberText = number,
                footerText = footer,
                accentColor = accent,
                withShadow = false
            )
            return bitmap
        }

        // Base crisp white card for all other widgets
        base(c, w, h, style, colors)

        // 2. Life shortcut widget (4x2): colored top bar + 4 crisp tinted tiles
        if (kind == "life") {
            val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINA))
            val bandH = (h * 0.25f).coerceIn(36f, 44f)
            drawHeaderBand(c, w, bandH, colors.accent, "Ease · 生活快捷", stamp)

            val labels = listOf("饮食", "运动", "行程", "小易")
            val targets = listOf("food", "exercise", "agenda", "ai")
            val tileAccents = listOf(0xFFDF7E43.toInt(), 0xFF448E6D.toInt(), 0xFF4B83D8.toInt(), 0xFF7C63BA.toInt())
            val bodyTop = bandH + 10f
            val bodyH = h - bodyTop - 10f
            val gap = 10f
            val tileW = (w - 32f - gap * 3f) / 4f
            val tileH = (bodyH - 22f).coerceIn(44f, 68f)
            val tileTop = bodyTop + (bodyH - tileH - 18f) / 2f

            targets.forEachIndexed { i, target ->
                val left = 16f + i * (tileW + gap)
                val tileAccent = tileAccents[i]
                val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ColorUtils.setAlphaComponent(tileAccent, 24)
                }
                c.drawRoundRect(RectF(left, tileTop, left + tileW, tileTop + tileH), 14f, 14f, tileBg)

                val iconSize = (minOf(tileW, tileH) * 0.44f).toInt().coerceIn(18, 26)
                drawVectorIcon(
                    context, c, target,
                    left + (tileW - iconSize) / 2f,
                    tileTop + (tileH - iconSize) / 2f,
                    iconSize,
                    tileAccent
                )
                text(
                    c, labels[i],
                    left + tileW / 2f,
                    tileTop + tileH + 15f,
                    11f, colors.ink, tileW + 4f, medium, Paint.Align.CENTER
                )
            }
            return bitmap
        }

        // 3. Content widgets (food / exercise / agenda / ai)
        val (heading, footerLabel, kindAccent) = when (kind) {
            "food" -> Triple("饮食记录", "记下一餐", if (style == 0) 0xFFDF7E43.toInt() else colors.accent)
            "exercise" -> Triple("运动记录", "记录运动", if (style == 0) 0xFF448E6D.toInt() else colors.accent)
            "agenda" -> Triple("今日行程", "查看安排", colors.accent)
            else -> Triple("小易助手", "和小易聊聊", if (style == 0) 0xFF7C63BA.toInt() else colors.accent)
        }
        val bandH = (h * 0.245f).coerceIn(36f, 44f)
        val footerH = (h * 0.20f).coerceIn(28f, 36f)
        drawHeaderBand(c, w, bandH, kindAccent, heading, context = context, iconKind = kind)
        drawFooterBand(c, w, h, footerH, footerLabel, colors.muted)

        val bodyTop = bandH
        val bodyBottom = h - footerH
        val bodyCenterY = (bodyTop + bodyBottom) / 2f
        val details = data?.takeIf { kind != "ai" && widgetAppearance(store, kind).optBoolean("details", false) && it.metric.isNotBlank() }

        if (details != null) {
            // Crisp bold metric number + unit + optional subline
            val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colors.ink
                textSize = ((bodyBottom - bodyTop) * 0.44f).coerceIn(24f, 44f)
                typeface = bold
            }
            while (numPaint.measureText(details.metric) > w * 0.62f && numPaint.textSize > 16f) {
                numPaint.textSize *= 0.9f
            }
            val baseline = bodyCenterY + (if (details.lines.isNotEmpty()) 4f else 11f)
            val numW = text(c, details.metric, 18f, baseline, numPaint.textSize, colors.ink, w * 0.64f, bold)
            text(c, details.unit, 23f + numW, baseline, 11.5f, colors.muted, w * 0.28f, medium)
            details.lines.firstOrNull()?.let {
                text(c, it, 18f, baseline + 18f, 10.5f, colors.muted, w - 36f, body)
            }
        } else {
            // Clean centered icon emblem + friendly concise subtitle
            val badgeSize = minOf(w * 0.28f, (bodyBottom - bodyTop) * 0.56f).coerceIn(34f, 52f)
            val badgeCx = w / 2f
            val badgeCy = bodyCenterY - 8f
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(kindAccent, 24)
            }
            c.drawRoundRect(
                RectF(badgeCx - badgeSize / 2f, badgeCy - badgeSize / 2f, badgeCx + badgeSize / 2f, badgeCy + badgeSize / 2f),
                badgeSize * 0.30f, badgeSize * 0.30f, badgePaint
            )
            val iconSz = (badgeSize * 0.52f).toInt().coerceIn(18, 28)
            drawVectorIcon(context, c, kind, badgeCx - iconSz / 2f, badgeCy - iconSz / 2f, iconSz, kindAccent)
            val hint = when (kind) {
                "food" -> "记录今日三餐"
                "exercise" -> "记录每一次运动"
                "agenda" -> "查看今天的小计划"
                else -> "随时提问或快速记录"
            }
            text(c, hint, w / 2f, badgeCy + badgeSize / 2f + 16f, 11f, colors.muted, w - 28f, medium, Paint.Align.CENTER)
        }

        // Crisp subtle outer stroke
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x16000000
            this.style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        c.drawRoundRect(RectF(0.5f, 0.5f, w - 0.5f, h - 0.5f), 18f, 18f, border)
        return bitmap
    }
}
