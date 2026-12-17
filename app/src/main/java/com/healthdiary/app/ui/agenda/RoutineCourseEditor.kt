@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.agenda

import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.healthdiary.app.data.MAX_ROUTINE_PERIODS
import com.healthdiary.app.data.RoutineEntry
import com.healthdiary.app.data.RoutinePeriodTime
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.AgendaKind

internal val RoutineNumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)

private val courseColors = listOf(
    "天蓝" to Color(0xFFD2E7FF), "粉色" to Color(0xFFFBD6DE), "杏橙" to Color(0xFFFFDFCA),
    "淡黄" to Color(0xFFFFEFC1), "浅绿" to Color(0xFFD2EDDA), "青绿" to Color(0xFFC9ECE8),
    "浅紫" to Color(0xFFE7DEFC), "浅灰" to Color(0xFFE5E8EF)
)

private fun RoutineEntry.colorIndex() =
    color?.takeIf { it in courseColors.indices } ?: Math.floorMod(title.trim().lowercase().hashCode(), courseColors.size)

internal fun RoutineEntry.courseBackground(): Color = courseColors[colorIndex()].second

@Composable
internal fun RoutineEditorPage(
    title: String,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    hasChanges: Boolean = false,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    var confirmDiscard by remember { mutableStateOf(false) }
    val back = { if (!busy) { if (hasChanges) confirmDiscard = true else onDismiss() } }
    val hostView = LocalView.current
    val configuration = LocalConfiguration.current
    val systemBars = remember(hostView, configuration) {
        val insets = if (Build.VERSION.SDK_INT >= 30) {
            val manager = hostView.context.getSystemService(WindowManager::class.java)
            val types = android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
            manager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(types).let {
                androidx.core.graphics.Insets.of(it.left, it.top, it.right, it.bottom)
            }
        } else ViewCompat.getRootWindowInsets(hostView)?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        ) ?: androidx.core.graphics.Insets.NONE
        WindowInsets(insets.left, insets.top, insets.right, insets.bottom)
    }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false,
        dismissOnClickOutside = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            window?.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
            window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(systemBars))) {
                SubTopBar(title, back, actions)
                content()
            }
        }
        if (confirmDiscard) ConfirmDialog("放弃修改？", "当前页面还有未保存的修改。", confirmText = "放弃",
            dismissText = "继续编辑", onConfirm = { confirmDiscard = false; onDismiss() },
            onDismiss = { confirmDiscard = false })
    }
}

