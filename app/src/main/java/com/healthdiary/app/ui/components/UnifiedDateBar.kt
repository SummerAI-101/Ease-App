package com.healthdiary.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.DateUtils
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

internal val MonthBarHeight = 38.dp
private const val DayCount = 7
private const val DatePickerShortcutDays = 7

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun UnifiedDateBar(
    date: String,
    onDateChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onTodayClick: (() -> Unit)? = null,
    hasRecord: (String) -> Boolean = { false },
    dayProgress: ((String) -> Float?)? = null
) {
    var picker by remember { mutableStateOf(false) }
    var browseDate by rememberSaveable { mutableStateOf(date) }
    var stripSelection by rememberSaveable { mutableStateOf(date) }
    var browseShift by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragRemainder by remember { mutableFloatStateOf(0f) }
    val selectDate by rememberUpdatedState(onDateChange)
    val today = DateUtils.today()
    val shown = remember(browseDate, browseShift) { DateUtils.addDays(browseDate, browseShift) }
    val colors = MaterialTheme.colorScheme
    val motion = rememberMotionEnabled()
    LaunchedEffect(date) {
        if (stripSelection != date) {
            browseDate = date
            stripSelection = date
        }
    }
    val offset = remember(today, shown) {
        java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(today), LocalDate.parse(shown))
    }
    val locale = LocalConfiguration.current.locales[0]
    val layoutDirection = LocalLayoutDirection.current
    val todayText = stringResource(R.string.date_today)
    val showsProgress = dayProgress != null
    val cellHeight = maxOf(if (showsProgress) 60.dp else 54.dp, with(LocalDensity.current) { 40.sp.toDp() })
    val returnToday = stringResource(R.string.date_return_today)
    val pickMonth = stringResource(R.string.a11y_pick_month)
    val previous = stringResource(R.string.a11y_prev_day)
    val next = stringResource(R.string.a11y_next_day)
    val chooseDay: (String) -> Unit = { day ->
        stripSelection = day
        if (day != date) selectDate(day)
    }
    val goToday: () -> Unit = {
        browseDate = today
        stripSelection = today
        onTodayClick?.invoke() ?: selectDate(today)
    }

    BoxWithConstraints(
        modifier.fillMaxWidth().clipToBounds()
            .pointerInput(date, layoutDirection) {
                val velocity = VelocityTracker()
                var distance = 0f
                val axis = if (layoutDirection == LayoutDirection.Ltr) -1f else 1f
                detectHorizontalDragGestures(
                    onDragStart = {
                        distance = 0f
                        browseShift = 0
                        dragging = true
                        dragRemainder = 0f
                        velocity.resetTracking()
                    },
                    onDragCancel = {
                        browseShift = 0
                        dragging = false
                    },
                    onDragEnd = {
                        if (abs(distance) >= 42.dp.toPx() && abs(velocity.calculateVelocity().x) >= 1150.dp.toPx()) {
                            picker = true
                        } else {
                            val days = if (browseShift == 0 && abs(distance) >= 18.dp.toPx()) {
                                if (distance * axis > 0f) 1 else -1
                            } else browseShift
                            if (days != 0) browseDate = DateUtils.addDays(browseDate, days)
                        }
                        browseShift = 0
                        dragging = false
                    },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        velocity.addPosition(change.uptimeMillis, change.position)
                        distance += delta
                        val cellDistance = distance / (size.width.coerceAtLeast(1) / DayCount.toFloat())
                        browseShift = (axis * cellDistance).roundToInt()
                        dragRemainder = cellDistance - axis * browseShift
                    }
                )
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(previous) { browseDate = DateUtils.addDays(browseDate, -1); true },
                    CustomAccessibilityAction(next) { browseDate = DateUtils.addDays(browseDate, 1); true },
                    CustomAccessibilityAction(returnToday) { goToday(); true },
                    CustomAccessibilityAction(pickMonth) { picker = true; true }
                )
            }
            .padding(3.dp)
    ) {
        val spacing = 1.dp
        val cellWidth = (maxWidth - spacing * (DayCount - 1)).coerceAtLeast(0.dp) / DayCount
        val dates = remember(shown) { List(DayCount) { DateUtils.addDays(shown, it - DayCount / 2) } }
        val isTodayAction: (Int) -> Boolean = { index ->
            (offset < 0 && index == 0) || (offset > 0 && index == DayCount - 1)
        }
        val isMonthAction: (Int) -> Boolean = { index ->
            (offset <= -DatePickerShortcutDays && index == DayCount - 1) ||
                (offset >= DatePickerShortcutDays && index == 0)
        }
        val slot = dates.indexOf(date).takeIf { it >= 0 && !isTodayAction(it) && !isMonthAction(it) }
        var lastSlot by remember { mutableIntStateOf(slot ?: DayCount / 2) }
        SideEffect { if (slot != null) lastSlot = slot }
        val glider by animateFloatAsState(
            (slot ?: lastSlot).toFloat(),
            if (motion && !dragging) spring(dampingRatio = .78f, stiffness = 410f) else snap(),
            label = "dateGlider"
        )
        val markerAlpha by animateFloatAsState(
            if (slot == null) 0f else 1f, if (motion && !dragging) tween(130) else snap(),
            label = "dateGliderVisibility"
        )
        val remainder by animateFloatAsState(
            if (dragging && motion) dragRemainder else 0f,
            if (motion && !dragging) spring(dampingRatio = 1f, stiffness = 380f) else snap(),
            label = "dateDragSettle"
        )
        val shape = RoundedCornerShape(13.dp)
        val selection = colors.primary.copy(alpha = if (showsProgress) .12f else .09f)
        Box(
            Modifier.offset {
                val position = if (dragging && slot != null) slot.toFloat() else glider
                IntOffset(((cellWidth + spacing).toPx() * position).roundToInt(), 0)
            }.width(cellWidth).height(cellHeight)
                .graphicsLayer {
                    translationX = (cellWidth + spacing).toPx() * remainder
                    alpha = markerAlpha
                }
                .background(selection, shape)
                .border(.75.dp, colors.primary.copy(alpha = .21f), shape)
        )
        Row(
            Modifier.fillMaxWidth().graphicsLayer {
                translationX = (cellWidth + spacing).toPx() * remainder
            },
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            repeat(DayCount) { index ->
                val cell = Modifier.weight(1f).height(cellHeight).clip(shape)
                when {
                    isTodayAction(index) ->
                        DateAction(cell, EaseIcons.RestartAlt, returnToday, returnToday, goToday)
                    isMonthAction(index) -> {
                        val month = LocalDate.parse(shown)
                        DateAction(cell, EaseIcons.CalendarToday, "${month.year}.${month.monthValue}", pickMonth) { picker = true }
                    }
                    else -> {
                        val day = dates[index]
                        val calendarDay = remember(day) { LocalDate.parse(day) }
                        val selectedDay = day == date
                        val progress = dayProgress?.invoke(day)?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
                        val recorded = hasRecord(day)
                        val ink = if (selectedDay) rememberDateSelectionInk(selection) else null
                        val selectedInk = ink?.color ?: colors.primary
                        val labelInk by animateColorAsState(
                            if (selectedDay) selectedInk else colors.onSurfaceVariant,
                            if (motion && !dragging) tween(150) else snap(), label = "dateLabelInk"
                        )
                        val numberInk by animateColorAsState(
                            if (selectedDay) selectedInk else colors.onSurface,
                            if (motion && !dragging) tween(150) else snap(), label = "dateNumberInk"
                        )
                        val completion = progress?.let { stringResource(R.string.date_completion_percent, (it * 100).roundToInt()) }
                        val label = when {
                            day == today -> todayText
                            calendarDay.dayOfMonth == 1 -> calendarDay.month.getDisplayName(java.time.format.TextStyle.SHORT, locale)
                            locale.language == "zh" -> "周" + "一二三四五六日"[calendarDay.dayOfWeek.value - 1]
                            else -> calendarDay.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
                        }
                        Column(
                            cell.then(ink?.modifier ?: Modifier)
                                .clickable { chooseDay(day) }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = DateUtils.display(day)
                                    selected = selectedDay
                                    if (completion != null) stateDescription = completion
                                    else if (recorded) stateDescription = "有记录"
                                },
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            EaseText(label, fontSize = 10.sp, maxLines = 1,
                                color = labelInk)
                            EaseText(calendarDay.dayOfMonth.toString(), fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold, color = numberInk)
                            if (showsProgress) {
                                val progressInk = if (selectedDay) selectedInk else colors.primary
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.fillMaxWidth(.60f).height(3.dp)) {
                                    if (progress != null) {
                                        val track = androidx.compose.foundation.shape.CircleShape
                                        Box(Modifier.fillMaxSize().background(progressInk.copy(alpha = .22f), track))
                                        if (progress > 0f) Box(Modifier.fillMaxWidth(progress).fillMaxHeight()
                                            .background(progressInk, track))
                                    }
                                }
                            } else {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(3.dp).then(
                                    if (recorded) Modifier.background(colors.primary.copy(alpha = .65f), CircleShape)
                                    else Modifier
                                ))
                            }
                        }
                    }
                }
            }
        }
    }

    if (picker) {
        var month by remember { mutableStateOf(DateUtils.startOfMonth(browseDate)) }
        var pending by remember { mutableStateOf(browseDate) }
        AppBottomSheet(onDismiss = { picker = false }, scrollable = true) {
            SheetHeader("选择日期", { picker = false })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                MonthCalendar(
                    monthAnchor = month,
                    onMonthChange = { month = it },
                    selectedDate = pending,
                    onSelectDate = { pending = it },
                    hasRecord = { day -> hasRecord(day) || (dayProgress?.invoke(day) ?: 0f) > 0f },
                    accent = colors.primary,
                    enter = remember { mutableFloatStateOf(1f) }
                )
                Spacer(Modifier.height(12.dp))
                EasePrimaryButton("确定", {
                    browseDate = pending
                    chooseDay(pending)
                    picker = false
                }, Modifier.fillMaxWidth())
                Spacer(Modifier.navigationBarsPadding().height(12.dp))
            }
        }
    }
}

@Composable
private fun DateAction(
    modifier: Modifier,
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    label: String,
    description: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.clickable(onClick = onClick)
            .semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EaseIcon(icon, null, Modifier.size(17.dp), tint = colors.onSurfaceVariant)
        EaseText(label, fontSize = 10.sp, maxLines = 2, letterSpacing = (-0.35).sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = colors.onSurfaceVariant)
    }
}
