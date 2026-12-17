@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.healthdiary.app.ui.plan

import com.healthdiary.app.data.accountStorageKey

import androidx.compose.ui.res.stringResource
import com.healthdiary.app.R
import com.healthdiary.app.ui.icons.EaseIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.EaseToolbarButton
import com.healthdiary.app.ui.components.WheelTimePicker
import com.healthdiary.app.ui.components.*
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppCheckbox
import com.healthdiary.app.ui.components.ProgressRing
import com.healthdiary.app.ui.components.RollingNumber
import com.healthdiary.app.ui.components.SectionTitle
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.enterStagger
import com.healthdiary.app.ui.components.rememberEnterProgressState
import com.healthdiary.app.ui.components.rememberIntroFloatState
import com.healthdiary.app.ui.components.pressScale
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.MealSlot
import com.healthdiary.app.util.MealSlotPlan
import com.healthdiary.app.util.TrendKind
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.recommend.DiningMethod
import com.healthdiary.app.util.recommend.FoodBudget
import com.healthdiary.app.ui.exercise.navigateToExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import com.healthdiary.app.util.recommend.RecommendPrefs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.CardTone
import com.healthdiary.app.ui.components.EaseFilterChip
import com.healthdiary.app.ui.components.LocalCardTone
import com.healthdiary.app.ui.components.easeFieldColors
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.data.mealplan.DailyDietRecipe

/** 计划页的两支状态色：达标绿 / 提醒琥珀。全页只有这两个"语义色" */
private val PlanOkGreen = Color(0xFF34A853)
private val PlanWarnAmber = Color(0xFFF0A546)

/** 专属减肥计划：目标 + 计划内容 + 今日监督提醒 + 近7天执行 */
@Composable
fun WeightLossPlanScreen(container: AppContainer, navController: NavController) {
    val vm: WeightLossPlanViewModel = viewModel { WeightLossPlanViewModel(container) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val photoStore = remember(context.applicationContext) { com.healthdiary.app.data.PlanFigurePhotoStore(context.applicationContext) }
    val photoEmail by container.settingsStore.localOwner.collectAsStateWithLifecycle(initialValue = null)
    val photoOwner = photoEmail?.let(::accountStorageKey)
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val aiNote by vm.aiNote.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    // 今天哪几餐已经吃了。**存在 VM 里、点了就落库**，所以这里没有「保存」这一步
    val mealsDone by vm.mealsDone.collectAsStateWithLifecycle()
    val todayPlan by vm.todayPlan.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var showTimes by remember { mutableStateOf(false) }
    var todayInit by remember { mutableStateOf(false) }

    // ⚠️ 入场时间轴必须提到 `when` **之上**：`reload()` 是「把 plan 置 null 再重算」，
    // 那一刻 `PlanContent` 整个被 dispose，时间轴若放在里面就会在「调整计划 / AI 制定目标」
    // 之后重播一遍入场。挂在这一层就不会被连坐。
    val enter = rememberEnterProgressState(Unit)
    LaunchedEffect(plan) {
        if (plan?.ready == true && !todayInit) {
            todayInit = true
            vm.ensureToday()
        }
    }
    // 从「AI 推荐设置」回来时重新读一次条件。**只在用户真的改了设置时才重出推荐**——
    // 进去看一眼就返回是空操作，否则他手动勾过的清单会被无声重置（判定逻辑在 VM 里）
    LaunchedEffect(Unit) { vm.onPrefsMaybeChanged() }

    val scrollState = rememberScrollState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.tool_plan),
        onBack = { navController.popBackStack() },
        scrollState = scrollState,
        actions = {
            EaseToolbarButton(
                icon = EaseIcons.Forum,
                description = "问小易",
                onClick = { navController.navigate(Routes.CHAT) { launchSingleTop = true } }
            )
        }
    ) { topInset ->
        when {
            plan == null -> Unit
            !plan!!.ready -> {
                val incomplete = plan!!
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(top = topInset, bottom = 24.dp + navBottom)
                ) {
                    if (incomplete.dailyDiet?.recipe != null) {
                        Column(Modifier.padding(horizontal = 20.dp)) {
                            TodayDietSection(incomplete, readOnly, emptySet(), { showTimes = true }, {}) {
                                navController.navigate(Routes.mealPlanDetail(it.id, it.dayIndex))
                            }
                        }
                    }
                    SoftCard(tone = CardTone.Blue,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 60.dp),
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Text("还差一点点", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "先完善身高、体重与目标体重，即可生成专属减肥计划。",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { navController.navigate(Routes.PROFILE_EDIT) }) { Text("去完善档案") }
                    }
                }
            }
            else -> PlanContent(
                p = plan!!,
                photoStore = photoStore,
                photoOwner = photoOwner,
                onSaveMetric = vm::updateFigureMetric,
                // PlanContent 是个纯展示组件（连 container 都不收），只读态得从外面传进去——
                // 不让它自己去读 DataStore，那会把「一个画界面的函数」和「同步状态」绑在一起
                readOnly = readOnly,
                scrollState = scrollState,
                topInset = topInset,
                bottomInset = navBottom,
                modifier = Modifier.fillMaxSize(),
                enter = enter,
                prefs = prefs,
                aiNote = aiNote,
                aiBusy = aiBusy,
                mealsDone = mealsDone,
                todayPlan = todayPlan,
                onEdit = { showSettings = true },
                onPrefs = { navController.navigate(Routes.PLAN_PREFS) },
                onAi = { vm.aiSetTarget() },
                onClearAi = { vm.clearAiNote() },
                onShuffle = { vm.generateToday() },
                onToggleMeal = vm::toggleMeal,
                onTogglePlan = { entry, checked -> vm.toggleTodayPlan(entry, checked) },
                onManagePlans = { navController.navigateToExercisePlan() },
                onOpenHistory = { navController.navigate(Routes.PLAN_HISTORY) },
                onEditTimes = { showTimes = true },
                onViewRecipe = { navController.navigate(Routes.mealPlanDetail(it.id, it.dayIndex)) }
            )
        }
    }

    val schedule = plan?.dailyDiet
    if (showTimes && schedule != null) {
        MealTimeDialog(
            times = schedule.mealTimes,
            eatingWindowEnabled = schedule.eatingWindowEnabled,
            onSave = { times ->
                showTimes = false
                vm.setMealTimes(times)
            },
            onDismiss = { showTimes = false }
        )
    }

    plan?.takeIf { it.ready }?.let { p ->
        if (showSettings) {
            PlanSettingsDialog(
                initialDeficit = p.deficitSetting,
                defaultDeficit = p.actualDeficit,
                initialWeeks = p.weeksSetting,
                autoWeeks = p.autoWeeks,
                initialLevel = p.levelSetting,
                onSave = { def, weeks, level ->
                    showSettings = false
                    scope.launch {
                        container.settingsStore.setPlanDeficitKcal(def)
                        container.settingsStore.setPlanWeeks(weeks)
                        container.settingsStore.setPlanExerciseLevel(level)
                        vm.reload()
                    }
                },
                onDismiss = { showSettings = false }
            )
        }
    }

}



