package com.healthdiary.app.ui.agenda

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.AgendaTaskEntity
import com.healthdiary.app.data.entity.MedicineEntity
import com.healthdiary.app.data.entity.MedicineLogEntity
import com.healthdiary.app.ui.components.*
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.icons.EaseIcons
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicineScreen(container: AppContainer, navController: NavController) {
    val repo = container.repository
    val medicines by remember(repo) { repo.agendaTaskDao.observeMedicines() }.collectAsState(initial = emptyList())
    val logs by remember(repo) { repo.agendaTaskDao.observeMedicineLogs() }.collectAsState(initial = emptyList())
    val notificationsEnabled by container.settingsStore.reminderEnabled.collectAsState(initial = false)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<MedicineEntity?>(null) }
    var editing by remember { mutableStateOf<MedicineEntity?>(null) }
    var editingReference by remember { mutableStateOf<MedicineInformation?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var scheduling by remember { mutableStateOf(false) }
    var currentMedicine by remember { mutableStateOf<MedicineEntity?>(null) }
    var delete by remember { mutableStateOf<MedicineEntity?>(null) }
    var deleteLog by remember { mutableStateOf<MedicineLogEntity?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun save(action: suspend () -> Unit, done: () -> Unit) {
        if (busy || container.readOnly.value) return
        busy = true
        scope.launch {
            try {
                check(!container.readOnly.first()) { "当前为只读状态" }
                action()
                done()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { EaseToast.showError(e.message ?: "保存失败") }
            finally { busy = false }
        }
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.tool_medicine),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        EaseLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 24.dp + navBottom)
        ) {
            item(key = "medicine_segments") {
                DesignSegments(listOf("我的用药", "用药记录"), tab, { tab = it })
                Spacer(Modifier.height(12.dp))
            }
            if (tab == 0) {
                item {
                    EasePrimaryButton("添加药物", onClick = guardedWrite(container) { choosing = true },
                        modifier = Modifier.fillMaxWidth())
                }
                if (medicines.isEmpty()) item {
                    Text("还没有添加药物", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium)
                }
                items(medicines, key = { it.id }) { medicine ->
                    val information = medicineInformation(medicine.name)
                    val title = information?.takeIf { it.name == medicine.name }?.displayName ?: medicine.name
                    DesignRow(EaseIcons.LocalPharmacy, title,
                        medicine.strength) {
                        selected = medicine
                    }
                }
            } else {
                if (logs.isEmpty()) item { Text("还没有用药记录", Modifier.padding(top = 16.dp)) }
                items(logs, key = { it.id }) { log ->
                    DesignRow(EaseIcons.CheckCircle, log.name,
                        listOf("${log.date} ${log.timeHhmm}", log.strength, log.amount)
                            .filter { it.isNotBlank() }.joinToString(" · ")) {
                        if (!container.readOnly.value) deleteLog = log
                    }
                }
            }
        }
    }
    if (choosing) {
        var search by rememberSaveable { mutableStateOf("") }
        val groups = medicinePresets.mapValues { (_, presets) -> presets.filter { it.matches(search.trim()) } }
            .filterValues { it.isNotEmpty() }
        AppBottomSheet(onDismiss = { choosing = false }) {
            SheetHeader("添加药物", { choosing = false })
            AppTextField(search, { search = it.take(80) }, "搜索学名、常用名或品牌",
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 6.dp), leadingIcon = EaseIcons.Search)
            EaseLazyColumn(Modifier.weight(1f, fill = false).imePadding(),
                contentPadding = PaddingValues(horizontal = 20.dp)) {
                groups.forEach { (category, presets) ->
                    item { DesignSection(category) }
                    items(presets, key = { it.name }) { preset ->
                        DesignRow(EaseIcons.LocalPharmacy, preset.displayName) {
                            choosing = false
                            editingReference = preset
                            editing = MedicineEntity(name = preset.name, category = category,
                                strength = preset.referencePack?.strength.orEmpty(),
                                instructions = preset.referencePack?.note.orEmpty())
                        }
                    }
                }
                if (groups.isEmpty()) item { Text("没有匹配的药物", Modifier.padding(vertical = 20.dp)) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 20.dp))
            DesignRow(EaseIcons.EditNote, "手动填写药品", "按药盒或输液单记录",
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
                choosing = false
                editingReference = null
                editing = MedicineEntity(name = search.trim(), category = "自定义", strength = "", instructions = "")
            }
        }
    }
    editing?.let { medicine ->
        var name by remember(medicine.id) { mutableStateOf(medicine.name) }
        var strength by remember(medicine.id) { mutableStateOf(medicine.strength) }
        var instructions by remember(medicine.id) { mutableStateOf(medicine.instructions) }
        val information = medicineInformation(name)
        val reference = editingReference?.referencePack
        AppBottomSheet(onDismiss = { if (!busy) editing = null }, scrollable = true) {
            MedicineTitle(information?.takeIf { it.name == name }?.displayName ?: name.ifBlank { "手动填写药品" }, information)
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                information?.let { MedicineDescription(it) }
                if (reference != null) {
                    Text("参考包装 · ${reference.label}\n请按手中的药盒或处方核对规格和备注。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppTextField(name, { value ->
                    name = value.take(80)
                    if (reference != null && medicineInformation(name) != editingReference) {
                        if (strength == reference.strength) strength = ""
                        if (instructions == reference.note) instructions = ""
                        editingReference = null
                    }
                }, "药品名称")
                AppTextField(strength, { strength = it.take(80) }, "包装规格（剂型、含量或浓度）")
                AppTextField(instructions, { instructions = it.take(160) }, "处方或说明书上的用药备注（选填）")
                EasePrimaryButton("保存到我的用药", onClick = {
                    val updated = medicine.copy(name = name.trim(), strength = strength.trim(),
                        instructions = instructions.trim())
                    save({ repo.saveMedicine(updated) }, { editing = null; selected = updated })
                }, modifier = Modifier.fillMaxWidth(), enabled = !busy && name.isNotBlank() && strength.isNotBlank())
            }
        }
    }
    selected?.let { medicine ->
        val information = medicineInformation(medicine.name)
        val infusion = information?.recordingOnly == true || medicine.category == "输液记录"
        AppBottomSheet(onDismiss = { selected = null }, scrollable = true) {
            MedicineTitle(information?.takeIf { it.name == medicine.name }?.displayName ?: medicine.name, information)
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(medicine.strength, style = MaterialTheme.typography.titleSmall)
                information?.let { MedicineDescription(it) }
                if (medicine.instructions.isNotBlank()) {
                    DesignSection("用药备注")
                    Text(medicine.instructions, style = MaterialTheme.typography.bodyMedium)
                }
                if (!infusion) EasePrimaryButton("加入今日行程提醒", modifier = Modifier.fillMaxWidth(), onClick = guardedWrite(container) {
                    currentMedicine = medicine; scheduling = true; selected = null
                })
                DesignRow(EaseIcons.CheckCircle, if (infusion) "记一次输液" else "记一次用药", onClick = guardedWrite(container) {
                    currentMedicine = medicine; recording = true; selected = null
                })
                Row {
                    TextButton(onClick = guardedWrite(container) {
                        editingReference = null
                        editing = medicine; selected = null
                    }) { Text("编辑用药资料") }
                    TextButton(onClick = guardedWrite(container) {
                        delete = medicine; selected = null
                    }) { Text("移除用药") }
                }
            }
        }
    }
    val activeMedicine = currentMedicine
    if ((recording || scheduling) && activeMedicine != null) {
        val isRecording = recording
        val infusion = medicineInformation(activeMedicine.name)?.recordingOnly == true || activeMedicine.category == "输液记录"
        var amount by remember(activeMedicine.id, isRecording) { mutableStateOf("") }
        var time by remember(activeMedicine.id, isRecording) {
            mutableStateOf(if (isRecording) DateUtils.hhmm(System.currentTimeMillis()) else "")
        }
        var repeat by remember(activeMedicine.id) { mutableIntStateOf(0) }
        val today = LocalDate.now()
        var start by remember(activeMedicine.id, isRecording) { mutableStateOf(today.toString()) }
        val parsedStart = remember(start) { runCatching { LocalDate.parse(start) }.getOrNull() }
        val validDate = start.length == 10 && parsedStart != null &&
            (if (isRecording) parsedStart <= today else parsedStart >= today)
        fun close() { recording = false; scheduling = false; currentMedicine = null }
        AppBottomSheet(onDismiss = { if (!busy) close() }, scrollable = true) {
            SheetHeader(if (isRecording) { if (infusion) "记录输液" else "记录用药" } else "用药提醒", { if (!busy) close() })
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${activeMedicine.name} · ${activeMedicine.strength}")
                AppTextField(start, { start = it.take(10) }, if (isRecording) "用药日期（YYYY-MM-DD）" else "开始日期（YYYY-MM-DD）")
                AppTextField(time, { time = it.take(5) }, "时间（HH:mm）")
                if (isRecording) AppTextField(amount, { amount = it.take(80) }, if (infusion) "输液单上的实际用量" else "实际用量")
                else {
                    DesignSegments(listOf("每天", "每周"), repeat, { repeat = it })
                    if (!notificationsEnabled) TextButton(onClick = { close(); navController.navigate(Routes.SETTINGS_REMINDERS) }) {
                        Text("提醒通知已关闭 · 去开启")
                    }
                }
                EasePrimaryButton(if (isRecording) "保存记录" else "添加提醒", onClick = {
                    save({
                        if (isRecording) repo.recordMedicine(MedicineLogEntity(medicineId = activeMedicine.id,
                            name = activeMedicine.name, strength = activeMedicine.strength,
                            amount = amount.trim(), date = start, timeHhmm = time))
                        else repo.addMedicineReminder(activeMedicine, start, time, repeat == 1)
                    }, {
                        if (isRecording) tab = 1
                        else EaseToast.showSuccess("已加入今日行程")
                        close()
                    })
                }, modifier = Modifier.fillMaxWidth(), enabled = !busy && validDate && AgendaPlan.minutesOf(time) != null &&
                    (!isRecording || amount.isNotBlank()))
            }
        }
    }
    delete?.let { medicine ->
        ConfirmDialog("移除「${medicine.name}」？", "同时移除它的提醒，已记录的用药仍可查看。",
            confirmText = "移除", danger = true, onConfirm = {
                save({ repo.deleteMedicine(medicine) }, { delete = null })
            }, onDismiss = { if (!busy) delete = null })
    }
    deleteLog?.let { log ->
        ConfirmDialog("删除这条用药记录？", "${log.name} · ${log.date} ${log.timeHhmm}",
            confirmText = "删除", danger = true, onConfirm = {
                save({ repo.deleteMedicineRecord(log) }, { deleteLog = null })
            }, onDismiss = { if (!busy) deleteLog = null })
    }
}

