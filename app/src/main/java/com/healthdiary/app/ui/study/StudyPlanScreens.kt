package com.healthdiary.app.ui.study

import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.DesignDateField
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.components.SheetGap
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.theme.BlueSecondary
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyCategory
import com.healthdiary.app.util.StudyStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 学习计划列表 + 增删改。
 *
 * 分类和记录一样存名字；删除计划**不删记录**（`StudyRepository.deletePlan` 先摘关联再删）。
 */
class StudyPlanViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.study

    val plans: StateFlow<List<StudyPlanEntity>> =
        repo.plans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> =
        container.settingsStore.studyCategories
            .map { custom -> (StudyCategory.presets + custom).distinct() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyCategory.presets)

    fun setPaused(plan: StudyPlanEntity, paused: Boolean) {
        viewModelScope.launch {
            try {
                repo.setPlanPaused(plan.id, paused)
                EaseToast.showSuccess(if (paused) "已暂停 · 不再生成待学任务" else "已恢复")
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("操作失败 · 请重试") }
        }
    }

    fun delete(plan: StudyPlanEntity) {
        viewModelScope.launch {
            // 仓库里先摘记录的关联、再删计划：历史学习记录一条都不会丢
            try {
                repo.deletePlan(plan.id)
                EaseToast.showSuccess("已删除计划 · 学习记录都保留着")
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (failure: Exception) { EaseToast.showError("删除失败 · 请重试") }
        }
    }

    /** 保存（新建或编辑）。失败时把原因回给表单，**不关表单** */
    fun save(plan: StudyPlanEntity, editing: Boolean, onResult: (Boolean, String?) -> Unit) {
        val why = when {
            plan.name.isBlank() -> "给计划起个名字吧"
            plan.dailyMinutes <= 0 -> "每日目标时长要大于 0 分钟"
            plan.endDate.isNotBlank() && plan.endDate < plan.startDate -> "结束日期不能早于开始日期"
            plan.repeat == StudyStats.Repeat.CUSTOM && StudyStats.parseDates(plan.customDates).isEmpty() ->
                "自定义重复至少要选一天"
            else -> null
        }
        if (why != null) {
            onResult(false, why)
            return
        }
        viewModelScope.launch {
            val res = runCatching {
                if (editing) repo.updatePlan(plan) else repo.createPlan(plan)
            }
            if (res.isSuccess) {
                EaseToast.showSuccess(if (editing) "已保存" else "计划已创建")
                onResult(true, null)
            } else {
                onResult(false, "保存失败：${res.exceptionOrNull()?.message ?: "未知原因"}")
            }
        }
    }
}

/** 计划列表：进行中 / 已暂停 / 已结束三档，各自独立排布 */
@Composable
fun StudyPlanListScreen(container: AppContainer, navController: NavController) {
    val vm: StudyPlanViewModel = viewModel { StudyPlanViewModel(container) }
    val plans by vm.plans.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<StudyPlanEntity?>(null) }
    var removing by remember { mutableStateOf<StudyPlanEntity?>(null) }
    val today = DateUtils.today()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SubTopBar(
            title = "学习计划",
            onBack = { navController.popBackStack() },
            actions = {
                IconButton(onClick = { navController.navigate(Routes.studyPlanEdit()) }) {
                    Icon(EaseIcons.Add, "新建学习计划")
                }
            }
        )

        if (plans.isEmpty()) {
            EmptyState(icon = EaseIcons.MenuBook, text = "还没有学习计划 · 创建一个目标开始吧")
            return@Column
        }

        val active = plans.filter { it.paused == 0 && !StudyStats.planEnded(it, today) }
        val paused = plans.filter { it.paused == 1 }
        val ended = plans.filter { it.paused == 0 && StudyStats.planEnded(it, today) }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (active.isNotEmpty()) {
                item { StudySectionLabel("进行中") }
                items(active, key = { it.id }) { p ->
                    PlanCard(p, today, onOpen = { menuFor = p })
                }
            }
            if (paused.isNotEmpty()) {
                item { StudySectionLabel("已暂停") }
                items(paused, key = { it.id }) { p -> PlanCard(p, today, onOpen = { menuFor = p }) }
            }
            if (ended.isNotEmpty()) {
                item { StudySectionLabel("已结束 · 记录仍在") }
                items(ended, key = { it.id }) { p -> PlanCard(p, today, onOpen = { menuFor = p }) }
            }
        }
    }

    menuFor?.let { p ->
        PlanActionsSheet(
            plan = p,
            onEdit = { menuFor = null; navController.navigate(Routes.studyPlanEdit(p.id)) },
            onRecords = { menuFor = null; navController.navigate(Routes.studyRecords(p.id)) },
            onTogglePause = { menuFor = null; vm.setPaused(p, p.paused == 0) },
            onDelete = { menuFor = null; removing = p },
            onDismiss = { menuFor = null }
        )
    }

    removing?.let { p ->
        ConfirmDialog(
            title = "删除「${p.name}」？",
            message = "这个计划的学习记录不会被删除：它们会解除关联并保留在统计里" +
                "所以已经学过的时长一分钟都不会少。计划本身无法恢复。",
            confirmText = "删除计划",
            danger = true,
            onConfirm = { vm.delete(p); removing = null },
            onDismiss = { removing = null }
        )
    }
}

