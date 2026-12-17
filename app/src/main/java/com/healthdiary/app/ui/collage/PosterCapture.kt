package com.healthdiary.app.ui.collage

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.isShareTitle
import java.util.UUID

/** Measures actual template nodes, rather than re-laying records out in another grid. */
class PosterCapture {
    var x = 0f; var y = 0f; var width = 0f; var height = 0f; var density = 1f
    val nodes = linkedMapOf<String, CollageItem>()
    fun document(template: String, background: CollageBg): EditablePoster? {
        if (width <= 0 || height <= 0) return null
        val copied = nodes.values.map { original -> original.snapshotCopy().apply { offsetX -= x + width / 2; offsetY -= y + height / 2; if(type==ItemType.STICKER) scale /= density.coerceAtLeast(.1f) } }
        return EditablePoster(template, width, height, density, copied, background)
    }
}
data class EditablePoster(val template: String, val width: Float, val height: Float, val density: Float, val items: List<CollageItem>, val background: CollageBg)
val LocalPosterCapture = staticCompositionLocalOf<PosterCapture?> { null }
val LocalPosterFoodId = staticCompositionLocalOf { "" }

@Composable
fun EditablePosterText(
    text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null, fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified, textDecoration: androidx.compose.ui.text.style.TextDecoration? = null,
    textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, style: TextStyle = androidx.compose.material3.LocalTextStyle.current,
    titleRole: Boolean = isShareTitle(fontSize, style)
) {
    val capture = LocalPosterCapture.current
    val food = LocalPosterFoodId.current
    val fontScale = LocalDensity.current.fontScale
    var wrappedText by remember(text) { mutableStateOf(text) }
    val id = remember { "text-" + UUID.randomUUID() }
    val resolvedSize = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize.takeIf { it != TextUnit.Unspecified } ?: 14.sp
    val resolvedFamily = com.healthdiary.app.data.fonts.BundledFonts.shareFamily(titleRole)
    val ink = if (color != Color.Unspecified) color else style.color.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurface
    val tracking = if (capture == null) modifier else modifier.onGloballyPositioned { position ->
        val p = position.positionInWindow()
        capture.nodes[id] = CollageItem(id, ItemType.TEXT).apply {
            this.text = wrappedText; offsetX = p.x + position.size.width / 2; offsetY = p.y + position.size.height / 2
            this.fontSize = resolvedSize.value * fontScale; textColor = ink.toArgb().toLong() and 0xffffffffL
            this.fontWeight = (fontWeight ?: style.fontWeight)?.weight ?: 400
            if (resolvedFamily == com.healthdiary.app.data.fonts.BundledFonts.title) this.fontWeight = 400
            fontId = com.healthdiary.app.data.fonts.BundledFonts.id(resolvedFamily) ?: "legacy"
            italic = fontStyle == FontStyle.Italic
            fontFamilyIndex = when (fontFamily) { FontFamily.Serif -> 2; FontFamily.Cursive -> 3; FontFamily.Monospace -> 4; is androidx.compose.ui.text.font.FontListFontFamily -> 0; else -> 1 }
            linkedId = food
            textAlignIndex = when (textAlign) { TextAlign.Start, TextAlign.Left -> 0; TextAlign.End, TextAlign.Right -> 2; else -> 1 }
        }
    }
    DisposableEffect(capture, id) { onDispose { capture?.nodes?.remove(id) } }
    com.healthdiary.app.ui.components.ShareText(text = text, modifier = tracking, color = color, fontSize = fontSize,
        fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = resolvedFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = { layout ->
            if (capture != null && layout.lineCount > 1) wrappedText = (0 until layout.lineCount).joinToString("\n") { i ->
                text.substring(layout.getLineStart(i).coerceIn(0, text.length), layout.getLineEnd(i, visibleEnd = true).coerceIn(0, text.length))
            }
        }, style = style, titleRole = titleRole)
}

@Composable
fun Modifier.editablePosterRule(color: Color): Modifier {
    val capture = LocalPosterCapture.current
    val id = remember { "rule-" + UUID.randomUUID() }
    DisposableEffect(capture, id) { onDispose { capture?.nodes?.remove(id) } }
    val original = this.then(Modifier.background(color))
    return if (capture == null) original else original.onGloballyPositioned { coordinates ->
        val p = coordinates.positionInWindow()
        capture.nodes[id] = CollageItem(id, ItemType.SHAPE).apply {
            shapeKind = "rect"; offsetX = p.x + coordinates.size.width / 2f; offsetY = p.y + coordinates.size.height / 2f
            artWidth = coordinates.size.width.toFloat(); artHeight = coordinates.size.height.toFloat()
            textColor = color.toArgb().toLong() and 0xffffffffL
        }
    }
}

@Composable
fun Modifier.editablePosterLogo(): Modifier {
    val capture = LocalPosterCapture.current
    val id = remember { "logo-" + UUID.randomUUID() }
    DisposableEffect(capture, id) { onDispose { capture?.nodes?.remove(id) } }
    return if (capture == null) this else onGloballyPositioned { coordinates ->
        val p = coordinates.positionInWindow()
        capture.nodes[id] = CollageItem(id, ItemType.STICKER, "res://ease_brand_icon").apply {
            offsetX = p.x + coordinates.size.width / 2f; offsetY = p.y + coordinates.size.height / 2f
            scale = maxOf(coordinates.size.width, coordinates.size.height) / 120f
        }
    }
}
