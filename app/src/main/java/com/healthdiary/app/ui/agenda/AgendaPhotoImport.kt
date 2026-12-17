@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.agenda

import com.healthdiary.app.ui.components.EaseActivityDots
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import kotlinx.coroutines.Job
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.MAX_ROUTINE_ROWS
import com.healthdiary.app.data.MAX_ROUTINE_WEEKS
import com.healthdiary.app.data.RoutineEntry
import com.healthdiary.app.data.RoutinePeriodTime
import com.healthdiary.app.data.RoutineTimetable
import com.healthdiary.app.data.mergeAdjacentCourses
import com.healthdiary.app.data.naturalMonday
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.util.AgendaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class PeriodSetupAction { IMPORT, ADD_COURSE, CHANGE }

@Composable
internal fun AgendaPhotoImport(
    container: AppContainer,
    date: String,
    onDismiss: () -> Unit,
    onOpenText: (() -> Unit)?,
    existing: RoutineTimetable? = null,
    editWeek: Int? = null,
    initialSelection: Int? = null,
    onSave: suspend (RoutineTimetable, Boolean) -> Unit
) {
    val initialMonday = when {
        existing == null -> LocalDate.parse(date).naturalMonday()
        editWeek != null -> existing.mondayOf(editWeek)
        else -> existing.firstMonday
    }
    val initialSchedule = remember {
        when {
            existing == null -> emptyList()
            editWeek != null -> existing.entriesIn(editWeek)
            else -> existing.rows
        }
    }
    var schedule by remember { mutableStateOf(initialSchedule) }
    var exceptions by remember { mutableStateOf(existing?.exceptions.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var recognition by remember { mutableStateOf<Job?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(initialMonday.toString()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var incomplete by remember { mutableStateOf(false) }
    var currentWeek by remember { mutableStateOf("1") }
    var showAllWeeks by remember { mutableStateOf(existing != null && editWeek == null) }
    var duration by remember { mutableStateOf(existing?.weekCount?.toString().orEmpty()) }
    var allowAi by remember { mutableStateOf(existing?.allowAi ?: false) }
    var copyToAgenda by remember { mutableStateOf(false) }
    var periodTimes by remember { mutableStateOf(existing?.periodTimes.orEmpty()) }
    var setup by remember { mutableStateOf<PeriodSetupAction?>(null) }
    var photoPeriodTimes by remember { mutableStateOf<List<RoutinePeriodTime>?>(null) }
    var selectedRow by remember { mutableStateOf(initialSelection) }
    var newKind by remember { mutableStateOf<AgendaKind?>(null) }

    val tableId = remember { existing?.id ?: java.util.UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    val hasCourses = periodTimes.isNotEmpty() || schedule.any { it.kind == AgendaKind.STUDY }
    val teachingWeek = if (hasCourses) currentWeek.toIntOrNull()?.takeIf { it in 1..MAX_ROUTINE_WEEKS } else 1
    val inferredWeeks = maxOf(schedule.flatMap { it.teachingWeeks }.maxOrNull() ?: 1, teachingWeek ?: 1)
    val weekCount = duration.toIntOrNull()?.takeIf { it in (teachingWeek ?: 1)..MAX_ROUTINE_WEEKS }
        ?: inferredWeeks.takeIf { duration.isEmpty() }
    val monday = LocalDate.parse(anchor).naturalMonday()
    val firstMonday = teachingWeek?.let { monday.minusWeeks(it - 1L) }
    val periodCount = periodTimes.size.takeIf { it > 0 }
        ?: (schedule.filter { it.kind == AgendaKind.STUDY }.maxOfOrNull { it.lastPeriod } ?: 0).coerceAtLeast(1)
    val draft = RoutineTimetable(name.trim().ifBlank { if (hasCourses) "课程表" else "排班表" },
        firstMonday ?: monday, weekCount ?: inferredWeeks, schedule, allowAi, id = tableId, periodTimes = periodTimes)
    val missingTime = schedule.count { draft.startOf(it).isBlank() }
    val needsWeekReview = schedule.any { row ->
        row.kind == AgendaKind.STUDY && row.weekRule.isNotBlank() &&
            (row.teachingWeeks.isEmpty() || row.teachingWeeks.any { it > (weekCount ?: MAX_ROUTINE_WEEKS) })
    }
    val invalid = when {
        editWeek == null && teachingWeek == null -> "请填写这周是第几教学周。"
        editWeek == null && weekCount == null -> "请填写有效的总周数，并包含所选教学周。"
        else -> null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !busy && !container.readOnly.value) {
            val job = scope.launch(start = CoroutineStart.LAZY) {
                busy = true
                try {
                    val requestedTimes = photoPeriodTimes
                    val recognized = recognizeAgendaPhoto(container, uri, requestedTimes?.size)
                    schedule = recognized.rows
                    periodTimes = requestedTimes.orEmpty()
                    incomplete = recognized.incomplete
                    showAllWeeks = true
                    duration = ""
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    EaseToast.showError(e.message ?: "照片识别失败")
                } finally {
                    busy = false
                    recognition = null
                }
            }
            recognition = job
            job.start()
        }
    }
    fun choosePhoto(times: List<RoutinePeriodTime>? = null) {
        photoPeriodTimes = times
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    fun addCourse() {
        if (periodTimes.isEmpty() && editWeek == null) setup = PeriodSetupAction.ADD_COURSE
        else newKind = AgendaKind.STUDY
    }
    val hasChanges = schedule != initialSchedule || name != existing?.name.orEmpty() ||
        periodTimes != existing?.periodTimes.orEmpty() || photoPeriodTimes != null ||
        anchor != initialMonday.toString() || currentWeek != "1" ||
        duration != existing?.weekCount?.toString().orEmpty() || allowAi != (existing?.allowAi ?: false) || copyToAgenda
    val entryActions: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (hasCourses || existing == null || schedule.isEmpty()) {
                TextButton(enabled = !busy && schedule.size < MAX_ROUTINE_ROWS, onClick = ::addCourse) { Text("新增课程") }
            }
            if (!hasCourses || schedule.any { it.kind == AgendaKind.LIFE }) {
                TextButton(enabled = !busy && schedule.size < MAX_ROUTINE_ROWS, onClick = { newKind = AgendaKind.LIFE }) { Text("新增班次") }
            }
            if (schedule.isNotEmpty() && existing == null) {
                TextButton(enabled = !busy, onClick = {
                    if (hasCourses) setup = PeriodSetupAction.IMPORT else choosePhoto()
                }) { Text(if (recognition != null) "正在识别…" else "重新选照片") }
            } else if (onOpenText != null) {
                TextButton(onClick = onOpenText, enabled = !busy) { Text("文字 / 文件") }
            }
        }
    }
    var confirmDiscard by remember { mutableStateOf(false) }
    if (existing == null && editWeek == null && schedule.isEmpty()) {
        val closeImport = {
            if (!busy) {
                if (hasChanges) confirmDiscard = true else onDismiss()
            }
        }
        AppBottomSheet(onDismiss = closeImport, dismissOnBackPress = !busy, dismissOnClickOutside = !busy && !hasChanges) {
            SheetHeader("课程表 / 排班 / 行程", closeImport)
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EasePrimaryButton(if (recognition != null && photoPeriodTimes != null) "正在识别…" else "拍照导入课程表",
                    onClick = { setup = PeriodSetupAction.IMPORT }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                EaseSecondaryButton(if (recognition != null && photoPeriodTimes == null) "正在识别…" else "导入排班照片",
                    onClick = { choosePhoto() }, enabled = !busy, modifier = Modifier.fillMaxWidth())
                entryActions()
                if (recognition != null) RecognitionStatus(onCancel = { recognition?.cancel() })
            }
        }
        if (confirmDiscard) ConfirmDialog("放弃修改？", "当前还有未保存的课程设置。", confirmText = "放弃",
            dismissText = "继续编辑", onConfirm = { confirmDiscard = false; onDismiss() },
            onDismiss = { confirmDiscard = false })
    } else RoutineEditorPage(when {
            editWeek != null -> "编辑 $initialMonday 这一周"
            existing != null -> "编辑整张表"
            schedule.isNotEmpty() -> if (hasCourses) "课程表" else "排班表"
            else -> "课程表 / 排班 / 行程"
        }, onDismiss, busy = busy, hasChanges = hasChanges, actions = {
            if (editWeek == null && (schedule.isNotEmpty() || existing != null)) {
                TextButton(onClick = { showSettings = true }, enabled = !busy) { Text("课表设置") }
            }
        }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (incomplete) Text("请对照原图核对课程、星期、连堂节次和上课周数",
                style = MaterialTheme.typography.bodySmall)
            if (schedule.any { it.kind == AgendaKind.STUDY && it.period == 0 && it.time.isBlank() }) {
                Text("有课程的节次待定 可以先保存 也可以点课程重新选择节次", style = MaterialTheme.typography.bodySmall)
            }
            if (editWeek == null && needsWeekReview) Text("有课程的上课周次待核对 可先保存后在整张课表中修正",
                style = MaterialTheme.typography.bodySmall)
            entryActions()
            if (recognition != null) RecognitionStatus(onCancel = { recognition?.cancel() })
            if (schedule.isNotEmpty() || (hasCourses && editWeek != null)) {
                val previewWeek = teachingWeek.takeIf { hasCourses && editWeek == null && !showAllWeeks }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(name.ifBlank { if (hasCourses) "课表预览" else "排班预览" },
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge)
                    if (hasCourses && editWeek == null && teachingWeek != null) {
                        TextButton(onClick = { showAllWeeks = !showAllWeeks }, enabled = !busy) {
                            Text(if (showAllWeeks) "全部周次 ▾" else "第 $teachingWeek 周 ▾")
                        }
                    }
                }
                val dateSummary = when {
                    editWeek != null -> "$initialMonday 至 ${initialMonday.plusDays(6)}"
                    firstMonday != null && weekCount != null ->
                        "$firstMonday 至 ${firstMonday.plusWeeks(weekCount.toLong()).minusDays(1)}"
                    else -> ""
                }
                if (dateSummary.isNotEmpty()) Text(dateSummary, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val visibleRows = schedule.withIndex().filter { previewWeek == null || it.value.occursIn(previewWeek) }
                RoutineWeekGrid(
                    rows = visibleRows.map { (_, entry) -> entry.copy(time = draft.startOf(entry)) },
                    monday = initialMonday.takeIf { editWeek != null } ?: monday.takeIf { previewWeek != null },
                    showTeachingWeeks = editWeek == null && showAllWeeks,
                    periodTimes = periodTimes,
                    periodCount = periodCount.takeIf { hasCourses } ?: 0,
                    showWeekends = schedule.any { it.day >= 5 },
                    onEntry = { if (!busy) selectedRow = visibleRows[it].index }
                )
            }
        }
        if (schedule.isNotEmpty() || editWeek != null || existing != null) {
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val status = invalid ?: if (missingTime > 0) {
                    "$missingTime 条事项的时间待定${if (copyToAgenda) "，这些事项暂不复制" else ""}。"
                } else null
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                EasePrimaryButton(if (editWeek != null) "保存本周调整" else if (hasCourses) "保存课表" else "保存排班表",
                    onClick = {
                        if (invalid != null || busy || container.readOnly.value) return@EasePrimaryButton
                        val entries = schedule.mergeAdjacentCourses()
                        val table = if (editWeek != null && existing != null) {
                            existing.copy(exceptions = existing.exceptions + (editWeek to entries))
                        } else {
                            draft.copy(rows = entries,
                                exceptions = exceptions.filterKeys { it <= draft.weekCount })
                        }
                        busy = true
                        scope.launch {
                            try {
                                check(!container.readOnly.first()) { "当前为只读状态" }
                                onSave(table, copyToAgenda)
                                onDismiss()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                EaseToast.showError(e.message ?: "保存失败")
                            } finally {
                                busy = false
                            }
                        }
                    }, enabled = invalid == null && !busy, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (showSettings) RoutineEditorPage("课表设置", onDismiss = { showSettings = false }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (hasCourses) "课表名称" else "排班表名称", style = MaterialTheme.typography.titleSmall)
            AppTextField(name, { name = it.take(50) }, "选填")
            if (hasCourses) {
                DesignRow(EaseIcons.Schedule, "每天的上课时间", value = if (periodTimes.isEmpty()) "设置" else "${periodTimes.size} 节") {
                    setup = PeriodSetupAction.CHANGE
                }
            }
            Text(if (hasCourses) "学期安排" else "排班日期", style = MaterialTheme.typography.titleSmall)
            DesignDateField(anchor, { anchor = it }, title = if (hasCourses) "对应教学周的日期" else "第一周的日期")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (hasCourses) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("对应教学周", style = MaterialTheme.typography.labelMedium)
                    AppTextField(currentWeek, { currentWeek = it.filter(Char::isDigit).take(2) }, "第几周",
                        keyboardOptions = RoutineNumberKeyboard)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (hasCourses) "学期总周数" else "连续周数", style = MaterialTheme.typography.labelMedium)
                    AppTextField(duration, { duration = it.filter(Char::isDigit).take(2) }, "$inferredWeeks 周",
                        keyboardOptions = RoutineNumberKeyboard)
                }
            }
            DesignToggle("供小易安排计划", "开启后，相关安排会随提问发给你配置的 AI 服务。",
                allowAi) { allowAi = it }
            if (existing == null) DesignToggle("同时复制到今日行程", "复制已有开始时间的事项。", copyToAgenda) { copyToAgenda = it }
        }
        EasePrimaryButton("完成", onClick = { showSettings = false },
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp))
    }
    setup?.let { action ->
        RoutinePeriodSetup(if (action == PeriodSetupAction.IMPORT) photoPeriodTimes ?: periodTimes else periodTimes,
            action = if (action == PeriodSetupAction.IMPORT) "选择课表照片" else "保存上课时间",
            onDismiss = { setup = null }, onConfirm = {
                setup = null
                when (action) {
                    PeriodSetupAction.IMPORT -> choosePhoto(it)
                    PeriodSetupAction.ADD_COURSE -> { periodTimes = it; newKind = AgendaKind.STUDY }
                    PeriodSetupAction.CHANGE -> {
                        fun recheck(row: RoutineEntry): RoutineEntry {
                            if (row.kind != AgendaKind.STUDY || row.lastPeriod <= it.size) return row
                            incomplete = true
                            return row.copy(period = 0, lastPeriod = 0, time = "")
                        }
                        schedule = schedule.map(::recheck)
                        exceptions = exceptions.mapValues { (_, rows) -> rows.map(::recheck) }
                        periodTimes = it
                    }
                }
            })
    }
    val index = selectedRow
    val entry = index?.let(schedule::getOrNull)
    val kind = entry?.kind ?: newKind
    if (kind != null) {
        val closeEditor = { selectedRow = null; newKind = null }
        RoutineEntryEditor(entry, kind, periodCount, singleWeek = editWeek != null,
            maxMeetings = MAX_ROUTINE_ROWS - schedule.size + if (entry == null) 0 else 1,
            onDismiss = closeEditor,
            onApply = { changes ->
                schedule = if (index == null) schedule + changes else schedule.take(index) + changes + schedule.drop(index + 1)
                closeEditor()
            },
            onRemove = index?.let { { schedule = schedule.filterIndexed { i, _ -> i != index }; closeEditor() } })
    }
}


@Composable
private fun RecognitionStatus(onCancel: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically) {
        EaseActivityDots(Modifier.size(18.dp))
        TextButton(onClick = onCancel) { Text("取消识别") }
    }
}