@Composable
private fun MedicineTitle(name: String, information: MedicineInformation?) {
    if (information == null) {
        SheetHeader(name) {}
        return
    }
    SheetHeaderWithAction(name) {
        MedicineSourceButton("查看药品资料", information.source)
    }
}

@Composable
private fun MedicineDescription(information: MedicineInformation) {
    Text(information.description, style = MaterialTheme.typography.bodyMedium)
    information.clinicalReference?.let { MedicineSourceButton(it.label, it.url) }
}

@Composable
private fun MedicineSourceButton(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = {
        runCatching { uriHandler.openUri(url) }
            .onFailure { EaseToast.showError("暂时无法打开参考资料") }
    }) { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
}

@Composable
internal fun RecurringTaskList(container: AppContainer) {
    val repo = container.repository
    val tasks by remember(repo) { repo.agendaTaskDao.observeTasks() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val readOnly by container.readOnly.collectAsState()
    var deleting by remember { mutableStateOf<AgendaTaskEntity?>(null) }
    fun write(action: suspend () -> Unit) {
        if (readOnly) return
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { EaseToast.showError(e.message ?: "保存失败") }
        }
    }
    if (tasks.isNotEmpty()) {
        DesignSection("重复计划与用药提醒")
        tasks.forEach { task ->
            val day = DateUtils.weekdayName(DateUtils.dayOfWeek(task.startDate))
            DesignToggle(task.title, "${if (task.weekly) "每$day" else "每天"} ${task.timeHhmm} · ${if (task.enabled) "运行中" else "已暂停"}",
                task.enabled, { enabled -> write { repo.agendaTaskDao.setEnabled(task.id, enabled) } })
            TextButton(enabled = !readOnly, onClick = { deleting = task }) { Text("删除自动任务") }
        }
    }
    deleting?.let { task ->
        ConfirmDialog("删除「${task.title}」？", "以后将停止生成此任务和发送提醒。",
            confirmText = "删除", danger = true,
            onConfirm = { write { repo.deleteAgendaTask(task); deleting = null } },
            onDismiss = { deleting = null })
    }
}
