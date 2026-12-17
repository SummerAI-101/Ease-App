@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.home

import com.healthdiary.app.ui.navigation.openTool
import com.healthdiary.app.ui.components.collectAsRetainedStateWithLifecycle
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.ui.badges.BadgeCatalog
import com.healthdiary.app.ui.components.AiSparkle
import com.healthdiary.app.ui.theme.PaperAccent
import com.healthdiary.app.ui.components.MacroLegend
import com.healthdiary.app.ui.components.MacroMiniRows
import com.healthdiary.app.ui.components.MacroStackBar
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.ui.components.EaseBrandMark
import com.healthdiary.app.ui.components.EaseCard
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.diet.DietNavigation
import com.healthdiary.app.ui.exercise.ExerciseNavigation
import com.healthdiary.app.ui.navigation.HomeFocus
import com.healthdiary.app.ui.navigation.QuickAddContext
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.navigation.navigateToMainTab
import com.healthdiary.app.ui.navigation.navigateToRecordPage
import com.healthdiary.app.ui.navigation.scrollToKey
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.theme.AccentGap
import com.healthdiary.app.ui.theme.AccentOk
import com.healthdiary.app.ui.theme.LocalDarkTheme
import com.healthdiary.app.ui.theme.AccentOver
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.ui.theme.LocalAppTheme
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.recommend.WeeklyReview
import com.healthdiary.app.ui.theme.WeeklyWarm
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.isWorkout
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.cardTitleColor

@Composable
fun HomeScreen(container: AppContainer, navController: NavController, actionClearance: androidx.compose.ui.unit.Dp = 0.dp) {
    com.healthdiary.app.ui.theme.OpenWallpaperPage { HomeScreenContent(container, navController, actionClearance) }
}

