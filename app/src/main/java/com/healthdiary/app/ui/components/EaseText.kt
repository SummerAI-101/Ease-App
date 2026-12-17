package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.theme.wallpaperTextInk
import com.healthdiary.app.util.localizedCopy

import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private val pendingLabels = setOf(
    "发送中", "写入中", "处理中", "加载中", "数据加载中", "导入中",
    "正在导入", "正在登录", "正在注册", "正在验证", "正在合并同步",
    "正在读取记录", "正在读取公告", "正在读取搭子消息", "正在加载", "正在读取今日饮食",
    "正在生成完整预览", "正在统计使用情况", "正在补全营养数据", "AI正在制定目标",
    "正在整理记录和图片", "正在连接旧手机", "准备发送", "正在核对备份", "等待新手机扫码",
    "等待确认 · 核对两台手机上的数字", "正在保留本机存档并导入", "正在检查云端版本",
    "正在整理记录和附件", "正在保存云端副本", "正在上传本机数据", "请稍候"
)

@Composable
private fun Modifier.waitingFeedback(label: String): Modifier {
    if (label.length !in 3..24 || label.trimEnd('…') !in pendingLabels || !rememberMotionEnabled()) return this
    val breath = rememberInfiniteTransition(label = "status").animateFloat(
        1f, .68f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "ink"
    )
    return graphicsLayer { alpha = breath.value }
}

/** Reuse native glyph measurements when a label reappears after navigation or scrolling. */
internal object TextMetricsCache {
    private data class Key(val face: Typeface?, val text: String)
    // Bound both entry count and retained text. Long notes are measured without caching.
    private val cache = object : android.util.LruCache<Key, Pair<Float, Float>>(256 * 1024) {
        override fun sizeOf(key: Key, value: Pair<Float, Float>): Int = maxOf(128, key.text.length * 2)
    }
    private val paints = ThreadLocal.withInitial { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val rectangles = ThreadLocal.withInitial { android.graphics.Rect() }
    private val fontMetrics = ThreadLocal.withInitial { Paint.FontMetrics() }

    fun measure(face: Typeface?, text: String): Pair<Float, Float> {
        val key = Key(face, text)
        cache.get(key)?.let { return it }
        val paint = requireNotNull(paints.get()).apply { typeface = face; textSize = 100f }
        val metrics = requireNotNull(fontMetrics.get())
        paint.getFontMetrics(metrics)
        val specimen = "国AgjpÅÉ0123456789" + text.replace('\n', ' ')
        val bounds = requireNotNull(rectangles.get())
        paint.getTextBounds(specimen, 0, specimen.length, bounds)
        val ink = bounds.height() / 100f
        val reported = (metrics.descent - metrics.ascent + metrics.leading) / 100f
        val result = com.healthdiary.app.ui.theme.fontLineHeightRatio(reported, ink) to
            com.healthdiary.app.ui.theme.fontTopSpaceFraction(-metrics.ascent, metrics.descent,
                maxOf(0f, -bounds.top.toFloat()), maxOf(0f, bounds.bottom.toFloat()))
        if (text.length <= 2048) cache.put(key, result)
        return result
    }
}

/** Safety for legacy explicit sizes as well as shared Typography roles. Native fallback stays on. */
@Composable
fun measuredTextStyle(text: String, style: TextStyle, fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified, family: FontFamily? = null, weight: FontWeight? = null,
    fontStyle: FontStyle? = null, compact: Boolean = false): TextStyle {
    val actualFamily = family ?: style.fontFamily ?: FontFamily.Default
    val face by LocalFontFamilyResolver.current.resolve(actualFamily, weight ?: style.fontWeight ?: FontWeight.Normal,
        fontStyle ?: style.fontStyle ?: FontStyle.Normal, style.fontSynthesis ?: FontSynthesis.All)
    val metricsPolicy = remember(face, text) {
        TextMetricsCache.measure(face as? Typeface, text)
    }
    val size = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize
    val emSize = if (size != TextUnit.Unspecified && size.isSp) size.value else 14f
    val requested = when {
        lineHeight != TextUnit.Unspecified -> lineHeight
        fontSize != TextUnit.Unspecified && style.fontSize.isSp && style.lineHeight.isSp ->
            com.healthdiary.app.ui.theme.scaledRoleLineHeight(emSize, style.fontSize.value, style.lineHeight.value).sp
        else -> style.lineHeight
    }
    val requestedSp = when {
        requested == TextUnit.Unspecified -> 0f
        requested.isEm -> requested.value * emSize
        else -> requested.value
    }
    return style.copy(lineHeight = maxOf(requestedSp, emSize * metricsPolicy.first).sp,
        // Compact UI is opt-in. Body text and dialogs retain platform padding.
        platformStyle = if (compact) PlatformTextStyle(includeFontPadding = false) else style.platformStyle,
        lineHeightStyle = if (compact) LineHeightStyle(LineHeightStyle.Alignment(metricsPolicy.second), LineHeightStyle.Trim.Both)
            else style.lineHeightStyle)

}

@Composable
fun EaseText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null, fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = LocalTextStyle.current,
    translate: Boolean = true) {
    val shown = if (translate) localizedCopy(text) else text
    val safe = measuredTextStyle(shown, style, fontSize, lineHeight, fontFamily, fontWeight, fontStyle)
    val ink = wallpaperTextInk(modifier, color)
    androidx.compose.material3.Text(shown, if (translate) ink.modifier.waitingFeedback(text) else ink.modifier, ink.color, fontSize, fontStyle, fontWeight, fontFamily,
        letterSpacing, textDecoration, textAlign, safe.lineHeight, overflow, softWrap, maxLines, minLines, { ink.onLayout(it); onTextLayout?.invoke(it) }, safe)
}

