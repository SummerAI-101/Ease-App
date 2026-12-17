package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
internal fun RecordCategoryRail(
    labels: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.width(90.dp).background(colors.surface)) {
        LazyColumn(
            Modifier.weight(1f).fillMaxHeight(),
            contentPadding = PaddingValues(start = 6.dp, top = topPadding + 6.dp, end = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(labels) { i, label ->
                if (i == 2) Spacer(Modifier.height(6.dp))
                val active = selected == label
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 42.dp).clip(shape)
                        .then(if (active) Modifier.background(colors.primary.copy(alpha = .10f)) else Modifier)
                        .clickable(role = Role.Tab) { onSelect(label) }
                        .semantics { this.selected = active }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (active) Box(Modifier.align(Alignment.CenterStart).padding(start = 4.dp)
                        .size(2.5.dp, 16.dp).background(colors.primary, RoundedCornerShape(2.dp)))
                    EaseText(label, Modifier.padding(start = 11.dp, end = 4.dp), fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) colors.primary else colors.onSurfaceVariant)
                }
            }
        }
        Box(Modifier.fillMaxHeight().width(0.5.dp).background(colors.outlineVariant.copy(alpha = 0.45f)))
    }
}

internal fun editRecordNumber(value: String, key: String): String {
    if (key == "⌫") return value.dropLast(1)
    if (key == "清空") return ""
    if (key == "+" || key == "-") {
        val ready = value.trimEnd('+', '-')
        return if (ready.isEmpty() || ready.length >= 19) value else ready + key
    }
    val operandStart = value.indexOfLast { it == '+' || it == '-' } + 1
    val operand = value.substring(operandStart)
    return when {
        value.length >= 19 || operand.length >= 8 -> value
        key == "." && '.' in operand -> value
        key == "." && operand.isEmpty() -> value + "0."
        operand == "0" && key != "." -> value.dropLast(1) + key
        else -> value + key
    }
}

internal fun recordNumberValue(value: String): Float? {
    val input = value.trimEnd('+', '-')
    val terms = input.split('+', '-')
    var total = terms.firstOrNull()?.toBigDecimalOrNull() ?: return null
    input.filter { it == '+' || it == '-' }.forEachIndexed { index, operator ->
        val next = terms[index + 1].toBigDecimalOrNull() ?: return null
        total = if (operator == '+') total + next else total - next
    }
    return total.toFloat().takeIf { it.isFinite() }
}

internal fun recordNumberComplete(value: String): Boolean =
    value.isNotEmpty() && value.last() != '+' && value.last() != '-'