@Composable
internal fun RoutinePeriodSetup(
    times: List<RoutinePeriodTime>,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: (List<RoutinePeriodTime>) -> Unit
) {
    var count by remember { mutableIntStateOf(times.size.coerceIn(1, MAX_ROUTINE_PERIODS)) }
    val drafts = remember { mutableStateListOf<RoutinePeriodTime>().apply {
        repeat(MAX_ROUTINE_PERIODS) { add(times.getOrNull(it) ?: RoutinePeriodTime("", "")) }
    } }
    var choosing by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
    val values = drafts.take(count)
    val issues = values.mapIndexed { index, item ->
        when {
            item.start.isBlank() || item.end.isBlank() -> "请选择上课和下课时间"
            item.start >= item.end -> "下课时间须晚于上课时间"
            index > 0 && values[index - 1].end > item.start -> "与第 $index 节的时间重叠"
            else -> null
        }
    }
    val firstIssue = issues.indexOfFirst { it != null }
    RoutineEditorPage("每天的上课时间", onDismiss, hasChanges = values != times && (times.isNotEmpty() ||
        count != 1 || values.any { it.start.isNotBlank() || it.end.isNotBlank() })) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .48f)) {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("每天多少节课？", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { count-- }, enabled = count > 1, modifier = Modifier.semantics {
                            contentDescription = "减少一节课"
                        }) { Text("−") }
                        RoutineChoice("$count 节 ▾", (1..MAX_ROUTINE_PERIODS).toList(), { "$it 节" }) { count = it }
                        TextButton(onClick = { count++ }, enabled = count < MAX_ROUTINE_PERIODS, modifier = Modifier.semantics {
                            contentDescription = "增加一节课"
                        }) { Text("＋") }
                    }
                }
            }
            for ((index, value) in values.withIndex()) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .26f)) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("第 ${index + 1} 节", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { choosing = index to true }, modifier = Modifier.weight(1f)) {
                                Text(if (value.start.isBlank()) "选择上课时间" else "上课 ${value.start}")
                            }
                            OutlinedButton(onClick = { choosing = index to false }, modifier = Modifier.weight(1f)) {
                                Text(if (value.end.isBlank()) "选择下课时间" else "下课 ${value.end}")
                            }
                        }
                        issues[index]?.takeUnless { value.start.isBlank() || value.end.isBlank() }?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (firstIssue >= 0) Text("第 ${firstIssue + 1} 节：${issues[firstIssue]}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            EasePrimaryButton(action, onClick = { onConfirm(values) }, enabled = firstIssue < 0,
                modifier = Modifier.fillMaxWidth())
        }
    }
    choosing?.let { (index, start) ->
        val value = drafts[index]
        val initial = if (start) value.start.ifBlank { drafts.getOrNull(index - 1)?.end.orEmpty() }
            else value.end.ifBlank { value.start }
        TimePickerSheet(initial, showQuickTimes = false, onConfirm = { time ->
            drafts[index] = if (start) value.copy(start = time) else value.copy(end = time)
            choosing = null
        }, onDismiss = { choosing = null })
    }
}

private data class CourseMeeting(val day: Int, val first: Int, val last: Int)

