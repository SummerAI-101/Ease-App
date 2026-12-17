package com.healthdiary.app.ui.components

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

internal val TimeWheelHeight = 180.dp
internal val TimeWheelItemHeight = 44.dp

/** Repeated values allow both midnight and the minute boundary to scroll continuously. */
internal class TimeWheelCycle(val count: Int) {
    init { require(count > 0) }
    val size = count * 1001
    fun value(index: Int) = Math.floorMod(index, count)
    fun middle(value: Int) = count * 500 + value.coerceIn(0, count - 1)
    fun nearest(index: Int, value: Int): Int {
        val delta = Math.floorMod(value - this.value(index) + count / 2, count) - count / 2
        return (index + delta).coerceIn(0, size - 1)
    }
}

/** Shared compact time wheel. Only a settled selection is written back. */
@Composable
internal fun TimeWheelColumn(
    count: Int,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val cycle = remember(count) { TimeWheelCycle(count) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = cycle.middle(selected))
    val itemPx = with(LocalDensity.current) { TimeWheelItemHeight.toPx() }
    val centerF by remember(state, itemPx) {
        derivedStateOf { state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / itemPx }
    }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    LaunchedEffect(state, cycle) {
        snapshotFlow { state.isScrollInProgress to centerF.roundToInt() }.collect { (scrolling, index) ->
            if (!scrolling) {
                val value = cycle.value(index)
                if (value != currentSelected) currentOnSelect(value)
                if (index < count * 2 || index >= cycle.size - count * 2) {
                    state.scrollToItem(cycle.middle(value))
                }
            }
        }
    }
    // Quick presets and switching the edited field must move the wheel as well.
    LaunchedEffect(selected) {
        snapshotFlow { state.isScrollInProgress }.first { !it }
        val center = centerF.roundToInt()
        if (cycle.value(center) != selected) state.scrollToItem(cycle.nearest(center, selected))
    }

    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        modifier = modifier.height(TimeWheelHeight),
        contentPadding = PaddingValues(vertical = (TimeWheelHeight - TimeWheelItemHeight) / 2),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(cycle.size) { index ->
            val distance = abs(index - centerF)
            val isCenter = index == centerF.roundToInt()
            Box(Modifier.fillMaxWidth().height(TimeWheelItemHeight), contentAlignment = Alignment.Center) {
                EaseText(
                    String.format(Locale.CHINA, "%02d", cycle.value(index)),
                    fontSize = (30f - distance * 10f).coerceIn(18f, 30f).sp,
                    fontWeight = if (isCenter) FontWeight.Medium else FontWeight.Normal,
                    color = if (isCenter) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = (0.7f - distance * 0.15f).coerceIn(0.25f, 0.7f)
                    )
                )
            }
        }
    }
}