/**
 * 可吃清单的一行：**勾选制**。
 *
 * 交互从「编辑态列表」改成「打勾清单」：整行可点、点一下就是「这项今天吃了」，
 * 文字随之变灰划线。删除退成右侧一个很低调的小 ✕——
 * 删掉某一项仍然是需要的，但它不该和「打勾」抢同一个视觉层级。
 */

/**
 * 摄入占比环。**一个动画值同时喂弧长和百分比文字**——拆成两个 Animatable 会各跑各的、读起来漂移。
 *
 * @param ratio 未夹紧的占比（>1 = 超标），环色按它分档；弧长另夹到 0..1
 */
@Composable
private fun PlanRing(
    label: String,
    ratio: Float,
    value: String,
    modifier: Modifier = Modifier,
    delayMs: Int = 0
) {
    val clamped = ratio.coerceIn(0f, 1f)
    val shown = rememberIntroFloatState(
        target = clamped,
        identity = Unit,
        intro = tween(durationMillis = 700, delayMillis = delayMs, easing = FastOutSlowInEasing)
    )
    val ringColor = when {
        ratio > 1.001f -> MaterialTheme.colorScheme.error
        ratio >= 0.7f -> PlanOkGreen
        else -> PlanWarnAmber
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ProgressRing(
            progress = shown.value,
            modifier = Modifier.size(64.dp),
            ringColor = ringColor,
            strokeWidth = 8.dp
        ) {
            Text(
                "${(shown.value * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleMedium,
                color = ringColor
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * 蛋白 / 运动进度（数字 + 线性占比 + 末端数值气泡）。
 *
 * 气泡里写「当前 / 目标」：光给一个当前值，用户不知道离目标还有多远。
 */
@Composable
private fun PlanBar(
    label: String,
    value: Float,
    max: Float,
    textOf: (Float) -> String,
    unit: String,
    modifier: Modifier = Modifier,
    delayMs: Int = 0
) {
    val fraction = if (max > 0f) (value / max).coerceIn(0f, 1f) else 0f
    val shown = rememberIntroFloatState(
        target = fraction,
        identity = Unit,
        intro = tween(durationMillis = 700, delayMillis = delayMs, easing = FastOutSlowInEasing)
    )
    val barColor = if (max > 0f && value >= max) PlanOkGreen else MaterialTheme.colorScheme.primary
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(textOf(value), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            // 在 draw 层读动画值：只失效这一层，不带着整卡重组
            Box(
                Modifier
                    .fillMaxWidth(shown.value)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (max > 0f) "${textOf(value)} / ${textOf(max)}$unit" else "—",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 监督提醒：左侧色条 + 图标按语气分级。
 * 之前提醒文案是裸字符串，几种语气只能整段涂灰——「干得漂亮」和「摄入超标」长得一模一样。
 */
@Composable
private fun ReminderCard(text: String, tone: ReminderTone) {
    val accent = when (tone) {
        ReminderTone.ENCOURAGE -> PlanOkGreen
        ReminderTone.WARN -> PlanWarnAmber
        ReminderTone.NEUTRAL -> MaterialTheme.colorScheme.primary
    }
    val icon = when (tone) {
        ReminderTone.ENCOURAGE -> EaseIcons.EmojiEvents
        ReminderTone.WARN -> EaseIcons.ErrorOutline
        ReminderTone.NEUTRAL -> EaseIcons.AutoAwesome
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.07f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accent)
        )
        Spacer(Modifier.width(10.dp))
        Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp)
        )
        Spacer(Modifier.width(10.dp))
    }
}

@Composable
private fun TodayDietSection(
    plan: WeightLossPlan,
    readOnly: Boolean,
    mealsDone: Set<String>,
    onEditTimes: () -> Unit,
    onToggleMeal: (String) -> Unit,
    onViewRecipe: (DailyDietRecipe) -> Unit
) {
    val recipe = plan.dailyDiet?.recipe
    var selectedSlot by remember(recipe) { mutableStateOf<MealSlot?>(null) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("今天的饮食", modifier = Modifier.weight(1f), style = typography.titleLarge,
            fontWeight = FontWeight.SemiBold)
        TextButton(onEditTimes, enabled = !readOnly) { Text("调整时间", style = typography.labelSmall) }
    }
    if (recipe != null) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(colors.primary.copy(alpha = 0.07f)).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text("食谱", style = typography.labelSmall, color = colors.onSurfaceVariant)
                Text(recipe.title, style = typography.bodySmall, color = colors.onSurface)
            }
            TextButton(onClick = { onViewRecipe(recipe) }) {
                Text("查看食谱", fontSize = 10.sp)
            }
        }
    }
    if (plan.todayIntakeTarget > 0f) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("热量目标 ${Format.kcal(plan.todayIntakeTarget)} kcal", Modifier.weight(1f),
                style = typography.labelMedium, color = colors.primary)
            Text("实际摄入 ${Format.kcal(plan.recordedIntake)} kcal", Modifier.weight(1f),
                style = typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
    plan.meals.forEach { meal ->
        val done = recipe == null && meal.slot.id in mealsDone
        DesignRow(
            icon = EaseIcons.Restaurant,
            title = "${meal.label} · ${meal.time}",
            detail = if (done) "已标记用餐 · ${meal.suggestion}" else meal.dishName ?: meal.suggestion,
            value = "${meal.kcal} kcal"
        ) { selectedSlot = meal.slot }
    }
    plan.meals.firstOrNull { it.slot == selectedSlot }?.let { meal ->
        AppBottomSheet(onDismiss = { selectedSlot = null }, scrollable = true) {
            SheetHeader("${meal.label} · ${meal.time}", { selectedSlot = null })
            Column(Modifier.padding(horizontal = 20.dp)) {
                meal.dishName?.let { Text(it, style = typography.titleSmall, modifier = Modifier.padding(bottom = 6.dp)) }
                Text(meal.suggestion, style = typography.bodyMedium)
                Text("建议约 ${meal.kcal} kcal · 实际摄入按吃过的份量记录",
                    style = typography.labelSmall, modifier = Modifier.padding(vertical = 10.dp))
                if (recipe == null) EasePrimaryButton(
                    onClick = { onToggleMeal(meal.slot.id); selectedSlot = null },
                    enabled = !readOnly, modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (meal.slot.id in mealsDone) "取消用餐标记" else "标记已用餐")
                }
            }
        }
    }
}

