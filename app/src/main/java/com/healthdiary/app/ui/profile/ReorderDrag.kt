package com.healthdiary.app.ui.profile

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

/**
 * 长按拖拽排序的状态与手势。
 *
 * 抽屉里的快捷入口和「所有工具」的编辑弹层共用这一份——「位移 → 跨越了几格 → 重排」
 * 这套换算只该写一次，否则两边迟早会长歪。前提是**每行等高**（各调用方自己定义行高，
 * 换了必须同步传进来）。
 *
 * ⚠️ [handle] 收到的 `indexOf` / `size` / `onMove` 必须能读到**最新的顺序**：
 * `pointerInput(key)` 在 key 不变时**不会重启协程**，闭包里捕获某次组合时的那份
 * `List` 快照就会一直用旧顺序算，越拖越乱。捕获一个稳定的 `SnapshotStateList` 实例、
 * 或外面套一层 `rememberUpdatedState` 都可以，但别直接捕获参数里的列表。
 */
@Stable
internal class ReorderDrag(private val rowHeightPx: Float) {

    /** 正在被拖的那一行的 id；没有在拖时为 null */
    var draggingId by mutableStateOf<String?>(null)
        private set

    /**
     * 手指相对**起始那一格**已经走过的位移。
     *
     * 只在行内 `graphicsLayer` 里读——那是 deferred read，每帧只失效这一层，
     * 不会让整个列表跟着重组。
     */
    var delta by mutableFloatStateOf(0f)
        private set

    private var moveActive: ((Float) -> Unit)? = null

    fun moveBy(distance: Float) { moveActive?.invoke(distance) }

    private fun finish() {
        moveActive = null
        draggingId = null
        delta = 0f
    }

    fun isDragging(id: String): Boolean = draggingId == id

    /**
     * 挂在拖拽手柄上的修饰符。长按才开始拖（普通滑动留给列表滚动）。
     *
     * @param indexOf 该条目在最新顺序里的下标；< 0 表示已经不在列表里了
     * @param size    最新顺序里的条目总数
     * @param onMove  把 from 挪到 to，调用方负责更新状态/落库
     */
    fun handle(
        id: String,
        indexOf: () -> Int,
        size: () -> Int,
        onMove: (from: Int, to: Int) -> Unit
    ): Modifier = Modifier.pointerInput(this, id) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                draggingId = id
                delta = 0f
                moveActive = move@{ distance ->
                    val from = indexOf()
                    if (from < 0) return@move
                    delta += distance
                    val last = (size() - 1).coerceAtLeast(0)
                    val to = (from + (delta / rowHeightPx).roundToInt()).coerceIn(0, last)
                    if (to != from) {
                        onMove(from, to)
                        delta -= (to - from) * rowHeightPx
                    }
                    if (to == 0) delta = delta.coerceAtLeast(-rowHeightPx)
                    if (to == last) delta = delta.coerceAtMost(rowHeightPx)
                }
            },
            onDrag = { change, amount ->
                if (draggingId == id) {
                    change.consume()
                    moveBy(amount.y)
                }
            },
            onDragEnd = { if (draggingId == id) finish() },
            onDragCancel = { if (draggingId == id) finish() }
        )
    }
}

/** [from] 挪到 [to] 之后的新列表（原列表不动） */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().also { it.add(to, it.removeAt(from)) }

@Composable
internal fun rememberReorderDrag(rowHeight: Dp): ReorderDrag {
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    return remember(rowHeightPx) { ReorderDrag(rowHeightPx) }
}
