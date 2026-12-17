package com.healthdiary.app.ui.plan

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.ai.OpenAiClient
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.mealplan.DailyDietPlan
import com.healthdiary.app.data.mealplan.observeDailyDiet
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import com.healthdiary.app.util.ActivityLevel
import com.healthdiary.app.util.AiJson
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DailyAdvice
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealSlot
import com.healthdiary.app.util.MealSlotPlan
import com.healthdiary.app.util.PlanTrend
import com.healthdiary.app.util.TrendAnalysis
import com.healthdiary.app.util.TrendDay
import com.healthdiary.app.util.TrendInput
import com.healthdiary.app.util.TrendPoint
import com.healthdiary.app.util.recommend.RecommendPrefs
import com.healthdiary.app.util.recommend.exerciseLevelFactor
import com.healthdiary.app.util.recommend.workoutStatsOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * 近 7 天里某一天的计划执行情况。
 *
 * ⚠️ **当天消耗分两个口径，不能混**：
 * - [exerciseKcal] = 全部运动记录的热量，**含步数记录**（那是真实的能量消耗，热量账要用它）；
 * - [workoutKcal] = 只算**真正的锻炼**（`steps == 0`）。
 *
 * 步数记录（`ExerciseRecordEntity.steps > 0`）代表「一整天的走路步数」而不是一次锻炼
 * ——它的 `minutes` 恒为 0，`ExerciseScreen` 也是按「N 步」而不是时长来展示的。
 * 拿它去算「运动达标 / 运动次数」的话，一个人只要在教室里走动 9000 步，
 * 计划里的「今天该练的」就会被判成已完成、待办直接清零。
 *
 * ⚠️ 「两个 VM 的近 7 天口径必须一致」这条不再靠约定维持——
 * 锻炼口径统一由 [workoutStatsOf] 一个函数算，两处都调它。
 */
data class PlanHistoryDay(
    val date: String,
    val intake: Float,
    val intakePct: Float,       // 相对建议摄入 0..1（无目标时为 0）
    val proteinG: Float,
    val exerciseKcal: Float,
    /** 只算真锻炼的热量（不含步数记录） */
    val workoutKcal: Float = 0f,
    val exerciseMinutes: Int = 0,
    /** 真锻炼的条数（不含步数记录） */
    val exerciseCount: Int = 0,
    val weightKg: Float?
)

/**
 * 监督提醒的语气。UI 按它给提醒卡上色条 + 换图标——
 * 提醒本身就是分好坏的，全用同一种灰字等于把这层信息丢了。
 */
enum class ReminderTone { ENCOURAGE, NEUTRAL, WARN }

/** 今日执行 + 监督提醒（计划执行进度式，非罗列） */
data class PlanToday(
    val intake: Float,
    val intakePct: Float,
    val proteinG: Float,
    val proteinTarget: Float,
    val exerciseKcal: Float,
    val exerciseTarget: Float,
    val reminder: String,
    val reminderTone: ReminderTone = ReminderTone.NEUTRAL,
    /**
     * 今天**有没有真的记过饮食**（不是「摄入是不是 0」）。
     *
     * 「今日还可吃」的口径靠它分流：记过就按真实摄入算（与首页一致），
     * 没记过才退回「目标摄入 − 已勾选餐次的 kcal」这种计划侧的粗算。
     * ⚠️ 不能用 `intake > 0` 顶替：记一条 0 kcal 的东西（黑咖啡）就会被误判成「没记过」，
     * 那天的「还可吃」会毫无征兆地从真实口径跳成计划口径。
     */
    val hasFoodRecords: Boolean = false,
)

