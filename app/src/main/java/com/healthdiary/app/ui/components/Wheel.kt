package com.healthdiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.Locale

/**
 * 内嵌滚轮时间选择器：时、分两列，滚动停下即回写（实时生效），没有「确定」按钮。
 *
 * 滚轮用 `LazyColumn` + `rememberSnapFlingBehavior`（内部就是 `SnapLayoutInfoProvider`），
 * 不引第三方库：本仓库一路是零额外依赖，自己写的可控性也更好。
 *
 * 原本是 `SleepScreen` 的私有实现，便便模块也要用同一套手感，所以提到这里共用。
 */
@Composable
fun WheelTimePicker(
    time: String,
    accent: Color,
    onTimeChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 要不要自带那个「收起」按钮。
     *
     * 默认 true —— 内联展开时（[SleepScreen]、便便模块）用户需要一个明确的收尾动作。
     * 放进 AlertDialog 时要传 false：那种场景的收尾是弹窗自己的「取消 / 确定」，
     * 两个按钮叠在一起会让人不知道该点哪个。
     */
    showDone: Boolean = true
) {
    val (h, m) = parseHhmm(time)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            // 浮层里用**实色块**（和数量卡片同一支）；页面上内联展开时才用 accent 6%
            .background(LocalOverlayStyle.current?.tile ?: accent.copy(alpha = 0.06f))
            .padding(vertical = 4.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "滚动选择 · 停下即生效",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            if (showDone) TextButton(onClick = onDone) { Text("收起") }
        }
        // ⚠️ 颜色必须在**外面**取 —— drawBehind 的 lambda 不是 @Composable，
        // 在里面调 MaterialTheme 编译不过
        val lineCol = MaterialTheme.colorScheme.outlineVariant
        Box(
            Modifier
                .fillMaxWidth()
                .height(TimeWheelHeight)
                // 选中行上下两条**极细横线**。用细线不用色块：
                // 色块会把整行压成一块背景，反而盖住「数字本身在变」这件事；
                // 细线只框范围，重心留在字上
                .drawBehind {
                    val h = TimeWheelItemHeight.toPx()
                    val top = size.height / 2f - h / 2f
                    drawLine(lineCol, Offset(0f, top), Offset(size.width, top), 1.dp.toPx())
                    drawLine(lineCol, Offset(0f, top + h), Offset(size.width, top + h), 1.dp.toPx())
                },
            contentAlignment = Alignment.Center
        ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimeWheelColumn(
                count = 24,
                selected = h,
                accent = accent,
                onSelect = { onTimeChange(String.format(Locale.CHINA, "%02d:%02d", it, m)) },
                modifier = Modifier.weight(1f)
            )
            // 两个小圆点代替冒号。
            // ⚠️ 这里**不放竖分隔线** —— 它和圆点都落在正中，会打架；
            // 圆点本身就是分隔，再加一条竖线是重复
            Column(
                Modifier.padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                repeat(2) {
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
            TimeWheelColumn(
                count = 60,
                selected = m,
                accent = accent,
                onSelect = { onTimeChange(String.format(Locale.CHINA, "%02d:%02d", h, it)) },
                modifier = Modifier.weight(1f)
            )
        }
        }
    }
}

/**
 * 单列滚轮。
 *
 * 中间那格 = 视口正中，判定方式是「首个可见项的下标 + 它被滚过去的偏移量超过半格就 +1」，
 * 比只看 `firstVisibleItemIndex` 稳（吸附过程中会有半格偏移）。
 *
 * **选中行的辨识度靠两件事同时成立**：正中间一条浅色背景带 + 该行加粗放大并染成强调色。
 * 只靠灰度深浅是不够的（浅色主题下对比度太低，一眼看不出选中哪一行）。
 */
