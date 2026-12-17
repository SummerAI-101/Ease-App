package com.healthdiary.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.DateUtils

/**
 * 日期格上的附加标记（周期记录等业务附加底色/虚线框）。
 */
data class DayMark(
    val fillColor: Color? = null,
    val dashedBorderColor: Color? = null,
    val tintColor: Color? = null
) {
    val isNone: Boolean
        get() = fillColor == null && dashedBorderColor == null && tintColor == null

    companion object {
        val None = DayMark()
    }
}

/**
 * 全站统一的纯选日期极简可滑动月历组件：
 * - 复用 [MonthCalendarFrame]：无 `< >` 箭头、极简「2026年12月」胶囊标题、非本月显示「今天」、支持平滑左右滑动切月；
 * - 无灰色方块底、无网格边框、无横杠占位符，采用纯净数字排布与充足留白；
 * - 仅在选中日期时显示圆润主题色圆形底 + 白色数字；有记录日期下方显示极小圆点轻量标记。
 */
@Composable
fun MonthCalendar(
    monthAnchor: String,
    onMonthChange: (String) -> Unit,
    selectedDate: String?,
    onSelectDate: (String) -> Unit,
    hasRecord: (String) -> Boolean,
    accent: Color,
    enter: State<Float>,
    modifier: Modifier = Modifier,
    markFor: ((String) -> DayMark)? = null,
    onLongPressDate: ((String) -> Unit)? = null,
    latestMonth: String? = null
) {
    val today = DateUtils.today()

    MonthCalendarFrame(
        monthAnchor = monthAnchor,
        onMonthChange = onMonthChange,
        modifier = modifier,
        latestMonth = latestMonth,
        onJumpToday = { onSelectDate(today) }
    ) { activeMonth ->
        val days = DateUtils.daysInMonth(activeMonth)
        val leading = DateUtils.dayOfWeek(activeMonth) - 1
        val weekRows = (leading + days + 6) / 7

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(weekRows) { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(7) { c ->
                        val dayNum = r * 7 + c - leading + 1
                        if (dayNum in 1..days) {
                            val date = DateUtils.addDays(activeMonth, dayNum - 1)
                            DayCell(
                                day = dayNum,
                                isToday = date == today,
                                hasRecord = hasRecord(date),
                                selected = date == selectedDate,
                                accent = accent,
                                mark = markFor?.invoke(date) ?: DayMark.None,
                                onClick = { onSelectDate(date) },
                                onLongClick = onLongPressDate?.let { handler -> { handler(date) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .enterStagger(enter, index = r * 7 + c, riseDp = 8.dp)
                            )
                        } else {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    day: Int,
    isToday: Boolean,
    hasRecord: Boolean,
    selected: Boolean,
    accent: Color,
    mark: DayMark,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val hasBusinessFill = mark.fillColor != null
    val circleFill by animateColorAsState(
        targetValue = when {
            selected -> accent
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "calendarSelectedCircle"
    )
    val targetNumberColor = when {
        selected -> if (accent.luminance() > 0.62f) Color.Black else Color.White
        hasBusinessFill -> if (mark.fillColor!!.luminance() > 0.5f) Color.Black else Color.White
        isToday -> accent
        else -> colors.onSurface
    }
    val numberColor by animateColorAsState(targetNumberColor, tween(180), label = "calendarDayInk")

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Box(
        modifier
            .height(48.dp)
            .clip(shape)
            .then(
                if (mark.tintColor != null && !hasBusinessFill) Modifier.background(mark.tintColor)
                else Modifier
            )
            .then(if (hasBusinessFill) Modifier.background(mark.fillColor!!) else Modifier)
            // 纯选日期月历采用无边框纯数字排布，仅保留业务虚线标记（如经期预测日）
            .then(
                if (mark.dashedBorderColor != null) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = mark.dashedBorderColor,
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            style = Stroke(
                                width = 1.4.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                            )
                        )
                    }
                } else Modifier
            )
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(circleFill),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "$day",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                    color = numberColor
                )
            }
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .size(4.5.dp)
                    .clip(CircleShape)
                    .then(
                        if (hasRecord) Modifier.background(if (hasBusinessFill && !selected) numberColor.copy(alpha = 0.85f) else accent)
                        else Modifier
                    )
            )
        }
    }
}