@Composable
private fun PlanContent(
    p: WeightLossPlan,
    photoStore: com.healthdiary.app.data.PlanFigurePhotoStore,
    photoOwner: String?,
    onSaveMetric: suspend (PlanFigureMetric,Float) -> Unit,
    readOnly: Boolean,
    scrollState: androidx.compose.foundation.ScrollState,
    topInset: androidx.compose.ui.unit.Dp,
    bottomInset: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    enter: State<Float>,
    prefs: RecommendPrefs,
    aiNote: String?,
    aiBusy: Boolean,
    /** 今天已经吃过的餐次（[MealSlot.id]） */
    mealsDone: Set<String>,
    todayPlan: List<TodayPlanEntry>,
    onEdit: () -> Unit,
    onPrefs: () -> Unit,
    onAi: () -> Unit,
    onClearAi: () -> Unit,
    onShuffle: () -> Unit,
    /** 勾选/取消「这一餐吃了」。**点了就落库**，这一页没有保存按钮 */
    onToggleMeal: (String) -> Unit,
    onTogglePlan: (TodayPlanEntry, Boolean) -> Unit,
    onManagePlans: () -> Unit,
    onOpenHistory: () -> Unit,
    onEditTimes: () -> Unit,
    onViewRecipe: (DailyDietRecipe) -> Unit
) {
    val recipe = p.dailyDiet?.recipe
    var detailsOpen by remember { mutableStateOf(false) }
    var mathExpanded by remember { mutableStateOf(false) }
    var dietExpanded by remember { mutableStateOf(false) }
    Column(modifier.verticalScroll(scrollState).padding(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + bottomInset)) {
        if(photoOwner!=null) PlanFigureSection(p,photoOwner,photoStore,readOnly,onSave=onSaveMetric)
        else PlanFigureOverview(p,enabled=false)
        val span = p.startWeight - p.targetWeight
        val progress = if (span > .05f) ((p.startWeight - p.currentWeight) / span).coerceIn(0f, 1f) else if (kotlin.math.abs(p.currentWeight - p.targetWeight) < .05f) 1f else 0f
        androidx.compose.material3.LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(7.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("起点 " + Format.weight(p.startWeight) + " kg", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("当前 " + Format.weight(p.currentWeight) + " kg", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TodayDietSection(p, readOnly, mealsDone, onEditTimes, onToggleMeal, onViewRecipe)
        DesignSection("今日运动", action = {
            TextButton(onEditTimes, enabled = !readOnly) {
                Text("计划 ${MealPlan.timeOf(p.dailyDiet?.mealTimes.orEmpty(), MealPlan.KEY_EXERCISE)}", fontSize = 11.sp)
            }
        })
        if (todayPlan.isEmpty()) DesignRow(EaseIcons.FitnessCenter, "安排一段容易开始的运动", "今天还没有运动计划") { onManagePlans() }
        else todayPlan.forEach { entry ->
            PlanCheckRow(label = entry.exerciseName, sub = Format.num(entry.minutes, 0) + " 分钟 · " + Format.kcal(entry.kcal) + " kcal",
                checked = entry.done, onToggle = { if (!readOnly) onTogglePlan(entry, !entry.done) })
        }
        DesignRow(EaseIcons.Settings, "推荐偏好", "预算、场景与容易做到的活动") { onPrefs() }
        DesignRow(EaseIcons.BarChart, "过去7天执行", "只回看真实记录") { onOpenHistory() }
        DesignRow(EaseIcons.Info, "计算依据", "基础代谢、活动与每日缺口") { mathExpanded = !mathExpanded }
        AnimatedVisibility(mathExpanded) { Text("基础代谢≈" + p.bmrInt + " × 活动系数（" + p.activityLabel + "）≈全天消耗 " + p.tdeeInt +
                " kcal；目标摄入=消耗−缺口 " + p.actualDeficit + " kcal。", fontSize = 11.sp, lineHeight = 18.sp) }
        DesignRow(EaseIcons.Tune, "调整计划", "缺口、周期与运动强度") { onEdit() }
        DesignRow(EaseIcons.BarChart, "执行详情与趋势建议", "饮食结构、实际执行与近期趋势") { detailsOpen = true }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (recipe == null) TextButton(onShuffle, enabled = !readOnly) { Text("换一组建议", fontSize = 11.sp) }
            TextButton(onAi, enabled = !readOnly && !aiBusy) { Text(if (aiBusy) "AI正在制定目标…" else "AI制定目标", fontSize = 11.sp) }
        }
        aiNote?.let { note -> DesignNotice("AI目标说明", note); TextButton(onClearAi) { Text("收起说明", fontSize = 11.sp) } }
    }
    if (detailsOpen) AppBottomSheet(onDismiss = { detailsOpen = false }, scrollable = true) {
        SheetHeader("执行详情与趋势建议", { detailsOpen = false })
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 每日建议
        SoftCard(tone = CardTone.Blue, modifier = Modifier.enterStagger(enter, index = 2, riseDp = 8.dp)) {
            SectionTitle("每日建议")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("建议摄入", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(Format.kcal(p.todayIntakeTarget), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text("kcal / 天", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.weight(1f))
                p.suggestion?.let { s ->
                    Column(horizontalAlignment = Alignment.End) {
                        Text("运动建议", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${s.exercise} ${s.minutes} 分钟",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.End
                        )
                        Text("约 ${Format.kcal(s.kcal)} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            p.suggestionReason?.let { reason ->
                Spacer(Modifier.height(10.dp))
                Text(reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { dietExpanded = !dietExpanded }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (recipe == null) "饮食结构建议" else "食谱 · 今日餐单",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                // 箭头转 180°，不用「收起 ▲ / 展开 ▼」两个字符硬切
                val dietRot by animateFloatAsState(
                    targetValue = if (dietExpanded) 180f else 0f,
                    animationSpec = tween(220),
                    label = "dietArrow"
                )
                Icon(
                    EaseIcons.ExpandMore,
                    if (dietExpanded) "收起" else "展开",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.graphicsLayer { rotationZ = dietRot }
                )
            }
            // 手风琴用 AnimatedVisibility(expandVertically) 而**不是** animateContentSize：
            // 后者只动容器尺寸、不动内容，文字会以全高瞬间出现再被裁掉。
            AnimatedVisibility(
                visible = dietExpanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                label = "dietBody"
            ) {
                Column {
                    p.meals.forEach { m ->
                        Text(
                            "${m.time} · ${m.label} · ${m.kcal} kcal",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(m.dishName ?: m.suggestion, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        // 今日执行
        p.today?.let { t ->
            SoftCard {
                SectionTitle("今日执行", trailing = "目标约 ${Format.kcal(t.exerciseTarget)} kcal 运动")
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 依次错开约 100ms：先摄入环，再蛋白条，再运动条
                    PlanRing(
                        label = "摄入",
                        ratio = t.intakePct,
                        value = Format.kcal(t.intake),
                        modifier = Modifier.weight(1f),
                        delayMs = 0
                    )
                    PlanBar(
                        label = "蛋白质",
                        value = t.proteinG,
                        max = t.proteinTarget,
                        textOf = { Format.grams(it) },
                        unit = "g",
                        modifier = Modifier.weight(1f),
                        delayMs = 100
                    )
                    PlanBar(
                        label = "运动",
                        value = t.exerciseKcal,
                        max = t.exerciseTarget,
                        textOf = { Format.kcal(it) },
                        unit = "kcal",
                        modifier = Modifier.weight(1f),
                        delayMs = 200
                    )
                }
                Spacer(Modifier.height(12.dp))
                ReminderCard(t.reminder, t.reminderTone)
            }
        }

        // ④ 最近趋势与建议：只在这几天真有可分析的称重数据时才出现。
        // 它的输入是「最近 5-7 天的体重 + 饮食 + 运动」，所以结论会随用户补录而变，
        // 不缓存（见 WeightLossPlan.trend 的说明）。
        p.trend?.takeIf { it.hasContent }?.let { t ->
            SoftCard(tone = CardTone.Blue, modifier = Modifier.enterStagger(enter, index = 3, riseDp = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        trendIcon(t.kind),
                        null,
                        tint = trendTone(t.kind),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    SectionTitle("最近趋势与建议", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text(t.headline, style = MaterialTheme.typography.titleSmall, color = trendTone(t.kind))
                if (t.detail.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (t.reasons.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "可能的原因",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    t.reasons.forEach { r -> AdviceLine(r, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (t.actions.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "明天怎么调整",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    t.actions.forEach { a -> AdviceLine(a, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        // ③ 近 7 天小卡：**只做摘要**。
        // 原来这里只有一行「查看近 7 天执行」，而 7 天数据算出来根本没人用；
        // 现在把最该被看见的三个执行率 + 平均摄入放上来，明细留给第三页。
        // 刻意不放「1596 / 2769」这种两个数字对着写的形式——用户会读成「差了一半」，
        // 而真实含义是「平均摄入 vs 目标摄入」，两者本来就不该相等
        SoftCard(tone = CardTone.Blue, onClick = onOpenHistory, modifier = Modifier.enterStagger(enter, index = 4, riseDp = 8.dp)) {
            val week = p.history
            val target = p.targetIntake
            // 口径与第三页一致（只算真锻炼），两页数字对不上是最容易被发现的 bug
            val dietDays = week.count { it.intake > 0f }
            val exDays = week.count { target > 0f && it.workoutKcal >= p.exerciseTarget * 0.9f }
            val fullDays = week.count { it.intake > 0f && it.exerciseCount > 0 }
            val avgIntake = week.filter { it.intake > 0f }.map { it.intake }
                .takeIf { it.isNotEmpty() }?.average()?.toFloat()

            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("📊 近 7 天", modifier = Modifier.weight(1f))
                Icon(
                    EaseIcons.KeyboardArrowRight,
                    null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                HistoryRate("饮食执行", dietDays, week.size)
                HistoryRate("运动达标", exDays, week.size)
                HistoryRate("记录完整", fullDays, week.size)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "平均摄入",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    avgIntake?.let { "${Format.kcal(it)} kcal" } ?: "--",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "查看近 7 天详情 ＞",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        }
    }
}

/** 运动待办的一行：与可吃清单同一套勾选语言（左侧圆形 checkbox + 勾选后变灰划线） */
@Composable
private fun PlanCheckRow(
    label: String,
    checked: Boolean,
    sub: String?,
    onToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (sub != null) {
                Text(
                    sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * 近 7 天小卡里的一格「X / 7 天」。
 *
 * 口径（文档没定义，这里定下来并写清楚，免得下次有人凭感觉改）：
 * - 饮食执行 = 当天有饮食记录
 * - 运动达标 = 当天运动消耗 ≥ 目标的 90%（留 10% 容差，不然「差一点」永远算没达标）
 * - 记录完整 = 当天既有饮食也有运动记录
 */
@Composable
private fun HistoryRate(label: String, hit: Int, total: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "$hit",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (total > 0 && hit * 2 >= total) PlanOkGreen
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                " / $total 天",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

/** 今日行动卡顶部的三个大号状态数字 */
@Composable
private fun ActionStat(value: String, unit: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
        )
    }
}

/**
 * 卡片右上角的小图标按钮（换一组 / AI 定目标）。
 *
 * 做成图标 + 一行小字：原来那两个是整行的 TextButton，在主操作区里非常抢眼，
 * 而它们其实都是低频的辅助动作。AI 那个额外用主题蓝 + ✨ 标识「这是 AI 生成的」。
 */
@Composable
private fun IconActionButton(
    icon: EaseGlyph,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val tint = if (enabled) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}


/** 目标之间的箭头：渐变色 + 缓慢右移，暗示「朝那个方向走」，比一个静态「→」有指向感 */
@Composable
private fun GoalArrow(modifier: Modifier = Modifier) {
    val light = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val solid = MaterialTheme.colorScheme.primary
    val slide = rememberInfiniteTransition(label = "goalArrow")
    val shift by slide.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift"
    )
    Canvas(modifier.width(38.dp).height(16.dp)) {
        val brush = Brush.linearGradient(
            colors = listOf(light, solid),
            start = Offset.Zero,
            end = Offset(size.width, 0f)
        )
        val cy = size.height / 2f
        val dx = shift * 3.dp.toPx()
        val stroke = 2.5.dp.toPx()
        val tipX = size.width - 7.dp.toPx() + dx
        drawLine(brush, Offset(2.dp.toPx() + dx, cy), Offset(tipX, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(brush, Offset(tipX, cy), Offset(tipX - 6.dp.toPx(), cy - 5.5.dp.toPx()), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(brush, Offset(tipX, cy), Offset(tipX - 6.dp.toPx(), cy + 5.5.dp.toPx()), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}


/** 调整计划：目标减重周期 / 每日热量缺口 / 运动目标强度 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun PlanSettingsDialog(
    initialDeficit: Int,
    defaultDeficit: Int,
    initialWeeks: Int,
    autoWeeks: Int,
    initialLevel: Int,
    onSave: (deficit: Int, weeks: Int, level: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var weeks by remember { mutableStateOf(if (initialWeeks > 0) initialWeeks.toString() else "") }
    val weeksNum = weeks.toIntOrNull() ?: 0
    var deficit by remember { mutableStateOf(initialDeficit) }
    var level by remember { mutableStateOf(if (initialLevel == 1 || initialLevel == 3) initialLevel else 0) }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("调整计划") },
        text = {
            Column {
                Text("目标减重周期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(
                    colors = easeFieldColors(),
                    value = weeks,
                    onValueChange = { weeks = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("目标周数（留空 = 按建议）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = InputFieldShape
                )
}
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(4, 8, 12).forEach { w ->
                        EaseFilterChip(
                            selected = weeksNum == w,
                            onClick = { weeks = w.toString() },
                            label = { Text("$w 周") }
                        )
                    }
                }
                Text(
                    "当前按建议自动估算约 $autoWeeks 周；填 4/8/12… 可自定义到期日。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("每日热量缺口", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val options = listOf(0 to "档案 $defaultDeficit", 250 to "250", 500 to "500", 750 to "750")
                    options.forEach { (v, label) ->
                        EaseFilterChip(selected = deficit == v, onClick = { deficit = v }, label = { Text(label, maxLines = 1, softWrap = false) })
                    }
                }
                Text(
                    "缺口影响建议摄入与运动目标（越大瘦得越快，越难坚持）。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(Modifier.height(16.dp))
                Text("运动目标强度", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val options = listOf(0 to "中（×1.0）", 1 to "低（×0.8）", 3 to "高（×1.3）")
                    options.forEach { (v, label) ->
                        EaseFilterChip(selected = level == v, onClick = { level = v }, label = { Text(label, maxLines = 1, softWrap = false) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = weeksNum >= 0,
                onClick = {
                    val w = if (weeksNum > 0) weeksNum.coerceIn(1, 104) else 0
                    onSave(deficit, w, level)
                }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/**
 * 今日行动卡底部那行条件摘要：把「你在哪吃 / 多少钱 / 买得到什么」压成一行。
 *
 * 一行都没设时给一句引导，而不是显示一串「不限制」——那看起来像坏了。
 * 完整的设置入口在右边的「AI 推荐设置」（新页面 `RecommendPrefsScreen`）。
 */
private fun recommendSummary(p: RecommendPrefs): String {
    if (!p.isSet) return "还没设过推荐条件，点右边告诉 AI 你的真实情况"
    val dining = p.diningMethods.map { DiningMethod.label(it) }.joinToString("+")
        .ifEmpty { "就餐不限" }
    val foods = p.availableFoods.take(4).joinToString("、").ifEmpty { "食物不限" }
    val ex = p.exerciseTypes.take(3).joinToString("、").ifEmpty { "运动不限" }
    return "$dining · ${FoodBudget.label(p.dailyFoodBudget)} · $foods ｜ 运动：$ex"
}

/**
 * 一餐一块：时间胶囊 + 餐名 + 该餐热量 + **这一餐的套餐推荐**，再挂今天安排给这餐的食物。
 *
 * 套餐文案是**主推荐，恒显示**，不是"没安排时才给的兜底"：
 * 以前只在 `foods.isEmpty()` 时露出它，于是默认状态下一顿饭看起来就是"面条（煮）"这么个
 * 孤零零的食材（推荐引擎挑的组合被 [MealPlan.assignSlots] 拆散到了三餐，
 * 每餐只剩一样）。用户要的「食堂/外卖能直接买到、主食+蛋白+蔬菜」的搭配恰恰就是这句文案。
 * 自选清单因此降级成「你选的」下面的一行行明细。
 */
/**
 * 一餐：**时间标签 → 餐名 → 约 kcal → 一句话建议 → 圆形勾选框**。
 *
 * 整行可点（点哪儿都是「这餐吃了」）——勾选框在一行文字的末尾，只有 22dp，
 * 手指点偏一点点就点不中，而它又是这一页最高频的动作。
 *
 * 勾上之后餐名与建议一起变灰划线：这行的语义是「这顿按计划吃过了」，
 * 只划餐名的话下面那句建议还黑着，看着像没生效。
 */
@Composable
private fun MealBlock(
    plan: MealSlotPlan,
    done: Boolean,
    onToggle: () -> Unit
) {
    val tap = remember { MutableInteractionSource() }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = tap, indication = null, onClick = onToggle)
            .pressScale(0.99f, tap)
            .padding(top = 10.dp, bottom = 2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (done) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.primaryContainer
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    plan.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (done) dim else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                plan.slot.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (done) dim else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier.weight(1f)
            )
            Text(
                "约 ${plan.kcal} kcal",
                style = MaterialTheme.typography.labelSmall,
                color = dim
            )
            Spacer(Modifier.width(10.dp))
            // 圆形：它在一行文字的末尾，圆形读起来像「打勾」；
            // 方形放在这个位置会被当成一个输入框
            AppCheckbox(checked = done, onCheckedChange = null, size = 22.dp, circle = true)
        }
        Text(
            plan.suggestion,
            style = MaterialTheme.typography.bodySmall,
            color = if (done) dim.copy(alpha = 0.7f) else dim,
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
        )
    }
}

/** 一句建议：前面一个小圆点，靠缩进而不是符号区分层级 */
@Composable
private fun AdviceLine(text: String, color: Color) {
    Row(Modifier.padding(top = 4.dp)) {
        Box(
            Modifier
                .padding(top = 6.dp, end = 6.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.6f))
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/** 趋势卡的语义色：下降绿 / 上升黄 / 平台期中性 */
/**
 * 「今日还可吃」。
 *
 * 口径（需求定的）：**今天在饮食页记过东西就按真实摄入算，没记过才按已勾选的餐次粗算。**
 * - 记过 → 用真实摄入：和首页那个摄入环一致。用户是拿首屏的数和这一页对的，
 *   两处口径不同必然被问「哪个准」。
 * - 没记过 → 用已勾选餐次的 kcal：勾一餐立刻看到热量掉下去，
 *   不必先去饮食页记一笔才有反馈（这一页本来就不是记账的地方）。
 *
 * ⚠️ 「记过没有」**不能**用 `摄入 > 0` 判：记一条 0 kcal 的东西（黑咖啡、零度可乐）
 * 会被算成「没记过」，于是同一天里这个数会毫无征兆地从真实口径跳成计划口径。
 * 判据在 VM 里算好（`PlanToday.hasFoodRecords`），因为它那边才知道今天有几条饮食记录。
 */
internal fun remainKcal(p: WeightLossPlan, mealsDone: Set<String>): Float {
    val used = if (p.today?.hasFoodRecords == true) {
        p.today.intake
    } else {
        if (p.dailyDiet?.recipe != null) 0f else p.meals.filter { it.slot.id in mealsDone }.sumOf { it.kcal }.toFloat()
    }
    return (p.todayIntakeTarget - used).coerceAtLeast(0f)
}

private fun trendTone(kind: TrendKind): Color = when (kind) {
    TrendKind.DOWN -> PlanOkGreen
    TrendKind.UP -> PlanWarnAmber
    else -> Color(0xFF6B9E9B)
}

private fun trendIcon(kind: TrendKind): EaseGlyph = when (kind) {
    TrendKind.DOWN -> EaseIcons.TrendingDown
    TrendKind.UP -> EaseIcons.TrendingUp
    TrendKind.PLATEAU -> EaseIcons.TrendingFlat
    TrendKind.UNKNOWN -> EaseIcons.Insights
}

/** 餐次和运动时间按 [MealPlan.defaults] 排列，修改保留在草稿里直到保存。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MealTimeDialog(
    times: Map<String, String>,
    eatingWindowEnabled: Boolean,
    onSave: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit
) {
    // 用 defaults.keySet 的顺序（四餐在前、运动在后），而不是 map 的迭代顺序
    val initial = remember { MealPlan.defaults.keys.associateWith { MealPlan.timeOf(times, it) } }
    val draft = remember { mutableStateMapOf<String, String>() }
    // 点开 TimePicker 的是哪一行（null = 没开）
    var picking by remember { mutableStateOf<String?>(null) }

    val changes = draft.filter { (key, time) -> time != initial[key] }
    fun timeFor(key: String) = draft[key] ?: initial.getValue(key)
    fun labelFor(key: String) = when {
        key == MealPlan.KEY_EXERCISE -> "运动"
        else -> MealSlot.of(key)?.label.orEmpty()
    }

    EaseAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("调整用餐与运动时间") },
        text = {
            // EaseAlertDialog owns vertical scrolling for the entire sheet.
            Column {
                Text(
                    if (eatingWindowEnabled) "手动设置优先。其余餐次按进食窗口安排。"
                    else "保存后，计划会按你设置的时间显示。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                MealPlan.defaults.keys.forEach { key ->
                    val label = labelFor(key)
                    // 一行一项：左边名字、右边当前时间。**整行可点**，点开 24 小时制滚轮
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { picking = key }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            timeFor(key),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            EaseIcons.Schedule,
                            contentDescription = "改「$label」的时间",
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = changes.isNotEmpty(),
                onClick = { onSave(changes) }
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    // 24 小时制滚轮。选完立刻写回 draft，不自动关（要改下一项时不用重新点一遍）
    picking?.let { key ->
        // 滚轮改的是临时值，点「确定」才写进 draft —— 取消/点外面都不生效
        var temp by remember(key) { mutableStateOf(timeFor(key)) }
        EaseAlertDialog(
            onDismissRequest = { picking = null },
            title = { Text(labelFor(key)) },
            text = {
                WheelTimePicker(
                    time = temp,
                    accent = MaterialTheme.colorScheme.primary,
                    onTimeChange = { temp = it },
                    onDone = {},
                    showDone = false,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    // 滚轮给的就是补零的 "HH:mm"，直接用 —— 写进 DataStore 的永远是
                    // TIME_RE 认的格式（09:00 而不是 9:0）
                    draft[key] = temp
                    picking = null
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("取消") } }
        )
    }
}