@Composable
fun EaseText(text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null, fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, inlineContent: Map<String, androidx.compose.foundation.text.InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {}, style: TextStyle = LocalTextStyle.current) {
    val translation = localizedCopy(text.text)
    val localized = if (translation == text.text || text.spanStyles.isNotEmpty() || text.paragraphStyles.isNotEmpty()) text else AnnotatedString(translation)
    val safe = measuredTextStyle(localized.text, style, fontSize, lineHeight, fontFamily, fontWeight, fontStyle)
    val ink = wallpaperTextInk(modifier, color)
    val shown = com.healthdiary.app.ui.theme.wallpaperAnnotatedInk(localized, ink.color)
    androidx.compose.material3.Text(shown, ink.modifier, ink.color, fontSize, fontStyle, fontWeight, fontFamily,
        letterSpacing, textDecoration, textAlign, safe.lineHeight, overflow, softWrap, maxLines, minLines, inlineContent, { ink.onLayout(it); onTextLayout(it) }, safe)
}

/** Opt-in for dense dashboard labels and values; never applied globally. */
@Composable
fun EaseCompactText(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null, fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, onTextLayout: ((TextLayoutResult) -> Unit)? = null, style: TextStyle = LocalTextStyle.current) {
    val shown = localizedCopy(text)
    val feedback = modifier.waitingFeedback(text)
    val safe = measuredTextStyle(shown, style, fontSize, lineHeight, fontFamily, fontWeight, fontStyle, compact = true)
    val ink = wallpaperTextInk(feedback, color)
    androidx.compose.material3.Text(shown, ink.modifier, ink.color, fontSize, fontStyle, fontWeight, fontFamily,
        letterSpacing, textDecoration, textAlign, safe.lineHeight, overflow, softWrap, maxLines, minLines, { ink.onLayout(it); onTextLayout?.invoke(it) }, safe)
}

@Composable
fun EaseCompactText(text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified, fontStyle: FontStyle? = null, fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null, letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null, textAlign: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true, maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1, inlineContent: Map<String, androidx.compose.foundation.text.InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {}, style: TextStyle = LocalTextStyle.current) {
    val translation = localizedCopy(text.text)
    val localized = if (translation == text.text || text.spanStyles.isNotEmpty() || text.paragraphStyles.isNotEmpty()) text else AnnotatedString(translation)
    val safe = measuredTextStyle(localized.text, style, fontSize, lineHeight, fontFamily, fontWeight, fontStyle, compact = true)
    val ink = wallpaperTextInk(modifier, color)
    val shown = com.healthdiary.app.ui.theme.wallpaperAnnotatedInk(localized, ink.color)
    androidx.compose.material3.Text(shown, ink.modifier, ink.color, fontSize, fontStyle, fontWeight, fontFamily,
        letterSpacing, textDecoration, textAlign, safe.lineHeight, overflow, softWrap, maxLines, minLines, inlineContent, { ink.onLayout(it); onTextLayout(it) }, safe)
}