@Composable
fun WheelColumn(
    range: IntRange,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 要不要自带那条高亮带。
     *
     * **放进 [WheelTimePicker] 时要传 false** —— 那里由父级在整行上画一条，
     * 把冒号一起包进去。两处都画的话，中间会被断开成两个色块。
     */
    showBand: Boolean = true
) {
    val values = remember(range) { range.toList() }
    // ⚠️ **56dp 不是随便定的**：Material 的触摸目标下限是 48dp，而中心那格要放到
    // 34sp 才够突出 —— 38dp 的行高既塞不下大字号，也让上下行之间只剩几像素的缝隙，
    // 手指一偏就落在死区里。行高和字号是同一个决定，不能分开调。
    val itemHeight = 56.dp
    val visibleCount = 5
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = (selected - range.first).coerceIn(0, values.lastIndex)
    )
    val fling = rememberSnapFlingBehavior(state)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }

    val center by remember {
        derivedStateOf {
            val idx = state.firstVisibleItemIndex
            if (state.firstVisibleItemScrollOffset > itemPx / 2f) idx + 1 else idx
        }
    }

    // 「离中心多远」的**小数**版本（含滚动偏移）。只用整数下标的话，
    // 渐隐是一格一跳的；带上偏移量才是连续虚化 —— 滚轮的「景深」就来自这里
    val centerF by remember {
        derivedStateOf {
            state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / itemPx
        }
    }

    // 滚轮驱动数值，不是数值驱动滚轮：停下才回写，避免和吸附动画打架
    LaunchedEffect(center) {
        val v = values.getOrNull(center) ?: return@LaunchedEffect
        if (v != selected) onSelect(v)
    }

    // ⚠️ **高度必须写死在这个 Box 上。**
    //
    // 原来只传 `modifier`（调用方给的是 `Modifier.width(76.dp)`），高度靠子项撑开。
    // 放进 AlertDialog 的 text 槽之后尺寸链被父级重新约束 ——
    // 结果是**下面几行画得出来、触摸却落在外层容器之外**，
    // 表现正是「只有中间两格能滑，按住上面的 06/07 没反应」。
    //
    // 写死之后，可视范围和触摸范围**由同一个数决定**，不会再被父级拆开。
    Box(
        modifier.height(itemHeight * visibleCount),
        contentAlignment = Alignment.Center
    ) {
        // 选中格的高亮带画在内容**下面**，免得盖住数字
        if (showBand) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.12f))
            )
        }
        LazyColumn(
            state = state,
            flingBehavior = fling,
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * visibleCount),
            contentPadding = PaddingValues(vertical = itemHeight * (visibleCount / 2)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(values.size) { i ->
                val isCenter = i == center
                val d = kotlin.math.abs(i - centerF)
                Box(Modifier.height(itemHeight), contentAlignment = Alignment.Center) {
                    Text(
                        String.format(Locale.CHINA, "%02d", values[i]),
                        // 字号也按距离连续插值，不再靠 titleLarge/bodyLarge 两档切换 ——
                        // 两态切换在滚动中会「啪」地跳一下，插值才是滚轮该有的手感
                        fontSize = (34f - d * 6f).coerceIn(20f, 34f).sp,
                        fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isCenter) accent
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            // 越远越淡。不加这两样，上下几行只是「灰一点」，
                            // 滚动时没有前后景层次，读起来像一个平面列表而不是滚轮
                            alpha = 0.55f * (1f - kotlin.math.abs(i - centerF) * 0.34f)
                                .coerceIn(0.18f, 1f)
                        ),
                        modifier = Modifier.graphicsLayer {
                            // 顺带轻微缩小，加强「转过去」的感觉
                            val sc = (1f - kotlin.math.abs(i - centerF) * 0.07f)
                                .coerceIn(0.78f, 1f)
                            scaleX = sc
                            scaleY = sc
                        }
                    )
                }
            }
        }
    }
}

/** 解析 "HH:mm"；解析不出来时回落到 23:30（同睡眠页的旧行为） */
fun parseHhmm(time: String): Pair<Int, Int> {
    val parts = time.split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return 23 to 30
    val m = parts.getOrNull(1)?.toIntOrNull() ?: return h to 0
    return h to m
}

