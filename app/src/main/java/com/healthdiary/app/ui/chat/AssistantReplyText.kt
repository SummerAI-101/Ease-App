package com.healthdiary.app.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.components.LocalReducedMotion
import com.healthdiary.app.ui.components.measuredTextStyle
import kotlinx.coroutines.delay
import kotlin.math.ceil

internal data class ReplyBlock(val text: String, val heading: Boolean = false, val marker: String? = null)

private data class FormattedReplyBlock(
    val block: ReplyBlock,
    val annotated: AnnotatedString
) {
    val length: Int get() = annotated.length
}

private val headingPattern = Regex("""^#{1,6}\s+(.+)$""")
private val listPattern = Regex("""^(?:([-+*•])\s+|(\d{1,3}[.)])\s+|((?:\d{1,3}|[一二三四五六七八九十]+)、)\s*)(.+)$""")
private val boldPattern = Regex("""(?<!\\)(\*\*|__)(?=\S)(.+?)(?<=\S)\1""")
private val codeFences = listOf("```", "~~~")
private val compactBoundary = Regex("""[\p{sc=Han}\p{sc=Hiragana}\p{sc=Katakana}、。！？；：，（）《》〈〉【】「」『』～]""")

private fun reflowProse(lines: List<String>): String {
    if (lines.size == 1) return lines.single()
    // Indented snippets, quoted lines and tables can use each newline as part of their structure.
    if (lines.any { it.startsWith("    ") || it.startsWith('\t') || it.trimStart().first() in ">|" }) {
        return lines.joinToString("\n")
    }
    return buildString {
        lines.forEachIndexed { index, line ->
            val content = line.trim()
            if (index > 0) {
                val previous = lines[index - 1]
                when {
                    previous.endsWith("  ") -> append('\n')
                    previous.endsWith('\\') -> {
                        deleteCharAt(lastIndex)
                        append('\n')
                    }
                    !compactBoundary.matches(last().toString()) &&
                        !compactBoundary.matches(content.first().toString()) -> append(' ')
                }
            }
            append(content)
        }
    }
}

internal fun replyBlocks(text: String): List<ReplyBlock> = buildList {
    val paragraph = mutableListOf<String>()
    var fence: String? = null
    fun flush(preserveLines: Boolean = false) {
        if (paragraph.isNotEmpty()) {
            add(ReplyBlock(if (preserveLines) paragraph.joinToString("\n") else reflowProse(paragraph)))
            paragraph.clear()
        }
    }
    for (line in text.lineSequence()) {
        val trimmed = line.trim()
        val fenceMarker = codeFences.firstOrNull { trimmed.startsWith(it) }
        if (fence != null || fenceMarker != null) {
            if (fence == null) {
                flush()
                fence = fenceMarker
            } else if (trimmed.startsWith(fence)) {
                fence = null
            }
            paragraph.add(line)
            if (fence == null) flush(preserveLines = true)
            continue
        }

        val heading = headingPattern.matchEntire(trimmed)
        val list = listPattern.matchEntire(trimmed)
        when {
            trimmed.isEmpty() -> flush()
            heading != null -> {
                flush()
                add(ReplyBlock(heading.groupValues[1], heading = true))
            }
            list != null -> {
                flush()
                val (bullet, numbered, chineseNumber, wording) = list.destructured
                val marker = if (bullet.isNotEmpty()) "•" else numbered.ifEmpty { chineseNumber }
                add(ReplyBlock(wording, marker = marker))
            }
            else -> paragraph.add(line)
        }
    }
    flush(preserveLines = fence != null)
}

private fun formatBlockText(raw: String): AnnotatedString {
    val isCode = codeFences.any { raw.trimStart().startsWith(it) }
    val matches = if (isCode) emptyList() else boldPattern.findAll(raw).toList()
    if (matches.isEmpty()) return AnnotatedString(raw)
    return buildAnnotatedString {
        var cursor = 0
        for (match in matches) {
            append(raw.substring(cursor, match.range.first))
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(match.groupValues[2]) }
            cursor = match.range.last + 1
        }
        append(raw.substring(cursor))
    }
}

/**
 * Slices a pre-formatted [AnnotatedString] up to [visibleCount] characters while preserving
 * the exact wrapped line breaks from [layoutResult], preventing mid-word horizontal jumps
 * or markdown marker jitter while typing.
 */
