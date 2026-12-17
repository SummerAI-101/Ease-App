package com.healthdiary.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AgendaDaySummary
import com.healthdiary.app.data.AgendaSeeder
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.agendaFlow
import com.healthdiary.app.data.agendaWeekFlow
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.CheckinRecordEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.data.entity.WaterLogEntity
import com.healthdiary.app.ui.agenda.setAgendaChecked
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.DayEnergy
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import com.healthdiary.app.util.recommend.WeeklyReview
import com.healthdiary.app.util.recommend.shouldShowWeeklyReview
import com.healthdiary.app.util.recommend.weeklyReviewOf
import com.healthdiary.app.util.recommend.workoutDates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 「还没读出来」和「读出来了、值是空的」必须分得开。
 *
 * `StateFlow` 的初始值只能是一个真实的 `T`。拿 `null` / `emptyList()` / `0` 当初始值，
 * UI 就会把「加载中」当成真实的空状态 —— 冷启动时正是用户看到的
 * 「今日行程 暂无安排」「完善个人档案」「今日 0 摄入」闪一下再消失。
 *
 * 所以凡是会被读成空状态的流一律是 `StateFlow<Loaded<T>?>`：
 * - `null`      = 数据源还没发过第一帧（加载中），UI 什么都不画
 * - `Loaded(v)` = 读完了；`v` 自己**仍然可以**是 null / 空列表 / 0，那才是真的「没有」
 *
 * 和 `HealthDiaryRoot` 那道登录门的 `Boolean?` 是同一条约定，只是这里要区分的情形是
 * 「值本身合法地为空」，多包一层才分得开。
 */
@JvmInline
value class Loaded<out T>(val value: T)

/** 读出来了就给出值，还没读出来就是 null。**不要**把它和「值是空的」混为一谈 */
private val <T> StateFlow<Loaded<T>?>.loaded: T? get() = value?.value

/** 今日计划清单条目（勾选后计入当日运动热量） */
class HomeViewModel(container: AppContainer) : ViewModel() {
    private val appContainer = container
    private val repo = container.repository
    private val settingsStore = container.settingsStore

    /** 当前查看日期（顶部工具栏可切换，默认今天；所有首页数据随其联动） */
    private val _date = MutableStateFlow(DateUtils.today())
    val date: StateFlow<String> = _date.asStateFlow()