@Composable
private fun HomeScreenContent(container: AppContainer, navController: NavController, actionClearance: androidx.compose.ui.unit.Dp) {
    val vm: HomeViewModel = viewModel { HomeViewModel(container) }
    val careNotice by container.xiaoyiCareNotice.collectAsStateWithLifecycle()
    LaunchedEffect(container) {
        while(true) {
            runCatching { com.healthdiary.app.ui.notify.XiaoyiCare.foreground(container.appContext) }
            kotlinx.coroutines.delay(60_000)
        }
    }

    val date by vm.date.collectAsStateWithLifecycle()
    val nearbyProgress by vm.nearbyProgress.collectAsStateWithLifecycle()
    // ⚠️ 下面这一组**全是三态**：`null` = 数据源还没发过第一帧（加载中）。
    // 不给它们兜 `emptyList()` / `0` —— 那正是「今日行程 暂无安排」「完善个人档案」
    // 「今日 0 摄入」在冷启动闪一下的成因。见 `HomeViewModel` 的 `Loaded`。
    val profileState by vm.profile.collectAsStateWithLifecycle()
    val metricsState by vm.metrics.collectAsStateWithLifecycle()
    val foodsState by vm.dayFoods.collectAsStateWithLifecycle()
    val exercisesState by vm.dayExercises.collectAsStateWithLifecycle()
    val energyState by vm.dayEnergy.collectAsStateWithLifecycle()
    val waterState by vm.dayWater.collectAsStateWithLifecycle()
    val waterGoalState by vm.waterGoal.collectAsStateWithLifecycle()
    val activityGoals by container.settingsStore.activityGoals.collectAsRetainedStateWithLifecycle(initialValue = emptyList())
    val dayPlanState by vm.dayPlan.collectAsStateWithLifecycle()
    val dayAgendaState by vm.dayAgenda.collectAsStateWithLifecycle()
    val agendaWeekState by vm.agendaWeek.collectAsStateWithLifecycle()
    val bodyRecordsState by vm.bodyRecords.collectAsStateWithLifecycle()
    val todayCheckinState by vm.todayCheckin.collectAsStateWithLifecycle()

    // 首批数据还没到齐。这一帧**一个空状态都不画**：
    // 「还在读」和「真的没有」对用户来说长得一模一样，先画哪个都是错的。
    val loading = profileState == null || metricsState == null || foodsState == null ||
        exercisesState == null || energyState == null || waterState == null || waterGoalState == null ||
        dayPlanState == null || dayAgendaState == null || agendaWeekState == null ||
        bodyRecordsState == null || todayCheckinState == null

    // 解包成普通局部值，下面照旧写。
    // ⚠️ 这里的兜底值**只在 [loading] 为真时存在**，而所有空状态分支都被 [loading] 挡住了，
    // 所以它们不会被渲染出去（`metrics` 这类非空类型必须有个值，只能兜）。
    val profile = profileState?.value
    val metrics = metricsState?.value ?: BodyMetrics(0f, 0f)
    val foods = foodsState?.value.orEmpty()
    val exercises = exercisesState?.value.orEmpty()
    val water = waterState?.value ?: 0
    val waterGoal = waterGoalState?.value ?: 0
    val dayPlan = dayPlanState?.value.orEmpty()

    // 计划里配的「运动时间」，显示在首页运动卡每条安排下面。
    // ⚠️ 是**整份计划一个**时间，不是逐条的；用户在「推荐设置 → ⏱ 运动时间」里改。
    // 缺省回落 19:30（`MealPlan.DEFAULT_EXERCISE_TIME`），所以正常永远有值
    val planMealTimes by container.settingsStore.planMealTimesFlow
        .collectAsRetainedStateWithLifecycle(initialValue = emptyMap())
    val planExerciseTime = MealPlan.timeOf(planMealTimes, MealPlan.KEY_EXERCISE)
    val dayAgenda = dayAgendaState?.value.orEmpty()
    val agendaWeek = agendaWeekState?.value.orEmpty()
    val bodyRecords = bodyRecordsState?.value.orEmpty()
    val todayCheckin = todayCheckinState?.value
    // ⚠️ 初始值必须是 MAX_VALUE，不能是 0：DataStore 发射前用 0 会让「7 > 0」成立，
    // 每进一次首页就弹一次恭喜弹窗（用户反馈过「坚持一周的恭喜弹了好几次」）。
    val badgeMilestoneShown by container.settingsStore.badgeMilestoneShown
        .collectAsRetainedStateWithLifecycle(initialValue = Int.MAX_VALUE)
    val badgePopupDate by container.settingsStore.badgePopupDate
        .collectAsRetainedStateWithLifecycle(initialValue = "")
    // 注：`weightMilestoneShown`（里程碑烟花）曾经在这里收集，供首页的减重卡使用。
    // 首页换成横向轨迹卡之后不再需要它——**那个设置项本身保留**，
    // 「体重变化」详情页仍在使用（那里还是半圆仪表盘 + 烟花）。
    // 底部正中「+」要记到「正在查看的那一天」，所以把自己的日期发布出去
    LaunchedEffect(date) { QuickAddContext.date.value = date }

    val intake = foods.sumOf { it.kcal.toDouble() }.toFloat()
    // 「今天还什么都没吃」：环画虚线、中心换成引导语，而不是摆一个「0」。
    // 判据用数值而不是 `foods.isEmpty()`——用户说的就是「今日摄入为 0」这个状态。
    // ⚠️ 再与 `!loading` 相与：数据没读出来时 `intake` 恒为 0，
    // 那是「还不知道」不是「没吃」，不能当成空态渲染出去
    val noIntake = !loading && intake <= 0f
    val proteinG = foods.sumOf { it.protein.toDouble() }.toFloat()
    val carbG = foods.sumOf { it.carb.toDouble() }.toFloat()
    val fatG = foods.sumOf { it.fat.toDouble() }.toFloat()
    // ⚠️ 只算真锻炼：「日常」不算运动。首页「今日评估」里那枚「运动 X kcal」和
    // 「运动未记录」的判定都读它，把日常混进来就会变成「走了 8000 步 = 今天运动过了」
    val workouts = exercises.filter { it.date == date && it.isWorkout }
    val exerciseKcal = workouts.sumOf { it.kcal.toDouble() }.toFloat()

    val p = profile
    // 热量计算一律使用最新身高/体重记录
    val bmr = if (p != null && metrics.isComplete) {
        Calculations.bmr(metrics.weightKg, metrics.heightCm, p.age, p.gender)
    } else 0f
    // ⚠️ 全天总消耗与目标摄入**一律取自 `container.energy`**（口径见 `util/DailyEnergy.kt`）：
    //     全天总消耗 = 基础代谢 + 日常活动额外消耗 + 专项运动额外消耗
    //     目标摄入   = 全天总消耗 − 每日目标缺口
    // 以前这两行是本地现算的 `BMR × 活动系数`，系数里把日常活动和习惯性运动一起折算了，
    // 导致「删掉一条运动记录，热量缺口纹丝不动」。现在专项运动走真实记录，
    // 新增/改时长/换类型/删除都会顺着 Room 的 Flow 自动重发。
    val energy = energyState?.value
    val expenditure = energy?.expenditure ?: 0f
    val target = energy?.targetIntake ?: 0f

    // 已减体重：初始体重取历史最早一条体重记录（无记录时回退档案基线），当前取最新体重。
    // 这三个数（初始 / 当前 / 目标）现在由首页的「减重进度」横向轨迹卡显示，
    // 「当前」那一格点进去是体重记录页。
    val initialWeight = bodyRecords.lastOrNull()?.weightKg ?: p?.weightKg ?: 0f
    val currentWeight = metrics.weightKg
    val targetWeight = p?.targetWeightKg ?: 0f

    val weightKg = metrics.weightKg.takeIf { it > 0f } ?: 60f
    val proteinLow = p != null && proteinG < weightKg * 1.2f * 0.8f

    val homeContent by container.homeContentVisibility.collectAsRetainedStateWithLifecycle(initialValue = container.homeContentVisibility.value)
    val showAgenda = homeContent?.agenda ?: container.boot.homeAgendaVisible
    val showWeightProgress = homeContent?.weightProgress ?: container.boot.homeWeightProgressVisible
    val homeLayoutRaw by container.settingsStore.homeLayoutJson.collectAsRetainedStateWithLifecycle(initialValue = "")
    val homeLayoutSlots = remember(homeLayoutRaw, showWeightProgress, showAgenda) {
        parseHomeLayout(homeLayoutRaw, showWeightProgress, showAgenda)
    }
    var customizeOpen by remember { mutableStateOf(false) }
    val monthExpenseSummary by vm.monthExpenseSummary.collectAsStateWithLifecycle()
    val latestSleep by vm.latestSleep.collectAsStateWithLifecycle()
    val latestNote by vm.latestNote.collectAsStateWithLifecycle()
    val checkinStatsState by vm.checkinStats.collectAsStateWithLifecycle()
    val checkinStats = checkinStatsState?.value ?: (0 to 0)
    val scope = rememberCoroutineScope()


    var showQuickWeight by remember { mutableStateOf(false) }
    var undoWeightAgenda by remember(date) { mutableStateOf<AgendaEntry?>(null) }
    var showQuickWater by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // 点每日提醒通知进来 → 把「今日计划」滚进视野。消费掉请求，理由见 HomeFocus
    val agendaFocus by HomeFocus.agendaRequest.collectAsStateWithLifecycle()
    LaunchedEffect(agendaFocus, loading, showAgenda, date) {
        // 等首批数据到位再滚：列表项还没发齐时按下标滚是滚不准的
        if (agendaFocus > 0 && !loading) {
            if (showAgenda) listState.scrollToKey(HomeFocus.AGENDA_KEY)
            else navController.navigate(Routes.agenda(date)) { launchSingleTop = true }
            HomeFocus.consume()
        }
    }

    val weeklyReviewState by vm.weeklyReview.collectAsStateWithLifecycle()
    val weeklyReview = weeklyReviewState?.value
    var reviewOpen by remember { mutableStateOf(false) }
    var viewedReview by remember { mutableStateOf<WeeklyReview?>(null) }

    // 「记一笔」的动作抽屉（右边缘左滑）2026-10-01 已整体删除，改由底部导航中间的「+」承担
    Box(Modifier.fillMaxSize()) {
        HomeDashboard(
            state = listState, date = date, loading = loading,
            actionClearance = actionClearance, showAgenda = showAgenda, showWeightProgress = showWeightProgress,
            needsProfile = p == null || p.age <= 0 || p.targetWeightKg <= 0 || !metrics.isComplete,
            intake = energy?.intakeKcal ?: intake, target = target, gap = energy?.gap ?: (expenditure - intake), weight = currentWeight, initialWeight = initialWeight, targetWeight = targetWeight, water = water, waterGoal = waterGoal,
            weightRecords = bodyRecords,
            dayProgress = nearbyProgress::get,
            workoutKcal = exerciseKcal,
            workoutGoal = activityGoals.firstOrNull() ?: 0,
            onWorkoutDetail = {
                ExerciseNavigation.pendingDate.value = date
                navController.navigateToRecordPage(Routes.EXERCISE)
            },
            meals = foods.map { it.mealType }.distinct().size, agenda = dayAgenda,
            onDate = vm::setDate, onSetup = { navController.navigate(Routes.PROFILE_EDIT) },
            onFood = {
                DietNavigation.pendingDate.value = date
                com.healthdiary.app.ui.navigation.AddButtonState.set(true)
                navigateToTab(navController, Routes.DIET)
            },
            onWater = { showQuickWater = true },
            onExercise = {
                com.healthdiary.app.ui.navigation.AddButtonState.set(true)
                navigateToTab(navController, Routes.EXERCISE)
            },
            onWeight = { showQuickWeight = true },
            // 点「减重进度」整张卡 → 升起的减重详情面板（样式同热量透视）。
            // 「体重变化」完整页仍在，从面板底部的「查看完整趋势」进。
            onWeightDetail = { navController.navigate(Routes.WEIGHT_DETAIL) },
            onWaterDetail = { navController.navigate(Routes.WATER) },
            onCalorieDetail = { navController.navigate(Routes.calorieDetail(date)) },
            onAgenda = { navController.navigate(Routes.agenda(date)) },
            onAgendaEntry = { openAgendaEntry(navController, date, it) },
            onAgendaToggle = {
                if (it.isAuto && it.kind == AgendaKind.WEIGHT) {
                    if (it.done) undoWeightAgenda = it else showQuickWeight = true
                } else vm.toggleAgenda(date, it, !it.done)
            },
            onChat = { navController.navigate(Routes.CHAT) { launchSingleTop = true } },
            layoutSlots = homeLayoutSlots,
            monthExpense = monthExpenseSummary.first,
            expenseCount = monthExpenseSummary.second,
            latestSleep = latestSleep,
            latestNote = latestNote,
            checkinStats = checkinStats,
            onExpenses = { navController.navigate(Routes.EXPENSES) },
            onSleep = { navController.navigate(Routes.SLEEP) },
            onNotes = { navController.navigate(Routes.NOTES) },
            onAssessment = { navController.navigate(Routes.DAILY_ASSESSMENT) },
            onReports = { navController.openTool(container, Routes.REPORTS) },
            onPlan = { navController.navigate(Routes.PLAN) },
            onCustomize = { customizeOpen = true }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 紧凑三格直达卡：替代原本占 200dp 的空洞文案行，一屏清爽直达评估 / 趋势 / 计划
                val dark = LocalDarkTheme.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeQuickTile(
                        icon = EaseIcons.AutoAwesome,
                        label = "每日评估",
                        accent = HomeWidgetId.QUICK_LINKS.accent(dark),
                        modifier = Modifier.weight(1f),
                        onClick = { navController.navigate(Routes.DAILY_ASSESSMENT) }
                    )
                    HomeQuickTile(
                        icon = EaseIcons.BarChart,
                        label = "趋势周报",
                        accent = HomeWidgetId.WATER.accent(dark),
                        modifier = Modifier.weight(1f),
                        onClick = { navController.openTool(container, Routes.REPORTS) }
                    )
                    HomeQuickTile(
                        icon = EaseIcons.Flag,
                        label = "我的计划",
                        accent = HomeWidgetId.WEIGHT.accent(dark),
                        modifier = Modifier.weight(1f),
                        onClick = { navController.navigate(Routes.PLAN) }
                    )
                }
                weeklyReview?.let { review ->
                    com.healthdiary.app.ui.components.PersistentReminder(
                        com.healthdiary.app.data.ReminderEvent("weekly.review", review.weekStart, review.weekStart, 0)
                    ) { view ->
                        EaseCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                            onClick = { view { viewedReview = review; reviewOpen = true; vm.dismissWeeklyReview() } }
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(EaseIcons.CalendarToday, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text("上周回顾", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        weeklyReviewSummary(review),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(EaseIcons.KeyboardArrowRight, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        }
        if (customizeOpen) {
            HomeCustomizeSheet(
                slots = homeLayoutSlots,
                previewData = HomePreviewData(
                    date = date,
                    needsProfile = p == null || p.age <= 0 || p.targetWeightKg <= 0 || !metrics.isComplete,
                    intake = energy?.intakeKcal ?: intake,
                    target = target,
                    gap = energy?.gap ?: (expenditure - intake),
                    weight = currentWeight,
                    initialWeight = initialWeight,
                    targetWeight = targetWeight,
                    water = water,
                    waterGoal = waterGoal,
                    workoutKcal = exerciseKcal,
                    workoutGoal = activityGoals.firstOrNull() ?: 0,
                    weightRecords = bodyRecords,
                    agenda = dayAgenda,
                    monthExpense = monthExpenseSummary.first,
                    expenseCount = monthExpenseSummary.second,
                    latestSleep = latestSleep,
                    latestNote = latestNote,
                    checkinStats = checkinStats
                ),
                onUpdate = { next ->
                    scope.launch {
                        container.settingsStore.setHomeLayoutJson(serializeHomeLayout(next))
                        next.firstOrNull { it.widget == HomeWidgetId.WEIGHT_PROGRESS }?.let {
                            container.settingsStore.setHomeWeightProgressVisible(it.enabled)
                        }
                        next.firstOrNull { it.widget == HomeWidgetId.AGENDA }?.let {
                            container.settingsStore.setHomeAgendaVisible(it.enabled)
                        }
                    }
                },
                onReset = {
                    scope.launch {
                        val defaults = defaultHomeLayout(true, true)
                        container.settingsStore.setHomeLayoutJson(serializeHomeLayout(defaults))
                        container.settingsStore.setHomeWeightProgressVisible(true)
                        container.settingsStore.setHomeAgendaVisible(true)
                    }
                },
                onDismiss = { customizeOpen = false }
            )
        }
        if (reviewOpen && viewedReview != null) com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { reviewOpen = false }, scrollable = true) {
            com.healthdiary.app.ui.components.SheetHeader("上周回顾", { reviewOpen = false })
            Column(Modifier.padding(horizontal = 20.dp)) { WeeklyReviewCard(viewedReview!!) { vm.dismissWeeklyReview(); reviewOpen = false } }
        }
        undoWeightAgenda?.let { entry ->
            ConfirmDialog(
                title = "取消体重行程",
                message = "取消完成会删除当天的体重记录",
                confirmText = "删除记录",
                danger = true,
                onConfirm = {
                    undoWeightAgenda = null
                    vm.toggleAgenda(date, entry, false)
                },
                onDismiss = { undoWeightAgenda = null }
            )
        }
        if (showQuickWeight) com.healthdiary.app.ui.components.QuickWeightSheet(container, date) { showQuickWeight = false }
        if (showQuickWater) com.healthdiary.app.ui.components.QuickWaterSheet(container, date) { showQuickWater = false }


    }
}

/**
 * 首页会弹「恭喜」的徽章里程碑：天数 → 名称。
 *
 * 直接从徽章目录里取「连续打卡」那组，**不再手写一份**——手写的话，目录里加了新徽章
 * 这里就悄悄漏掉，两边说法也会慢慢对不上。
 */
private val badgeMilestones: List<Pair<Int, String>> = BadgeCatalog.all
    .filter { it.group in BadgeCatalog.POPUP_GROUPS }
    .map { it.threshold to it.name }

/** 见 [navigateToMainTab]：跳主 Tab 只有那么一个实现，别再抄一份 */
private fun navigateToTab(navController: NavController, route: String) =
    navController.navigateToMainTab(route)

/**
 * 「今日计划」里点某一行 → 进这一项**对应的功能页**（需求：每一项可以点击进入对应功能）。
 *
 * 按类型分派：
 * - 体重 → 身体数据页（记一笔体重）
 * - 系统运动 → 今日运动页（勾选 / 看安排）
 * - 用户自建的运动（`FITNESS`）→「运动」Tab
 * - 打卡 / 其它 / 自建项 → 今日行程页（那里能看全、能编辑）
 *
 * ⚠️ 这只是**导航**分派，不碰任何状态：勾选/取消统一走 `HomeViewModel.toggleAgenda`
 * （它和行程页共用 `setAgendaChecked`）。
 *
 * 幂等：`launchSingleTop` 保证连点两次不会叠出两个页面。
 */
private fun openAgendaEntry(navController: NavController, date: String, entry: AgendaEntry) {
    when (entry.kind) {
        AgendaKind.WEIGHT -> navController.navigate(Routes.BODY) { launchSingleTop = true }
        AgendaKind.EXERCISE ->
            navController.navigate(Routes.todayExercise(date)) { launchSingleTop = true }
        AgendaKind.FITNESS -> navigateToTab(navController, Routes.EXERCISE)
        else -> navController.navigate(Routes.agenda(date)) { launchSingleTop = true }
    }
}

/**
 * 首页的「上周回顾」卡。
 *
 * 需求要点是「**未达成也显示**，而不是完成了才显示、没完成就沉默」——
 * 所以这张卡只在有没达成的项时出现（判据在 `shouldShowWeeklyReview`），
 * 而且**语气必须是鼓励而不是问责**：它是来递台阶的，不是来记账的。
 *
 * ⚠️ 门槛数字（3 天 / 5 天）**不是用户设的**——项目里没有这个设置项。
 * 所以文案里把门槛写出来（「目标 3 天」），否则用户会以为是自己什么时候设过、
 * 或者以为 App 在凭空定规矩。
 */
@Composable
private fun WeeklyReviewCard(
    review: WeeklyReview,
    onDismiss: () -> Unit
) {
    SoftCard(
        // 2026-10-01 统一视觉：去掉暖琥珀底，改纯白。这张卡是「递台阶」不是「警告」，
        // 靠徽标和文字语气表达就够了，不必再铺一层颜色
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(EaseIcons.CalendarMonth, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_weekly_review),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    // 只说没达成的那一项。都写上去会让「做到了的那项」也显得像在挨批
                    weeklyReviewSummary(review),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.home_ignore),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            // 鼓励性收尾：不追问、不给「补做」按钮——上周已经过去了，
            // 能做的只有这周，所以话说到「这周可以补回来」为止
            stringResource(R.string.home_review_catchup),
            style = MaterialTheme.typography.labelSmall,
            color = WeeklyWarm
        )
    }
}

/** 「上周回顾」卡正文：只列没过线的那几项，并带上门槛 */
@Composable
private fun weeklyReviewSummary(review: WeeklyReview): String {
    val parts = buildList {
        if (!review.workoutMet) {
            add(stringResource(R.string.home_review_workout, review.workoutDays, review.workoutGoal))
        }
        if (!review.foodMet) {
            add(stringResource(R.string.home_review_food, review.foodDays, review.foodGoal))
        }
    }
    // 两个都没达成时用顿号连起来读着更像一句话；只有一项时直接用它
    return parts.joinToString("，")
}

/**
 * 首页顶栏那枚 **小易入口**：一颗星芒 + 「小易」两个字，**没有底、没有胶囊**。
 *
 * ## 为什么是「裸的」而不是又一颗胶囊
 *
 * 顶栏右侧本来就有两个圆形图标按钮（提醒、设置）。再塞第三颗**有底色的胶囊**进去，
 * 三个东西会互相抢，而且一眼看过去像「三个同级动作」——但小易不是一个动作，
 * 它是一个**地方**。做成纯文字 + 星芒之后，它读起来是「标题旁边的一个入口」，
 * 权重低于右边那两颗按钮，也不占用它们的视觉预算。
 *
 * 这也正好对上需求：「不强制使用胶囊形状」「不要机械地增加一个胶囊按钮」。
 *
 * ## 位置与尺寸
 *
 * 放在铃铛**左边**：一个「记东西 / 问一句」的入口比「看提醒」更常按，
 * 放内侧离拇指更近，也刚好落在标题和两个图标按钮之间，不挤谁。
 * 视觉只有约 60×24dp，但外面套了 `defaultMinSize(48.dp)` 把触控区补到 Material 的下限。
 *
 * ## 三套主题的差异
 *
 * 位置、尺寸、交互三套完全一样，只有**星芒的颜色**变：
 * 纸感下换成暖金（蓝紫的星压在一块暖纸页面上像从别的 App 抠下来的），
 * 其他主题使用主题强调色。
 * 文字色一律走 `colorScheme.primary`，所以纸感是金棕、玻璃是品牌蓝。
 *
 * 按下时浮出一层很淡的主色底（松手就消失）—— 反馈要有，但**不要常驻一块底**。
 */
@Composable
private fun XiaoyiHomeEntry(onClick: () -> Unit) {
    val paper = LocalAppTheme.current == AppTheme.PAPER
    val dark = LocalDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(14.dp)
    val sparkleInk = if (paper) PaperAccent else accent

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(110),
        label = "xiaoyiScale"
    )
    val pressBg by animateColorAsState(
        targetValue = if (pressed) accent.copy(alpha = if (dark) 0.18f else 0.08f)
        else Color.Transparent,
        animationSpec = tween(140),
        label = "xiaoyiBg"
    )

    Box(
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(pressBg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier.graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiSparkle(size = 15.dp, tint = sparkleInk)
            Spacer(Modifier.width(4.dp))
            Text(
                "小易",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

/**
 * 顶部轻量工具栏（48dp 透明）：左侧品牌标 + 名称，右侧三个入口。
 *
 * 2026-10-11 加了「AI 快捷记录」胶囊。原来这里只有提醒 + 设置两个图标按钮，
 * 而那一条「顶部只保留一个简洁的提醒图标」的旧要求，是**在 AI 记录还没有
 * 快捷入口**的前提下定的——现在 AI 记录的入口在首页是缺位的（旧入口随左滑面板
 * 一起没了，`Routes.METRIC_SCAN` 一度成了死路由），所以这里补一个**小胶囊**而不是
 * 又一个大卡片：既不违反「顶栏要干净」，也把那个功能重新变得够得着。
 *
 * 日期切换**不在这里**：它在上面那条 `UnifiedDateBar` 上。
 */
@Composable
private fun HomeTopBar(onSettings: () -> Unit, onReminder: () -> Unit, onAi: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 首页左上角：App 图标 + 名称。标本身是共享组件——
        // 登录引导页用的是同一个，两处不会长歪
        EaseBrandMark(size = 26.dp, modifier = Modifier.padding(start = 12.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            "Ease",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.weight(1f))

        // AI 快捷记录：星芒 + 「AI」的小胶囊。放在**铃铛左边** ——
        // 一个「记东西」的入口比「看提醒」更常按，放内侧离拇指更近，
        // 同时也刚好落在两个图标按钮和标题之间，不挤谁
        XiaoyiHomeEntry(onClick = onAi)
        Spacer(Modifier.width(2.dp))

        // 提醒：进「今日行程」看今天还有什么没做。App 没有通知中心，
        // 所以这里不假装有未读、不带红点——它就是一个直达入口。
        // ⚠️ 40dp → 48dp（规格四：触摸区 ≥48dp）：`Modifier.size` 会**覆盖**
        // IconButton 自带的 48dp 最小触区，写 40dp 就是真的只有 40dp
        IconButton(onClick = onReminder, modifier = Modifier.size(48.dp)) {
            Icon(
                EaseIcons.NotificationsNone, stringResource(R.string.home_reminder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // 点击反馈：齿轮转 15° 再弹回。纯手感，不影响跳转
        val gearRot = remember { Animatable(0f) }
        val gearScope = rememberCoroutineScope()
        IconButton(
            onClick = {
                onSettings()
                gearScope.launch {
                    gearRot.snapTo(0f)
                    gearRot.animateTo(15f, tween(120))
                    gearRot.animateTo(
                        0f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                    )
                }
            },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                EaseIcons.Settings, stringResource(R.string.set_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = gearRot.value }
            )
        }
    }
}

@Composable
private fun ProfileSetupCard(onClick: () -> Unit) {
    SoftCard(
        onClick = onClick,
        contentPadding = PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_setup_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.home_setup_sub),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onClick) { Text(stringResource(R.string.home_setup_action)) }
        }
    }
}

/**
 * 今日摄入概览 —— 首页第一核心。
 *
 * ```
 * ▍今日摄入                            三餐明细 ›
 * 热量缺口 ›
 * 1310 kcal
 * ▓▓▓▓▓▓░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  24%
 * ─────────────────────────────────────────────
 * 已摄入 712 kcal   还可摄入 2310 kcal   基础代谢 2273 kcal
 * ─────────────────────────────────────────────
 * ● 蛋白质 31/151g  ● 碳水 44/378g  ● 脂肪 46/101g
 * ```
 *
 * ## 主数字是「热量缺口」（2026-10-01 从「还可摄入」换过来）
 *
 * 口径：**缺口 = 日总消耗(TDEE) − 已摄入**，日总消耗和目标摄入**共用同一个 TDEE**。
 *
 * ⚠️ 不要退回旧口径「基础代谢 + 运动消耗 − 已摄入」：那条用的是 BMR 而不是 TDEE，
 * 而目标摄入踩在 TDEE（BMR × 活动系数，本例 2273 × 1.55 ≈ 3522）上，
 * 于是**吃满目标 3022 那天**会算出 2273 − 3022 = −749，把「刚好达标」显示成「盈余 749」。
 * 换了口径之后吃满目标恰好等于预设缺口（3522 − 3022 = 500），正负号才有意义。
 * 不含当天运动消耗：活动系数本身就在折算一天的活动量，再叠加运动会重复计算。
 *
 * 颜色：缺口为正 → 绿；为负（吃多了）→ 琥珀橙，标签换成「热量盈余」且**数字不带负号**；
 * 今天一笔都没记 → 灰色 `--`（缺口无从谈起，不能拿 TDEE 当缺口摆出来）。
 * 「还可摄入」退到下面三栏，仍按老算法（目标 − 已摄入）。
 *
 * ## 为什么是横条不是圆环
 *
 * 圆环占掉近一半宽度却只表达一个比例。需求也明确说了「不要做巨大圆环」。
 * 现在是一条横贯整卡的比例条，入场时从 0 平滑长到当前值；右侧那枚百分比跟它同源。
 *
 * ## 点按：两个目标，别搞混
 *
 * - **整卡**（含「三餐明细 ›」）→ 饮食页，看完整三餐
 * - **「热量缺口」那一块**（标签 + 大数字 + ›）→ 热量缺口详情页
 *
 * 这一块自己挂了一层 `clickable`，内层会吃掉事件，不会冒泡去触发整卡那个。
 * 它旁边那个 14dp 灰箭头就是为了让「这里能点」看得出来。
 *
 * ⚠️ **不能用 `SoftCard(onClick = ...)`**：M3 的 clickable Surface
 * 按下时会给整张卡叠一层状态色，而这张卡几乎占满一屏——表现是「点一下整个页面前后
 * 暗一档」（用户报过这个）。这里自己挂 `clickable` + `indication = null`，
 * 按压反馈交给 [pressScale] 的轻微缩放。
 */
@Composable
private fun CaloriesCard(
    intake: Float,
    target: Float,
    /**
     * 全天总消耗 = 基础代谢 + 日常活动额外消耗 + 专项运动额外消耗（`util/DailyEnergy.kt`）。
     * 热量缺口 = 它 − 已摄入。**不是** `BMR × 活动系数`，也不再是裸的 BMR。
     */
    tdee: Float,
    bmr: Float,
    proteinG: Float,
    carbG: Float,
    fatG: Float,
    isToday: Boolean,
    /** 今日 0 摄入：数字压暗，那句话换成可点的引导 */
    empty: Boolean,
    /** 整卡 / 「三餐明细」都走这里：去饮食页看完整三餐 */
    onOpen: () -> Unit,
    /** 空态那行引导：跳去饮食页记一笔 */
    onAddFood: () -> Unit,
    /** 点「热量缺口」那一块：去热量缺口详情页，那里把它怎么算的摊开讲 */
    onOpenCalorieDetail: () -> Unit
) {
    val dark = LocalDarkTheme.current
    // 2026-10-02：这一页的强调色改成**当前 tone 的 accent**（这张卡是 Blue），
    // 不再读 colorScheme.primary——primary 是主题角色色（#3D6FE0），accent 是配色规范里的
    // 点缀色（#5B7CFA），两者不是同一个值，混用会让同一张卡上出现两种蓝。
    // 只换了「进度条 + 卡内强调文字」，下面三档状态里的绿/橙红是**语义色**，保留。
    val accent = MaterialTheme.colorScheme.primary
    val ratio = if (target > 0f) intake / target else 0f
    // 三档状态：<90% 蓝 / 90–100% 绿（接近目标）/ >100% 橙红（超标）
    val state = intakeStateOf(intake, target)
    val stateColor = when (state) {
        IntakeState.Near -> AccentOk
        IntakeState.Over -> AccentOver
        else -> accent
    }
    val track = MaterialTheme.colorScheme.primary.copy(alpha = .12f)

    val interaction = remember { MutableInteractionSource() }
    // 比例条入场：从 0 长到当前值。identity = Unit → 进首页播一次，
    // 之后记了东西只平滑跟随。夹在 0..1：超标时条子画满，不溢出容器
    val barGrow by rememberIntroFloatState(
        target = ratio.coerceIn(0f, 1f),
        identity = Unit,
        intro = tween(durationMillis = 760, delayMillis = 80, easing = FastOutSlowInEasing)
    )
    // 营养素条错开一点点长出来，比主条晚 90ms，形成「主条先落、细条跟上」的节奏
    val macroGrow = rememberIntroFloatState(
        target = 1f,
        identity = Unit,
        intro = tween(durationMillis = 700, delayMillis = 90, easing = FastOutSlowInEasing)
    )
    val (proteinGoal, carbGoal, fatGoal) = Calculations.macroGoals(target)
    val remaining = remainingValue(intake, target, state)
    // 热量缺口 = 日总消耗(TDEE) − 已摄入。⚠️ **不复用 `Calculations.dailyGap`**：
    // 那条是「BMR + 运动消耗 − 摄入」，和目标摄入踩的 TDEE 不是同一套数据，见本函数 KDoc
    val gap = calorieGap(tdee, intake)
    // 正缺口（在减）→ 绿；负缺口（吃多了）→ 琥珀橙。
    // 用 AccentGap 这支是因为「全 App 只有热量用这个色」（theme/Color.kt），
    // 不要为「盈余」另开一支橙——同一张卡上两个橙会分不清哪支是什么
    val gapColor = if (gap < 0f) AccentGap else AccentOk

    SoftCard(
        modifier = Modifier.pressScale(0.992f, interactionSource = interaction),
        // 渐变底：这张卡是首页主视觉，用一层极浅蓝把它从其余白卡里抬出来。
        // 玻璃主题下会被 SoftCard 忽略（玻璃有自己的底），深色模式走另一组暗色
        // 全 App **唯一**允许有底色的卡：规格指定的极淡蓝 #F6F8FF（暗色走对应暗值）。
        // 原来是 From→To 的斜向渐变，现在改成常数平涂——统一视觉要求底色是「一层色」，
        // 不是「一个渐变」
        // 2026-10-02：全 App 唯一那张「允许有底色」的极淡蓝卡下线，
        // 改用统一的 tone（这张是饮食/热量 → Blue）
        tone = CardTone.Blue,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(interactionSource = interaction, indication = null, onClick = onOpen),
            // ⚠️ 8dp → 7dp：主数字从 32sp 抬到 36sp（行高 38→42）多出 4dp，
            // 全部从这 5 道间隙里扣回来——卡片总高度**不比改之前高**（净矮 1dp）
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // ---- 标题行 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 2026-10-01 统一视觉：标题前那根 4dp 蓝色竖条去掉。
                // 卡片标题统一「纯文字 + 半粗」，不靠装饰件区分层级
                Text(
                    if (isToday) stringResource(R.string.home_intake_today) else stringResource(R.string.home_intake_day),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cardTitleColor()
                )
                Spacer(Modifier.weight(1f))
                // 整卡已经可点，这里只是把「点了会去哪」写明白
                Text(
                    stringResource(R.string.home_meal_detail),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Icon(
                    EaseIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }

            // ---- 主数字：热量缺口 ----
            // 这一整块可点 → 热量缺口详情页（那里把口径摊开成拆解等式）。
            // 整卡本身的点击是去饮食页，两者目标不同，所以这里自己挂一层 clickable：
            // 内层 clickable 会吃掉事件，不会再冒泡去触发整卡的 onOpen。
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCalorieDetail)
                    .padding(horizontal = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        gapLabel(gap),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (empty) MaterialTheme.colorScheme.onSurfaceVariant
                        else gapColor.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.width(2.dp))
                    // 14dp 灰箭头（›）：表示这一块可以点进去看详情。
                    // ⚠️ 尺寸压在 labelSmall 那一行之内（14dp < 16dp 行高），不能把这一行顶高——
                    // 卡片高度是卡死的
                    Icon(
                        EaseIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.height(1.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    if (empty) {
                        // 今天一笔都没记 → 缺口无从谈起。摆一个压暗的「--」，
                        // 而不是把 TDEE 当缺口亮出来（那是「还没吃」，不是「缺口 3522」）。
                        // 字号行高与下面那个数字**逐项对齐**，切换时整卡不会跳
                        Text(
                            "--",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    } else {
                        RollingNumber(
                            value = abs(gap).toDouble(),
                            identity = Unit,
                            formatter = { Format.kcal(it.toFloat()) },
                            // 36sp：规格定的主数字字号。行高跟着抬到 42sp，
                            // 否则等宽数字会贴到上一行标签上
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            // ⚠️ 取绝对值：「热量盈余」时**不显示负号**，
                            // 正负由标签和颜色表达，数字本身永远是非负的
                            color = gapColor
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "kcal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                // 固定一行高度：空态提示与非空态的那句话**都只占一行 labelSmall**，
                // 切换时卡片高度不会跳
                Box(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.CenterStart) {
                    if (empty) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onAddFood)
                                .padding(horizontal = 2.dp)
                        ) {
                            Text(
                                stringResource(R.string.home_no_record),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                EaseIcons.ArrowRight,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    } else {
                        Text(
                            stringResource(R.string.home_target, Format.kcal(target)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            // ---- 横向进度条 + 百分比 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(track)) {
                    if (barGrow > 0.001f) Box(Modifier.fillMaxWidth(barGrow).height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(stateColor.copy(alpha = 0.55f), stateColor))))
                }
                Spacer(Modifier.width(10.dp))
                Text("${(ratio * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (empty) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else stateColor)
            }

            // ---- 三项参照：一行三列 ----
            // 2026-10-01：中间那栏从「目标摄入」换成「还可摄入」（目标摄入挪到主数字下面那行小字）。
            // 三栏都是 weight(1f) → 等宽；字号/颜色都走 IntakeStat 同一份，不在这里单独覆盖
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntakeStat(stringResource(R.string.home_eaten), intake, modifier = Modifier.weight(1f))
                // 「还可摄入」按老算法（目标 − 已摄入）；超标时标签自己变成「已超出」
                IntakeStat(remainingLabel(state), remaining, modifier = Modifier.weight(1f))
                IntakeStat(stringResource(R.string.home_bmr), bmr, modifier = Modifier.weight(1f))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

            // ---- 营养素：一行三列，每列「圆点 + 名称 + 克数」一行 + 6dp 细条 ----
            if (proteinGoal > 0f) {
                // 有热量目标 → 每栏各有自己的克数目标，条长 = 克数 ÷ 目标
                MacroMiniRows(
                    proteinG = proteinG,
                    carbG = carbG,
                    fatG = fatG,
                    proteinGoal = proteinGoal,
                    carbGoal = carbGoal,
                    fatGoal = fatGoal,
                    progress = macroGrow.value,
                    barHeight = 6.dp,
                    empty = empty
                )
            } else {
                // 没设档案 → 没有目标，回落到原来的「三段拼满整条」
                Column {
                    MacroStackBar(
                        proteinG = proteinG,
                        carbG = carbG,
                        fatG = fatG,
                        progress = macroGrow.value,
                        height = 6.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    MacroLegend(proteinG, carbG, fatG)
                }
            }
        }
    }
}

/** 摄入状态。只有这三档会改变主色，别再加取值——多一档就多一套颜色要维护 */
internal enum class IntakeState { Under, Near, Over }

/**
 * 摄入状态判定。**主色、「还可摄入」那一栏的标签和数值都只读这里。**
 *
 * 抽成纯函数是为了能单测边界：90% 和 100% 这两个点差一点点，视觉上却是蓝 / 绿 / 橙红三档，
 * 而它们在真机上很难凑出来（要刚好吃到那个量）。
 *
 * ⚠️ 判据写的是 `intake >= target * 0.9f` 而不是 `intake / target >= 0.9f`：后者多一次除法，
 * 在边界值上会因浮点误差偶尔落到不同的一档。
 */
internal fun intakeStateOf(intake: Float, target: Float): IntakeState = when {
    // 没设档案（没有目标）就无从谈进度，一律走蓝
    target <= 0f -> IntakeState.Under
    intake > target -> IntakeState.Over
    intake >= target * 0.9f -> IntakeState.Near
    else -> IntakeState.Under
}

/**
 * 今日热量缺口 = 全天总消耗 − 已摄入。
 *
 * ## ⚠️ 两个操作数必须是同一套口径里的值
 *
 * 传进来的 `expenditure` 只能是 `util/DailyEnergy.kt` 算出来的**全天总消耗**
 * （基础代谢 + 日常活动额外消耗 + 专项运动额外消耗），不能是裸 BMR、也不能是别处
 * 另算的一个数。历史上这里踩过两次坑：
 * - 老公式「基础代谢 + 运动消耗 − 摄入」拿 BMR 去打目标摄入的 TDEE，
 *   **吃满目标 3022 那天**会算出 `2273 − 3022 = −749`，把「刚好达标」显示成「盈余 749」，
 *   正负号完全是反的；
 * - 更早的一版又把运动挡在外面，于是删掉运动缺口不动。
 *
 * 现在全天总消耗这一个值同时供「缺口」和「目标摄入」使用，两者不会再打架。
 *
 * 抽成纯函数是为了能单测边界：吃满目标、持平、盈余这三个点真机上很难凑。
 */
internal fun calorieGap(expenditure: Float, intake: Float): Float = expenditure - intake

/**
 * 缺口那行标签。缺口为负（吃多了）时换成「热量盈余」，
 * 数字本身仍按绝对值显示——正负交给标签和颜色表达，不靠一个小小的负号。
 *
 * 边界取 `gap < 0`：**刚好持平时算「缺口 0」而不是「盈余 0」**。
 */
@Composable
internal fun gapLabel(gap: Float): String = stringResource(gapLabelRes(gap))

/**
 * [gapLabel] 里「取哪条资源」的那一半，抽成**纯函数**。
 *
 * i18n 之后文案改由 `stringResource` 提供，而它只能在 `@Composable` 里调——
 * 于是 `IntakeStateTest` 这种纯 JVM 单测一行都跑不了了（整个单测源集编译不过）。
 * 分支判断留在这一层，界面那版只剩一层外壳，单测就能继续钉边界。
 */
@StringRes
internal fun gapLabelRes(gap: Float): Int =
    if (gap < 0f) R.string.home_surplus else R.string.home_deficit

/** 中间那一栏的标题：超标时是「已超出」，其余是「还可摄入」 */
@Composable
internal fun remainingLabel(state: IntakeState): String = stringResource(remainingLabelRes(state))

/** 见 [gapLabelRes] 里为什么要把「取哪条资源」单独拆出来 */
@StringRes
internal fun remainingLabelRes(state: IntakeState): Int =
    if (state == IntakeState.Over) R.string.home_over else R.string.home_remaining

/** 中间那一栏的数值：超标时是超出量，其余是剩余量（不会为负） */
internal fun remainingValue(intake: Float, target: Float, state: IntakeState): Float =
    if (state == IntakeState.Over) intake - target else (target - intake).coerceAtLeast(0f)

/**
 * 「已摄入 / 还可摄入 / 基础代谢」三栏之一。
 *
 * ⚠️ 三栏**必须长得一样**：等宽（调用方 `weight(1f)`）、同字号、同颜色。
 * 2026-10-01 换主数字之后，主角是上面那个「热量缺口」，这三栏全是参照值——
 * 「还可摄入」不再享受主色 + 大字号那一档待遇（那是它当主角时的旧样式），
 * 谁都不许在这里单独上色，层级差靠「不跟主数字抢」来拉。
 *
 * ⚠️ 字号刻意收了一档（bodySmall）：每列约 100dp，再大一号 `3,022 kcal` 就会换行或截断。
 */
@Composable
private fun IntakeStat(
    label: String,
    value: Float,
    modifier: Modifier = Modifier
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = muted.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                Format.kcal(value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(3.dp))
            Text(
                "kcal",
                style = MaterialTheme.typography.labelSmall,
                color = muted.copy(alpha = 0.55f),
                modifier = Modifier.padding(bottom = 1.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 首页底部一行式入口卡
// ---------------------------------------------------------------------------

/** 「今日评估」那几枚小标签的尺寸 */
private val ChipH = 22.dp
private val ChipRadius = 11.dp
private val ChipPadH = 9.dp
private val ChipGap = 6.dp
private val ChipTextStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)

/** 一行最多显示几枚标签。放不下的**丢掉、不换行**（换行会把卡撑高，这套卡要的就是矮） */
private const val CHIP_MAX = 3


/**
 * 首页「今日食谱」一行。只在今天落在某个方案的进行区间里时出现（见调用点的判空）。
 *
 * 点它去饮食页 —— 那才是能点「已吃」、能改克数的地方。
 */
@Composable
private fun TodayMealPlanBar(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    SoftCard(
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.pressScale(0.992f, interactionSource = interaction),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                EaseIcons.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                EaseIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * 首页底部的「你的专属计划」入口。
 *
 * 需求要求它**降低视觉占比**：原来是一张带 36dp 圆形图标底的卡片，占了和
 * 「今日评估」一样的分量。现在压成**一行**——一句标题 + 一句说明 + 右侧文字入口，
 * 没有大图标、没有尾随箭头，靠页脚这个位置本身表达「还有一层更细的」。
 */
@Composable
private fun PlanEntryCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    // ⚠️ 内边距**不要自己传**：以前这里是 (14,12)，比别的卡片窄 6~8dp，
    // 结果这张卡的标题左边缘跟「今日评估」「减重进度」对不齐，一眼能看出来。
    // 走 EaseCard 的默认 20dp，全 App 卡片的文字左边缘就都在同一条竖线上
    EaseCard(
        tone = CardTone.Blue,
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.pressScale(interactionSource = interaction),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.home_plan_entry_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cardTitleColor(),
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.home_plan_entry_sub),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.home_plan_entry_action),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                EaseIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** 「今日评估」摘要里的一枚小标签 */
private data class MiniChip(val text: String, val color: Color)

/**
 * ⚠️ **饮食占比的两个阈值就在这两个数上**：低于 [DIET_LOW] 橙色、[DIET_LOW]–[DIET_HIGH] 绿色、
 * 高于 [DIET_HIGH] 红色。要调分档改这里就够了。
 */
private const val DIET_LOW = 50
private const val DIET_HIGH = 100

/**
 * 今日评估的三个小标签。
 *
 * 蛋白质那枚**只在「有异常项」时才出**：三项全绿等于三句「很好」，白占一行位置。
 * 但它自己正常时用绿字 —— 用户才知道「这项我看过了，没问题」，而不是「漏了」。
 */
@Composable
private fun assessmentChips(
    intake: Float,
    target: Float,
    exerciseKcal: Float,
    proteinLow: Boolean
): List<MiniChip> {
    val pct = if (target > 0f) (intake / target * 100f).toInt() else 0
    val dietColor = when {
        pct > DIET_HIGH -> AccentOver
        pct >= DIET_LOW -> AccentOk
        else -> AccentGap
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val out = mutableListOf(MiniChip(stringResource(R.string.home_assess_diet, pct), dietColor))
    out += if (exerciseKcal > 0f) MiniChip(stringResource(R.string.home_assess_exercise, Format.kcal(exerciseKcal)), AccentOk)
    else MiniChip(stringResource(R.string.home_assess_no_exercise), muted)
    val anyAbnormal = dietColor != AccentOk || exerciseKcal <= 0f || proteinLow
    if (proteinLow) out += MiniChip(stringResource(R.string.home_assess_protein_low), AccentGap)
    else if (anyAbnormal) out += MiniChip(stringResource(R.string.home_assess_protein_ok), AccentOk)
    return out
}

/**
 * 今日评估入口：AI 星标 + 标题 + 一排小标签 + 「查看今日建议 ›」。
 *
 * ## 为什么和别处长得不一样
 *
 * 需求要它「更像 Ease 的智能反馈，而不是普通数据卡」。所以底色不是纯 surface，
 * 而是往品牌色上 lerp 一点点（`lerp(surface, primary, 0.05f)`）——**极淡**，
 * 不到「彩色卡片」的程度，但和上面那几张中性卡一眼分得开。
 * 左侧用 [AiSparkle]（周期记录页的 AI 点评也使用此图标），
 * 把「这是系统给你的判断」这层意思带出来。
 *
 * ## 标签宽度是量出来的
 *
 * 一行塞不下就把后面的丢掉（需求：不换行）。用「按字数估算」在中英文混排、
 * 字体缩放变化时会失准，那正是要避免的。
 */
@Composable
private fun DailyAssessmentEntryCard(
    intake: Float,
    target: Float,
    exerciseKcal: Float,
    proteinLow: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    SoftCard(
        tone = CardTone.Blue,
        onClick = onClick,
        interactionSource = interaction,
        modifier = Modifier.pressScale(interactionSource = interaction),
        // 2026-10-01 统一视觉：去掉紫色调底，改纯白。
        // 「这是智能反馈」由左侧的 AiSparkle 表达，不靠底色
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AiSparkle()
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.home_assessment),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = cardTitleColor()
            )
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.home_assessment_action),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                EaseIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        BoxWithConstraints {
            val chips = assessmentChips(intake, target, exerciseKcal, proteinLow)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val shown = remember(chips, maxWidth, density) {
                val picked = mutableListOf<MiniChip>()
                var used = 0f
                for (c in chips) {
                    if (picked.size >= CHIP_MAX) break
                    val textW = with(density) {
                        measurer.measure(c.text, style = ChipTextStyle).size.width.toDp().value
                    }
                    val w = textW + ChipPadH.value * 2
                    val need = if (picked.isEmpty()) w else ChipGap.value + w
                    if (picked.isNotEmpty() && used + need > maxWidth.value) break
                    picked += c
                    used += need
                }
                picked
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ChipGap)) {
                shown.forEach { c ->
                    Box(
                        Modifier
                            .height(ChipH)
                            .clip(RoundedCornerShape(ChipRadius))
                            .background(c.color.copy(alpha = 0.14f))
                            .padding(horizontal = ChipPadH),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(c.text, style = ChipTextStyle, color = c.color, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeQuickTile(
    icon: com.healthdiary.app.ui.icons.EaseGlyph,
    label: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EaseCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, Modifier.size(16.dp), tint = accent)
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