/**
 * 整数滚轮：给「克重」这类需要精确到 1 的数值用。
 *
 * ## 和 [WheelColumn] 的区别只有一处，但那一处是必须的
 *
 * [WheelColumn] 是**单向**的：滚轮驱动数值，外部改不了它。时间选择器够用
 * （从来没人从别处改时间），但克重不行——上面那排预设按钮（50/100/150/250）
 * 点一下就得让滚轮**跟着跳过去**。所以这里多了一条「外部值变了就滚过去」的回路。
 *
 * ## 两条回路不会打架
 *
 * - 手指滚 → `center` 变 → 回写 `onValueChange` → 外部 `value` 变成同一个数
 *   → 跳转回路发现 `center` 已经在位，什么都不做（收敛）
 * - 点预设 → 外部 `value` 变 → 跳转回路 `scrollToItem` 过去 → `center` 跟上
 *   → 回写回路发现和 `value` 一致，什么都不做（收敛）
 *
 * 跳转用 `scrollToItem`（瞬间到位）而不是 `animateScrollToItem`：跨几百项的
 * 动画要滚一两秒，中间每一帧都会经过别的数值——万一哪一帧停在了整数上，
 * 回写回路就把那个中间值当成用户选的存下去了。
 *
 * ⚠️ 只在**用户没在滚**的时候跳（`isScrollInProgress` 判断）：
 * 否则用户正甩着滚轮，一次外部回调就能把它硬拽回去。
 */
