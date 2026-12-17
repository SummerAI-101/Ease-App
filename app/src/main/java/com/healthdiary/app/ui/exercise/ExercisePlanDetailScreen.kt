package com.healthdiary.app.ui.exercise

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignToggle
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.EaseToast
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.fabColors
import com.healthdiary.app.ui.components.guardedWrite
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.CustomIntensityLevels
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.PlanMode
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.BottomContentPadding
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.theme.InputFieldShape

/** 运动计划详情：编辑计划名、启用停用、按星期/每日增删改运动条目 */
@Composable
fun ExercisePlanDetailScreen(container: AppContainer, navController: NavController, planId: Long) {
    val vm: ExercisePlanViewModel = viewModel { ExercisePlanViewModel(container) }
    val plans by vm.plans.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val metrics by vm.metrics.collectAsStateWithLifecycle()
    val (fabBg, fabFg) = fabColors(container)

    val plan = plans.firstOrNull { it.id == planId }
    if (plan == null) {
        // 首帧 plans 可能仍为初始空列表（数据库加载中）：先占位等待，避免误判计划不存在而退出
        if (plans.isEmpty()) {
            Box(Modifier.fillMaxSize())
        } else {
            // 列表已加载但未找到该计划（已被删除），返回列表
            LaunchedEffect(Unit) { navController.popBackStack() }
        }
        return
    }

    val planItems = items.filter { it.planId == planId }
    val weightKg = metrics.weightKg.takeIf { it > 0f } ?: 60f
    val totalKcal = planItems.sumOf {
        Calculations.exerciseKcal(it.met, weightKg, it.minutes).toDouble()
    }.toFloat()

    var showRename by remember { mutableStateOf(false) }
    var deletePlan by remember { mutableStateOf(false) }
    /**
     * 待删除的运动项目。
     *
     * 原来这里长按 = 直接 `vm.deleteItem`，没有任何确认 —— 而长按是**最容易误触**的手势，
     * 删掉的又是不好重建的排期。改成先弹确认框，框里把「哪一项、哪天、多久」摆出来核对。
     */
    var pendingItemDelete by remember { mutableStateOf<ExercisePlanItemEntity?>(null) }
    var editing by remember { mutableStateOf<ExercisePlanItemEntity?>(null) }
    var addDow by remember { mutableStateOf<Int?>(null) }   // null=关闭；非空=要添加到的星期（每日计划仅作占位）
    val isWeek = plan.mode == PlanMode.WEEK

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        com.healthdiary.app.ui.components.SubPageGlassScroll(
            title = plan.name,
            onBack = { navController.popBackStack() },
            listState = listState,
            actions = {
                IconButton(onClick = { showRename = true }) {
                    Icon(
                        EaseIcons.Edit,
                        "重命名",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        ) { topInset ->
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = BottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item { DesignToggle("启用这份计划", "启用后会在当天安排中显示", plan.isEnabled) { vm.setEnabled(plan, it) } }
                item { Text(PlanMode.label(plan.mode) + " · 预计 " + Format.kcal(totalKcal) + if (isWeek) " kcal/周" else " kcal/天", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item { DesignSection("本周安排", action = { TextButton({ addDow = DateUtils.dayOfWeek(DateUtils.today()) }) { Text("添加项目", fontSize = 11.sp) } }) }
                if (isWeek) {
                    // 一周计划：始终展示全部 7 天，可向任意一天添加 / 增删改当天项目
                    (1..7).forEach { dow ->
                        val dayItems = planItems.filter { it.dayOfWeek == dow }
                        item(key = "d$dow") {
                            DayCard(
                                title = DateUtils.weekdayName(dow),
                                dayItems = dayItems,
                                weightKg = weightKg,
                                onEdit = { editing = it },
                                onDelete = { pendingItemDelete = it },
                                onAdd = { addDow = dow }
                            )
                        }
                    }
                } else {
                    item {
                        DayCard(
                            title = "每日",
                            dayItems = planItems,
                            weightKg = weightKg,
                            onEdit = { editing = it },
                            onDelete = { pendingItemDelete = it },
                            onAdd = { addDow = DateUtils.dayOfWeek(DateUtils.today()) }
                        )
                    }
                }
                item { Text("完成安排才写入专项运动记录 计划本身不计入消耗", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                item { DesignRow(EaseIcons.DeleteOutline, "删除这份计划", "删除前确认 · 已有运动记录保留", danger = true) { deletePlan = true } }

            }
        }

    }

    if (deletePlan) ConfirmDialog(
        title = "删除这份计划？",
        message = "计划安排会移除 · 已经保存的运动记录保留",
        confirmText = "删除",
        danger = true,
        onConfirm = {
            deletePlan = false
            // 删成功才退页：失败留在原地并说明，否则用户会以为计划已经没了
            vm.deletePlan(plan) { ok, msg ->
                if (ok) navController.popBackStack()
                else EaseToast.showError(msg ?: "删除失败 · 请重试")
            }
        },
        onDismiss = { deletePlan = false }
    )

    // 删单项：先确认再落库，失败如实报错（那一行会自己回来）
    pendingItemDelete?.let { item ->
        ConfirmDialog(
            title = "删除这项运动？",
            message = buildString {
                append(item.exerciseName)
                append(" · ")
                append(Format.num(item.minutes, 0))
                append(" 分钟")
                item.dayOfWeek?.let { append(" · ").append(DateUtils.weekdayName(it)) }
                append("\n只影响这份计划的安排，已保存的运动记录不受影响。")
            },
            confirmText = "删除",
            danger = true,
            onConfirm = {
                pendingItemDelete = null
                vm.deleteItem(item) { ok, msg ->
                    if (!ok) EaseToast.showError(msg ?: "删除失败 · 请重试")
                }
            },
            onDismiss = { pendingItemDelete = null }
        )
    }

    if (showRename) {
        RenamePlanDialog(
            current = plan.name,
            onConfirm = {
                vm.renamePlan(plan, it) { ok, msg ->
                    if (ok) showRename = false else EaseToast.showError(msg ?: "保存失败 · 请重试")
                }
            },
            onDismiss = { showRename = false }
        )
    }

    if (editing != null) {
        val target = editing!!
        PlanItemDialog(
            isWeek = isWeek,
            initialDow = target.dayOfWeek,
            initialName = target.exerciseName,
            initialMet = target.met,
            initialMinutes = target.minutes,
            templates = templates,
            title = "编辑运动",
            onConfirm = { dow, name, met, minutes ->
                vm.updateItem(target, dow, name, met, minutes) { ok, msg ->
                    if (ok) editing = null else EaseToast.showError(msg ?: "保存失败 · 请重试")
                }
            },
            onDismiss = { editing = null }
        )
    } else if (addDow != null) {
        PlanItemDialog(
            isWeek = isWeek,
            initialDow = addDow,
            templates = templates,
            title = "添加运动",
            onConfirm = { dow, name, met, minutes ->
                vm.addItem(planId, dow, name, met, minutes) { ok, msg ->
                    if (ok) addDow = null else EaseToast.showError(msg ?: "保存失败 · 请重试")
                }
            },
            onDismiss = { addDow = null }
        )
    }
}

@Composable
private fun DayCard(
    title: String,
    dayItems: List<ExercisePlanItemEntity>,
    weightKg: Float,
    onEdit: (ExercisePlanItemEntity) -> Unit,
    onDelete: (ExercisePlanItemEntity) -> Unit,
    onAdd: () -> Unit
) {
    val swipe = remember { com.healthdiary.app.ui.components.RecordSwipeState() }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        if (dayItems.isEmpty()) Text("自由活动 · 按当天情况调整", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        dayItems.forEach { item ->
            androidx.compose.runtime.key(item.id) {
                com.healthdiary.app.ui.components.RecordSwipeRow(item.id.toString(), swipe, { onDelete(item) }) {
                    DesignRow(EaseIcons.FitnessCenter, item.exerciseName,
                        Format.num(item.minutes, 0) + " 分钟 · " + Format.kcal(Calculations.exerciseKcal(item.met, weightKg, item.minutes)) + " kcal") { onEdit(item) }
                }
            }
        }
        TextButton(onClick = onAdd) { Text("添加安排", fontSize = 11.sp) }
        HorizontalDivider(thickness = .5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    }
}

@Composable
private fun PlanItemRow(
    item: ExercisePlanItemEntity,
    weightKg: Float,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val kcal = Calculations.exerciseKcal(item.met, weightKg, item.minutes)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.exerciseName, style = MaterialTheme.typography.bodyLarge)
            Text("${item.met.toInt()} MET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${Format.num(item.minutes, 0)} 分钟", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text("${Format.kcal(kcal)} kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        IconButton(onClick = onEdit) {
            Icon(EaseIcons.Edit, "编辑", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete) {
            Icon(EaseIcons.DeleteOutline, "删除", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun RenamePlanDialog(current: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重命名计划") },
        text = {
            OutlinedTextField(
                colors = easeFieldColors(),
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = InputFieldShape
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun PlanItemDialog(
    isWeek: Boolean,
    initialDow: Int?,
    templates: List<ExerciseTemplateEntity>,
    initialName: String = "",
    initialMet: Float = 0f,
    initialMinutes: Float = 30f,
    title: String,
    onConfirm: (dayOfWeek: Int?, name: String, met: Float, minutes: Float) -> Unit,
    onDismiss: () -> Unit
) {
    var isCustom by remember { mutableStateOf(initialName.isNotBlank() && templates.none { it.name == initialName }) }
    var selectedTemplate by remember { mutableStateOf(templates.firstOrNull { it.name == initialName }) }
    var customName by remember { mutableStateOf(if (isCustom) initialName else "") }
    var customLevel by remember { mutableStateOf(CustomIntensityLevels.firstOrNull { it.second == initialMet } ?: CustomIntensityLevels[1]) }
    var minutes by remember { mutableStateOf(initialMinutes) }
    var dow by remember { mutableStateOf(initialDow ?: DateUtils.dayOfWeek(DateUtils.today())) }

    val name = if (isCustom) customName.trim() else selectedTemplate?.name ?: ""
    val met = if (isCustom) customLevel.second else selectedTemplate?.met ?: 0f

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isWeek) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((1..7).toList()) { d ->
                            EaseFilterChip(
                                selected = dow == d,
                                onClick = { dow = d },
                                label = { Text(DateUtils.weekdayName(d)) }
                            )
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates) { t ->
                        EaseFilterChip(
                            selected = !isCustom && selectedTemplate?.id == t.id,
                            onClick = {
                                isCustom = false
                                selectedTemplate = t
                            },
                            label = { Text(t.name) }
                        )
                    }
                    item {
                        EaseFilterChip(
                            selected = isCustom,
                            onClick = { isCustom = true; selectedTemplate = null },
                            label = { Text("自定义") }
                        )
                    }
                }

                if (isCustom) {
                    OutlinedTextField(
                        colors = easeFieldColors(),
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("运动名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = InputFieldShape
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CustomIntensityLevels) { level ->
                            EaseFilterChip(
                                selected = customLevel == level,
                                onClick = { customLevel = level },
                                label = { Text("${level.first} ${level.second.toInt()}MET") }
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(EaseIcons.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("运动时长", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Stepper(
                    value = minutes,
                    onValueChange = { minutes = it },
                    step = 5f,
                    min = 5f,
                    max = 300f,
                    suffix = " 分钟"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(if (isWeek) dow else null, name, met, minutes) },
                enabled = name.isNotEmpty() && met > 0f && minutes > 0f
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