/** 专属减肥计划（按档案+用户自设参数实时计算，不落库；参数存 DataStore） */
data class WeightLossPlan(
    val ready: Boolean,
    val currentWeight: Float = 0f,
    val targetWeight: Float = 0f,
    /** 起点体重（最早一条体重记录）——进度条要用它算「已经走了多少」 */
    val startWeight: Float = 0f,
    val weightLeft: Float = 0f,      // 还需减（负数=需增，0=已达）
    val autoWeeks: Int = 0,          // 按每周约 0.5kg 估算
    val weeks: Int = 0,              // 采用周期（自设优先，否则 autoWeeks）
    val targetEndLabel: String? = null, // 自设周期时的预计完成日
    val actualDeficit: Int = 0,      // 生效缺口（自设优先，否则档案）
    val bmrInt: Int = 0,             // 基础代谢（用于透明展示）
    val tdeeInt: Int = 0,            // 全天消耗估算
    val activityLabel: String = "",  // 活动水平中文
    val targetIntake: Float = 0f,
    val exerciseTarget: Float = 0f,
    val suggestion: DailyAdvice.ExerciseSuggestion? = null,
    val suggestionReason: String? = null,
    /**
     * 四餐结构（时间 + 该餐热量 + 建议吃什么）。
     *
     * 类型是 [MealSlotPlan] 而不是 `DailyAdvice.MealSuggestion`：界面要按 `slot`
     * 把可吃清单分到对应的餐里去，靠下标对齐 [MealSlot.entries] 迟早会错位。
     */
    val meals: List<MealSlotPlan> = emptyList(),
    // 用户自设原始值（用于 UI 回显：0=未设）
    val deficitSetting: Int = 0,
    val weeksSetting: Int = 0,
    val levelSetting: Int = 0,       // 0=中(自动) / 1=低 / 3=高
    val today: PlanToday? = null,
    val history: List<PlanHistoryDay> = emptyList(),
    /**
     * 最近 5-7 天的体重趋势与应对建议。
     *
     * **不落库、每次读页面现算**：它的输入是「最近这段时间的记录」，
     * 缓存下来的话，用户刚在身体数据里补录一条体重、回到这页看到的还是旧结论。
     */
    val trend: TrendAnalysis? = null,
    val gender: String = "男",
    val dailyDiet: DailyDietPlan? = null,
    val recordedIntake: Float = 0f
) {
    val todayIntakeTarget: Float get() = dailyDiet?.targetKcal ?: targetIntake
}

/** 「专属减肥计划」：目标 + 计划内容 + 今日监督提醒 + 近7天执行 + AI目标 + 按现实条件安排 */
class WeightLossPlanViewModel(container: AppContainer) : ViewModel() {

    private val app = container
    private val repo = container.repository
    private val store = container.settingsStore

