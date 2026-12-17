package com.healthdiary.app.ui.badges

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/** 徽章一格的大小。规格 22–26dp，取中值 */
internal val WornBadgeSize = 24.dp

/** 相邻两枚之间的间距。规格 4–6dp */
private val WornBadgeGap = 5.dp

/**
 * 佩戴徽章条的拖动态。
 *
 * ⚠️ [suppressClick] 是为了挡住「拖完抬手那一下又被当成轻点」。
 * 事件顺序是 `onDragEnd`（把 id 清空）→ 手指抬起 → 子级的 `clickable` 触发，
 * 所以**不能**用 `id == null` 当判据——那时候它已经空了。
 */
@Stable
internal class WornBadgeDrag {
    var id by mutableStateOf<String?>(null)
        private set

    /** 拖动中：手指在根坐标系里的位置 */
    var pointer by mutableStateOf(Offset.Zero)

    /** 按下时手指相对那一格中心的偏移，让格子不会「跳」到手指正下方 */
    var grab by mutableStateOf(Offset.Zero)

    /** 刚拖过，接下来那一次轻点要吞掉 */
    var suppressClick by mutableStateOf(false)
        internal set

    /** 每格最近一次上报的**布局**矩形（不含拖动位移） */
    val bounds = mutableMapOf<String, Rect>()

    fun isDragging(badgeId: String) = id == badgeId

    internal fun begin(badgeId: String, p: Offset, grabOffset: Offset) {
        id = badgeId
        pointer = p
        grab = grabOffset
        suppressClick = true
    }

    internal fun end() {
        id = null
    }
}

@Composable
internal fun rememberWornBadgeDrag(): WornBadgeDrag = remember { WornBadgeDrag() }

/**
 * 整条徽章的长按拖动排序。
 *
 * ## 为什么不用仓库里那套 `ReorderDrag`
 *
 * `ui/profile/ReorderDrag` 按**等高单列**算位移（「拖过了几个行高」换算下标）。
 * 这里是**多行网格**：横向、纵向都会换位，也可能跨行，那套换算不成立。
 *
 * 所以这里按**几何命中**判：每一格把自己的布局矩形报上来（[WornBadgeDrag.bounds]），
 * 拖动时看手指落在谁的矩形里，就与它换位。行数、每行几个都不用预先知道，
 * 折行之后坐标自己会变。
 *
 * ⚠️ 上报的必须是**布局**坐标而不是绘制坐标：被拖的那一格画在别处，
 * 如果拿它绘制后的位置去判命中，手指会永远停在它自己身上、再也换不动。
 * 所以每格的结构是「外层只记坐标（不位移）+ 内层只负责画（位移）」。
 */
