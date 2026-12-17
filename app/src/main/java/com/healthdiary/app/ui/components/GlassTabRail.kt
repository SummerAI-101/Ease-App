package com.healthdiary.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.theme.LocalDarkTheme
import kotlin.math.roundToInt

private suspend fun AwaitPointerEventScope.awaitTabDrag(pointer: PointerId) =
    awaitHorizontalTouchSlopOrCancellation(pointer) { change, _ -> change.consume() }

@Composable
internal fun GlassTabRail(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    allowLongPress: Boolean = false,
    cells: @Composable RowScope.(preview: Int, activate: (Int) -> Unit) -> Unit
) {
    val select by rememberUpdatedState(onSelect)
    val direction = LocalLayoutDirection.current
    val animate = rememberMotionEnabled()
    val dark = LocalDarkTheme.current
    val backdrop = LocalBottomGlassBackdrop.current
    val travel = remember { Animatable(selected.toFloat()) }
    var pressedIndex by remember { mutableStateOf<Int?>(null) }
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var releasedAt by remember { mutableStateOf<Float?>(null) }
    var releaseCount by remember { mutableIntStateOf(0) }
    val preview by remember(selected, count) {
        derivedStateOf { dragPosition?.roundToInt()?.coerceIn(0, count - 1) ?: pressedIndex ?: selected }
    }
    val engaged = pressedIndex != null || dragPosition != null
    val lifted by animateFloatAsState(
        targetValue = if (engaged && animate) 1f else 0f,
        animationSpec = if (animate) tween(if (engaged) 90 else 145, easing = FastOutSlowInEasing) else snap(),
        label = "glassTabLift"
    )

    LaunchedEffect(selected, pressedIndex, animate, releaseCount) {
        releasedAt?.let { point ->
            travel.snapTo(point)
            releasedAt = null
        }
        val destination = (pressedIndex ?: selected).toFloat()
        if (animate) travel.animateTo(destination, spring(dampingRatio = 1f, stiffness = 560f))
        else travel.snapTo(destination)
    }

    BoxWithConstraints(modifier) {
        val cell = maxWidth / count
        val width = minOf(70.dp, (cell - 8.dp).coerceAtLeast(1.dp))
        Box(Modifier.fillMaxSize().pointerInput(count, direction, allowLongPress) {
            val axis = if (direction == LayoutDirection.Ltr) 1f else -1f
            fun release(commit: Boolean) {
                val point = dragPosition ?: return
                releasedAt = point
                dragPosition = null
                if (commit) select(point.roundToInt())
                releaseCount++
            }
            try {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cellWidth = size.width.coerceAtLeast(1).toFloat() / count
                    val logicalStart = if (axis > 0f) down.position.x else size.width - down.position.x
                    val initial = (logicalStart / cellWidth).toInt().coerceIn(0, count - 1)
                    pressedIndex = initial
                    try {
                        val start = if (allowLongPress) {
                            var timedOut = true
                            val horizontal = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                awaitTabDrag(down.id).also { timedOut = false }
                            }
                            if (timedOut) currentEvent.changes.firstOrNull {
                                it.id == down.id && it.pressed && it.position.y in 0f..size.height.toFloat()
                            } else horizontal
                        } else awaitTabDrag(down.id)
                        if (start == null) return@awaitEachGesture
                        val range = 0f..(count - 1).toFloat()
                        dragPosition = (initial + axis * (start.position.x - down.position.x) / cellWidth).coerceIn(range)
                        val completed = drag(start.id) { change ->
                            val current = dragPosition ?: initial.toFloat()
                            dragPosition = (current + axis * change.positionChange().x / cellWidth).coerceIn(range)
                            change.consume()
                        }
                        if (completed) currentEvent.changes.filter { it.changedToUp() }.forEach { it.consume() }
                        release(commit = completed)
                    } finally {
                        pressedIndex = null
                    }
                }
            } finally {
                release(commit = false)
            }
        }) {
            LiquidGlassSurface(
                shape = CircleShape,
                modifier = Modifier.matchParentSize().border(.7.dp,
                    if (dark) Color.White.copy(alpha = .11f) else Color.Black.copy(alpha = .05f), CircleShape),
                backdrop = backdrop,
                elevation = 0.dp,
                fillAlpha = .14f,
                blurRadius = 5.dp,
                refraction = 0.dp,
                showRim = false
            ) {}
            Box(
                Modifier.offset {
                    val position = (dragPosition ?: releasedAt ?: travel.value).coerceIn(0f, (count - 1).toFloat())
                    IntOffset((cell.toPx() * position + (cell - width).toPx() / 2f).roundToInt(), 4.dp.roundToPx())
                }.width(width).height(BottomTabHeight - 8.dp)
                    .graphicsLayer {
                        scaleX = 1f + lifted * .07f
                        scaleY = 1f + lifted * .36f
                        translationY = -2.dp.toPx() * lifted
                    }
            ) {
                val markerColor = if (dark) Color.White.copy(alpha = .22f) else Color.Black.copy(alpha = .16f)
                Box(Modifier.matchParentSize().border(1.dp, markerColor, CircleShape))
            }
            Row(Modifier.fillMaxSize().selectableGroup()) { cells(preview, select) }
        }
    }
}