@Composable
internal fun RoutineEntryEditor(
    entry: RoutineEntry?,
    kind: AgendaKind,
    periodCount: Int,
    singleWeek: Boolean,
    maxMeetings: Int,
    onDismiss: () -> Unit,
    onApply: (List<RoutineEntry>) -> Unit,
    onRemove: (() -> Unit)?
) {
    val base = remember { entry ?: RoutineEntry(0, "", "", "", period = if (kind == AgendaKind.STUDY) 1 else 0, kind = kind) }
    val course = kind == AgendaKind.STUDY
    var title by remember { mutableStateOf(base.title) }
    var room by remember { mutableStateOf(base.room) }
    var note by remember { mutableStateOf(base.note) }
    var weeks by remember { mutableStateOf(base.weekRule) }
    var color by remember { mutableIntStateOf(base.colorIndex()) }
    var customColor by remember { mutableStateOf(base.color != null) }
    var time by remember { mutableStateOf(base.time) }
    var pickingTime by remember { mutableStateOf(false) }
    val meetings = remember { mutableStateListOf(CourseMeeting(base.day, base.period, base.lastPeriod)) }
    val rule = weeks.trim().let { if (it == "每周" || it == "全学期") "" else it }
    val validWeeks = !course || singleWeek || rule.isEmpty() || base.copy(weeks = rule).teachingWeeks.isNotEmpty()
    val validMeetings = meetings.distinct().size == meetings.size
    val changed = title != base.title || room != base.room || note != base.note || weeks != base.weekRule ||
        time != base.time || meetings.toList() != listOf(CourseMeeting(base.day, base.period, base.lastPeriod)) ||
        (customColor && color != base.color)
    val pageTitle = if (course) "课程" else "班次"
    RoutineEditorPage(if (entry == null) "新建$pageTitle" else "编辑$pageTitle", onDismiss, hasChanges = changed) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField(title, { title = it.take(100) }, if (course) "课程名（必填）" else "班次名（必填）")
            if (course) AppTextField(room, { room = it.take(120) }, "教室（选填）")
            AppTextField(note, { note = it.take(320) }, if (course) "备注（如老师）" else "地点、备注或结束时间（选填）",
                singleLine = false)
            if (course) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("上课时段", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { meetings.removeAt(meetings.lastIndex) }, enabled = meetings.size > 1) { Text("−") }
                        Text(meetings.size.toString())
                        TextButton(onClick = {
                            val last = meetings.last()
                            meetings += CourseMeeting((last.day + 1) % 7, last.first.coerceAtLeast(1), last.last.coerceAtLeast(1))
                        }, enabled = meetings.size < maxMeetings) { Text("＋") }
                    }
                }
                meetings.forEachIndexed { index, meeting ->
                    Text("课程时间 ${index + 1}", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        RoutineChoice("周${ROUTINE_WEEKDAYS[meeting.day]}", (0..6).toList(),
                            { "周${ROUTINE_WEEKDAYS[it]}" }) { meetings[index] = meeting.copy(day = it) }
                        RoutineChoice(meeting.first.takeIf { it > 0 }?.let { "第 $it 节起" } ?: "节次待定",
                            (0..periodCount).toList(), { if (it == 0) "节次待定" else "第 $it 节" }) { first ->
                            val last = if (first == 0) 0 else meeting.last.coerceIn(first, periodCount)
                            meetings[index] = meeting.copy(first = first, last = last)
                        }
                        if (meeting.first > 0) RoutineChoice("至第 ${meeting.last} 节", (meeting.first..periodCount).toList(),
                            { "第 $it 节" }) { meetings[index] = meeting.copy(last = it) }
                    }
                }
                if (!validMeetings) Text("请移除重复的上课时段", style = MaterialTheme.typography.bodySmall)
                if (!singleWeek) {
                    Text("上课周数", style = MaterialTheme.typography.titleSmall)
                    AppTextField(weeks, { weeks = it.take(100) }, "例如 1–14,16–17 周，留空为每周")
                    if (!validWeeks) Text("请检查教学周格式", style = MaterialTheme.typography.bodySmall)
                }
                Text("课程背景色", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val selectedColor = if (customColor) color else base.copy(title = title).colorIndex()
                    courseColors.forEachIndexed { index, (label, fill) ->
                        Box(Modifier.size(34.dp).clip(CircleShape).background(fill)
                            .then(if (selectedColor == index) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable(role = Role.RadioButton) { customColor = true; color = index }
                            .semantics { contentDescription = label; selected = selectedColor == index })
                    }
                }
            } else {
                val meeting = meetings.single()
                RoutineChoice("周${ROUTINE_WEEKDAYS[meeting.day]}", (0..6).toList(), { "周${ROUTINE_WEEKDAYS[it]}" }) {
                    meetings[0] = meeting.copy(day = it)
                }
                DesignRow(EaseIcons.Schedule, "开始时间", value = time.ifBlank { "选择" }) { pickingTime = true }
                if (time.isNotBlank()) TextButton(onClick = { time = "" }) { Text("清除开始时间") }
            }
            EasePrimaryButton("完成", onClick = {
                onApply(meetings.mapIndexed { index, meeting ->
                    base.copy(day = meeting.day, time = if (index == 0) time else "", title = title.trim(), note = note.trim(),
                        period = meeting.first, lastPeriod = meeting.last, weeks = if (course && !singleWeek) rule else base.weeks,
                        room = room.trim(), color = color.takeIf { course && customColor })
                })
            }, enabled = title.isNotBlank() && validWeeks && validMeetings, modifier = Modifier.fillMaxWidth())
            if (onRemove != null) TextButton(onClick = onRemove) { Text(if (course) "移除这节课" else "移除班次") }
        }
    }
    if (pickingTime) TimePickerSheet(time, usedTimes = emptyList(), onConfirm = { time = it; pickingTime = false },
        onDismiss = { pickingTime = false })
}

@Composable
private fun RoutineChoice(label: String, options: List<Int>, itemLabel: (Int) -> String, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(label) }
        com.healthdiary.app.ui.components.EaseGlassDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(itemLabel(option)) }, onClick = { expanded = false; onSelect(option) })
            }
        }
    }
}
