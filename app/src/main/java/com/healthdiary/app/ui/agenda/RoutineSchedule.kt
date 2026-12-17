package com.healthdiary.app.ui.agenda

import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.RoutineContext
import com.healthdiary.app.data.RoutineEntry
import com.healthdiary.app.data.RoutineTimetable
import com.healthdiary.app.data.agendaClock
import com.healthdiary.app.data.agendaSlot
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Free-form schedule context; never interpreted as assistant instructions. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RoutineSchedule(container: AppContainer, date: String) {
    val prefs = remember(container) { RoutineContext.preferences(container.appContext) }
    val account by container.settingsStore.localOwner.collectAsState(initial = null)
    val email = account
    val readOnly by container.readOnly.collectAsState()
    val key = "routine_" + email
    var text by remember(key) { mutableStateOf(prefs.getString(key, "").orEmpty()) }
    var visible by remember(key) { mutableStateOf(prefs.getBoolean(key + "_visible", false)) }
    var allowAi by remember(key) { mutableStateOf(prefs.getBoolean(key + "_allow_ai", false)) }
    var savedText by remember(key) { mutableStateOf(text) }
    var savedVisible by remember(key) { mutableStateOf(visible) }
    var photoDate by remember(key) { mutableStateOf<String?>(null) }
    var editorTable by remember(key) { mutableStateOf<RoutineTimetable?>(null) }
    var editorWeek by remember(key) { mutableStateOf<Int?>(null) }
    var editorEntry by remember(key) { mutableStateOf<Int?>(null) }
    var showLibrary by remember(key) { mutableStateOf(false) }
    var selectedTable by remember(key) { mutableStateOf<String?>(null) }
    var selectedWeek by remember(key) { mutableIntStateOf(1) }
    var deletingTable by remember(key) { mutableStateOf<RoutineTimetable?>(null) }
    var tables by remember(key) { mutableStateOf(emptyList<RoutineTimetable>()) }
    var editing by remember(key) { mutableStateOf(false) }
    var importing by remember(key) { mutableStateOf(false) }
    var saving by remember(key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(email) {
        if (email != null) tables = withContext(Dispatchers.IO) {
            runCatching { RoutineContext.read(prefs, email) }.getOrDefault(emptyList())
        }
    }
    fun openEditor(table: RoutineTimetable? = null, week: Int? = null, entry: Int? = null) {
        editorTable = table
        editorWeek = week
        editorEntry = entry
        photoDate = date
    }
    fun openTable(table: RoutineTimetable) {
        selectedTable = table.id
        selectedWeek = table.weekOf(LocalDate.parse(date)).coerceIn(1, table.weekCount)
    }
    suspend fun copyToAgenda(table: RoutineTimetable) {
        check(!container.readOnly.first()) { "当前为只读状态" }
        check(container.settingsStore.localOwner.first() == email) { "请重新打开课表" }
        val count = container.repository.copyRoutineToAgenda(table)
        EaseToast.showSuccess(if (count > 0) "已复制 $count 条到今日行程" else "没有可新增的带时间事项")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !readOnly) scope.launch {
            importing = true
            try {
                val content = withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        com.healthdiary.app.util.readRoutineText(it)
                    } ?: error("文件无法打开")
                }
                if (editing && !readOnly) text = content
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { EaseToast.showError("读取失败 请选择不超过两万字的文本、CSV或日历文件") }
            finally { importing = false }
        }
    }

    DesignRow(EaseIcons.Today, "课程表 / 排班 / 行程",
        if (tables.isEmpty()) "从照片导入课表或排班" else "${tables.size} 张表 · 按自然周查看") {
        if (email == null) return@DesignRow
        if (tables.isEmpty() && !readOnly) openEditor() else showLibrary = true
    }
    val viewed = tables.firstOrNull { it.id == selectedTable }
    if (email != null && photoDate != null) {
        val anchor = checkNotNull(photoDate)
        AgendaPhotoImport(container, anchor, onDismiss = { photoDate = null },
            existing = editorTable, editWeek = editorWeek, initialSelection = editorEntry,
            onOpenText = if (editorTable == null) {
                {
                    photoDate = null
                    text = savedText
                    visible = savedVisible
                    allowAi = prefs.getBoolean(key + "_allow_ai", false)
                    editing = true
                }
            } else null,
            onSave = { table, copy ->
                check(container.settingsStore.localOwner.first() == email) { "请重新打开课表" }
                tables = withContext(Dispatchers.IO) {
                    RoutineContext.save(prefs, email, table)
                    RoutineContext.read(prefs, email)
                }
                showLibrary = true
                if (selectedTable != table.id) openTable(table)
                else selectedWeek = selectedWeek.coerceIn(1, table.weekCount)
                if (copy) {
                    try {
                        copyToAgenda(table)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        EaseToast.showError("表已保存 复制到今日行程失败 可从表内重试")
                    }
                } else EaseToast.showSuccess("已保存")
            })
    } else if (showLibrary && !editing) {
        if (viewed != null) {
            RoutineWeekPreview(container, viewed, selectedWeek.coerceIn(1, viewed.weekCount), { selectedWeek = it }, !readOnly && !saving,
                onDismiss = { selectedTable = null },
                onEditWeek = { openEditor(viewed, it) },
                onEditTable = { openEditor(viewed) },
                onEditEntry = { week, entry ->
                    val singleWeek = week in viewed.exceptions
                    val source = if (singleWeek) viewed.entriesIn(week) else viewed.rows
                    openEditor(viewed, week.takeIf { singleWeek }, source.indexOf(entry).takeIf { it >= 0 })
                },
                onComplete = { occurrence, checked ->
                    if (!saving) {
                        saving = true
                        scope.launch {
                            try {
                                check(container.settingsStore.localOwner.first() == email)
                                container.repository.setRoutineOccurrenceDone(occurrence, checked)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                EaseToast.showError("更新完成状态失败 请重试")
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                onCopy = {
                    if (!saving) {
                        saving = true
                        scope.launch {
                            try { copyToAgenda(viewed) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (e: Exception) { EaseToast.showError(e.message ?: "复制失败，请重试") }
                            finally { saving = false }
                        }
                    }
                },
                onDelete = { deletingTable = viewed })
        } else AppBottomSheet(onDismiss = { showLibrary = false }, scrollable = true) {
            SheetHeader("课程表 / 排班 / 行程") { showLibrary = false }
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                tables.forEach { table ->
                    DesignRow(EaseIcons.CalendarMonth, table.name,
                        "${table.firstMonday} 至 ${table.lastSunday}") { openTable(table) }
                }
                if (!readOnly) EaseSecondaryButton("导入照片或手动添加", { openEditor() }, Modifier.fillMaxWidth())
            }
        }
    }
    if (savedVisible && savedText.isNotBlank()) Text(savedText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
    if (editing) AppBottomSheet(onDismiss = { if (!saving && !importing) editing = false }, scrollable = true,
        dismissOnBackPress = !saving && !importing, dismissOnClickOutside = !saving && !importing) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SheetHeader("文字与文件安排", { if (!saving && !importing) editing = false })
        Text("写下日期、时间和事项 或从文件导入 安排保存在本机 你可以单独选择展示与 AI 使用",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(text, { text = it.take(20000) }, label = { Text("粘贴课程表、排班表或行程") }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp), minLines = 5, maxLines = 8, enabled = !saving && !importing)
        TextButton(onClick = { picker.launch(arrayOf("text/plain", "text/csv", "text/calendar")) }, enabled = !importing && !saving) { Text("导入文本 / CSV / 日历文件") }
        DesignToggle("在行程页显示", "控制页面展示，不会自动授权 AI 使用", visible, { visible = it })
        DesignToggle("允许小易通过 AI 服务使用安排", "开启后发送至设置中的 AI 服务；可随时关闭", allowAi, { allowAi = it })
        EasePrimaryButton("保存安排", {
            if (readOnly || importing || saving) return@EasePrimaryButton
            saving = true
            val draftText = text
            val draftVisible = visible
            val draftAllowAi = allowAi
            scope.launch {
                try {
                    val success = withContext(Dispatchers.IO) {
                        prefs.edit().putString(key, draftText).putBoolean(key + "_visible", draftVisible)
                            .putBoolean(key + "_allow_ai", draftAllowAi).commit()
                    }
                    if (success) {
                        savedText = draftText; savedVisible = draftVisible
                        editing = false
                        EaseToast.showSuccess("已保存日常安排")
                    } else EaseToast.showError("保存失败 请重试")
                } finally { saving = false }
            }
        }, enabled = !saving && !importing && !readOnly, modifier = Modifier.fillMaxWidth())
        }
    }
    deletingTable?.let { table ->
        ConfirmDialog("删除「${table.name}」？", "这张表将从课表列表和小易的参考资料中移除。",
            confirmText = "删除", danger = true, onConfirm = {
                if (!saving && !readOnly && email != null) {
                    saving = true
                    scope.launch {
                        try {
                            check(container.settingsStore.localOwner.first() == email)
                            tables = withContext(Dispatchers.IO) {
                                RoutineContext.delete(prefs, email, table.id)
                                RoutineContext.read(prefs, email)
                            }
                            selectedTable = null
                            deletingTable = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            EaseToast.showError("删除失败 请重试")
                        } finally {
                            saving = false
                        }
                    }
                }
            }, onDismiss = { if (!saving) deletingTable = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineWeekPreview(
    container: AppContainer, table: RoutineTimetable, week: Int, onWeekChange: (Int) -> Unit, canEdit: Boolean, onDismiss: () -> Unit,
    onEditWeek: (Int) -> Unit, onEditTable: () -> Unit, onEditEntry: (Int, RoutineEntry) -> Unit,
    onComplete: (AgendaItemEntity, Boolean) -> Unit, onCopy: () -> Unit, onDelete: () -> Unit
) {
    val monday = table.mondayOf(week)
    val rows = remember(table, week) { table.entriesIn(week) }
    val scheduled = remember(table, week) { rows.map { table.agendaEntry(week, it) } }
    val clock = remember { agendaClock() }
    val now by clock.collectAsState(initial = java.time.LocalDateTime.now())
    val savedAgenda by remember(container, monday) {
        container.repository.agendaItemDao.observeByRange(monday.toString(), monday.plusDays(6).toString())
    }.collectAsState(initial = emptyList())
    val manuallyCompleted = remember(savedAgenda) {
        savedAgenda.filter { it.source == AgendaPlan.SOURCE_CUSTOM && it.hidden == 0 && it.done == 1 }
            .mapTo(mutableSetOf()) { it.agendaSlot() }
    }
    val completed = remember(scheduled, manuallyCompleted, now) {
        scheduled.indices.filterTo(mutableSetOf()) { index ->
            scheduled[index]?.let { it.agendaSlot() in manuallyCompleted || AgendaPlan.routineFinished(it, now) } == true
        }
    }
    val view = LocalView.current
    var selectedEntry by remember(table, week) { mutableIntStateOf(-1) }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        SheetHeader(table.name, onDismiss)
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(onClick = { onWeekChange(week - 1) }, enabled = week > 1) { Text("上一周") }
                Text("第 $week / ${table.weekCount} 周", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { onWeekChange(week + 1) }, enabled = week < table.weekCount) { Text("下一周") }
            }
            Text("$monday 至 ${monday.plusDays(6)}", style = MaterialTheme.typography.bodySmall)
            if (canEdit) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { onEditWeek(week) }) { Text("编辑本周") }
                TextButton(onClick = onEditTable) { Text("编辑整张表") }
            }
            if (rows.isEmpty()) {
                Text("这一周没有安排", modifier = Modifier.padding(vertical = 12.dp))
            } else {
                RoutineWeekGrid(rows.map { it.copy(time = table.startOf(it)) }, monday, periodTimes = table.periodTimes,
                    completed = completed,
                    onEntry = { selectedEntry = if (selectedEntry == it) -1 else it })
                rows.getOrNull(selectedEntry)?.let { row ->
                    Text(row.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
                    val time = listOf(table.startOf(row), table.endOf(row)).filter(String::isNotBlank).joinToString("–")
                    Text(
                        listOf("周${ROUTINE_WEEKDAYS[row.day]}", row.periodLabel, time.ifBlank { "时间待定" }, row.room, row.note)
                            .filter(String::isNotBlank).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    val occurrence = scheduled[selectedEntry]
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (occurrence != null) {
                            val finishedByTime = AgendaPlan.routineFinished(occurrence, now)
                            val done = selectedEntry in completed
                            TextButton(
                                enabled = canEdit && !finishedByTime,
                                onClick = {
                                    performSelectionTick(view)
                                    onComplete(occurrence, !done)
                                }
                            ) {
                                if (done) {
                                    Icon(EaseIcons.Check, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(if (done) "已完成" else "标记完成")
                            }
                        }
                        if (canEdit) TextButton(onClick = { onEditEntry(week, row) }) { Text("编辑事项") }
                    }
                }
            }
            if (canEdit) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onCopy, enabled = (table.rows + table.exceptions.values.flatten())
                    .any { table.startOf(it).isNotBlank() }) { Text("复制到今日行程") }
                TextButton(onClick = onDelete) { Text("删除这张表") }
            }
        }
    }
}
