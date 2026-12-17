@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.study

import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.RollingNumber
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.ui.BottomContentPadding
import com.healthdiary.app.ui.components.SheetContentPadding
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyStats

/** `pickedPlanId` 的「用户还没选过」哨兵。用 -1 而不是 0，因为 0 是「自由学习」这个**真实选择** */
private const val NO_PICK = -1L

/**
 * 知行首页。
 *
 * 自上而下**只有三块**（2026-10-09 重做）：标题栏 → 计时卡片 → 今日学习任务 → 最近学习记录。
 * 移走的部分：「快捷操作」「今日/目标/完成率三列」「近 7 天图表」「底部小字」全部搬去统计页；
 * 「正在学习中」那一行也删了 —— 它和计时卡片讲的是同一件事。
 *
 * ⚠️ **这一页不自己挂秒表**：计时中那一段由 `s.liveSeconds` 每秒推上来，
 * 今天总时长/百分比/任务进度全都从它派生。各挂一个 tick 的话，
 * 秒表和下面那几个数字会各走各的。
 */
@Composable
fun StudyHomeScreen(container: AppContainer, navController: NavController) {
    val vm: StudyViewModel = viewModel { StudyViewModel(container) }
    val s by vm.state.collectAsStateWithLifecycle()
    val allPlans by vm.plans.collectAsStateWithLifecycle()

    var timerSettings by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var planMenuOpen by remember { mutableStateOf(false) }
    /**
     * 还没开始时选中的计划。**-1 = 用户还没选过**，这时默认落在今天的第一个计划上
     * （有目标可看），而不是「自由学习」—— 否则一进页面就是「未设目标」，
     * 明明有目标却像没设。用户显式选过（含选「自由学习」= 0）之后就一直是他的选择。
     */
    var pickedPlanId by remember { mutableLongStateOf(NO_PICK) }

    val timer = s.timer
    val activePlanId = timer?.planId
        ?: pickedPlanId.takeIf { it != NO_PICK }
        ?: s.todayPlans.firstOrNull()?.plan?.id
        ?: 0L
    val currentPlanName = allPlans.firstOrNull { it.id == activePlanId }?.name
        ?: stringResource(R.string.study_free_study)

    /**
     * 计时器关联的那个计划**今天的目标**。0 = 自由学习 / 计划没设目标。
     *
     * 从 `todayPlans` 里找而不是从 `plans` 里找：面板要的是「今天打算学多久」，
     * 一个暂停了的计划即使还躺在库里，今天的目标也不该算进来。
     */
    val timerProgress = timer?.planId
        ?.takeIf { it != 0L }
        ?.let { id -> s.todayPlans.firstOrNull { it.plan.id == id } }

    /**
     * 卡片要展示进度的那个计划：计时中就是计时器关联的那个，
     * 没在计时就是胶囊里选中的那个。null = 自由学习 / 不在今天的清单里。
     */
    val planProgress = timerProgress
        ?: s.todayPlans.firstOrNull { it.plan.id == activePlanId }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    com.healthdiary.app.ui.components.ScrollingGlassHeader(
        state = listState,
        minimumHeight = 58.dp,
        heading = {
            StudyTopBar(
                title = stringResource(R.string.tool_study),
                onBack = { navController.popBackStack() },
                actions = {
                    StudyCircleIconButton(EaseIcons.BarChart, stringResource(R.string.study_stats)) {
                        navController.navigate(Routes.STUDY_STATS)
                    }
                    Spacer(Modifier.width(8.dp))
                    StudyCircleIconButton(
                        EaseIcons.NotificationsNone,
                        stringResource(R.string.study_reminder)
                    ) {
                        navController.navigate(Routes.STUDY_REMINDER)
                    }
                }
            )
        }
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = StudyContentInset, end = StudyContentInset, top = topInset,
                bottom = BottomContentPadding + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- ① 计时卡片 ----
            item {
                val colors = MaterialTheme.colorScheme
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.primaryContainer.copy(alpha = .55f))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("今天已专注", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                        if (s.streak > 0) {
                            StudyBadge(stringResource(R.string.study_streak_pill, s.streak), Modifier.padding(start = 8.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                            RollingNumber(
                                s.todayMinutes.toDouble(), DateUtils.today(), { it.toInt().toString() },
                                style = MaterialTheme.typography.displaySmall
                            )
                            Text(" 分钟", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 7.dp), color = colors.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                if (timer != null) navController.navigate(Routes.STUDY_TIMER)
                                else vm.startTimer(activePlanId, allPlans.firstOrNull { it.id == activePlanId }?.name.orEmpty()) {
                                    navController.navigate(Routes.STUDY_TIMER)
                                }
                            }
                        ) {
                            Box(
                                Modifier.size(40.dp).background(colors.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(EaseIcons.PlayArrow, "进入计时", tint = colors.onPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    TextButton(
                        onClick = { timerSettings = true },
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        Text(
                            if (timer == null) "当前计划：$currentPlanName" else "查看当前计时",
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(EaseIcons.KeyboardArrowDown, null, modifier = Modifier.padding(start = 4.dp).size(16.dp))
                    }
                }
            }

            // ---- ② 今日学习任务 ----
            item {
                StudySectionHeader(
                    title = stringResource(R.string.study_today_tasks),
                    trailing = {
                        Box {
                            StudyPlusButton(
                                description = stringResource(R.string.study_today_tasks),
                                size = 30.dp,
                                iconSize = 14.dp
                            ) { menuOpen = true }
                            StudyDropdown(
                                expanded = menuOpen,
                                onDismiss = { menuOpen = false }
                            ) {
                                StudyDropdownItem(
                                    stringResource(R.string.study_menu_new_plan),
                                    icon = EaseIcons.Add
                                ) {
                                    menuOpen = false
                                    navController.navigate(Routes.studyPlanEdit())
                                }
                                StudyDropdownItem(
                                    stringResource(R.string.study_menu_log_record),
                                    icon = EaseIcons.MenuBook
                                ) {
                                    menuOpen = false
                                    // ⚠️ new=1 是字符串。改成 NavType.BoolType 的话 `?new=1` 会被
                                    // 解析成 false，表单不弹而且**一点报错都没有**
                                    navController.navigate(Routes.STUDY_RECORDS + "?new=1")
                                }
                                StudyDropdownItem(
                                    stringResource(R.string.study_menu_timer_no_plan),
                                    icon = EaseIcons.PlayArrow
                                ) {
                                    menuOpen = false
                                    pickedPlanId = 0L
                                    vm.startTimer(0L, "") {
                                        navController.navigate(Routes.STUDY_TIMER)
                                    }
                                }
                            }
                        }
                    }
                )
            }
            if (s.todayPlans.isEmpty()) {
                item { StudyEmptyHint(stringResource(R.string.study_no_plan_yet)) }
            } else {
                item {
                    Column {
                        s.todayPlans.forEachIndexed { index, progress ->
                            if (index > 0) StudyRowDivider()
                            StudyTaskRow(
                                state = s,
                                progress = progress,
                                beingTimed = timer != null && timer.planId == progress.plan.id,
                                onStart = {
                                    vm.startTimer(progress.plan.id, progress.plan.name) {
                                        navController.navigate(Routes.STUDY_TIMER)
                                    }
                                },
                                onOpenTimer = { navController.navigate(Routes.STUDY_TIMER) }
                            )
                        }
                    }
                }
            }

            // ---- ③ 最近学习记录（只放 3 条，完整清单在记录页）----
            item {
                StudySectionHeader(
                    title = stringResource(R.string.study_recent_records),
                    action = stringResource(R.string.study_see_all),
                    actionChevron = true,
                    onAction = { navController.navigate(Routes.STUDY_RECORDS) }
                )
            }
            item {
                if (s.recent.isEmpty()) {
                    StudyEmptyHint(stringResource(R.string.study_recent_empty))
                } else {
                    Column {
                        s.recent.take(3).forEachIndexed { index, record ->
                            if (index > 0) StudyRowDivider()
                            StudyRecordRow(
                                record = record,
                                // 首页混着好几天，非今天的要自己带上日期
                                showDate = record.date != DateUtils.today(),
                                onClick = { navController.navigate(Routes.STUDY_RECORDS) }
                            )
                        }
                    }
                }
            }
            item {
                DesignRow(EaseIcons.MenuBook, "学习计划", "管理目标、重复日期和暂停状态") { navController.navigate(Routes.STUDY_PLANS) }
                DesignRow(EaseIcons.BarChart, "学习统计与日历", "看看一段时间的积累") { navController.navigate(Routes.STUDY_STATS) }
                DesignRow(EaseIcons.NotificationsNone, "学习提醒", "每日时间与计划截止提醒") { navController.navigate(Routes.STUDY_REMINDER) }
            }

        }
    }

    if (timerSettings) AppBottomSheet({ timerSettings = false }, scrollable = true) {
        SheetHeader("计时与计划", { timerSettings = false })
        StudyTimerPanel(
            state = s,
            planName = currentPlanName,
            planMenuEnabled = timer == null,
            planMenuOpen = planMenuOpen,
            onPlanMenuOpen = { if (timer == null) planMenuOpen = true },
            onPlanMenuDismiss = { planMenuOpen = false },
            menuPlans = s.todayPlans.map { it.plan },
            pickedPlanId = activePlanId,
            onPickPlan = {
                pickedPlanId = it
                planMenuOpen = false
            },
            planProgress = planProgress,
            onStart = {
                val plan = allPlans.firstOrNull { it.id == activePlanId }
                vm.startTimer(activePlanId, plan?.name.orEmpty()) {
                    navController.navigate(Routes.STUDY_TIMER)
                }
            },
            onPause = { vm.pauseTimer() },
            onResume = { vm.resumeTimer() },
            onFinish = { finishing = true }
        )
    }

    // 首页直接「结束学习」：走的是和计时页**同一个表单 + 同一个 finishTimer**
    if (finishing) {
        s.timer?.let { t ->
            StudyRecordSheet(
                initial = null,
                presetMinutes = vm.effectiveMinutes(t, System.currentTimeMillis()),
                plans = allPlans,
                categories = vm.categories.value,
                onSave = { record, cb ->
                    vm.finish(record.content, record.chapter, record.note) { ok, why -> cb(ok, why) }
                },
                onDismiss = { finishing = false }
            )
        }
    }
}

/**
 * 首页那张计时卡。
 *
 * ```
 *  [Java 基础 ⌄]                 19:47 开始
 *          ╭───────────╮
 *         │  本次学习     │       环 168dp / 描边 8dp
 *         │  34:12      │       34sp Medium
 *          ╰───────────╯
 *     今日 1 小时 19 分 / 目标 1 小时 30 分
 *    ( ⏸ )   [       结束学习       ]
 * ```
 *
 * 环心那行小字只有**一个槽位**，按状态换内容：暂停 →「已暂停」、
 * 达成 →「今日目标已达成」、其余 →「本次学习」。三件事不会同时出现在屏幕上。
 *
 * 没在学习时环静止、显示 `00:00`，操作区只剩一颗实心「开始学习」。
 * 环的进度是**今日该计划已学（含本次）÷ 目标** —— 不是本次这一段。
 */
@Composable
private fun StudyTimerPanel(
    state: StudyHomeState,
    planName: String,
    planMenuEnabled: Boolean,
    planMenuOpen: Boolean,
    onPlanMenuOpen: () -> Unit,
    onPlanMenuDismiss: () -> Unit,
    menuPlans: List<StudyPlanEntity>,
    pickedPlanId: Long,
    onPickPlan: (Long) -> Unit,
    /** 卡片要展示进度的那个计划；null = 自由学习 / 不在今天的清单里 */
    planProgress: StudyStats.PlanProgress?,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit
) {
    val p = studyPalette()
    val timer = state.timer
    val paused = timer?.paused == 1

    val targetMinutes = planProgress?.targetMinutes ?: 0
    val hasTarget = targetMinutes > 0
    // 进度 = 今日该计划已学（含本次）÷ 目标。没目标就是一圈装饰
    val learnedToday = planProgress?.let { state.minutesOf(it) } ?: state.todayMinutes
    // "达成"只在**真的在学**时才说：没开始就报「今日目标已达成」是另一种谎报
    val achieved = timer != null && planProgress != null && state.isDone(planProgress)

    Column(Modifier.fillMaxWidth().then(SheetContentPadding)) {

        // ---- 顶行：计划胶囊 + 开始时刻 ----
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f, fill = false)) {
                StudySelectPill(
                    label = planName,
                    enabled = planMenuEnabled,
                    onClick = onPlanMenuOpen
                )
                StudyDropdown(
                    expanded = planMenuOpen,
                    onDismiss = onPlanMenuDismiss
                ) {
                    StudyDropdownItem(
                        stringResource(R.string.study_free_study),
                        selected = pickedPlanId == 0L
                    ) { onPickPlan(0L) }
                    menuPlans.forEach { plan ->
                        StudyDropdownItem(
                            plan.name,
                            selected = pickedPlanId == plan.id
                        ) { onPickPlan(plan.id) }
                    }
                }
            }
            if (timer != null) {
                Text(
                    stringResource(R.string.study_started_at, DateUtils.hhmm(timer.startedAt)),
                    modifier = Modifier.padding(start = 12.dp),
                    fontSize = 12.sp,
                    color = p.textTertiary,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // ---- 圆环 ----
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("今天已专注", style = MaterialTheme.typography.bodyMedium, color = p.textSecondary)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(state.todayMinutes.toString(), style = MaterialTheme.typography.displayMedium, color = p.accent)
                    Text(" 分钟", style = MaterialTheme.typography.labelMedium, color = p.textTertiary, modifier = Modifier.padding(bottom = 6.dp))
                }
                if (timer != null) Text("本次 " + clockText(state.liveSeconds.toLong()) + if (paused) " · 已暂停" else " · 学习中", style = MaterialTheme.typography.labelMedium, color = p.textSecondary)
            }
            if (timer == null) StudyCircleButton(icon = EaseIcons.PlayArrow, highlighted = true, size = 48.dp, onClick = onStart)
        }

        Spacer(Modifier.height(14.dp))

        // ---- 环下一行：今日 / 目标 ----
        Text(
            stringResource(
                R.string.study_today_and_goal,
                studyMinutes(learnedToday),
                if (hasTarget) studyMinutes(targetMinutes)
                else stringResource(R.string.study_target_not_set)
            ),
            fontSize = 12.sp,
            color = p.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(18.dp))

        // ---- 操作区：独立成行，不压圆环也不叠数字 ----
        if (timer != null) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudyCircleButton(
                    icon = if (paused == true) EaseIcons.PlayArrow else EaseIcons.Pause,
                    highlighted = false,
                    size = 48.dp,
                    onClick = { if (paused == true) onResume() else onPause() }
                )
                StudyPrimaryButton(
                    text = stringResource(R.string.study_end_session),
                    onClick = onFinish,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * 今日学习任务的一行：
 *
 * ```
 *  [📖]  Java 基础                     ▶
 *        已学 1 小时 19 分 / 1 小时 30 分
 * ```
 *
 * 正在学这个计划时，右侧那颗播放钮换成「学习中」小胶囊（点它回到计时页）。
 */
@Composable
private fun StudyTaskRow(
    state: StudyHomeState,
    progress: StudyStats.PlanProgress,
    beingTimed: Boolean,
    onStart: () -> Unit,
    onOpenTimer: () -> Unit
) {
    val p = studyPalette()
    // ⚠️ 已学一律走 minutesOf —— 正在计时的那个任务也算得进去，
    // 直接用 progress.actualMinutes 会显示成 0 分钟
    val learned = state.minutesOf(progress)

    Row(
        Modifier.fillMaxWidth().padding(StudyRowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StudyIconBlock(EaseIcons.MenuBook)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                progress.plan.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                stringResource(
                    R.string.study_learned_of,
                    studyMinutes(learned),
                    studyMinutes(progress.targetMinutes)
                ),
                fontSize = 12.sp,
                color = p.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        if (beingTimed) {
            Box(Modifier.clickable(onClick = onOpenTimer)) {
                StudyStatePill(stringResource(R.string.study_in_progress))
            }
        } else {
            StudyPlayButton(stringResource(R.string.study_start_session), onClick = onStart)
        }
    }
}
