package com.healthdiary.app.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.RoutineEntry
import com.healthdiary.app.data.RoutinePeriodTime
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.util.AgendaKind
import java.time.LocalDate

@Composable
internal fun RoutineWeekGrid(
    rows: List<RoutineEntry>,
    monday: LocalDate? = null,
    showTeachingWeeks: Boolean = false,
    periodTimes: List<RoutinePeriodTime> = emptyList(),
    periodCount: Int = periodTimes.size,
    showWeekends: Boolean = rows.any { it.day >= 5 },
    completed: Set<Int> = emptySet(),
    onEntry: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val (courses, timed) = remember(rows) {
        rows.withIndex().partition { it.value.kind == AgendaKind.STUDY && it.value.period > 0 }
    }
    val slots = remember(timed) { timed.groupBy { it.value.time }.toSortedMap(compareBy { it.ifBlank { "99:99" } }) }
    val total = maxOf(periodCount, courses.maxOfOrNull { maxOf(it.value.period, it.value.lastPeriod) } ?: 0)
    val days = if (showWeekends || rows.any { it.day >= 5 }) 7 else 5
    val slotWidth = 47.dp
    val periodHeight = 76.dp
    val slotHeights = slots.mapValues { (_, rows) ->
        periodHeight * (rows.groupingBy { it.value.day }.eachCount().values.maxOrNull() ?: 1)
    }
    val headerHeight = 42.dp
    val line = colors.outlineVariant.copy(alpha = .75f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val dayWidth = maxOf(84.dp, (availableWidth - slotWidth) / days)
        Column {
            if (slotWidth + dayWidth * days > availableWidth + 1.dp) Text(
                if (days == 7) "左右滑动查看周一至周日" else "左右滑动查看其他日期",
                style = typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp)
            )
            Row(Modifier.clip(RoundedCornerShape(12.dp)).border(0.5.dp, line, RoundedCornerShape(12.dp))) {
                Column(Modifier.width(slotWidth)) {
                    Box(Modifier.fillMaxWidth().height(headerHeight).background(colors.surfaceVariant.copy(alpha = .45f)),
                        contentAlignment = Alignment.Center) { Text("节次", style = typography.labelMedium) }
                    for (period in 1..total) {
                        val time = periodTimes.getOrNull(period - 1)
                        Column(Modifier.fillMaxWidth().height(periodHeight).border(0.5.dp, line),
                            Arrangement.Center, Alignment.CenterHorizontally) {
                            Text(period.toString(), style = typography.labelLarge)
                            if (time != null) {
                                Text(time.start, color = colors.onSurfaceVariant, style = typography.labelSmall)
                                Text(time.end, color = colors.onSurfaceVariant, style = typography.labelSmall)
                            }
                        }
                    }
                    for ((time, height) in slotHeights) {
                        Box(Modifier.fillMaxWidth().height(height).border(0.5.dp, line), contentAlignment = Alignment.Center) {
                            Text(time.ifBlank { "待定" }, style = typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
                }
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    for (day in 0 until days) {
                        val dayCourses = remember(courses, day) { courseBlocks(courses.filter { it.value.day == day }) }
                        Column(Modifier.width(dayWidth)) {
                            Column(Modifier.fillMaxWidth().height(headerHeight).background(colors.surfaceVariant.copy(alpha = .45f)),
                                Arrangement.Center, Alignment.CenterHorizontally) {
                                Text("周${ROUTINE_WEEKDAYS[day]}", style = typography.labelMedium)
                                monday?.plusDays(day.toLong())?.let {
                                    Text("${it.monthValue}/${it.dayOfMonth}", style = typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                            }
                            if (total > 0) Box(Modifier.fillMaxWidth().height(periodHeight * total)) {
                                Column {
                                    repeat(total) { Box(Modifier.fillMaxWidth().height(periodHeight).border(0.5.dp, line)) }
                                }
                                for (block in dayCourses) {
                                    val width = dayWidth / block.lanes
                                    val height = periodHeight * (block.periods.last - block.periods.first + 1)
                                    Column(Modifier.offset(x = width * block.lane, y = periodHeight * (block.periods.first - 1))
                                        .width(width).height(height).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        for ((index, row) in block.entries) {
                                            RoutineGridCard(row, showTeachingWeeks, index in completed, Modifier.weight(1f)) { onEntry(index) }
                                        }
                                    }
                                }
                            }
                            for ((time, slot) in slots) {
                                val dayRows = slot.filter { it.value.day == day }
                                Column(Modifier.fillMaxWidth().height(slotHeights.getValue(time))
                                    .border(0.5.dp, line).padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    for ((index, row) in dayRows) {
                                        RoutineGridCard(row, showTeachingWeeks, index in completed, Modifier.weight(1f, fill = false)) { onEntry(index) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoutineGridCard(row: RoutineEntry, showWeeks: Boolean, done: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val course = row.kind == AgendaKind.STUDY
    val fill = if (course) row.courseBackground() else MaterialTheme.colorScheme.secondaryContainer
    val ink = if (course) Color(0xFF252332) else MaterialTheme.colorScheme.onSecondaryContainer
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (done) fill.copy(alpha = .65f) else fill)
        .clickable(onClickLabel = "打开${row.title}", onClick = onClick).padding(horizontal = 6.dp, vertical = 5.dp)) {
        val compact = maxHeight < 86.dp
        val titleOnly = maxHeight < 44.dp
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(row.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                color = ink, maxLines = if (titleOnly) 1 else if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
            val details = listOf("已完成".takeIf { done }.orEmpty(), row.room,
                row.weekRule.takeIf { showWeeks }.orEmpty(), row.note).filter(String::isNotBlank)
            for (detail in if (titleOnly) emptyList() else if (compact) details.take(1) else details) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = ink.copy(alpha = .75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private data class CourseBlock(
    val periods: IntRange,
    val entries: List<IndexedValue<RoutineEntry>>,
    val lane: Int,
    val lanes: Int = 1
)

private fun courseBlocks(rows: List<IndexedValue<RoutineEntry>>): List<CourseBlock> {
    val groups = rows.groupBy { it.value.period..maxOf(it.value.period, it.value.lastPeriod) }
        .entries.sortedBy { it.key.first }
    return buildList {
        val lanes = mutableListOf<Int>()
        val cluster = mutableListOf<CourseBlock>()
        fun finishCluster() {
            cluster.forEach { add(it.copy(lanes = lanes.size)) }
            cluster.clear()
            lanes.clear()
        }
        for ((periods, entries) in groups) {
            if (lanes.isNotEmpty() && lanes.all { it < periods.first }) finishCluster()
            val lane = lanes.indexOfFirst { it < periods.first }.takeIf { it >= 0 } ?: lanes.size
            if (lane == lanes.size) lanes += periods.last else lanes[lane] = periods.last
            cluster += CourseBlock(periods, entries, lane)
        }
        finishCluster()
    }
}