    private val _plan = MutableStateFlow<WeightLossPlan?>(null)
    private val todayDate = DateUtils.today()
    val plan: StateFlow<WeightLossPlan?> =
        combine(_plan, app.observeDailyDiet(todayDate), repo.foodRecordDao.observeByDate(todayDate)) { base, diet, foods ->
            base ?: return@combine null
            val intake = foods.sumOf { it.kcal.toDouble() }.toFloat()
            val protein = foods.sumOf { it.protein.toDouble() }.toFloat()
            val today = base.today?.let { current ->
                val proteinTarget = diet.macroGoals.protein
                val ratio = if (diet.targetKcal > 0f) (intake / diet.targetKcal).coerceIn(0f, 1f) else 0f
                val day = base.history.last().copy(intake = intake, proteinG = protein, intakePct = ratio)
                val (message, tone) = buildReminder(day, diet.targetKcal, proteinTarget, current.exerciseTarget)
                current.copy(intake = intake, intakePct = ratio, proteinG = protein, proteinTarget = proteinTarget,
                    reminder = message, reminderTone = tone, hasFoodRecords = foods.isNotEmpty())
            }
            base.copy(meals = diet.meals, today = today, dailyDiet = diet, recordedIntake = intake)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 「AI 推荐设置」（③）：我平时有什么条件，而不是我喜欢什么 */
    private val _prefs = MutableStateFlow(RecommendPrefs())
    val prefs: StateFlow<RecommendPrefs> = _prefs.asStateFlow()

    /** 通用餐单的当前变体。写入 plan_today 后，计划和评估同步更新。 */
    private var mealVariant = 0


    /** AI 制定目标的提示/理由（④） */
    private val _aiNote = MutableStateFlow<String?>(null)
    val aiNote: StateFlow<String?> = _aiNote.asStateFlow()
    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    init {
        viewModelScope.launch {
            _prefs.value = loadPrefs()
        }
        reload()
    }

    fun clearAiNote() { _aiNote.value = null }

    /** [RecommendPrefs.savedAt] 的「本 VM 已经用过的」那一份。-1 = 还没记录过 */
    private var seenPrefsStamp = -1L

    /**
     * 从「AI 推荐设置」页返回时调一次：**只在用户真的改了条件时才重出推荐**。
     *
     * 用 `savedAt` 而不是比对整个对象：那个字段只在用户点「保存推荐设置」时才变，
     * 语义精确。直接比对内容的话，首次进页面会因为「VM 还没记录基线」而白白重算一次，
     * 顺带多消耗一轮 AI 调用。用户只是进去看了一眼没改就返回时，这里必须是空操作——
     * 否则他手动勾过的清单会被无声地重置。
     */
    fun onPrefsMaybeChanged() {
        viewModelScope.launch {
            val now = loadPrefs()
            if (seenPrefsStamp < 0L) {
                seenPrefsStamp = now.savedAt
                _prefs.value = now
                return@launch
            }
            if (now.savedAt == seenPrefsStamp) return@launch
            seenPrefsStamp = now.savedAt
            _prefs.value = now
            // 条件变了 → 换一份新的（种子与黑名单一并重置，用户看到的确实是「按新条件重排」）
            generateToday()
        }
    }

    /** 读偏好。旧数据（「喜欢什么」）由 SettingsStore 惰性迁移成新结构，这里拿到的永远是新的 */
    private suspend fun loadPrefs(): RecommendPrefs = store.recommendPrefsOnce()

    fun reload() {
        viewModelScope.launch {
            _plan.value = null
            _plan.value = safeLoad()
        }
    }

    /** Edit the source value, then refresh the existing plan without blanking its UI. */
    internal suspend fun updateFigureMetric(metric: PlanFigureMetric, value: Float) {
        check(!app.readOnly.value) { "当前为只读状态" }
        val current = _plan.value ?: error("计划尚未加载")
        require(metric.error(value,current) == null) { metric.error(value,current).orEmpty() }
        when(metric) {
            PlanFigureMetric.CURRENT_WEIGHT, PlanFigureMetric.TARGET_WEIGHT -> {
                val profile = repo.profileDao.get() ?: error("请先完善档案")
                val metrics = repo.currentMetricsOnce()
                repo.saveProfileWithMetrics(
                    if(metric == PlanFigureMetric.TARGET_WEIGHT) profile.copy(targetWeightKg=value) else profile,
                    metrics.heightCm, if(metric == PlanFigureMetric.CURRENT_WEIGHT) value else metrics.weightKg)
            }
            PlanFigureMetric.INTAKE -> store.setPlanDeficitKcal((current.tdeeInt-value).roundToInt())
            PlanFigureMetric.DEFICIT -> store.setPlanDeficitKcal(value.roundToInt())
            PlanFigureMetric.WEEKS -> store.setPlanWeeks(value.toInt())
            PlanFigureMetric.EXERCISE -> store.setPlanExerciseLevel(value.toInt())
        }
        _plan.value = load()
    }

    private suspend fun safeLoad(): WeightLossPlan = try {
        load()
    } catch (t: Throwable) {
        Log.e("EasePlan", "减肥计划加载失败", t)
        WeightLossPlan(ready = false)
    }

    private suspend fun load(): WeightLossPlan {
        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        val today = DateUtils.today()
        val from = DateUtils.addDays(today, -6)

        val deficitSetting = store.planDeficitKcal.first()
        val weeksSetting = store.planWeeks.first()
        val levelSetting = store.planExerciseLevel.first()
        mealVariant = store.planToday(today).mealVariant

        val foods = repo.foodRecordDao.byRange(from, today)
        val exercises = repo.exerciseDao.byRange(from, today)
        val bodies = repo.bodyDao.getAllAsc().filter { it.date <= today }

        if (profile == null || !metrics.isComplete || profile.targetWeightKg <= 0f ||
            metrics.weightKg <= 0f
        ) {
            return WeightLossPlan(ready = false)
        }

        val actualDeficit = if (deficitSetting > 0) deficitSetting else profile.dailyDeficit
        val weightKg = metrics.weightKg
        val bmr = Calculations.bmr(weightKg, metrics.heightCm, profile.age, profile.gender)
        val targetIntake = Calculations.dailyTargetKcal(
            Calculations.tdee(bmr, profile.activityLevel), actualDeficit
        )
        val bmrInt = bmr.roundToInt()
        val tdeeInt = (Calculations.tdee(bmr, profile.activityLevel)).roundToInt()
        val activityLabel = ActivityLevel.label(profile.activityLevel)

        // 运动目标：按缺口基数 × 档位倍率
        val baseTarget = DailyAdvice.exerciseTargetKcal(actualDeficit)
        val exerciseTarget = (baseTarget * exerciseLevelFactor(levelSetting)).coerceIn(100f, 700f)
        val proteinTarget = weightKg * 1.2f
        val suggestion = DailyAdvice.exerciseRecommendation(weightKg, exerciseTarget, 0f)
        val suggestionReason = DailyAdvice.exerciseReason(weightKg, actualDeficit, exerciseTarget)

        val autoWeeks = Calculations.estimateWeeks(weightKg, profile.targetWeightKg)
        val customWeeks = weeksSetting > 0
        val weeks = if (customWeeks) weeksSetting else autoWeeks
        val targetEndLabel = if (customWeeks) {
            DateUtils.display(DateUtils.addDays(today, weeks * 7))
        } else null

        // 近7天逐日
        val dayList = (0..6).map { DateUtils.addDays(from, it) }
        val intakeByDate = foods.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }
        val proteinByDate = foods.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.protein.toDouble() }.toFloat() }
        val exerciseByDate = exercises.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }

        val history = dayList.map { day ->
            val intake = intakeByDate[day] ?: 0f
            val workout = workoutStatsOf(exercises.filter { it.date == day })
            PlanHistoryDay(
                date = day,
                intake = intake,
                intakePct = if (targetIntake > 0f) (intake / targetIntake).coerceIn(0f, 1f) else 0f,
                proteinG = proteinByDate[day] ?: 0f,
                exerciseKcal = exerciseByDate[day] ?: 0f,
                // 步数记录不算锻炼，理由与口径见 workoutStatsOf
                workoutKcal = workout.kcal,
                exerciseMinutes = workout.minutes,
                exerciseCount = workout.count,
                weightKg = bodies.lastOrNull { it.date <= day }?.weightKg
            )
        }

        val todayInfo = history.lastOrNull()
        // 语气和文案一起判出来，别让 UI 只拿到一段裸文本、只能整段涂灰
        val (reminderText, reminderTone) = if (todayInfo != null) {
            buildReminder(todayInfo, targetIntake, proteinTarget, exerciseTarget)
        } else "" to ReminderTone.NEUTRAL
        val todaySnap = if (todayInfo != null) {
            PlanToday(
                intake = todayInfo.intake,
                intakePct = todayInfo.intakePct,
                proteinG = todayInfo.proteinG,
                proteinTarget = proteinTarget,
                exerciseKcal = todayInfo.exerciseKcal,
                exerciseTarget = exerciseTarget,
                reminder = reminderText,
                reminderTone = reminderTone,
                hasFoodRecords = foods.any { it.date == today }
            )
        } else null

        val weightLeft = weightKg - profile.targetWeightKg
        // 起点体重 = 最早一条体重记录（没有记录就退回当前值，进度条自然落在起点）
        val startWeight = bodies.firstOrNull()?.weightKg ?: weightKg
        val prefsNow = loadPrefs()
        _prefs.value = prefsNow
        val trend = PlanTrend.analyze(
            TrendInput(
                // 只取窗口内的体重记录；同一天多条取最后那条（后称的覆盖先称的）
                weights = bodies.filter { it.date in from..today }
                    .groupBy { it.date }
                    .mapNotNull { (d, list) ->
                        list.maxWithOrNull(compareBy({ it.id }))?.weightKg?.let { TrendPoint(d, it) }
                    },
                days = trendDays(dayList, foods, exercises),
                targetIntake = targetIntake,
                exerciseTargetKcal = exerciseTarget,
                proteinTargetG = proteinTarget,
                // 平台期重算基础代谢要用**减重起点**，不是 7 天窗口的第一天
                startWeightKg = startWeight,
                heightCm = metrics.heightCm,
                age = profile.age,
                gender = profile.gender
            )
        )
        return WeightLossPlan(
            ready = true,
            currentWeight = weightKg,
            targetWeight = profile.targetWeightKg,
            startWeight = startWeight,
            weightLeft = weightLeft,
            autoWeeks = autoWeeks,
            weeks = weeks,
            targetEndLabel = targetEndLabel,
            actualDeficit = actualDeficit,
            bmrInt = bmrInt,
            tdeeInt = tdeeInt,
            activityLabel = activityLabel,
            targetIntake = targetIntake,
            exerciseTarget = exerciseTarget,
            suggestion = suggestion,
            suggestionReason = suggestionReason,
            deficitSetting = deficitSetting,
            weeksSetting = weeksSetting,
            levelSetting = levelSetting,
            today = todaySnap,
            history = history,
            trend = trend,
            gender = profile.gender
        )
    }

    /**
     * 趋势分析要看的逐日明细。
     *
     * 口径说明：
     * - [TrendDay.snackKcal] = 记在「加餐」里的 + 标了零食/饮品分类的。**正餐之外的都算**，
     *   因为「这几天正餐之外记了不少」正是体重不降时最该被指出来的一件事；
     * - [TrendDay.lateKcal] = 21 点之后才记录的进食。用的是 `createdAt`（操作时刻），
     *   它不完全等于吃饭时刻，所以文案里说的是「记录」而不是「吃了」；
     * - `createdAt = 0`（老数据/旧备份）的 `hourOf` 返回 -1，不会被误判成夜宵。
     */
    private fun trendDays(
        dayList: List<String>,
        foods: List<com.healthdiary.app.data.entity.FoodRecordEntity>,
        exercises: List<ExerciseRecordEntity>
    ): List<TrendDay> = dayList.map { day ->
        val dayFoods = foods.filter { it.date == day }
        TrendDay(
            date = day,
            intake = dayFoods.sumOf { it.kcal.toDouble() }.toFloat(),
            workoutKcal = workoutStatsOf(exercises.filter { it.date == day }).kcal,
            snackKcal = dayFoods.filter {
                it.mealType == "snack" || it.expenseCategory == "零食" || it.expenseCategory == "饮品"
            }.sumOf { it.kcal.toDouble() }.toFloat(),
            lateKcal = dayFoods.filter { DateUtils.hourOf(it.createdAt) >= 21 }
                .sumOf { it.kcal.toDouble() }.toFloat()
        )
    }


    // ---------- 今日安排（按餐次勾选 + 今日运动） ----------

    /**
     * 今日运动：**启用中的运动计划里今天该做的那些**。
     *
     * ⚠️ 与首页「今日运动计划」是**同一份数据、同一个计算函数**（[TodayExercisePlan]）。
     * 这一页以前维护着自己的一套运动待办（DataStore 的 `plan_today.todos`），
     * 与运动页的计划完全无关——同一个「今天练什么」，两处答案不同、勾了也不互相同步。
     * 现在这一页只做「运动计划的执行面」，新增/修改计划仍然只在运动页做。
     */
    val todayPlan: StateFlow<List<TodayPlanEntry>> =
        combine(
            repo.exercisePlanDao.observePlans(),
            repo.exercisePlanDao.observeAllItems(),
            repo.exercisePlanDao.observeDoneForDate(DateUtils.today()),
            repo.currentMetrics
        ) { plans, items, done, m ->
            TodayExercisePlan.entries(plans, items, done, DateUtils.today(), m.weightKg)
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 今天哪几餐已经吃过了（[MealSlot.id] 的集合）。
     *
     * 这是「吃完点一下划线」的唯一状态。**不写饮食记录**：这一页管的是「打算怎么吃」，
     * 真记账还是走饮食页——以前那份可吃清单勾选时也是同一条约定。
     *
     * 落库走 `plan_today`（带 date，跨天自动失效），所以杀进程重进、次日再来都自洽。
     */
    private val _mealsDone = MutableStateFlow<Set<String>>(emptySet())
    val mealsDone: StateFlow<Set<String>> = _mealsDone.asStateFlow()

    /** 进页面时调一次：把今天已经勾上的餐次读回来 */
    fun ensureToday() {
        viewModelScope.launch {
            _mealsDone.value = store.planToday(DateUtils.today()).mealsDone.toSet()
        }
    }

    /**
     * 勾选 / 取消「这一餐吃了」。**点了就落库，没有保存按钮。**
     *
     * 不落库的话「已吃 2/4」杀进程就没了，而用户的心智是「我点过了」——
     * 这种状态必须在下次进来时还在，才谈得上可信。
     */
    fun toggleMeal(slotId: String) {
        if (!repo.canEditRecords()) return
        val next = if (slotId in _mealsDone.value) _mealsDone.value - slotId
        else _mealsDone.value + slotId
        _mealsDone.value = next
        viewModelScope.launch {
            // mealVariant 一起带上：它和勾选状态同住在 plan_today 这一条记录里，
            // 只写勾选会把上一次「换一组」换到的那套文案冲回第 0 套
            store.setPlanToday(DateUtils.today(), mealVariant, next.toList())
        }
    }

    fun setMealTimes(times: Map<String, String>) {
        viewModelScope.launch {
            store.setPlanMealTimes(times)
        }
    }

    /** 勾选/取消今日运动：与首页同一条副作用（写运动记录 + 计划打卡） */
    fun toggleTodayPlan(entry: TodayPlanEntry, checked: Boolean) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            TodayExercisePlan.toggle(
                repo, entry, DateUtils.today(), repo.currentMetricsOnce().weightKg, checked
            )
        }
    }

    /**
     * 「换一组」：换一套四餐的**建议文案**。
     *
     * 它以前是「重摇整份可吃清单 + 套餐文案」。清单下线后能换的只剩文案，
     * 所以现在只做一件事：把 [mealVariant] 递增 1，再重排 `meals`。
     *
     * 用**递增**而不是随机：随机取模完全可能连着两次摇到同一套，
     * 表现就是「点了换一组没反应」。递增 1 则文案必然换一套。
     *
     * ⚠️ 不动运动：运动来自运动计划，换一组不该改用户的计划。
     */
    fun generateToday() {
        viewModelScope.launch {
            mealVariant++
            // 先落盘：这个值和 mealsDone 同住 plan_today，不写的话下次进来文案又跳回去
            store.setPlanToday(DateUtils.today(), mealVariant, _mealsDone.value.toList())
        }
    }


    /** ④ AI 制定每日缺口与周期（自动应用；理由见 [aiNote]） */
    fun aiSetTarget() {
        if (_aiBusy.value) return
        _aiBusy.value = true
        viewModelScope.launch {
            val profile = repo.profileDao.get()
            val m = repo.currentMetricsOnce()
            if (profile == null || !m.isComplete || profile.targetWeightKg <= 0f) {
                _aiNote.value = "档案不全 · 先完善档案再用 AI 制定目标"
                _aiBusy.value = false
                return@launch
            }
            // 「AI 建议」总开关关掉后不发任何请求。
            // ⚠️ 这个检查以前漏了：关掉开关后点这个按钮照样会发请求出去
            if (!store.aiAdvice.first()) {
                _aiNote.value = "已关闭「AI 建议」 · 可在设置里重新打开"
                _aiBusy.value = false
                return@launch
            }
            val bmr = Calculations.bmr(m.weightKg, m.heightCm, profile.age, profile.gender)
            val bmrInt = bmr.roundToInt()
            val cfg = app.aiClientConfigOnce()
            if (!cfg.isConfigured) {
                _aiNote.value = "尚未配置 AI 服务（设置→AI 服务 填 Key）"
                _aiBusy.value = false
                return@launch
            }
            val prompt = "你是专业的减脂营养师。用户数据：性别=${profile.gender} 年龄=${profile.age} 身高=${m.heightCm}cm 体重=${m.weightKg}kg 活动水平=${profile.activityLevel}级，目标体重=${profile.targetWeightKg}kg，基础代谢(Mifflin)约$bmrInt kcal。\n" +
                "请给出建议：1) 每日热量缺口 deficit（100-800 的整数）；2) 目标减重周数 weeks（4-24 的整数）。\n" +
                "只输出 JSON：{\"deficit\":300,\"weeks\":8,\"reason\":\"不超过35字的理由\"}，不要 markdown。"
            val res = OpenAiClient(cfg.apiKey, cfg.baseUrl, cfg.model).completeText(prompt, systemPrompt = com.healthdiary.app.util.AppCopy.proseSystemPrompt())
            _aiBusy.value = false
            val json = extractJson(res.getOrNull().orEmpty())
            if (json == null) {
                _aiNote.value = "AI 没给到可用建议 · 请重试或手动调整"
                return@launch
            }
            try {
                val o = JSONObject(json)
                val deficit = o.optInt("deficit", profile.dailyDeficit).coerceIn(100, 800)
                val weeks = o.optInt("weeks", 8).coerceIn(4, 24)
                val reason = o.optString("reason", "根据你的基础代谢与活动量估算").trim().take(60)
                store.setPlanDeficitKcal(deficit)
                store.setPlanWeeks(weeks)
                val tdee = Calculations.tdee(bmr, profile.activityLevel).roundToInt()
                val target = (tdee - deficit)
                _aiNote.value = "AI 已应用：每日缺口 $deficit kcal、目标 $weeks 周 → 建议摄入约 $target kcal/天（基础代谢约 $bmrInt）。理由：$reason"
                reload()
            } catch (t: Throwable) {
                _aiNote.value = "AI 返回无法解析，请重试（${t.message.orEmpty().take(60)}）"
            }
        }
    }

    private fun extractJson(raw: String): String? = AiJson.extractObject(raw)

    /**
     * 生成一句监督提醒：更像「执行进度」的反馈，而非罗列数据。
     *
     * 同时把**语气**一起判出来（[ReminderTone]）——原来语气信息在拼字符串时就丢了，
     * UI 拿到的只是一段裸文本，只能整段涂灰。
     */
    private fun buildReminder(
        d: PlanHistoryDay,
        targetIntake: Float,
        proteinTarget: Float,
        exerciseTarget: Float
    ): Pair<String, ReminderTone> {
        val parts = mutableListOf<String>()
        var tone = ReminderTone.NEUTRAL
        fun warn(s: String) { parts += s; tone = maxOf(tone, ReminderTone.WARN) }
        fun good(s: String) { parts += s; if (tone == ReminderTone.NEUTRAL) tone = ReminderTone.ENCOURAGE }

        if (d.intake <= 0f && d.exerciseKcal <= 0f) {
            parts += "今天还没记录饮食和运动，从一餐和一次快走开始吧"
            tone = ReminderTone.NEUTRAL
        } else {
            when {
                d.intake > targetIntake ->
                    warn("摄入已超标 ${(d.intake - targetIntake).roundToInt()} kcal，下一餐减量")
                d.intake > 0f && d.intake < targetIntake * 0.8f ->
                    warn("摄入偏低 · 注意别过度节食")
                d.intake > 0f -> good("摄入基本在目标内 · 继续保持")
            }
            if (d.proteinG < proteinTarget * 0.8f) warn("蛋白质不足 · 补充瘦肉/鸡蛋/豆制品")
            when {
                d.exerciseKcal <= 0f ->
                    warn("今天还没运动，建议完成约 ${exerciseTarget.roundToInt()} kcal")
                d.exerciseKcal < exerciseTarget * 0.8f -> warn("运动量可再加一点")
                else -> good("运动量达标 · 干得漂亮")
            }
        }
        return parts.joinToString("；") to tone
    }
}
