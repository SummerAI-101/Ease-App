package com.healthdiary.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 空态插画主题 */
enum class EmptyArt {
    CUP,
    STOOL,
    MOON,

    /** 今日行程空态：一张卡片 + 一枚圆点 + 两行「文字」 */
    NOTE
}

/**
 * 空态：居中手绘插画 + 一行文案。
 *
 * 为什么是手绘 `Canvas` 而不是图片资源：本仓库没有插画类 assets，
 * 引一张 PNG 要处理多密度切图、深色模式反色、还要跟着主题色走——
 * 而这三个形状都只是几根线，用 Canvas 画出来反而**天然跟随主题色**、
 * 且 APK 不增大（同 `V70.2` 手绘 sparkle 的做法）。
 *
 * ⚠️ 这是**新函数**，不是给 [EmptyState] 加参数：那个有 7 个调用方，
 * 签名得保持源码兼容。
 */
@Composable
fun EmptyStateArt(
    art: EmptyArt,
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    // ⚠️ 主题色必须在 Canvas **外面**读好：draw lambda 是 DrawScope.() -> Unit，
    // 不是 @Composable，在里面读 MaterialTheme.colorScheme 编译不过
    val outline = MaterialTheme.colorScheme.outline
    val soft = accent.copy(alpha = 0.16f)
    val line = accent.copy(alpha = 0.45f)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(size)) {
            when (art) {
                EmptyArt.CUP -> drawCup(soft, line, outline)
                EmptyArt.STOOL -> drawSwirl(line, outline)
                EmptyArt.MOON -> drawMoon(soft, line, outline)
                EmptyArt.NOTE -> drawNote(soft, line, outline)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 今日行程空态：一张卡片 + 一枚圆点 + 两行「文字」。
 *
 * 画的是**一张还没写内容的行程卡**，而不是清单/打勾那类 Todo 意象——
 * 这一页要传达的是「还没安排」，不是「还没完成」。
 */
private fun DrawScope.drawNote(soft: Color, line: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val cardW = w * 0.56f
    val cardH = h * 0.60f
    val left = (w - cardW) / 2f
    val top = (h - cardH) / 2f
    val radius = cardW * 0.14f
    val stroke = h * 0.020f

    val card = Path().apply {
        addRoundRect(
            RoundRect(
                Rect(left, top, left + cardW, top + cardH),
                CornerRadius(radius, radius)
            )
        )
    }
    drawPath(card, color = soft)
    drawPath(card, color = outline.copy(alpha = 0.55f), style = Stroke(width = stroke))

    // 左上一枚小圆点：卡片上「一条行程」的位置
    drawCircle(line, radius = cardW * 0.075f, center = Offset(left + cardW * 0.22f, top + cardH * 0.32f))

    // 两行「文字」，一长一短，右端不对齐才像真的写了字
    val y1 = top + cardH * 0.32f
    val y2 = top + cardH * 0.62f
    drawLine(
        line,
        Offset(left + cardW * 0.40f, y1), Offset(left + cardW * 0.80f, y1),
        strokeWidth = stroke
    )
    drawLine(
        line.copy(alpha = 0.55f),
        Offset(left + cardW * 0.22f, y2), Offset(left + cardW * 0.72f, y2),
        strokeWidth = stroke
    )
}

/** 玻璃杯：杯身轮廓 + 半杯水 + 两颗气泡。形状与首页的 `WaterCup` 呼应 */
private fun DrawScope.drawCup(soft: Color, line: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val cupW = w * 0.46f
    val left = (w - cupW) / 2f
    val right = left + cupW
    val top = h * 0.16f
    val bottom = h * 0.88f
    val taper = cupW * 0.10f

    val body = Path().apply {
        moveTo(left, top)
        lineTo(right, top)
        lineTo(right - taper, bottom)
        lineTo(left + taper, bottom)
        close()
    }

    // 水位：杯子内 45% 高处
    val waterY = bottom - (bottom - top) * 0.45f

    // 先画水（低透明度填充），再用杯身路径裁切
    clipPath(body) {
        drawRect(
            color = soft,
            topLeft = Offset(left, waterY),
            size = Size(cupW, bottom - waterY)
        )
        // 水面那道波：两段小弧拼出来，比一条直线更像水
        val wave = Path().apply {
            moveTo(left, waterY)
            val step = cupW / 4f
            var x = left
            repeat(4) { i ->
                val dir = if (i % 2 == 0) -1f else 1f
                quadraticTo(x + step / 2f, waterY + dir * h * 0.022f, x + step, waterY)
                x += step
            }
        }
        drawPath(wave, color = line, style = Stroke(width = h * 0.018f))
    }

    // 杯身轮廓盖在最上面，保证边缘干净
    drawPath(body, color = outline.copy(alpha = 0.55f), style = Stroke(width = h * 0.022f))

    // 两颗气泡
    drawCircle(line, radius = h * 0.022f, center = Offset(left + cupW * 0.34f, bottom - (bottom - top) * 0.20f))
    drawCircle(line, radius = h * 0.015f, center = Offset(left + cupW * 0.62f, bottom - (bottom - top) * 0.32f))
}

/** 便便空态：三圈由大到小的同心弧，抽象的「堆积」形状，不画具象图形 */
private fun DrawScope.drawSwirl(line: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val baseY = h * 0.80f

    // 从下往上三层，越往上越窄，形成柔和的堆叠感
    val layers = listOf(0.34f to 0f, 0.26f to -0.20f, 0.17f to -0.36f)
    layers.forEachIndexed { i, (rw, dy) ->
        val rect = Rect(
            left = cx - w * rw,
            top = baseY + h * dy - h * rw * 0.62f,
            right = cx + w * rw,
            bottom = baseY + h * dy + h * rw * 0.62f
        )
        drawArc(
            color = if (i == 0) outline.copy(alpha = 0.45f) else line,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = rect.topLeft,
            size = rect.size,
            style = Stroke(width = h * 0.022f)
        )
    }
    // 底座一条淡线，让三层落在同一水平面上
    drawLine(
        color = outline.copy(alpha = 0.35f),
        start = Offset(cx - w * 0.36f, baseY),
        end = Offset(cx + w * 0.36f, baseY),
        strokeWidth = h * 0.018f
    )
}

/** 亲密记录空态：新月 + 两颗小星（刻意不用心形，保持中性） */
private fun DrawScope.drawMoon(soft: Color, line: Color, outline: Color) {
    val w = size.width
    val h = size.height
    val cx = w * 0.46f
    val cy = h * 0.52f
    val r = w * 0.30f

    val moon = Path().apply {
        // 外弧：半圆；内弧半径略大，两弧交于上下两点 → 月牙
        moveTo(cx, cy - r)
        arcTo(
            rect = Rect(cx - r, cy - r, cx + r, cy + r),
            startAngleDegrees = 270f,
            sweepAngleDegrees = -180f,
            forceMoveTo = false
        )
        arcTo(
            rect = Rect(cx - r * 1.04f, cy - r, cx + r * 1.04f, cy + r),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }

    drawPath(moon, color = soft)
    drawPath(moon, color = line, style = Stroke(width = h * 0.022f))

    // 两颗四角星：两条交叉的短线即可，不做复杂星形
    fun sparkle(x: Float, y: Float, s: Float) {
        drawLine(line, Offset(x - s, y), Offset(x + s, y), strokeWidth = h * 0.018f)
        drawLine(line, Offset(x, y - s), Offset(x, y + s), strokeWidth = h * 0.018f)
    }
    sparkle(w * 0.78f, h * 0.30f, w * 0.045f)
    sparkle(w * 0.86f, h * 0.46f, w * 0.028f)

    // 一圈很淡的虚线圈，把插画和背景轻轻隔开
    drawCircle(
        color = outline.copy(alpha = 0.22f),
        radius = w * 0.42f,
        center = Offset(cx, cy),
        style = Stroke(
            width = h * 0.012f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 12f))
        )
    )
}
