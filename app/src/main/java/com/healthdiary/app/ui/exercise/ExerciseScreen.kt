@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.exercise

import com.healthdiary.app.ui.components.collectAsRetainedStateWithLifecycle
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.animation.animateContentSize

import com.healthdiary.app.ui.theme.wallpaperTextProtection
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.components.rememberIntroFloatState
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.AppChip
import com.healthdiary.app.ui.components.AppTextField
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.components.ScrollingDateItemKey
import com.healthdiary.app.ui.components.ScrollingGlassHeader
import com.healthdiary.app.ui.components.UnifiedDateBar
import com.healthdiary.app.ui.components.EaseActionButton
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.PageHeading
import com.healthdiary.app.ui.components.SubTopBar
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import com.healthdiary.app.ui.components.DuplicateHintBar
import com.healthdiary.app.ui.components.EmptyState
import com.healthdiary.app.ui.components.RecordMetaText
import com.healthdiary.app.ui.components.RecordSwipeState
import com.healthdiary.app.ui.components.RecordSwipeRow
import com.healthdiary.app.util.SimilarRecords
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SheetActions
import com.healthdiary.app.ui.components.SheetBodyPadding
import com.healthdiary.app.ui.components.SheetChip
import com.healthdiary.app.ui.components.SheetChipGap
import com.healthdiary.app.ui.components.SheetHeader
import com.healthdiary.app.ui.components.SheetPrimaryButton
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.navigation.QuickAddContext
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.CustomIntensityLevels
import com.healthdiary.app.util.DAILY_ACTIVITY_LABEL
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.ExercisePlanner
import com.healthdiary.app.util.Format
import com.healthdiary.app.data.CheckinProgress
import com.healthdiary.app.util.PlanItemDraft
import com.healthdiary.app.util.PlanMode
import com.healthdiary.app.util.isDailyActivity
import com.healthdiary.app.util.isWorkout
import com.healthdiary.app.ui.navigation.AddButtonState
import com.healthdiary.app.util.recommend.ExerciseMatcher
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.theme.OpenWallpaperPage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseScreen(container: AppContainer, navController: NavController, showBack: Boolean = false) {
    OpenWallpaperPage { ExerciseScreenContent(container, navController, showBack) }
}

