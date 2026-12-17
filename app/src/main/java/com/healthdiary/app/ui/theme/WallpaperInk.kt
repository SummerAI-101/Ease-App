package com.healthdiary.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.drawText

data class WallpaperTextInk(val modifier: Modifier, val color: Color, val onLayout: (TextLayoutResult) -> Unit)

/** Units keep their font size/family/baseline while matching the number's local ink. */
@Composable
fun wallpaperAnnotatedInk(text: AnnotatedString, color: Color): AnnotatedString {
    if (!LocalOpenWallpaper.current || color == Color.Unspecified) return text
    val neutral = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    for (span in text.spanStyles) {
        if (span.item.color != Color.Unspecified && isWallpaperInk(span.item.color)) neutral += span
    }
    return remember(text, color, neutral) {
        AnnotatedString.Builder(text).apply {
            neutral.forEach { addStyle(SpanStyle(color = color), it.start, it.end) }
        }.toAnnotatedString()
    }
}

/** The only optional text protection is a one-pixel glyph edge. It paints no backdrop. */
@Composable
fun wallpaperTextInk(modifier: Modifier, color: Color): WallpaperTextInk {
    if (!isWallpaperInk(color)) return WallpaperTextInk(modifier, color, {})
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val (decision, update) = rememberWallpaperInk {
        layout?.takeIf { it.lineCount > 0 }?.let { result ->
            Rect((0 until result.lineCount).minOf { result.getLineLeft(it) }, result.getLineTop(0),
                (0 until result.lineCount).maxOf { result.getLineRight(it) },
                minOf(result.size.height.toFloat(), result.getLineBottom(result.lineCount - 1)))
        }
    }
    val ink by animateColorAsState(wallpaperInkColor(decision.lightInk), tween(140), label = "photoTextInk")
    val edge = if (decision.lightInk) Color(0xFF101820) else Color.White
    return WallpaperTextInk(modifier.onGloballyPositioned(update).drawWithContent {
        if (decision.outline) layout?.let {
            drawText(it, color = edge, drawStyle = Stroke(width = 1f, join = StrokeJoin.Round))
        }
        drawContent()
    }, ink, { layout = it })
}