@Composable
fun WheelNumberPicker(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    accent: Color,
    modifier: Modifier = Modifier,
    /**
     * 可见行数（奇数）。**默认 3 = 上下各一行陪衬**。
     *
     * 试过 5 行：多出来的两行只在传达"上面/下面还有东西"，
     * 而这件事上下各一行就已经说清楚了——代价却是整块高 60%、
     * 把弹窗顶得几乎占满一屏。三行是"看得出能滑"和"不占地方"的平衡点。
     */
    visibleCount: Int = 3,
    /**
     * 单行高度。
     *
     * ⚠️ 34dp 是与中心那行字号配套的**下限**：中心是 `displaySmall`
     * （26sp / 行高 32sp），再往下压就会把字裁掉。想让滚轮更矮只能减少
     * [visibleCount]；想改中心字号就必须同步改这里，两者是一对。
     *
     * 高度演进史，免得下次又调回去：
     * 3 行 × 38dp = 114dp（老版）→ 5 行 × 38dp = 190dp（近正方形，占掉弹窗一半）
     * → 5 行 × 24dp = 120dp（宽扁了，但行数还是多）→
     * **3 行 × 34dp = 102dp**（现在）。中心数字从 15sp 提到 26sp 的同时
     * 整块还矮了 18dp：少的是陪衬行，多的是那个真正要看的数。
     */
    itemHeight: Dp = 34.dp,
    /** 单位（"g"），只跟在**中心**那个数字后面。陪衬行只显示裸数字，少一点视觉重量 */
    suffix: String = "",
    /**
     * 中心那行可点——点了变成输入框，直接敲数字。
     *
     * 为什么必须留着这条：滚轮的量程是 1~2000，从 100 甩到 873 要甩十几下，
     * 光靠滚轮"精确到 1g"是句空话。它也是**唯一**的精确输入入口
     * （原来那个独立的大字标题已经并进中心行了）。
     */
    editable: Boolean = false,
    hapticTicks: Boolean = false
) {
    val values = remember(range) { range.toList() }
    val indexOf = { v: Int -> (v - range.first).coerceIn(0, values.lastIndex) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = indexOf(value))
    val fling = rememberSnapFlingBehavior(state)
    val itemPx = with(LocalDensity.current) { itemHeight.toPx() }
    val view = LocalView.current

    val center by remember {
        derivedStateOf {
            val idx = state.firstVisibleItemIndex
            if (state.firstVisibleItemScrollOffset > itemPx / 2f) idx + 1 else idx
        }
    }

    // ---- 中心行的「点一下直接输入」----
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    /** 收下输入：非数字/超范围一律夹回合法值，不因为手滑丢掉整次输入 */
    fun commit() {
        if (!editing) return
        editing = false
        val v = text.trim().toIntOrNull() ?: value
        onValueChange(v.coerceIn(range.first, range.last))
    }

    LaunchedEffect(editing) {
        if (editing) {
            // 等一帧再要焦点：输入框刚组合时焦点系统还没就绪，直接 requestFocus 会落空
            delay(60)
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    // ① 滚轮 → 数值
    LaunchedEffect(center) {
        val v = values.getOrNull(center) ?: return@LaunchedEffect
        if (v != value) {
            if (hapticTicks && state.isScrollInProgress) performSelectionTick(view)
            onValueChange(v)
        }
    }
    // ② 数值 → 滚轮（预设按钮点一下就走这条）
    LaunchedEffect(value) {
        // 还在滚就先别硬拽：用户正甩着滚轮时被拽回去很难受；
        // 而且点预设**恰好**发生在惯性没停的那一下时，直接 return 会让滚轮
        // 永远停在旧位置上（数字变了、滚轮没动，两边对不上）。
        // 所以是"等它停"而不是"放弃"——停下来之后再对齐。
        snapshotFlow { state.isScrollInProgress }.first { !it }
        val target = indexOf(value)
        if (state.firstVisibleItemIndex != target || state.firstVisibleItemScrollOffset != 0) {
            state.scrollToItem(target)
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        // 选中行只靠**上下两条极细分隔线**夹出来，不铺色块。
        //
        // 原来是一条 12% 主题蓝的实心高亮带：在浅色主题下它就是一块灰蓝色块，
        // 和这个 App 里该被清掉的那套"拿灰块当强调"是同一个问题；
        // 而且色块和数字贴得很紧，四个方向都没有留白，看着挤。
        // 两条线只占 1dp，中间整行是空的，数字该有多大喘气空间就有多大。
        Column(
            Modifier
                .fillMaxWidth()
                .height(itemHeight),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            WheelRule()
            WheelRule()
        }
        LazyColumn(
            state = state,
            flingBehavior = fling,
            // 正在输入时冻结滚动：中心那一行此刻是个输入框，
            // 手指一动它就跑到别的行上去了（写到一半的数字跟着滚走）
            userScrollEnabled = !editing,
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * visibleCount),
            contentPadding = PaddingValues(vertical = itemHeight * (visibleCount / 2)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(values.size) { i ->
                // 远近感靠**字号 + 深浅同时**变化（只变灰是平铺的，看着像没选中而不是"远"）
                val distance = kotlin.math.abs(i - center)
                val isCenter = distance == 0

                if (isCenter && editing) {
                    Box(Modifier.height(itemHeight), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = text,
                                onValueChange = { raw -> text = raw.filter { it.isDigit() }.take(4) },
                                singleLine = true,
                                textStyle = CenterNumberStyle.copy(textAlign = TextAlign.Center),
                                cursorBrush = SolidColor(accent),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(96.dp)
                                    .focusRequester(focusRequester)
                                    // 失焦就收下：用户点别处（比如直接去点「添加」）时，
                                    // 那个刚敲进去的数字不能就这么丢了
                                    .onFocusChanged { if (!it.isFocused) commit() }
                            )
                            if (suffix.isNotEmpty()) {
                                Spacer(Modifier.width(2.dp))
                                Text(suffix, style = SuffixStyle, color = accent)
                            }
                        }
                    }
                } else {
                    Box(
                        Modifier
                            .height(itemHeight)
                            .then(
                                // 只有中心行可点，且只在允许编辑时。点击不会挡掉拖拽
                                // （clickable 不消费滑动），所以滚轮照样能滚
                                if (isCenter && editable) Modifier.clickable {
                                    text = value.toString()
                                    editing = true
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${values[i]}",
                                style = if (isCenter) CenterNumberStyle
                                else MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCenter) accent
                                // 陪衬行只负责"提示还能滑"，不该有任何视觉重量
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                            if (isCenter && suffix.isNotEmpty()) {
                                Spacer(Modifier.width(2.dp))
                                Text(suffix, style = SuffixStyle, color = accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 中心行那个大数字：`displaySmall`（26sp）加粗、强调色。
 *
 * 它是**整个组件里唯一**显示当前值的地方（之前上面还有一个独立的大字标题 +
 * 铅笔图标，两处显示同一个数，纯属重复，已经并进这一行了）。
 */
private val CenterNumberStyle: TextStyle
    @Composable get() = MaterialTheme.typography.displaySmall.copy(
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center
    )

/** 单位"g"：比中心数字小一大截，免得跟数值抢注意力 */
private val SuffixStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)

/** 滚轮选中行的夹线：1dp、极浅，只负责"框出中间这一行" */
@Composable
private fun WheelRule() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}
