package com.healthdiary.app.ui.components

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 左滑露出「删除」按钮的那一下，松手后该停在哪儿。
 *
 * **抽成纯函数是为了能测**：阈值、方向、边界这几件事在这台机器上只能靠手感验证，
 * 而它们恰恰是「滑了没留住」「轻轻一碰就开了」这类毛病的根源，肉眼盯着看不出所以然。
 *
 * 规则（和微信/邮件那套一致）：
 * 1. 甩得够快就按**方向**走，不看位置——手指甩出去的时候用户的意思很明确，
 *    这时候还按「过没过一半」判断会显得很黏；
 * 2. 没甩起来就按**位置**：过半即开，不过半即回。
 *
 * @param offset   松手瞬间的横向偏移（负数 = 已经向左滑了）
 * @param revealPx 露出宽度（正数）
 * @param velocity 松手时的横向速度（px/s，负数 = 向左）
 */
internal fun swipeSettleTarget(
    offset: Float,
    revealPx: Float,
    velocity: Float,
    flingThreshold: Float = 900f
): Float {
    if (revealPx <= 0f) return 0f
    // 向左甩 → 打开；向右甩 → 收回。两条都在位置判断**之前**，见上面第 1 条
    if (velocity <= -flingThreshold) return -revealPx
    if (velocity >= flingThreshold) return 0f
    return if (offset <= -revealPx / 2f) -revealPx else 0f
}

/** 露出的删除条宽度。够放下「图标 + 删除」两个字，又不占掉太多气泡 */
private val RevealWidth = 76.dp

private val DeleteRed = Color(0xFFE53935)

/** One shared state per record list keeps only one delete action open at a time. */
@Stable
class RecordSwipeState {
    var revealedKey: String? by mutableStateOf(null)
}

@Composable
fun RecordSwipeRow(key: String, state: RecordSwipeState, onDelete: () -> Unit, content: @Composable () -> Unit) {
    SwipeRevealRow(
        revealed = state.revealedKey == key,
        onReveal = { state.revealedKey = key },
        onClose = { if (state.revealedKey == key) state.revealedKey = null },
        onDelete = { state.revealedKey = null; onDelete() },
        modifier = Modifier.clipToBounds(),
        content = content
    )
}

/**
 * 一行可以左滑露出删除按钮的内容。
 *
 * ## 为什么不是 [androidx.compose.material3.SwipeToDismissBox]
 *
 * 需求要的是「左滑**露出按钮**，再点按钮删除」——要有第二步。
 * `SwipeToDismissBox` 只有「滑到底 = 滑掉了」一种结局，滑到一半松手会弹回去，
 * 中间没有「停住、等你点」这个状态，做不出这个交互。
 *
 * ## 为什么不是自己写 pointerInput
 *
 * `Modifier.draggable` 自带横向 touch slop，而且只在自己那条轴上参与手势；
 * 手搓 `detectHorizontalDragGestures` 拿不到松手速度（要自己接 VelocityTracker），
 * 而速度正是上面 [swipeSettleTarget] 两条规则里的一条。
 *
 * ⚠️ 这条和「整页左右滑动切月」那种**父级**横向手势不是一回事，两者不冲突：
 * 气泡列表的父级只有纵向滚动（LazyColumn），纵轴手势与这里的横轴各走各的。
 * （`ExpensesScreen` 里那个被删掉的 `ManualSwipeRow` 是反例：它的父级 LazyColumn
 * 上挂着切月的横向 `detectHorizontalDragGestures`，同轴抢手势，会「想切月结果删了一笔」。）
 *
 * @param revealed 这一行现在是不是开着。**由外部持有**，因为一次只允许开一行——
 *                 「滑开这条，上一条自己收回」这个行为必须有单一来源，
 *                 放在行内部就会变成每行各记各的，同时开着好几行。
 */
@Composable
fun SwipeRevealRow(
    revealed: Boolean,
    onReveal: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val revealPx = with(LocalDensity.current) { RevealWidth.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun settle(target: Float) {
        scope.launch { offset.animateTo(target, tween(180)) }
    }

    // 别的行被滑开时这一行自己收回去。这里只处理「关」：「开」由本行手势直接 settle，
    // 走这条 LaunchedEffect 反而会漏掉动画（revealed 本来就是 true，key 没变，effect 不重跑）
    LaunchedEffect(revealed) {
        if (!revealed && offset.value != 0f) offset.animateTo(0f, tween(180))
    }

    Box(modifier.fillMaxWidth()) {
        // 内容跟着手指横向走
        Box(
            Modifier
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            offset.snapTo((offset.value + delta).coerceIn(-revealPx, 0f))
                        }
                    },
                    onDragStopped = { velocity ->
                        val target = swipeSettleTarget(offset.value, revealPx, velocity)
                        settle(target)
                        if (target < 0f) onReveal() else onClose()
                    }
                )
                // 只挪「已经量好」的位置，不参与测量：用 offset{} 而不是 padding/graphicsLayer。
                // offset{} 移动的是**布局位置**，所以命中区域跟着一起挪 —— 这正是要的：
                // 滑开之后那 76dp 得真空出来，否则底下的删除条点不着（见下面 DeleteStrip 的注释）。
                // graphicsLayer.translationX 做不到这点，它只挪画面不挪命中区
                .offset { IntOffset(offset.value.roundToInt(), 0) }
        ) {
            content()
        }

        // ⚠️ 删除条**必须是最后一个子项**。这条是**实测出来的**，不是推测：
        //
        // Box 的子项按「后画的在上层、也先拿到触摸」排序。放第一个时，
        // 上面那个包着气泡的 Box 排在它前面收到触摸 —— 而它的命中区域仍是**整行宽**
        // （offset{} 只挪了更里面那层内容，`draggable` 挂的外层容器还是满宽），
        // 于是点在红色删除条上的那一下被它吃掉，删除条永远收不到。
        //
        // 真机 A/B 对照（同一台机器、同一条气泡、同一次点击坐标，只换这一个顺序）：
        // 放前面 → 左滑能滑开、点删除**毫无反应**（消息还在，而且滑开状态也没收起）；
        // 放最后 → 同一下点击就把消息删掉了。用户报的「删除不了」就是前者。
        //
        // 铺满整行（matchParentSize）是为了高度对齐气泡；它横向上只在右边缘占
        // RevealWidth 宽，左边那一大片在关闭状态下根本不 compose（见 DeleteStrip）
        DeleteStrip(offset, revealPx, onDelete, Modifier.matchParentSize())
    }
}

/**
 * 露出来的那个红色删除条。
 *
 * 单独拆成一个 composable，是为了把 `offset` 的**逐帧读取**关在这一个小盒子里：
 * 读在谁身上，谁就跟着手指每帧重组。写在 [SwipeRevealRow] 主体里的话，
 * 被滑的那条气泡、底下的记录卡（列表、输入框）全都会跟着一起重组。
 *
 * 偏移为 0 时**整个不出现**：AI 的气泡靠左，只占 86% 宽，右边缘那块本来就空着——
 * 不藏起来的话，一条没被滑开的 AI 消息右边缘会一直挂着一个能点的删除按钮。
 */
@Composable
private fun DeleteStrip(
    offset: Animatable<Float, AnimationVector1D>,
    revealPx: Float,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = (-offset.value / revealPx).coerceIn(0f, 1f)
    if (fraction <= 0f) return
    Row(
        modifier.alpha(fraction),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(RevealWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(DeleteRed.copy(alpha = 0.08f))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                EaseIcons.DeleteOutline,
                contentDescription = "删除这条",
                tint = DeleteRed.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