@Composable
internal fun RecordNumberPad(
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean,
    onRuler: (() -> Unit)? = null,
    onKey: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val keys = listOf(listOf("1", "2", "3", "⌫"), listOf("4", "5", "6", "+"),
        listOf("7", "8", "9", "-"), listOf(if (onRuler != null) "滑尺" else "清空", "0", ".", "保存"))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(lerp(colors.surface, colors.primary, .10f)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { index, key ->
                    val isPrimary = key == "保存"
                    val toolKey = index == 3 || key == "滑尺" || key == "清空"
                    val ink = if (isPrimary && primaryEnabled) colors.onPrimary else if (toolKey) colors.primary else colors.onSurface
                    val fill = when {
                        isPrimary && primaryEnabled -> colors.primary
                        toolKey -> lerp(colors.surface, colors.primary, .045f)
                        else -> colors.surface
                    }
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        interactionSource = interaction,
                        onClick = {
                            performSelectionTick(view)
                            when (key) {
                                "保存" -> onPrimary()
                                "滑尺" -> onRuler?.invoke()
                                else -> onKey(key)
                            }
                        },
                        enabled = !isPrimary || primaryEnabled,
                        modifier = Modifier.weight(if (index == 3) 1.10f else 1f).heightIn(min = 46.dp)
                            .buttonPress(interaction, .94f),
                        shape = RoundedCornerShape(11.dp), color = fill, contentColor = ink,
                        shadowElevation = if (toolKey) 0.dp else 1.dp
                    ) {
                        Box(Modifier.padding(3.dp), contentAlignment = Alignment.Center) {
                            when (key) {
                                "⌫" -> EaseIcon(EaseIcons.Backspace, "退格", Modifier.size(18.dp), tint = ink)
                                "滑尺" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    EaseIcon(EaseIcons.Straighten, null, Modifier.size(16.dp), tint = ink)
                                    EaseText("滑尺输入", fontSize = 10.sp, color = ink, maxLines = 1)
                                }
                                "保存", "清空" -> EaseText(if (isPrimary) primaryLabel else key, fontSize = 14.sp,
                                    color = if (isPrimary && !primaryEnabled) colors.onSurfaceVariant else ink,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                                else -> EaseText(if (key == "-") "−" else key, fontSize = 21.sp, color = ink,
                                    fontWeight = FontWeight.SemiBold, translate = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecordWeightRuler(value: Float, maxGrams: Float = 2000f, onValue: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val tickSpace = with(LocalDensity.current) { 8.dp.toPx() }
    val range = 1f..maxGrams
    val textMeasurer = rememberTextMeasurer()
    var dragValue by remember { mutableFloatStateOf(value) }
    var lastTick by remember { mutableIntStateOf((value / 5f).roundToInt()) }
    var lastFeedback by remember { mutableLongStateOf(0L) }
    val position = value.coerceIn(range)
    val dragState = rememberDraggableState { delta ->
        val before = dragValue.roundToInt()
        dragValue = (dragValue - delta * 5f / tickSpace).coerceIn(range)
        val grams = dragValue.roundToInt()
        val tick = grams / 5
        if (tick != lastTick) {
            lastTick = tick
            val now = SystemClock.elapsedRealtime()
            if (now - lastFeedback >= 45L) {
                performSelectionTick(view)
                lastFeedback = now
            }
        }
        if (grams != before) onValue(grams.toFloat())
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(lerp(colors.surface, colors.primary, .06f))
        .semantics {
            contentDescription = "克数滑尺"
            progressBarRangeInfo = ProgressBarRangeInfo(position, range)
            setProgress {
                val next = it.coerceIn(range)
                if (next != position) {
                    performSelectionTick(view)
                    onValue(next)
                }
                true
            }
        }
        .draggable(dragState, Orientation.Horizontal, onDragStarted = {
            dragValue = position
            lastTick = position.roundToInt() / 5
            lastFeedback = 0
        })
        .padding(horizontal = 10.dp, vertical = 6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(54.dp)) {
            val center = size.width / 2f
            val baseline = size.height - 17.dp.toPx()
            val first = (floor((position - center * 5f / tickSpace) / 5f).toInt() * 5).coerceAtLeast(0)
            val last = (position + center * 5f / tickSpace).toInt().coerceAtMost(maxGrams.toInt())
            for (mark in first..last step 5) {
                val x = center + (mark - position) * tickSpace / 5f
                val length = if (mark % 50 == 0) 21.dp.toPx() else if (mark % 25 == 0) 15.dp.toPx() else 9.dp.toPx()
                drawLine(colors.outline.copy(alpha = .85f), Offset(x, baseline - length), Offset(x, baseline), 1.dp.toPx())
                if (mark % 50 == 0) {
                    val label = textMeasurer.measure(mark.toString(), TextStyle(color = colors.onSurfaceVariant, fontSize = 10.sp))
                    val start = x - label.size.width / 2f
                    if (start >= 0 && start + label.size.width <= size.width) {
                        drawText(label, topLeft = Offset(start, baseline + 3.dp.toPx()))
                    }
                }
            }
            drawLine(colors.primary, Offset(center, 4.dp.toPx()), Offset(center, baseline), 2.dp.toPx())
            drawCircle(colors.primary, 3.dp.toPx(), Offset(center, 4.dp.toPx()))
        }
    }
}
