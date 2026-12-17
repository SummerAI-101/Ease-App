package com.healthdiary.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.healthdiary.app.ui.components.ReportDayRow
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.rememberChartValues
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.components.shortDateLabel
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format

@Composable
internal fun ReportHero(report: ReportData, isDay: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 20.dp)) {
        listOf(
            Triple(if (isDay) "当日摄入" else "日均摄入", Format.kcal(report.intakeAvg), "kcal"),
            Triple("体重变化", report.weightChange?.let { (if (it > 0f) "+" else "") + Format.weight(it) } ?: "—", "kg"),
            Triple("运动次数", report.workoutCount.toString(), "次")
        ).forEachIndexed { index, (label, value, unit) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (index == 0) RollingNumber(report.intakeAvg.toDouble(), report.from to report.to, { Format.kcal(it.toFloat()) },
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold))
                else if (index == 1 && report.weightChange != null) RollingNumber(
                    report.weightChange.toDouble(), Unit,
                    { (if (it > 0) "+" else "") + Format.weight(it.toFloat()) },
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                ) else Text(value, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Text(label + " · " + unit, fontSize = 10.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
internal fun IntakeActivityChart(rows: List<ReportDayRow>) {
    val colors = MaterialTheme.colorScheme
    val bubbleBg = colors.inverseSurface
    val bubbleFg = colors.inverseOnSurface
    val textMeasurer = rememberTextMeasurer()
    val haptic = LocalHapticFeedback.current
    val intake = rememberChartValues(remember(rows) { rows.associate { it.date to it.intake } })
    val exercise = rememberChartValues(remember(rows) { rows.associate { it.date to it.exercise } })
    if (rows.none { it.intake > 0f || it.exercise > 0f }) {
        Text("这个时段暂无饮食和专项运动记录", fontSize = 11.sp, color = colors.onSurfaceVariant)
        return
    }
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val dates = remember(rows) { rows.map { it.date } }
    val selectedIndex = dates.indexOfFirst { it == selectedDate }
    val selected = rows.getOrNull(selectedIndex)
    val selection = rememberEnterProgressState(selectedDate, 190, animateOnEnter = true)
    val peak = rows.maxOf { maxOf(it.intake, it.exercise) }.coerceAtLeast(1f)
    Column {
        Canvas(Modifier.fillMaxWidth().height(156.dp).semantics {
            contentDescription = "饮食与活动趋势"
            if (selected != null) stateDescription = reportChartDetail(selected)
            customActions = listOf(
                CustomAccessibilityAction("查看前一天") {
                    dates.getOrNull(if (selectedIndex < 0) dates.lastIndex else selectedIndex - 1)?.let { selectedDate = it } != null
                },
                CustomAccessibilityAction("查看后一天") {
                    dates.getOrNull(selectedIndex + 1)?.let { selectedDate = it } != null
                }
            )
        }.pointerInput(dates) {
            awaitEachGesture {
                if (dates.isEmpty()) return@awaitEachGesture
                fun pick(x: Float): Int =
                    ((x / size.width.coerceAtLeast(1)) * dates.size).toInt().coerceIn(dates.indices)
                val down = awaitFirstDown(requireUnconsumed = false)
                val tapped = dates[pick(down.position.x)]
                val same = tapped == selectedDate
                if (!same) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedDate = tapped
                var moved = false
                var pressed = true
                while (pressed) {
                    val e = awaitPointerEvent()
                    val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                    pressed = ch.pressed
                    if (pressed) {
                        if (moved || (ch.position - down.position).getDistance() > 8.dp.toPx()) {
                            moved = true
                            val next = dates[pick(ch.position.x)]
                            if (next != selectedDate) {
                                selectedDate = next
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                }
                if (!moved && same) selectedDate = null
            }
        }) {
            val topPad = 30.dp.toPx()
            val bottomPad = 18.dp.toPx()
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val baseline = topPad + chartH
            val step = size.width / rows.size.coerceAtLeast(1)
            val width = (step * 0.30f).coerceIn(3.dp.toPx(), 13.dp.toPx())
            val pairGap = 2.dp.toPx()
            val pairTotalW = width * 2f + pairGap
            val intakeFrame = intake.value
            val exerciseFrame = exercise.value

            drawLine(colors.outlineVariant, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())

            if (selectedIndex in rows.indices) {
                val cx = step * selectedIndex + step * 0.5f
                drawLine(
                    color = colors.primary.copy(alpha = 0.24f),
                    start = Offset(cx, topPad * 0.8f),
                    end = Offset(cx, baseline),
                    strokeWidth = 1.dp.toPx()
                )
            }

            rows.forEachIndexed { index, day ->
                val opacity = if (selectedIndex < 0) 1f else if (index == selectedIndex) 0.85f + 0.15f * selection.value else 0.34f
                val intakeValue = intakeFrame[day.date] ?: day.intake
                val exerciseValue = exerciseFrame[day.date] ?: day.exercise
                val startX = step * index + (step - pairTotalW) * 0.5f
                listOf(intakeValue to colors.primary, exerciseValue to colors.tertiary).forEachIndexed { series, (value, color) ->
                    val height = chartH * (value / peak).coerceIn(0f, 1f)
                    val x = startX + series * (width + pairGap)
                    if (height > 0f) {
                        drawRoundRect(
                            color = color.copy(alpha = opacity),
                            topLeft = Offset(x, baseline - height.coerceAtLeast(2.dp.toPx())),
                            size = Size(width, height.coerceAtLeast(2.dp.toPx())),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }
                }
            }

            if (selected != null && selectedIndex in rows.indices) {
                val cx = step * selectedIndex + step * 0.5f
                val maxDayVal = maxOf(selected.intake, selected.exercise)
                val topBarY = baseline - chartH * (maxDayVal / peak).coerceIn(0f, 1f)
                val tipText = "${shortDateLabel(selected.date)} · 摄入 ${Format.kcal(selected.intake)} · 运动 ${Format.kcal(selected.exercise)} kcal"
                val layout = textMeasurer.measure(
                    AnnotatedString(tipText),
                    style = TextStyle(fontSize = 10.5.sp, color = bubbleFg)
                )
                val bw = layout.size.width + 16.dp.toPx()
                val bh = layout.size.height + 9.dp.toPx()
                val bx = (cx - bw / 2f).coerceIn(0f, (size.width - bw).coerceAtLeast(0f))
                val by = (topBarY - bh - 8.dp.toPx()).coerceIn(0f, (baseline - bh - 6.dp.toPx()).coerceAtLeast(0f))
                drawRoundRect(
                    color = bubbleBg,
                    topLeft = Offset(bx, by),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(bh / 2f)
                )
                drawText(
                    layout,
                    topLeft = Offset(bx + (bw - layout.size.width) / 2f, by + (bh - layout.size.height) / 2f)
                )
            }

            val labelStep = when {
                rows.size <= 7 -> 1
                rows.size <= 30 -> 5
                else -> 15
            }
            rows.forEachIndexed { i, day ->
                if (i % labelStep == 0 || i == rows.lastIndex || i == selectedIndex) {
                    val isActive = i == selectedIndex
                    val layout = textMeasurer.measure(
                        AnnotatedString(shortDateLabel(day.date)),
                        style = TextStyle(
                            fontSize = 9.sp,
                            color = if (isActive) colors.primary else colors.onSurfaceVariant
                        )
                    )
                    val x = (step * i + (step - layout.size.width) * 0.5f)
                        .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
                    drawText(layout, topLeft = Offset(x, baseline + 4.dp.toPx()))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("蓝色 · 摄入   辅助色 · 专项运动", fontSize = 10.sp, color = colors.onSurfaceVariant)
            if (selected != null) {
                Text(
                    "${shortDateLabel(selected.date)}  ${Format.kcal(selected.intake)} / ${Format.kcal(selected.exercise)} kcal",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
            }
        }
    }
}

private fun reportChartDetail(day: ReportDayRow) =
    "${DateUtils.display(day.date)} · 摄入 ${Format.kcal(day.intake)} kcal · 运动 ${Format.kcal(day.exercise)} kcal"
