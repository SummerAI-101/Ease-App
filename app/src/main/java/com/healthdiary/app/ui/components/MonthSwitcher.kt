package com.healthdiary.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.EaseIcon as Icon
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.launch

private val CalendarWeekdayShort = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 全站统一的极简月份头部：
 * - 彻底移除右侧 `<` / `>` 翻月箭头（改由下方网格左右滑动切月）；
 * - 左侧仅保留「2026年12月」粗体大字号标题 + 轻量微透明胶囊底色（无生硬下拉小箭头），点击弹出年月选择器；
 * - 仅在当前展示的不是本月时，右侧淡入显示极简「今天」文字按钮一键回跳本月。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthSwitcher(
    month: String,
    onMonthChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    latestMonth: String? = null,
    onJumpToday: (() -> Unit)? = null
) {
    var picker by remember { mutableStateOf(false) }
    val first = DateUtils.startOfMonth(month)
    val currentMonth = DateUtils.startOfMonth(DateUtils.today())
    val isCurrentMonth = first == currentMonth
    val colors = MaterialTheme.colorScheme

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = MonthBarHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.045f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { picker = true }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                DateUtils.monthLabel(first),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                color = colors.onSurface
            )
        }
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(
            visible = !isCurrentMonth,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Text(
                "今天",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onMonthChange(currentMonth)
                        onJumpToday?.invoke()
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
    if (picker) {
        MonthPickerSheet(first, onMonthChange, { picker = false }, latestMonth)
    }
}

/**
 * 全站统一的可滑动月历外壳（头部 + 星期表头 + 左右滑动切月手势 + 平滑翻页动画）：
 * - 左滑 → 下一月，右滑 → 上一月（带跟手弹性阻尼与方向滑动过渡）；
 * - 供 `MonthCalendar`、体重月历、睡眠月历、学习月历等全局复用。
 */
@Composable
fun MonthCalendarFrame(
    monthAnchor: String,
    onMonthChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    latestMonth: String? = null,
    onJumpToday: (() -> Unit)? = null,
    showHeader: Boolean = true,
    weekdayLabels: List<String> = CalendarWeekdayShort,
    content: @Composable (activeMonth: String) -> Unit
) {
    val first = DateUtils.startOfMonth(monthAnchor)
    val latestOnChange by rememberUpdatedState(onMonthChange)
    val latestMax by rememberUpdatedState(latestMonth)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 46.dp.toPx() }
    val dragOffsetX = remember { Animatable(0f) }
    var slideDirection by remember { mutableIntStateOf(1) }

    fun shiftMonth(forward: Boolean) {
        val next = if (forward) {
            DateUtils.startOfMonth(DateUtils.addDays(first, DateUtils.daysInMonth(first)))
        } else {
            DateUtils.startOfMonth(DateUtils.addDays(first, -1))
        }
        val limit = latestMax?.let(DateUtils::startOfMonth)
        if (forward && limit != null && next > limit) return
        slideDirection = if (forward) 1 else -1
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        latestOnChange(next)
    }

    Column(modifier.fillMaxWidth()) {
        if (showHeader) {
            MonthSwitcher(
                month = first,
                onMonthChange = { target ->
                    slideDirection = if (target >= first) 1 else -1
                    onMonthChange(target)
                },
                latestMonth = latestMonth,
                onJumpToday = onJumpToday
            )
            Spacer(Modifier.height(10.dp))
        }

        // 星期表头
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            weekdayLabels.forEach { w ->
                Text(
                    w,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // 可左右平滑滑动切月的网格容器
        Box(
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .pointerInput(first, latestMonth) {
                    var totalDrag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDrag += dragAmount
                            val limit = latestMax?.let(DateUtils::startOfMonth)
                            val blockedForward = totalDrag < 0f && limit != null && first >= limit
                            val damped = if (blockedForward) totalDrag * 0.16f else (totalDrag * 0.42f).coerceIn(-110f, 110f)
                            scope.launch { dragOffsetX.snapTo(damped) }
                        },
                        onDragCancel = {
                            totalDrag = 0f
                            scope.launch { dragOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) }
                        },
                        onDragEnd = {
                            val triggeredLeft = totalDrag <= -swipeThresholdPx
                            val triggeredRight = totalDrag >= swipeThresholdPx
                            totalDrag = 0f
                            scope.launch { dragOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 520f)) }
                            when {
                                triggeredLeft -> shiftMonth(forward = true)
                                triggeredRight -> shiftMonth(forward = false)
                            }
                        }
                    )
                }
        ) {
            AnimatedContent(
                targetState = first,
                transitionSpec = {
                    val dir = if (targetState >= initialState) 1 else -1
                    (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w -> dir * (w / 4) } + fadeIn(tween(200)))
                        .togetherWith(slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { w -> -dir * (w / 4) } + fadeOut(tween(150)))
                },
                label = "calendarMonthSlide"
            ) { activeMonth ->
                Box(Modifier.fillMaxWidth().graphicsLayer { translationX = dragOffsetX.value }) {
                    content(activeMonth)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthPickerSheet(
    month: String,
    onMonthChange: (String) -> Unit,
    onDismiss: () -> Unit,
    latestMonth: String? = null
) {
    val first = DateUtils.startOfMonth(month)
    var year by remember(first) { mutableIntStateOf(first.substring(0, 4).toInt()) }
    AppBottomSheet(onDismiss = onDismiss) {
        SheetHeader("选择月份", onDismiss)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (year > 1900) year-- }) { Icon(EaseIcons.KeyboardArrowLeft, "上一年") }
                Text(
                    year.toString() + "年",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                IconButton(
                    enabled = year < (latestMonth?.take(4)?.toIntOrNull() ?: 2100),
                    onClick = { if (year < 2100) year++ }
                ) { Icon(EaseIcons.KeyboardArrowRight, "下一年") }
            }
            repeat(4) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { col ->
                        val number = row * 3 + col + 1
                        val value = year.toString() + "-" + number.toString().padStart(2, '0') + "-01"
                        val active = value == first
                        TextButton(
                            enabled = latestMonth == null || value <= latestMonth,
                            onClick = { onMonthChange(value); onDismiss() },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                        ) {
                            Text(
                                number.toString() + "月",
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            EaseSecondaryButton("回到本月", { onMonthChange(DateUtils.startOfMonth(DateUtils.today())); onDismiss() }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }
    }
}