@Composable
private fun PlanCard(plan: StudyPlanEntity, today: String, onOpen: () -> Unit) {
    DesignRow(EaseIcons.MenuBook, plan.name,
        plan.category + " · 每日 " + StudyStats.formatMinutes(plan.dailyMinutes) + " · " + StudyStats.Repeat.label(plan.repeat),
        value = if (plan.paused == 1) "已暂停" else if (StudyStats.planEnded(plan, today)) "已结束" else if (StudyStats.planActiveOn(plan, today)) "今天要做" else null) { onOpen() }
}

/** 分类小标签：色块 + 名字。色随名字固定（`StudyCategory.colorOf`） */
@Composable
fun StudyCategoryTag(name: String, modifier: Modifier = Modifier) {
    val color = Color(com.healthdiary.app.util.StudyCategory.colorOf(name))
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(name, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

@Composable
fun StudySectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

/** 计划的操作面板：编辑 / 看记录 / 暂停恢复 / 删除 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanActionsSheet(
    plan: StudyPlanEntity,
    onEdit: () -> Unit,
    onRecords: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(SheetContentPadding) {
            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            SheetGap(8.dp)
            PlanActionRow(if (plan.paused == 1) EaseIcons.PlayCircleOutline else EaseIcons.PauseCircleOutline,
                if (plan.paused == 1) "恢复计划" else "暂停计划", onTogglePause)
            PlanActionRow(EaseIcons.MenuBook, "看这个计划的记录", onRecords)
            PlanActionRow(EaseIcons.Add, "编辑计划", onEdit)
            PlanActionRow(EaseIcons.DeleteOutline, "删除计划", onDelete, danger = true)
            SheetGap(12.dp)
        }
    }
}

@Composable
private fun PlanActionRow(
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 新建 / 编辑学习计划。
 *
 * 表单状态全在本地（`rememberSaveable`），只有「保存」才落库 —— 和这个 App 里
 * 其它编辑页一个路子。计划改名/改目标**不会回改任何历史记录**：
 * 记录里存的是自己那一份快照。
 */
@Composable
fun StudyPlanEditScreen(container: AppContainer, navController: NavController, planId: Long) {
    val vm: StudyPlanViewModel = viewModel { StudyPlanViewModel(container) }
    val categories by vm.categories.collectAsStateWithLifecycle()
    val editing = planId != 0L

    var loaded by remember { mutableStateOf(!editing) }
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableStateOf("") }
    var minutesText by rememberSaveable { mutableStateOf("30") }
    var startDate by rememberSaveable { mutableStateOf(DateUtils.today()) }
    var endDate by rememberSaveable { mutableStateOf("") }
    var repeat by rememberSaveable { mutableStateOf(StudyStats.Repeat.DAILY) }
    var weekdays by rememberSaveable { mutableStateOf("") }
    var customDates by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // 编辑模式：从库里读一次填进表单。**只读一次**（loaded 标记），
    // 否则用户一边打字、Flow 一边把它冲掉
    if (editing && !loaded) {
        LaunchedEffectOnce(planId) {
            container.study.planOnce(planId)?.let { p ->
                name = p.name; category = p.category; goal = p.goal
                minutesText = p.dailyMinutes.toString()
                startDate = p.startDate; endDate = p.endDate
                repeat = p.repeat; weekdays = p.repeatDays; customDates = p.customDates
                note = p.note
            }
            loaded = true
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SubTopBar(if (editing) "编辑计划" else "新建学习计划", onBack = { navController.popBackStack() })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            SheetLabel("计划名称")
            AppTextField(name, { name = it.take(20); error = null }, "例如：英语六级", Modifier.fillMaxWidth())
            SheetGap()

            SheetLabel("学习分类")
            CategoryChips(categories = categories, selected = category, onSelect = { category = it })
            SheetGap()

            SheetLabel("学习目标")
            AppTextField(goal, { goal = it.take(40) }, "这个计划要达成什么", Modifier.fillMaxWidth())
            SheetGap()

            SheetLabel("每日目标时长（分钟）")
            AppTextField(
                minutesText,
                { minutesText = it.filter { c -> c.isDigit() }.take(4); error = null },
                "30",
                suffix = "分钟",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            SheetGap()

            SheetLabel("开始日期")
            DesignDateField(date = startDate, onDateChange = { startDate = it })
            SheetGap()

            SheetLabel("结束日期")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = SheetChipGap) {
                AppChip("不限", endDate.isBlank(), compact = true, onClick = { endDate = "" })
                AppChip("指定", endDate.isNotBlank(), compact = true, onClick = {
                    if (endDate.isBlank()) endDate = DateUtils.addDays(startDate, 30)
                })
            }
            if (endDate.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                DesignDateField(date = endDate, onDateChange = { endDate = it })
            }
            SheetGap()

            SheetLabel("重复周期")
            Row(horizontalArrangement = SheetChipGap) {
                StudyStats.Repeat.all.forEach { r ->
                    AppChip(StudyStats.Repeat.label(r), repeat == r, compact = true, onClick = { repeat = r })
                }
            }
            if (repeat == StudyStats.Repeat.WEEKLY) {
                SheetGap(8.dp)
                val picked = StudyStats.parseWeekdays(weekdays)
                Row(horizontalArrangement = SheetChipGap) {
                    (1..7).forEach { d ->
                        AppChip(
                            listOf("一", "二", "三", "四", "五", "六", "日")[d - 1],
                            d in picked,
                            compact = true,
                            onClick = {
                                val next = if (d in picked) picked - d else picked + d
                                weekdays = next.sorted().joinToString(",")
                            }
                        )
                    }
                }
            }
            if (repeat == StudyStats.Repeat.CUSTOM) {
                SheetGap(8.dp)
                val picked = StudyStats.parseDates(customDates)
                DesignDateField(
                    date = DateUtils.today(),
                    onDateChange = { d ->
                        val next = if (d in picked) picked - d else picked + d
                        customDates = next.sorted().joinToString(",")
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (picked.isEmpty()) "打开日期选择 · 选择一天加入安排"
                    else "已选 ${picked.size} 天：${picked.sorted().joinToString("、") { DateUtils.display(it) }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SheetGap()

            SheetLabel("备注（可选）")
            AppTextField(note, { note = it.take(100) }, "为什么定这个计划", Modifier.fillMaxWidth())

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(16.dp))

            val plan = StudyPlanEntity(
                id = planId,
                name = name.trim(),
                category = category,
                goal = goal.trim(),
                dailyMinutes = minutesText.toIntOrNull() ?: 0,
                startDate = startDate,
                endDate = endDate,
                repeat = repeat,
                repeatDays = weekdays,
                customDates = customDates,
                note = note.trim()
            )
            EasePrimaryButton(
                onClick = {
                    vm.save(plan, editing) { ok, why ->
                        if (ok) navController.popBackStack() else error = why
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (editing) "保存修改" else "创建计划", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** 只在 key 第一次进入时跑一次。编辑页用它把库里的值填进表单 */
@Composable
private fun LaunchedEffectOnce(key: Any, block: suspend () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(key) { block() }
}

/** 供首页/统计页复用的小色点 */
@Composable
fun StudyDot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

/** 蓝色作为知行模块的主色（技能卡/进度条），与全局蓝一致 */
val StudyAccent: Color get() = BlueSecondary