@Composable
private fun ExerciseScreenContent(container: AppContainer, navController: NavController, showBack: Boolean) {
    val recordVm: ExerciseViewModel = viewModel { ExerciseViewModel(container) }
    val timerVm: WorkoutTimerViewModel = viewModel { WorkoutTimerViewModel(container) }
    val activeTimer by timerVm.timer.collectAsStateWithLifecycle()
    var timerOpen by rememberSaveable { mutableStateOf(false) }
    val activityGoals by container.settingsStore.activityGoals.collectAsRetainedStateWithLifecycle(initialValue = listOf(0, 0, 0))
    val ringsCompact by container.activityRingsCompact.collectAsStateWithLifecycle()
    val nearbyActivityKcal by recordVm.nearbyActivityKcal.collectAsStateWithLifecycle()
    var editingWorkout by remember { mutableStateOf<ExerciseRecordEntity?>(null) }
    var showGoals by remember { mutableStateOf(false) }
    var showAutoActivity by remember { mutableStateOf(false) }
    val goalsScope = rememberCoroutineScope()

    // 打开面板时是不是直接进「日常」那一档。从「+」/空态进来是普通运动（false），
    // 点列表里那条日常进来是编辑（true）——面板本身是同一个，只是初始选中不同
    var addDialogDaily by remember { mutableStateOf(false) }

    // 「+」展没展开**只有一份状态**，在导航层的 `AddButtonState`（见那个文件的注释）。
    // 这一页不再另存一份 `showAddDialog`：面板的可见性**就是**这个状态。
    //
    // ⚠️ 这一改是为了「点面板外 / 下滑 / 系统返回 / 保存成功 / 切 Tab」五条关闭路径
    // 都会经过同一处复位。以前它们各写各的 `showAddDialog = false`，漏一条加号就卡在 × 上。
    val addButtonOpen by AddButtonState.open.collectAsStateWithLifecycle()

    val date by recordVm.date.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        ExerciseNavigation.pendingDate.collect { selected ->
            if (selected != null) {
                recordVm.setDate(selected)
                ExerciseNavigation.pendingDate.value = null
            }
        }
    }
    // 「+」该记到哪一天 —— 发布给底部导航那个加号
    LaunchedEffect(date) { QuickAddContext.date.value = date }
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val records by recordVm.records.collectAsStateWithLifecycle()
    if (showAutoActivity) ActivityCaptureSheet(container) { showAutoActivity = false }
    val recordsReady by recordVm.recordsReady.collectAsStateWithLifecycle()
    val metrics by recordVm.metrics.collectAsStateWithLifecycle()
    val advice by recordVm.advice.collectAsStateWithLifecycle()
    val gymDates by recordVm.gymDates.collectAsStateWithLifecycle()
    val gymProgress by container.gymCheckinProgress.collectAsStateWithLifecycle(initialValue = CheckinProgress())
    val gymReady by recordVm.gymReady.collectAsStateWithLifecycle()
    val weightKg = metrics.weightKg.takeIf { it > 0f } ?: 60f
    LaunchedEffect(addButtonOpen, addDialogDaily, readOnly, date) {
        if (addButtonOpen && !addDialogDaily && !readOnly) {
            AddButtonState.set(false)
            navController.navigate(Routes.exerciseAdd(ExerciseNavigation.pendingDate.value ?: recordVm.date.value)) {
                launchSingleTop = true
            }
        }
    }

    val enter = rememberEnterProgressState(Unit)
    val listState = rememberLazyListState()
    val dateStrip: @Composable () -> Unit = {
        UnifiedDateBar(date, recordVm::setDate, hasRecord = { it in nearbyActivityKcal })
    }
    ScrollingGlassHeader(
        state = listState,
        heading = {
            val recordActivity: @Composable () -> Unit = {
                EaseToolbarButton(EaseIcons.ActivityCapture, "自动记录", { showAutoActivity = true })
            }
            if (showBack) SubTopBar("运动", onBack = { navController.popBackStack() }, actions = recordActivity)
            else PageHeading("运动", "", Modifier.heightIn(min = 60.dp).padding(horizontal = 20.dp), compact = true) {
                recordActivity()
            }
        }
    ) { topInset ->
        val savedRingSize = ringsCompact
        if (recordsReady && gymReady && activityGoals.size == 3 && savedRingSize != null) ExerciseRecordsSection(
            enter = enter,
            listState = listState,
            topInset = topInset,
            dateStrip = dateStrip,
            date = date,
            goals = activityGoals,
            ringsCompact = savedRingSize,
            onRingsCompactChange = container::setActivityRingsCompact,
            onGoals = { showGoals = true },
            records = records,
            onDelete = recordVm::deleteRecord,
            onEditWorkout = { editingWorkout = it },
            onTodayPlan = { navController.navigate(Routes.todayExercise(date)) },
            onPlans = navController::navigateToExercisePlan,
            advice = advice,
            gymCheckedToday = gymDates.contains(DateUtils.today()),
            gymStreak = gymProgress.current,
            gymTotal = gymProgress.total,
            onToggleGym = {
                val next = !gymDates.contains(DateUtils.today())
                recordVm.setGymCheckin(next)
                if (next) {
                    EaseToast.showSuccess(
                        "今日运动打卡成功 · 已连续 ${gymProgress.current + 1} 天",
                        actionLabel = "撤销"
                    ) { recordVm.setGymCheckin(false) }
                } else {
                    EaseToast.showSuccess(
                        "已取消今日运动打卡",
                        actionLabel = "恢复"
                    ) { recordVm.setGymCheckin(true) }
                }
            },
            timer = activeTimer,
            onTimer = { timerOpen = true },
            canRecord = !readOnly,
            onAddRecord = { addDialogDaily = false; AddButtonState.set(true) },
            onEditDaily = { addDialogDaily = true; AddButtonState.set(true) }
        ) else Box(Modifier.padding(start = 20.dp, end = 20.dp, top = topInset)) { dateStrip() }
    }

    editingWorkout?.let { record ->
        WorkoutRecordSheet(record, onSave = { name, minutes, kcal, distanceKm, callback ->
            recordVm.updateWorkout(record, name, minutes, kcal, distanceKm, callback)
        }, onDismiss = { editingWorkout = null })
    }
    if (timerOpen) WorkoutTimerSheet(timerVm, weightKg, onSaved = { recordVm.setDate(it) }, onDismiss = { timerOpen = false })

    if (addButtonOpen && addDialogDaily && !readOnly) {
        val existing = records.filter { it.isDailyActivity }
        DailyActivitySheet(existing.firstOrNull(), onSave = { steps, kcal ->
            recordVm.saveDaily(date, existing, steps, kcal)
            AddButtonState.set(false)
            addDialogDaily = false
            EaseToast.showSuccess("已保存")
        }, onDismiss = {
            AddButtonState.set(false)
            addDialogDaily = false
        })
    }
    if (showGoals) ActivityGoalsSheet(activityGoals, onDismiss = { showGoals = false }) { goals ->
        goalsScope.launch { container.settingsStore.setActivityGoals(goals) }
        showGoals = false
    }
}