    val profile: StateFlow<Loaded<ProfileEntity?>?> =
        repo.profileDao.observe().map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 当前身高/体重：最新记录优先，其次档案基线 */
    val metrics: StateFlow<Loaded<BodyMetrics>?> =
        repo.currentMetrics.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 全部体重记录（倒序，最新在前）——用于「初始体重 = 历史最早一条」 */
    val bodyRecords: StateFlow<Loaded<List<BodyRecordEntity>>?> =
        repo.bodyDao.observeAll().map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dayFoods: StateFlow<Loaded<List<FoodRecordEntity>>?> =
        _date.flatMapLatest { repo.foodRecordDao.observeByDate(it) }.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dayExercises: StateFlow<Loaded<List<ExerciseRecordEntity>>?> =
        _date.flatMapLatest { repo.exerciseDao.observeByDate(it) }.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val nearbyProgress = _date.flatMapLatest { date ->
        val from = DateUtils.addDays(date, -3)
        val to = DateUtils.addDays(date, 3)
        combine(
            appContainer.energy.observeRange(from, to),
            repo.waterDao.observeTotalsByRange(from, to),
            settingsStore.activityGoals,
            settingsStore.waterGoalMl
        ) { energy, water, goals, waterGoal ->
            val waterByDate = water.associate { it.date to it.total }
            val workoutGoal = goals.firstOrNull()?.takeIf { it > 0 }
            energy.mapValues { (day, totals) ->
                val progress = listOfNotNull(
                    totals.takeIf { it.ready }?.let { it.intakeKcal / it.targetIntake },
                    workoutGoal?.let { totals.workoutKcal / it },
                    waterGoal.takeIf { it > 0 }?.let { (waterByDate[day] ?: 0).toFloat() / it }
                ).filter { it.isFinite() }
                if (progress.isEmpty()) null else progress.map { it.coerceIn(0f, 1f) }.average().toFloat()
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /**
     * 当天的完整热量账（全天总消耗 / 摄入 / 缺口 / 目标摄入 / 还可吃）。
     *
     * 口径在 `util/DailyEnergy.kt`，取数在 `data/energy/EnergyService.kt`——
     * 首页**不再自己拼** `BMR × 活动系数`。表格里的每一项都跟着当天的饮食与运动记录变，
     * 日期切换就是换一条 `Flow`，见 [EnergyService.observe]。
     */
    val dayEnergy: StateFlow<Loaded<DayEnergy>?> =
        _date.flatMapLatest { appContainer.energy.observe(it) }.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val dayWater: StateFlow<Loaded<Int>?> =
        _date.flatMapLatest { repo.waterDao.observeTotalByDate(it) }.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val waterGoal: StateFlow<Loaded<Int>?> =
        container.settingsStore.waterGoalMl.map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 今天的打卡记录（固定取当天，用于首页徽章判断） */
    val todayCheckin: StateFlow<Loaded<CheckinRecordEntity?>?> =
        repo.checkinDao.observeByDate(DateUtils.today()).map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 打卡统计：`累计天数 to 连续天数`。首页顶部快捷行要显示。
     *
     * 连续天数取「今天有记录就用今天的，否则用昨天的」——**和健身房打卡同一套规则**：
     * 今天还没记不该算断，否则每天凌晨会先归零一次、当天记了再跳回来。
     */
    val checkinStats: StateFlow<Loaded<Pair<Int, Int>>?> = container.checkinProgress
        .map { Loaded(it.total to it.current) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 健身房打卡统计：`累计天数 to 连续天数`。
     *
     * 和饮食打卡**各算各的**——健身房是「额外奖励」，断了不该拖累主打卡的连续天数。
     * 连续天数从真实打卡日期和接续进度计算。
     */
    val gymStats: StateFlow<Loaded<Pair<Int, Int>>?> = container.gymCheckinProgress
        .map { Loaded(it.total to it.current) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 当月消费总额与笔数（饮食开销 + 手动支出），供首页「本月收支」卡片实时展示。 */
    val monthExpenseSummary: StateFlow<Pair<Double, Int>> = _date.flatMapLatest { d ->
        val start = DateUtils.startOfMonth(d)
        val end = DateUtils.endOfMonth(d)
        repo.expenseDao.observeByRange(start, end, isIncome = 0, currency = null).map { list ->
            list.sumOf { it.amount } to list.size
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0 to 0)

    /** 最近一条睡眠记录，供首页「最近睡眠」卡片实时展示。 */
    val latestSleep: StateFlow<SleepRecordEntity?> = repo.sleepDao.observeAll()
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 最近一条笔记，供首页「最近笔记」卡片实时展示。 */
    val latestNote: StateFlow<NoteEntity?> = repo.noteDao.observeRecent(1)
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // ------------------------------------------------------------------
    // 上周回顾
    // ------------------------------------------------------------------

    /**
     * 首页「上周回顾」卡（未达成才出现）。
     *
     * 时间窗在**构造时算一次**：需求就是
     * 「打开 App 时回看一下上周」，所以「打开那一刻算出来的上周」正好是想要的语义。
     * 代价是进程活过一整周（周日夜→周一）时窗口会滞后一次——ViewModel 随 Activity 走，
     * 这种情况罕见，且用户重开一次就对了，不值得为它引入每分钟重算的复杂度。
     */
    private val lastWeekStart = DateUtils.lastWeekStart()
    private val lastWeekEnd = DateUtils.addDays(lastWeekStart, 6)

    val weeklyReview: StateFlow<Loaded<WeeklyReview?>?> = combine(
        repo.exerciseDao.observeByRange(lastWeekStart, lastWeekEnd),
        repo.foodRecordDao.observeByRange(lastWeekStart, lastWeekEnd),
        settingsStore.weeklyReviewDismissedWeek
    ) { exercises, foods, dismissedWeek ->
        // ⚠️ **上一周一条记录都没有时直接不显示。**
        // `shouldShowWeeklyReview` 只判「有没有没达标的项」，而零记录会让
        // 每一项都不达标 → 一个刚装 App 的用户会看到「运动 0 天（目标 3 天）」，
        // 那是一张拿用户没有的数据来数落他的空卡片。
        // 判据放在这里而不是改 `shouldShowWeeklyReview`：那个函数的语义
        //（「这份回顾值不值得给用户看」）没变，只是这里先问一句「有数据可回顾吗」。
        if (exercises.isEmpty() && foods.isEmpty()) return@combine null

        val review = weeklyReviewOf(
            weekStart = lastWeekStart,
            // 「最小行动」下线后这里只剩严口径（真锻炼）。以前「只做了最小行动」的那几天
            // 也算动过，现在不算——而这张卡**只在没达标时才显示**，
            // 所以它会比以前更常出现，可能把原本达标的一周翻成「运动 1 天，目标 3 天」。
            // 这是功能下线的既定代价，不是回归。
            workoutDates = workoutDates(exercises),
            foodDates = foods.map { it.date }
        )
        if (shouldShowWeeklyReview(review, dismissedWeek)) review else null
    }.map { Loaded(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 关掉这张卡。只对**这一周**有效，下周那张是全新的一张，该出现照样出现 */
    fun dismissWeeklyReview() {
        viewModelScope.launch { settingsStore.setWeeklyReviewDismissedWeek(lastWeekStart) }
    }

    /**
     * 当日运动计划清单：启用计划中「每日」全部条目 + 「一周」中查看日期的条目。
     *
     * ⚠️ 计算与勾选都走 [TodayExercisePlan]，**和「专属减肥计划」页共用同一份**——
     * 两处以前各算各的，同一个「今天该练什么」会给出不同答案。
     */
    val dayPlan: StateFlow<Loaded<List<TodayPlanEntry>>?> =
        combine(
            repo.exercisePlanDao.observePlans(),
            repo.exercisePlanDao.observeAllItems(),
            _date.flatMapLatest { repo.exercisePlanDao.observeDoneForDate(it) },
            metrics
        ) { plans, items, done, m ->
            // ⚠️ 体重还没读出来就先**不算**：`TodayExercisePlan.entries` 用它折算消耗，
            // 拿 0 去算会算出一份 kcal 全为 0 的清单 —— 那一帧不该被渲染出来。
            // 「列表是空的」和「还不知道列表是什么」是两回事，见 [Loaded]。
            m?.let { TodayExercisePlan.entries(plans, items, done, _date.value, it.value.weightKg) }
        }
            .filterNotNull()
            .map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * 首页那张「今日行程」卡的数据。
     *
     * ⚠️ 合成逻辑**不在这个文件里**，而是和行程页共用 [agendaFlow]——两处各拼一套
     * combine 的话，首页说「5 条」、点进去 6 条，而且不会有任何编译错误提醒。
     *
     * 首页也要补插自动项（[AgendaSeeder]）：用户可能整天没点进行程页，
     * 那张卡不该因为「没人去看过完整页」而空着。两边的补插都幂等。
     */
    val dayAgenda: StateFlow<Loaded<List<AgendaEntry>>?> =
        agendaFlow(repo, settingsStore, _date).map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 未来 7 天的概况。首页只用它说两句话：「明天还没有安排」/「本周还有 N 天没有安排」 */
    val agendaWeek: StateFlow<Loaded<List<AgendaDaySummary>>?> =
        agendaWeekFlow(repo, settingsStore, _date).map { Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val agendaUpdates = mutableSetOf<Pair<String, Long>>()

    /** 勾选与取消和行程页共用同一份写入逻辑。 */
    fun toggleAgenda(date: String, entry: AgendaEntry, checked: Boolean) {
        if (!repo.canEditRecords() || date != _date.value) return
        if (entry.isAuto && entry.kind == AgendaKind.CHECKIN && date != DateUtils.today()) return
        val key = date to entry.id
        if (!agendaUpdates.add(key)) return
        val plan = dayPlan.loaded.orEmpty()
        val weight = metrics.loaded?.weightKg ?: 0f
        viewModelScope.launch {
            try {
                setAgendaChecked(repo, date, plan, weight, entry, checked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                EaseToast.showError(e.message ?: "更新行程失败")
            } finally {
                agendaUpdates.remove(key)
            }
        }
    }

    init {
        AgendaSeeder(repo, settingsStore).watch(viewModelScope, _date)
    }

    fun setDate(d: String) {
        _date.value = d
    }

    /**
     * 记录已弹出过的徽章里程碑，避免重复打扰。
     *
     * 里程碑号（挡 7/30/100 之间的重复）和日期（挡同一天的重复）**一起写**：
     * 只写里程碑的话，重新进首页时 DataStore 的初始值会让判断短暂成立，弹窗会再弹一次。
     */
    fun markBadgeShown(streakDays: Int) {
        viewModelScope.launch {
            settingsStore.setBadgeMilestoneShown(streakDays)
            settingsStore.setBadgePopupDate(DateUtils.today())
        }
    }

    fun addWater(ml: Int = 250, onAdded: ((() -> Unit) -> Unit)? = null) {
        if (!repo.canEditRecords()) return
        val record = WaterLogEntity(date = _date.value, amountMl = ml, createdAt = System.currentTimeMillis())
        viewModelScope.launch {
            try {
                val id = repo.waterDao.insert(record)
                onAdded?.invoke { viewModelScope.launch { repo.deleteWater(record.copy(id = id)) } }
            } catch (_: Exception) {
                com.healthdiary.app.ui.components.EaseToast.showError("喝水记录保存失败 · 请重试")
            }
        }
    }

    /** 撤销查看日期最后一次喝水 */
    fun undoWater() {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            // 走仓库而不是直接 waterDao.delete：删除要留下同步墓碑，
            // 否则另一台设备下次同步会把它当新记录又传回来
            repo.waterDao.observeByDate(_date.value).first().lastOrNull()
                ?.let { repo.deleteWater(it) }
        }
    }

    /** 勾选/取消勾选当日计划项：写运动记录 + 计划打卡，**与专属计划页共用同一份副作用** */
    fun togglePlanItem(entry: TodayPlanEntry, checked: Boolean) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch {
            TodayExercisePlan.toggle(repo, entry, _date.value, metrics.loaded?.weightKg ?: 0f, checked)
        }
    }
}
