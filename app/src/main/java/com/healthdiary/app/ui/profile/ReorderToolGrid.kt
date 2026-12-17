package com.healthdiary.app.ui.profile

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.healthdiary.app.util.moveRecordTool
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize

/** Drag math and rendered rows share the same measured height after a font change. */
@Composable
internal fun adaptiveToolRowHeight(minimum: androidx.compose.ui.unit.Dp): androidx.compose.ui.unit.Dp {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val width = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val sample = "记录饮食与健康报告"
    val style = com.healthdiary.app.ui.components.measuredTextStyle(sample, androidx.compose.material3.MaterialTheme.typography.bodyLarge)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val measured = measurer.measure(sample, style = style,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = with(density) { (width - 180).coerceAtLeast(80).dp.roundToPx() }))
    return maxOf(minimum, with(density) { measured.size.height.toDp() } + 20.dp)
}

@Stable
internal class ToolGridDrag {
    var id by mutableStateOf<String?>(null)
        private set
    var center by mutableStateOf(Offset.Zero)
        private set
    var order by mutableStateOf<List<String>>(emptyList())
        private set
    private var original = emptyList<String>()
    private var itemSize = IntSize.Zero
    private var reorderableCount = 0
    var viewport: LayoutCoordinates? = null

    fun start(id: String, item: LazyGridItemInfo, ids: List<String>, reorderableCount: Int) {
        original = ids
        order = ids
        center = item.center()
        itemSize = item.size
        this.reorderableCount = reorderableCount
        this.id = id
    }

    fun move(delta: Offset, state: LazyGridState) {
        val from = id ?: return
        val layout = state.layoutInfo
        val visible = layout.visibleItemsInfo
        if (visible.isEmpty()) return
        val halfWidth = itemSize.width / 2f
        val halfHeight = itemSize.height / 2f
        val startX = visible.minOf { it.offset.x } + halfWidth
        val endX = (visible.maxOf { it.offset.x + it.size.width } - halfWidth).coerceAtLeast(startX)
        val allowedTop = visibleTopRange(layout, itemSize.height)
        val startY = allowedTop.start + halfHeight
        val endY = allowedTop.endInclusive + halfHeight
        center = Offset((center.x + delta.x).coerceIn(startX, endX), (center.y + delta.y).coerceIn(startY, endY))
        val targets = visible.filter { it.index < reorderableCount }
        val row = targets.minByOrNull { kotlin.math.abs(center.y - it.center().y) }?.row
        val target = targets.asSequence().filter { it.row == row }
            .minByOrNull { kotlin.math.abs(center.x - it.center().x) }
        val to = target?.let { order.getOrNull(it.index) }
        if (to != null && to != from) order = moveRecordTool(order, from, to)
    }

    fun finish(): List<String>? = order.takeIf { id != null && it != original }.also { id = null }
    fun cancel() { id = null }

    fun visibleTopRange(layout: LazyGridLayoutInfo, height: Int): ClosedFloatingPointRange<Float> {
        var top = layout.viewportStartOffset.toFloat()
        var bottom = layout.viewportEndOffset.toFloat()
        val coordinates = viewport?.takeIf { it.isAttached }
        if (coordinates != null) {
            val bounds = coordinates.boundsInWindow()
            val origin = coordinates.positionInWindow()
            if (bounds.height > 0f) {
                top += (bounds.top - origin.y).coerceAtLeast(0f)
                bottom -= (origin.y + coordinates.size.height - bounds.bottom).coerceAtLeast(0f)
            }
        }
        return top..(bottom - height).coerceAtLeast(top)
    }
}

private fun LazyGridItemInfo.center() =
    Offset(offset.x + size.width / 2f, offset.y + size.height / 2f)

@Composable
internal fun Modifier.reorderTool(id: String, state: LazyGridState, drag: ToolGridDrag,
                                 ids: List<String>, reorderableCount: Int, onCommit: (List<String>) -> Unit): Modifier {
    val latestIds by rememberUpdatedState(ids)
    val commit by rememberUpdatedState(onCommit)
    val targetCount by rememberUpdatedState(reorderableCount)
    val haptics = LocalHapticFeedback.current
    return pointerInput(state, drag, id, haptics) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                val item = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
                if (item != null && drag.id == null) {
                    drag.start(id, item, latestIds, targetCount)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            onDrag = { change, delta ->
                if (drag.id == id) {
                    change.consume()
                    drag.move(delta, state)
                }
            },
            onDragEnd = { if (drag.id == id) drag.finish()?.let(commit) },
            onDragCancel = { if (drag.id == id) drag.cancel() }
        )
    }
}

@Composable
internal fun ToolGridAutoScroll(state: LazyGridState, drag: ToolGridDrag) {
    val density = LocalDensity.current
    val edge = with(density) { 64.dp.toPx() }
    LaunchedEffect(state, drag.id, edge) {
        if (drag.id == null) return@LaunchedEffect
        while (drag.id != null) {
            withFrameNanos { }
            val layout = state.layoutInfo
            val top = layout.viewportStartOffset + edge
            val bottom = layout.viewportEndOffset - edge
            val y = drag.center.y
            val speed = when {
                y < top -> (y - top).coerceAtLeast(-edge)
                y > bottom -> (y - bottom).coerceAtMost(edge)
                else -> 0f
            } * .13f
            if (speed != 0f && state.scrollBy(speed) != 0f) drag.move(Offset.Zero, state)
        }
    }
}

@Composable
internal fun Modifier.toolDragOffset(id: String, state: LazyGridState, drag: ToolGridDrag): Modifier {
    val accent = MaterialTheme.colorScheme.primary
    return zIndex(if (drag.id == id) 2f else 0f).drawWithContent {
        val radius = CornerRadius(12.dp.toPx())
        if (drag.id == id) drawRoundRect(accent.copy(alpha = .06f), cornerRadius = radius)
        drawContent()
        if (drag.id == id) {
            drawRoundRect(accent.copy(alpha = .36f), cornerRadius = radius,
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
        }
    }.graphicsLayer {
        if (drag.id == id) {
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.key == id }
            if (item != null) {
                val offset = drag.center - item.center()
                val allowedTop = drag.visibleTopRange(layout, item.size.height)
                translationX = offset.x
                translationY = (item.offset.y + offset.y - 10.dp.toPx()).coerceIn(allowedTop) - item.offset.y
            }
        }
    }
}

@Composable
internal fun Modifier.toolDragHighlight(dragging: Boolean, shape: Shape): Modifier {
    if (!dragging) return this
    val colors = MaterialTheme.colorScheme
    return background(com.healthdiary.app.ui.theme.LocalEaseTokens.current.overlay.tile, shape)
        .border(1.dp, colors.primary.copy(alpha = .4f), shape)
}