@Composable
internal fun Modifier.wornBadgeReorder(
    drag: WornBadgeDrag,
    ids: () -> List<String>,
    onDraft: (List<String>) -> Unit,
    onCommit: () -> Unit
): Modifier {
    val haptic = LocalHapticFeedback.current
    // ⚠️ 坐标基准：`onGloballyPositioned` 报的是**根坐标**，而手势回调给的手指点是
    // **这个节点的局部坐标**。两者不换算就直接比，命中判定会永远失败——
    // 表现是「长按拖不动」，而且没有任何报错。所以要记下本条的根原点做偏移。
    var origin by remember { mutableStateOf(Offset.Zero) }

    // 松手后落库一次（不「每跨一格写一次」），并把点击抑制延迟一小会儿再放开
    LaunchedEffect(drag.id) {
        if (drag.id == null && drag.suppressClick) {
            // 抓住同一次拖动的尾巴：抬手事件就在这几毫秒内到达
            delay(220)
            drag.suppressClick = false
        }
    }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(drag.id) {
        if (drag.id != null) dragging = true
        else if (dragging) { dragging = false; onCommit() }
    }

    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(drag) {
        // 只认**当前仍在佩戴列表里**的格子：被摘下之后它的矩形还留在 map 里，
        // 不筛的话会拖到一个已经不存在的位置上
        fun hit(local: Offset): String? {
            val root = local + origin
            val current = ids()
            return drag.bounds.entries
                .firstOrNull { it.key in current && it.value.contains(root) }?.key
        }

        detectDragGesturesAfterLongPress(
            onDragStart = { p ->
                val target = hit(p) ?: return@detectDragGesturesAfterLongPress
                val rect = drag.bounds[target] ?: return@detectDragGesturesAfterLongPress
                drag.begin(target, p, p - rect.center)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onDrag = { change, delta ->
                val from = drag.id ?: return@detectDragGesturesAfterLongPress
                change.consume()
                drag.pointer += delta
                val to = hit(drag.pointer)
                if (to != null && to != from) {
                    val next = moveBadge(ids(), from, to)
                    if (next != ids()) onDraft(next)
                }
            },
            onDragEnd = { drag.end() },
            onDragCancel = { drag.end() }
        )
    }
}

/**
 * 一枚可拖动的徽章。
 *
 * 外层 `Box` **只记坐标**（`onGloballyPositioned` + `positionInRoot`），不施加任何位移；
 * 内层 `Box` 才在拖动时跟着手指走。分开之后，命中判定用的始终是**原始格子位置**。
 */
@Composable
internal fun WornBadgeCell(
    drag: WornBadgeDrag,
    id: String,
    badge: Badge,
    size: Dp = WornBadgeSize
) {
    Box(
        Modifier
            .zIndex(if (drag.isDragging(id)) 2f else 0f)
            .onGloballyPositioned { c ->
                val p = c.positionInRoot()
                drag.bounds[id] = Rect(p, Size(c.size.width.toFloat(), c.size.height.toFloat()))
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            // ⚠️ 只在 graphicsLayer 里读 `drag.pointer`：这是 deferred read，
            // 每帧只失效这一层，不会让整条徽章跟着重组
            Modifier.graphicsLayer {
                if (!drag.isDragging(id)) return@graphicsLayer
                val rect = drag.bounds[id] ?: return@graphicsLayer
                translationX = drag.pointer.x - drag.grab.x - rect.center.x
                translationY = drag.pointer.y - drag.grab.y - rect.center.y
                scaleX = 1.18f
                scaleY = 1.18f
            }
        ) {
            BadgeArt(badge, BadgeTier.WORN, size)
        }
    }
}

/**
 * 「已佩戴」那一段：标题 + 自动换行的徽章条。
 *
 * 用 `FlowRow` 而不是 `Row`：徽章数量不设上限，一行放不下必须折行。
 * `Row` 会把超出屏幕的那些**悄悄挤没**（不报错、不省略号，就是看不见了）。
 *
 * 空的时候给一句话而不是留白——用户在这里最需要知道的是「怎么戴」。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WornBadgeSection(
    badges: List<Badge>,
    collectedCount: Int,
    totalCount: Int,
    drag: WornBadgeDrag,
    /** 拖动中：把新顺序交给调用方（它持有草稿） */
    onDraft: (List<String>) -> Unit,
    /** 松手：落库 */
    onCommit: () -> Unit,
    onClickBadge: (Badge) -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "已佩戴 " + badges.size + " 枚",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "已收藏 $collectedCount / $totalCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (badges.size > 1) {
                Text(
                    "长按拖动排序",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        if (badges.isEmpty()) {
            Text(
                "点已获得的徽章名称即可佩戴",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        } else {
            FlowRow(
                Modifier.fillMaxWidth().wornBadgeReorder(
                    drag = drag,
                    ids = { badges.map { it.id } },
                    onDraft = onDraft,
                    onCommit = onCommit
                ),
                horizontalArrangement = Arrangement.spacedBy(WornBadgeGap),
                verticalArrangement = Arrangement.spacedBy(WornBadgeGap)
            ) {
                badges.forEach { b ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = .07f))
                            .padding(3.dp)
                            // 拖完抬手那一下不能又被当成轻点：`suppressClick` 挡它
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { if (!drag.suppressClick) onClickBadge(b) }
                    ) {
                        WornBadgeCell(drag = drag, id = b.id, badge = b)
                    }
                }
            }
        }
    }
}

/** [from] 挪到 [to] 之后的新列表（原列表不动）。找不到任一 id 时原样返回 */
internal fun moveBadge(ids: List<String>, from: String, to: String): List<String> {
    val i = ids.indexOf(from)
    val j = ids.indexOf(to)
    if (i < 0 || j < 0 || i == j) return ids
    return ids.toMutableList().also { it.add(j, it.removeAt(i)) }
}