@Composable
private fun ExerciseRecordsSection(
    enter: State<Float>,
    listState: LazyListState,
    topInset: Dp,
    dateStrip: @Composable () -> Unit,
    date: String,
    goals: List<Int>,
    ringsCompact: Boolean,
    onRingsCompactChange: (Boolean) -> Unit,
    onGoals: () -> Unit,
    records: List<ExerciseRecordEntity>,
    onDelete: (ExerciseRecordEntity) -> Unit,
    onEditWorkout: (ExerciseRecordEntity) -> Unit,
    onTodayPlan: () -> Unit,
    onPlans: () -> Unit,
    advice: ExerciseAdvice?,
    gymCheckedToday: Boolean,
    gymStreak: Int,
    gymTotal: Int,
    onToggleGym: () -> Unit,
    timer: WorkoutTimer?,
    onTimer: () -> Unit,
    /** Opens the existing workout recorder from the activity overview. */
    canRecord: Boolean,
    onAddRecord: () -> Unit,
    /** 点「日常」那一行：打开已经带出今天数值的日常面板 */
    onEditDaily: () -> Unit
) {
    // ⚠️ 运动统计**一律排除「日常」**：走一天路不是锻炼，混进来会把这一屏的数字全带偏
    // （日常那两行单独显示，见下面的「日常消耗」）
    val workoutRecords = records.filter { it.isWorkout }
    val totalKcal = workoutRecords.sumOf { it.kcal.toDouble() }.toFloat()
    // 日常记录没有时长，不能混进「运动时长」——否则会显示 0 分钟
    val dailyRecords = records.filter { it.isDailyActivity }
    val totalSteps = dailyRecords.sumOf { it.steps }
    val totalMinutes = workoutRecords.sumOf { it.minutes.toDouble() }.toFloat()
    val dailyKcal = dailyRecords.sumOf { it.kcal.toDouble() }.toFloat()
    val recordSwipe = remember(date) { RecordSwipeState() }

    var adviceOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) recordSwipe.revealedKey = null
    }

    // 「刚记过又记了一笔」的轻提示：和开销/饮食共用 SimilarRecords 这一份判定。
    // ⚠️ 分组键里带上时长（而不是把它拼进比对串）：字集相似度对数字几乎不敏感——
    // 「跑步 30 分钟」和「跑步 40 分钟」的字符重合度高达 0.83，会把两次真实训练误判成重复。
    // 时长相同才可能重复，这是个精确条件，该放进 groupOf。
    val duplicatePair = remember(records) {
        SimilarRecords.findRecentDuplicatePair(
            records = records.sortedByDescending { it.createdAt },
            groupOf = { "${it.date}#${it.minutes.toInt()}" },
            nameOf = { it.exerciseName },
            timeOf = { it.createdAt }
        )
    }
    val dup = duplicatePair?.older

    // 活动概览、可选的重复提示和专项运动标题排在第一条记录前。
    val recordStartOffset = if (dup != null) 4 else 3
    val dailyHeaderIndex = recordStartOffset + workoutRecords.size.coerceAtLeast(1)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        // 只在列表末尾避让悬浮按钮，内容可正常绘制到按钮下方。
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = com.healthdiary.app.ui.components.LocalQuickActionClearance.current + 16.dp + com.healthdiary.app.ui.components.LocalBottomGlassOverlap.current),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = ScrollingDateItemKey) { dateStrip() }
        item {
            // ⚠️ 步数传 `null`（而不是 0）表示**当天没有步数记录**：
            // 两者在界面上必须长得不一样，见 ActivityScene 的说明
            com.healthdiary.app.ui.theme.WallpaperGroup { ActivityScene(totalKcal, totalMinutes, totalSteps.takeIf { dailyRecords.isNotEmpty() }, dailyKcal,
                onAddRecord, onEditDaily, goals, onGoals, showDailySummary = false, canRecord = canRecord, ringsDate = date,
                ringsCompact = ringsCompact, onRingsCompactChange = onRingsCompactChange) }
        }
        // 提示条放在整组记录前面，不打断任何操作，也不自动删除任何东西。
        // 点了滚到那条已有记录——同一天的记录就在下面，就地核对最方便
        if (dup != null) {
            item {
                DuplicateHintBar(
            event = com.healthdiary.app.data.ReminderEvent.similar("exercise", duplicatePair!!.newer.id.toString(), dup.id.toString(), duplicatePair.newer.createdAt),
                    text = "刚刚已记录过类似的「${dup.exerciseName}」",
                    onClick = {
                        val idx = workoutRecords.indexOf(dup)
                        val target = if (idx >= 0) recordStartOffset + idx else dailyHeaderIndex + 1 + dailyRecords.indexOf(dup).coerceAtLeast(0)
                        scope.launch { listState.animateScrollToItem(target) }
                    },
                    modifier = Modifier
                )
            }
        }

        item {
            if (date == DateUtils.today()) {
                DesignSection("专项运动") {
                    WorkoutActions(gymCheckedToday, onToggleGym, timer, onTimer, canRecord)
                }
                val streakAccent = if (gymCheckedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                androidx.compose.animation.AnimatedContent(
                    targetState = Triple(gymCheckedToday, gymTotal, gymStreak),
                    label = "gymStreakStatus"
                ) { (done, total, streak) ->
                    Text(
                        if (done) "今日已打卡 · 累计 $total 天 · 连续 $streak 天" else "累计 $total 天 · 连续 $streak 天",
                        Modifier.wallpaperTextProtection(),
                        style = MaterialTheme.typography.labelSmall,
                        color = streakAccent
                    )
                }
            } else {
                DesignSection("专项运动")
            }
        }
        if (workoutRecords.isEmpty()) {
            item {
                Column(
                    Modifier.wallpaperTextProtection()
                        .fillMaxWidth()
                        .padding(top = 18.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        EaseIcons.DirectionsRun,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "今天还没有运动记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(workoutRecords, key = { _, r -> r.id }) { i, record ->
                ExerciseRow(
                    record = record,
                    onDelete = onDelete,
                    // 只有日常那一行可以点开编辑；运动记录点进去没有对应的「编辑」面板
                    // （添加面板是模板选择器，不是编辑器），所以传 null 让整行不可点
                    onEdit = if (record.isDailyActivity) onEditDaily else { { onEditWorkout(record) } },
                    enter = enter,
                    index = 6 + i,
                    swipe = recordSwipe
                )
            }
        }
        item {
            DesignSection("日常活动", action = {
                EaseActionButton("记录步数", EaseIcons.StepCount, onEditDaily, enabled = canRecord)
            })
            com.healthdiary.app.ui.components.DesignNotice(totalSteps.toString() + " 步 · " + Format.kcal(dailyKcal) + " kcal", "设备识别的全天活动消耗已包含专项运动。")
        }
        itemsIndexed(dailyRecords, key = { _, record -> "daily_" + record.id }) { index, record ->
            ExerciseRow(record, onDelete, onEditDaily, enter, 6 + workoutRecords.size + index, recordSwipe)
        }

        item {
            DesignRow(EaseIcons.Flag, "查看当天的安排", "完成计划项目后 · 生成实际记录", onClick = onTodayPlan)
            if (date == DateUtils.today() && advice != null) DesignRow(EaseIcons.DirectionsRun, "看看运动建议", "按你的资料与已有运动记录") { adviceOpen = true }
            DesignRow(EaseIcons.CalendarMonth, "运动计划", "查看与管理运动计划", onClick = onPlans)
        }
    }
    if (adviceOpen && advice != null) com.healthdiary.app.ui.components.AppBottomSheet({ adviceOpen = false }, scrollable = true) {
        com.healthdiary.app.ui.components.SheetHeader("运动建议", { adviceOpen = false })
        ExerciseAdviceCard(advice, enter, 0)
    }

}

/** 运动页「今日运动建议」：有推荐显示项目/时长/kcal；已达标则提示 */
@Composable
private fun ExerciseAdviceCard(advice: ExerciseAdvice, enter: State<Float>, index: Int) {
    val s = advice.suggestion
    val target = advice.targetKcal
    val done = advice.alreadyKcal
    val reached = s == null
    val fraction = if (target > 0f) (done / target).coerceIn(0f, 1f) else 0f
    val barColor = if (reached) AdviceGreen else MaterialTheme.colorScheme.primary

    // 进度条从 0 长到实际进度；下面的数字用同一条时间轴滚动，两者天然同步
    val grow = rememberIntroFloatState(
        target = fraction,
        identity = Unit,
        intro = tween(durationMillis = 800, easing = FastOutSlowInEasing)
    )
    // 达标时一整行做一次柔和脉冲（不循环）
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(reached) {
        if (reached) {
            pulse.snapTo(1f)
            pulse.snapTo(1f)
            pulse.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }

    SoftCard(tone = CardTone.Blue,
        modifier = Modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        SectionTitle("今日运动建议")
        Spacer(Modifier.height(12.dp))
        // ---- 主角：今天建议做什么。这一页最该被读到的一行，所以比正文大一号 ----
        Row(
            Modifier.graphicsLayer {
                scaleX = pulse.value
                scaleY = pulse.value
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (reached) {
                Icon(
                    EaseIcons.CheckCircle,
                    null,
                    tint = barColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "今日运动目标已达成",
                    style = MaterialTheme.typography.titleSmall,
                    color = barColor
                )
            } else {
                Text(
                    "建议 ${s.exercise} · ${s.minutes} 分钟 · 约 ${Format.kcal(s.kcal)} kcal",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        // 进度条**刻意细**（5dp）：它是「还差多少」的参照，不是这一页的主角；
        // 粗条会把它自己变成视觉重点，而真正要读的是上面那行建议
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(grow.value)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Spacer(Modifier.height(8.dp))
        // 两端对齐：左边「已完成多少」，右边「目标多少」，一眼看出差距
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "已完成 ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RollingNumber(
                    value = done.toDouble(),
                    identity = Unit,
                    formatter = { Format.kcal(it.toFloat()) },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = barColor
                )
                Text(
                    " kcal",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "目标 ${Format.kcal(target)} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 达标绿（与首页、计划页同一支） */
private val AdviceGreen = Color(0xFF34A853)

/** 同一张卡里两列数据之间的分隔：一条淡到几乎看不见的竖线 */
@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(30.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    )
}

/**
 * 数据列：数值在上（主角）、单位和标题在下（辅助）。
 *
 * 数字仍然用 count-up 从 0 滚上来，和卡片入场共用同一条时间轴；
 * [emphasized] 的那一列（总消耗）用主色——它是这一页唯一的「成果」数字，
 * 另外两列保持中性，免得三个彩色数字互相打架。
 */
@Composable
private fun StatColumn(
    label: String,
    value: Double,
    unit: String,
    formatter: (Double) -> String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RollingNumber(
            value = value,
            identity = Unit,
            formatter = formatter,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
            color = if (emphasized) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * 「日常」那一行的正文：「1,234 步 · 567 kcal」。
 *
 * 只写用户真填了的那几项（面板允许只填一项）；两项都没有时返回 null，
 * 那一行干脆不渲染，不留一个空白行。
 */
private fun dailyMeta(record: ExerciseRecordEntity): String? {
    val parts = buildList {
        if (record.steps > 0) add("${Format.num(record.steps.toFloat(), 0)} 步")
        if (record.kcal > 0f) add("${Format.kcal(record.kcal)} kcal")
    }
    return parts.joinToString(" · ").ifEmpty { null }
}

@Composable
private fun ExerciseRow(
    record: ExerciseRecordEntity,
    onDelete: (ExerciseRecordEntity) -> Unit,
    /** 「日常」那一行点整行就是编辑（打开已填好的日常面板）；运动记录传 null，整行不可点 */
    onEdit: (() -> Unit)?,
    enter: State<Float>,
    index: Int,
    swipe: RecordSwipeState
) {
    val daily = record.isDailyActivity
    RecordSwipeRow("exercise:${record.id}", swipe, { onDelete(record) }) {
        SoftCard(tone = CardTone.Blue,
            modifier = Modifier

                .pressScale(0.99f)
                .then(if (onEdit != null) Modifier.clickable {
                    if (swipe.revealedKey != null) swipe.revealedKey = null else onEdit()
                } else Modifier),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .then(if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) Modifier else Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (daily) EaseIcons.StepCount else EaseIcons.FitnessCenter,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    // 名字统一成「日常活动」而不读库里的：历史数据里有「运动消耗」「日常活动消耗」
                    // 两个旧名字，摆在一起会像两种不同的东西
                    Text(
                        if (daily) DAILY_ACTIVITY_LABEL else record.exerciseName,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    // 步数记录显示步数；没有时长的记录干脆不显示时长行，免得冒出「0 分钟」。
                    // 日常那一行两个数都要：用户填的就是这两项
                    val sub = when {
                        daily -> dailyMeta(record)
                        record.minutes > 0f -> buildString {
                            append("${Format.num(record.minutes, 1)} 分钟")
                            record.distanceKm?.let { append(" · ${Format.num(it, 2)} 公里") }
                        }
                        else -> null
                    }
                    // 次要信息行 = 时长/步数 + 末尾的添加时间；两者都为空（老数据没有时间、
                    // 也没有时长）时整行不渲染，不留下一个空行
                    val displayedAt = if (daily) maxOf(record.createdAt, record.updatedAt) else record.createdAt
                    if (sub != null || displayedAt > 0L) {
                        RecordMetaText(base = sub ?: "", createdAt = displayedAt)
                    }
                }
                // 日常的消耗已经在上面那行里了，右边再摆一次就是重复
                if (!daily) {
                    RollingNumber(
                        value = record.kcal.toDouble(),
                        identity = Unit,
                        formatter = { "${Format.kcal(it.toFloat())} kcal" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

// ---- 运动计划分区 ----

private data class RecommendState(val mode: String, val drafts: List<PlanItemDraft>)

/** 今天星期几（1=周一 .. 7=周日）。一周计划里用它挑出「今天」那一列 */
private fun todayDow(): Int = DateUtils.dayOfWeek(DateUtils.today())

@Composable
internal fun ExercisePlansScreen(container: AppContainer, navController: NavController) {
    OpenWallpaperPage {
        val planVm: ExercisePlanViewModel = viewModel { ExercisePlanViewModel(container) }
        val plans by planVm.plans.collectAsStateWithLifecycle()
        val planItems by planVm.items.collectAsStateWithLifecycle()
        val metrics by planVm.metrics.collectAsStateWithLifecycle()
        val weightKg = metrics.weightKg.takeIf { it > 0f } ?: 60f
        val swipe = remember { RecordSwipeState() }
        val listState = rememberLazyListState()
        var showNewPlanDialog by rememberSaveable { mutableStateOf(false) }
        var recommend by remember { mutableStateOf<RecommendState?>(null) }
        var pendingPlanDelete by remember { mutableStateOf<ExercisePlanEntity?>(null) }
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) swipe.revealedKey = null
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            SubTopBar("运动计划", onBack = { navController.popBackStack() }) {
                EaseToolbarButton(EaseIcons.Add, "新建", { showNewPlanDialog = true })
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "recommended") {
                    RecommendCard(
                        onDaily = { recommend = RecommendState(PlanMode.DAY, planVm.drafts(PlanMode.DAY, weightKg)) },
                        onWeekly = { recommend = RecommendState(PlanMode.WEEK, planVm.drafts(PlanMode.WEEK, weightKg)) }
                    )
                }
                item(key = "my-plans") {
                    Column(Modifier.padding(top = 8.dp)) {
                        DesignSection("我的计划", action = {
                            if (plans.isNotEmpty()) {
                                Text("${plans.size} 个", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        })
                    }
                }
                if (plans.isEmpty()) {
                    item { NoPlanCard() }
                } else {
                    items(plans, key = { "exercise-plan:${it.id}" }) { plan ->
                        PlanCard(
                            plan = plan,
                            itemList = planItems.filter { it.planId == plan.id },
                            weightKg = weightKg,
                            onToggleEnabled = { enabled ->
                                planVm.setEnabled(plan, enabled) { ok, msg ->
                                    if (!ok) EaseToast.showError(msg ?: "保存失败 · 请重试")
                                }
                            },
                            onEdit = { navController.navigate(Routes.exercisePlanEdit(plan.id)) },
                            onDelete = { pendingPlanDelete = plan },
                            swipe = swipe
                        )
                    }
                }
            }
        }

        if (showNewPlanDialog) {
            NewPlanSheet(
                onConfirm = { name, mode ->
                    showNewPlanDialog = false
                    planVm.createPlan(name, mode) { id -> navController.navigate(Routes.exercisePlanEdit(id)) }
                },
                onDismiss = { showNewPlanDialog = false }
            )
        }
        recommend?.let { state ->
            RecommendDialog(
                mode = state.mode,
                drafts = state.drafts,
                weightKg = weightKg,
                onConfirm = {
                    recommend = null
                    planVm.saveRecommendation(state.mode, state.drafts) { id ->
                        navController.navigate(Routes.exercisePlanEdit(id))
                    }
                },
                onDismiss = { recommend = null }
            )
        }

        pendingPlanDelete?.let { plan ->
            ConfirmDialog(
                title = "删除计划",
                message = "将删除「${plan.name}」及其全部运动安排，确定？",
                confirmText = "删除",
                danger = true,
                onConfirm = {
                    planVm.deletePlan(plan) { ok, msg ->
                        if (!ok) EaseToast.showError(msg ?: "删除失败 · 请重试")
                    }
                    pendingPlanDelete = null
                },
                onDismiss = { pendingPlanDelete = null }
            )
        }
    }
}

@Composable
private fun RecommendCard(
    onDaily: () -> Unit,
    onWeekly: () -> Unit
) {
    SoftCard(tone = CardTone.Blue, contentPadding = PaddingValues(16.dp)) {
        Text("系统推荐", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RecommendEntry(EaseIcons.Today, "每日推荐", Modifier.weight(1f), onDaily)
            RecommendEntry(EaseIcons.DateRange, "一周推荐", Modifier.weight(1f), onWeekly)
        }
    }
}

@Composable
private fun RecommendEntry(
    icon: EaseGlyph,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.primary.copy(alpha = .09f))
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(12.dp)
    ) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface,
                modifier = Modifier.weight(1f))
            Icon(EaseIcons.KeyboardArrowRight, null, tint = colors.primary, modifier = Modifier.size(16.dp))
        }
    }
}

/** 空态：一个紧凑的两行块，**不是**一大片留白 */
@Composable
private fun NoPlanCard() {
    SoftCard(tone = CardTone.Blue, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    EaseIcons.FitnessCenter,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("还没有运动计划", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    "暂无运动安排",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * 一个计划卡。
 *
 * 这张卡的职责是回答「**今天做什么、做多久、大概消耗多少**」——
 * 所以一周计划直接把今天那一列摊开，其余几天压成一行一个。
 * 原来只写「3 项运动 · 预计 220 kcal」，用户还得点进详情才知道今天要干嘛。
 */
@Composable
private fun PlanCard(
    plan: ExercisePlanEntity,
    itemList: List<ExercisePlanItemEntity>,
    weightKg: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    swipe: RecordSwipeState
) {
    val dow = todayDow()
    // 「今天」的口径：一周计划取今天那一列；每日计划本来就是每天重复，整份都是今天
    val todayItems = if (plan.mode == PlanMode.WEEK) itemList.filter { it.dayOfWeek == dow } else itemList
    val otherDays = if (plan.mode == PlanMode.WEEK) {
        (1..7).filter { it != dow }.mapNotNull { d ->
            itemList.filter { it.dayOfWeek == d }.takeIf { it.isNotEmpty() }?.let { d to it }
        }
    } else emptyList()

    fun kcalOf(list: List<ExercisePlanItemEntity>): Float =
        list.sumOf { Calculations.exerciseKcal(it.met, weightKg, it.minutes).toDouble() }.toFloat()

    RecordSwipeRow("plan:${plan.id}", swipe, onDelete) {
        SoftCard(tone = CardTone.Blue,
            // 停用的计划整体压暗：一眼能看出它不参与首页提醒，而不是只靠一个开关的位置去推断
            modifier = Modifier.graphicsLayer { alpha = if (plan.isEnabled) 1f else 0.55f },
            contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            plan.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        ModeChip(plan.mode)
                    }
                    if (plan.isSystem) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "系统推荐",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Switch(checked = plan.isEnabled, onCheckedChange = onToggleEnabled)
                IconButton(onClick = onEdit) {
                    Icon(EaseIcons.Edit, "编辑", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            if (todayItems.isEmpty()) {
                Text(
                    "今天没有安排",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.40f))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "今天 · ${DateUtils.weekdayName(dow)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "预计 ${Format.kcal(kcalOf(todayItems))} kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    todayItems.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                item.exerciseName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${Format.num(item.minutes, 0)} 分钟",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (otherDays.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "其他几天",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Spacer(Modifier.height(2.dp))
                otherDays.forEach { (d, list) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, top = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            DateUtils.weekdayName(d),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${list.size} 项 · 约 ${Format.kcal(kcalOf(list))} kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

}

@Composable
private fun ModeChip(mode: String) {
    Text(
        PlanMode.label(mode),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/**
 * 每日 / 一周推荐弹窗。
 *
 * 两个形态共用这一层：都**底部固定**「取消 / 保存为计划」，中间内容超过
 * [MAX_LIST_HEIGHT] 就自然滚动，合计那一行始终留在滚动区外面。
 * 原来合计跟在列表末尾一起滚，列表一长用户就得先滑到底才知道一共多少。
 */
@Composable
private fun RecommendDialog(
    mode: String,
    drafts: List<PlanItemDraft>,
    weightKg: Float,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isWeek = mode == PlanMode.WEEK
    val total = ExercisePlanner.totalKcal(drafts, weightKg)

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isWeek) "一周推荐" else "每日推荐") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = MAX_LIST_HEIGHT)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (isWeek) {
                        val dow = todayDow()
                        (1..7).forEach { d ->
                            val dayItems = drafts.filter { it.dayOfWeek == d }
                            if (dayItems.isNotEmpty()) {
                                WeekDayBlock(d, dayItems, weightKg, isToday = d == dow)
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    } else {
                        drafts.forEach { RecRow(it, weightKg) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isWeek) "预计每周消耗" else "预计今日消耗",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "≈${Format.kcal(total)} kcal",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("保存为计划") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 列表最多占这么高，再多就滚动——弹窗不该顶到屏幕上下沿 */
private val MAX_LIST_HEIGHT = 330.dp

/**
 * 每日推荐里的一行：**名称 / MET / 时长 / 消耗 各占一列**。
 * 名称是主体，MET 作它的第二行小字；时长次之，消耗用主色收尾。
 */
@Composable
private fun RecRow(draft: PlanItemDraft, weightKg: Float) {
    val kcal = Calculations.exerciseKcal(draft.met, weightKg, draft.minutes)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                draft.exerciseName,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${Format.num(draft.met, 1)} MET",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 大体重 + 跑跳/爬楼：提一句，但不拦。用户勾了就是他真会做，
            // 替他删掉等于推一个他不会做的运动
            ExerciseMatcher.conflictNote(draft.exerciseName, weightKg)?.let { note ->
                Text(
                    note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        Text(
            "${Format.num(draft.minutes, 0)} 分钟",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(14.dp))
        Text(
            "≈${Format.kcal(kcal)} kcal",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * 一周推荐里的一天：一块**很轻的背景**把这一天的几项圈起来。
 *
 * 原来每天只用一行主色小标题分隔，七天连排下来分不清哪几项属于哪天。
 * 现在运动名是主体、时长是次要的灰字，**热量只在天头留一个当日合计**——
 * 逐项标热量会把「今天练什么」这件事淹掉。
 */
@Composable
private fun WeekDayBlock(
    dow: Int,
    items: List<PlanItemDraft>,
    weightKg: Float,
    isToday: Boolean
) {
    val dayKcal = items.sumOf {
        Calculations.exerciseKcal(it.met, weightKg, it.minutes).toDouble()
    }.toFloat()
    val bg = if (isToday) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isToday) "${DateUtils.weekdayName(dow)} · 今天" else DateUtils.weekdayName(dow),
                style = MaterialTheme.typography.titleSmall,
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                "约 ${Format.kcal(dayKcal)} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(5.dp))
        items.forEach { d ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    d.exerciseName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${Format.num(d.minutes, 0)} 分钟",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewPlanSheet(
    onConfirm: (name: String, mode: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(PlanMode.DAY) }
    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("新建运动计划", style = MaterialTheme.typography.titleMedium)
            AppTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = "计划名称 · 如：减脂日常",
                leadingIcon = EaseIcons.Flag
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppChip(
                    label = "每日计划",
                    selected = mode == PlanMode.DAY,
                    onClick = { mode = PlanMode.DAY }
                )
                AppChip(
                    label = "一周计划",
                    selected = mode == PlanMode.WEEK,
                    onClick = { mode = PlanMode.WEEK }
                )
            }
            Text(
                if (mode == PlanMode.WEEK)
                    "一周计划：为周一到周日分别安排运动，每天执行当天的项目。"
                else
                    "每日计划：每天重复执行同一组运动",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SheetActions(
                confirmText = "创建",
                onConfirm = { onConfirm(name, mode) },
                confirmEnabled = name.isNotBlank(),
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
internal fun DailyActivitySheet(
    existing: ExerciseRecordEntity?,
    onSave: (Int, Float) -> Unit,
    onDismiss: () -> Unit
) {
    var stepsText by remember(existing?.id) { mutableStateOf(existing?.steps?.toString().orEmpty()) }
    var kcalText by remember(existing?.id) { mutableStateOf(existing?.kcal?.toString().orEmpty()) }
    val steps = stepsText.toIntOrNull() ?: 0
    val kcal = kcalText.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
    AppBottomSheet(onDismiss, scrollable = true) {
        SheetHeader("日常活动", onDismiss)
        Column(SheetBodyPadding.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("步数", style = MaterialTheme.typography.labelMedium)
            AppTextField(stepsText, { stepsText = it.filter(Char::isDigit) }, placeholder = "步数",
                suffix = "步", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Text("日常消耗", style = MaterialTheme.typography.labelMedium)
            AppTextField(kcalText, { kcalText = it.filter { c -> c.isDigit() || c == '.' } },
                placeholder = "日常活动消耗", suffix = "kcal", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text("记录走路、家务、通勤的日常消耗 已单独记录的运动请避免重复填写",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.healthdiary.app.ui.components.EasePrimaryButton(if (existing == null) "记录" else "保存", { onSave(steps, kcal) },
                Modifier.fillMaxWidth(), enabled = steps > 0 || kcal > 0f)
            Spacer(Modifier.height(12.dp))
        }
    }
}