private fun sliceWithLockedLines(
    full: AnnotatedString,
    layoutResult: TextLayoutResult,
    visibleCount: Int
): AnnotatedString {
    if (visibleCount <= 0) return AnnotatedString("")
    if (visibleCount >= full.length) return full
    val lastOffset = (visibleCount - 1).coerceIn(0, (full.length - 1).coerceAtLeast(0))
    val lastLine = layoutResult.getLineForOffset(lastOffset)
    return buildAnnotatedString {
        for (line in 0..lastLine) {
            val start = layoutResult.getLineStart(line).coerceIn(0, visibleCount)
            val lineEnd = layoutResult.getLineEnd(line, visibleEnd = false).coerceIn(start, visibleCount)
            var endedWithNewline = false
            if (lineEnd > start) {
                val slice = full.subSequence(start, lineEnd)
                append(slice)
                endedWithNewline = slice.text.endsWith('\n')
            }
            if (line < lastLine && !endedWithNewline) {
                append('\n')
            }
        }
    }
}

@Composable
internal fun AssistantReplyText(
    text: String,
    animateReveal: Boolean = false,
    skipSignal: Int = 0,
    onRevealStep: () -> Unit = {},
    onRevealDone: () -> Unit = {}
) {
    val reducedMotion = LocalReducedMotion.current
    // 提前完整解析段落与加粗，杜绝出字过程中暴露 `**` / `###` 造成气泡忽宽忽窄
    val formattedBlocks = remember(text) {
        replyBlocks(com.healthdiary.app.util.AppCopy.concise(text)).map { FormattedReplyBlock(it, formatBlockText(it.text)) }
    }
    val plainAll = remember(formattedBlocks) {
        formattedBlocks.joinToString("") { it.annotated.text }
    }
    val totalChars = remember(formattedBlocks) { formattedBlocks.sumOf { it.length } }
    val shouldAnimate = animateReveal && !reducedMotion && totalChars > 2
    val initialStep = remember(plainAll, totalChars) {
        if (totalChars == 0) 0
        else if (plainAll.length > 1 && Character.isHighSurrogate(plainAll[0])) 2
        else 1
    }
    var visibleChars by remember(text) {
        mutableIntStateOf(if (shouldAnimate) initialStep else totalChars)
    }

    LaunchedEffect(skipSignal) {
        if (skipSignal > 0 && visibleChars < totalChars) {
            visibleChars = totalChars
            onRevealDone()
        }
    }

    LaunchedEffect(text, shouldAnimate, totalChars) {
        if (!shouldAnimate || totalChars <= 0) {
            visibleChars = totalChars
            if (animateReveal) onRevealDone()
            return@LaunchedEffect
        }
        val frameDelayMs = when {
            totalChars <= 45 -> 24L
            totalChars <= 120 -> 17L
            totalChars <= 240 -> 12L
            else -> 8L
        }
        var current = visibleChars.coerceIn(initialStep, totalChars)
        var tick = 0
        while (current < totalChars && visibleChars < totalChars) {
            val tailChar = plainAll.getOrNull(current - 1) ?: ' '
            val pause = if (tailChar in "。！？…\n") frameDelayMs * 3 else frameDelayMs
            delay(pause)
            if (visibleChars >= totalChars) break
            var next = (current + 1).coerceAtMost(totalChars)
            if (next < totalChars && plainAll.getOrNull(next - 1)?.let(Character::isHighSurrogate) == true) {
                next = (next + 1).coerceAtMost(totalChars)
            }
            current = next
            visibleChars = current
            tick++
            if (tick % 4 == 0 || current == totalChars) {
                onRevealStep()
            }
        }
        onRevealDone()
    }

    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 23.sp)
    val headingStyle = bodyStyle.copy(fontWeight = FontWeight.SemiBold)
    val revealing = shouldAnimate && visibleChars < totalChars

    if (!revealing) {
        Column {
            formattedBlocks.forEachIndexed { index, item ->
                if (index > 0) {
                    val betweenListItems = item.block.marker != null && formattedBlocks[index - 1].block.marker != null
                    Spacer(Modifier.height(if (betweenListItems) 4.dp else 8.dp))
                }
                val style = if (item.block.heading) headingStyle else bodyStyle
                val wording: @Composable (Modifier) -> Unit = { modifier ->
                    if (item.annotated.spanStyles.isEmpty()) Text(item.annotated.text, modifier = modifier, style = style, translate = false)
                    else Text(item.annotated, modifier = modifier, style = style)
                }
                if (item.block.marker == null) {
                    wording(Modifier)
                } else {
                    Row {
                        Text(item.block.marker, modifier = Modifier.padding(end = 8.dp), style = bodyStyle,
                            color = MaterialTheme.colorScheme.primary, translate = false)
                        wording(Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
        return
    }

    // 预排锁定宽度 + 逐行平滑长高：气泡从首字就匹配成文宽度，不忽宽忽窄、不闪空框、不半词跳行
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val safeBody = measuredTextStyle(plainAll.ifEmpty { "中" }, bodyStyle)
    val safeHeading = measuredTextStyle(plainAll.ifEmpty { "中" }, headingStyle)

    BoxWithConstraints {
        val maxPx = constraints.maxWidth
        val markerPadPx = with(density) { 8.dp.roundToPx() }
        val layouts = remember(formattedBlocks, maxPx, safeBody, safeHeading) {
            formattedBlocks.map { item ->
                val markerW = item.block.marker?.let { mk ->
                    textMeasurer.measure(AnnotatedString(mk), style = safeBody).size.width + markerPadPx
                } ?: 0
                val availW = (maxPx - markerW).coerceAtLeast(1)
                val style = if (item.block.heading) safeHeading else safeBody
                val measured = textMeasurer.measure(
                    text = item.annotated,
                    style = style,
                    constraints = Constraints(maxWidth = availW)
                )
                Triple(measured, markerW, (measured.size.width + markerW).coerceAtMost(maxPx))
            }
        }
        val lockedWidthPx = remember(layouts) {
            layouts.maxOfOrNull { it.third }?.coerceAtLeast(1) ?: 1
        }
        val lockedWidthDp = with(density) { lockedWidthPx.toDp() }

        // 按已显现字数精准算出当前需要展开的总高度（逐行丝滑过渡，绝不先撑出大片空白）
        var consumed = 0
        var targetHeightPx = 0
        val visibleEntries = mutableListOf<Triple<Int, FormattedReplyBlock, Int>>()
        for (i in formattedBlocks.indices) {
            val item = formattedBlocks[i]
            val shown = (visibleChars - consumed).coerceIn(0, item.length)
            consumed += item.length
            if (shown <= 0) break
            if (i > 0) {
                val betweenListItems = item.block.marker != null && formattedBlocks[i - 1].block.marker != null
                targetHeightPx += with(density) { (if (betweenListItems) 4.dp else 8.dp).roundToPx() }
            }
            val layout = layouts[i].first
            val lineIdx = layout.getLineForOffset((shown - 1).coerceIn(0, (item.length - 1).coerceAtLeast(0)))
            val blockHeight = ceil(layout.getLineBottom(lineIdx)).toInt()
            targetHeightPx += blockHeight
            visibleEntries.add(Triple(i, item, shown))
        }

        val animatedHeightPx by animateFloatAsState(
            targetValue = targetHeightPx.coerceAtLeast(1).toFloat(),
            animationSpec = tween(durationMillis = 135, easing = FastOutSlowInEasing),
            label = "replyRevealHeight"
        )
        val heightDp = with(density) { animatedHeightPx.toDp() }

        Box(
            modifier = Modifier
                .width(lockedWidthDp)
                .height(heightDp)
                .clipToBounds()
        ) {
            Column(Modifier.width(lockedWidthDp)) {
                visibleEntries.forEach { (index, item, shown) ->
                    if (index > 0) {
                        val betweenListItems = item.block.marker != null && formattedBlocks[index - 1].block.marker != null
                        Spacer(Modifier.height(if (betweenListItems) 4.dp else 8.dp))
                    }
                    val style = if (item.block.heading) headingStyle else bodyStyle
                    val layout = layouts[index].first
                    val sliced = sliceWithLockedLines(item.annotated, layout, shown)
                    val wording: @Composable (Modifier) -> Unit = { modifier ->
                        if (sliced.spanStyles.isEmpty()) Text(sliced.text, modifier = modifier, style = style, translate = false)
                        else Text(sliced, modifier = modifier, style = style)
                    }
                    if (item.block.marker == null) {
                        wording(Modifier)
                    } else {
                        Row {
                            Text(item.block.marker, modifier = Modifier.padding(end = 8.dp), style = bodyStyle,
                                color = MaterialTheme.colorScheme.primary, translate = false)
                            wording(Modifier.weight(1f, fill = false))
                        }
                    }
                }
            }
        }
    }
}
