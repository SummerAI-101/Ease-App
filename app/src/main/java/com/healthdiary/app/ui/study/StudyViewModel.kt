package com.healthdiary.app.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.StudyRepository
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudyTimerEntity
import com.healthdiary.app.ui.components.EaseToast
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.StudyCategory
import com.healthdiary.app.util.StudyStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 知行首页的状态。
 *
 * ## 数字之间不许重复表达
 *
 * 这张卡上的每个数字回答一个**不同**的问题（需求点名的「不要在一个区域重复展示
 * 多个意义相同的数字」）：
 * - [targetMinutes] 今天**打算**学多久（所有启用计划的每日目标之和）
 * - [todayMinutes] 今天**到手**多少（已落库的记录 + 正在计时的那一段）
 * - [donePlans] / [activePlans] 今天有几项计划达标了
 * - [streak] 连着多少天有学习记录
 *
 * 「已完成任务数」不是时长，所以它不再换算成一个百分比显示——
 * 进度条只表达时长这一个维度。
 *
 * ## ⚠️ 为什么有两个时长字段
 *
 * [actualMinutes] 是**已落库**的记录之和，[liveSeconds] 是计时器**还没落库**的那一段。
 * 界面要显示的是两者之和 [todayMinutes] ——
 * 计时器跑着 41 分钟而「今日已学」显示 0，就是因为以前只读了前者。
 *
 * **两个字段都留着，不要合并成一个**：历史视图（统计页 / 日历 / 连续天数）只认
 * 已落库的记录 —— 一次没结束的计时不算「学过一天」。
 */
data class StudyHomeState(
    val loading: Boolean = true,
    val targetMinutes: Int = 0,
    val actualMinutes: Int = 0,
    /**
     * 计时器已经走的**秒**数（暂停中就是暂停那一刻冻结的值）。没在计时就是 0。
     *
     * 秒不会丢：计时数字要精确到秒，只在显示总时长时才降到分钟。
     */
    val liveSeconds: Int = 0,
    val activePlans: Int = 0,
    val streak: Int = 0,
    val todayPlans: List<StudyStats.PlanProgress> = emptyList(),
    val recent: List<StudyRecordEntity> = emptyList(),
    val week: List<Pair<String, Int>> = emptyList(),
    val timer: StudyTimerEntity? = null
) {
    /** 还没落库的那一段（分钟）。和记录一样向下取整到分钟，两个数才可比 */
    val liveMinutes: Int get() = liveSeconds / 60

    /**
     * 今天有几项计划达标了。
     *
     * **算出来的，不是构造参数** —— 它必须和任务卡上显示的进度同源，
     * 否则会出现「卡片写着 100%、这一行却说已完成 0/1 项」。
     */
    val donePlans: Int get() = todayPlans.count { isDone(it) }

    /** 今日到手 = 已落库的记录 + 正在计时的那一段。**今日相关的界面一律用它** */
    val todayMinutes: Int get() = actualMinutes + liveMinutes

    /** 完成率 0..1。目标为 0 时是 0 而不是 100% */
    val progress: Float get() = StudyStats.completion(todayMinutes, targetMinutes)

    val percent: Int get() = StudyStats.completionPercent(todayMinutes, targetMinutes)

    /**
     * 某个计划今天**到手**的分钟数：该计划的记录 + （这个计划正在计时的话）计时器那一段。
     *
     * 自由学习（`planId == 0`）不计进任何计划 —— 它本来就不属于哪个计划。
     */
    fun minutesOf(progress: StudyStats.PlanProgress): Int {
        val live = if (timer != null && timer.planId != 0L && timer.planId == progress.plan.id) liveMinutes else 0
        return progress.actualMinutes + live
    }

    /** 这个计划今天到手的完成率。**别直接用 `progress.percent`** —— 那个不含计时中那一段 */
    fun percentOf(progress: StudyStats.PlanProgress): Int =
        StudyStats.completionPercent(minutesOf(progress), progress.targetMinutes)

    /** 这个计划今天算不算达标（含计时中那一段） */
    fun isDone(progress: StudyStats.PlanProgress): Boolean =
        progress.targetMinutes > 0 && minutesOf(progress) >= progress.targetMinutes

    /** 一句话状态。**空数据说空数据**，不硬凑一句「加油」出来 */
    val statusLine: String
        get() = when {
            timer != null -> "正在学习中"
            targetMinutes == 0 && todayMinutes == 0 -> "今天还没有学习安排"
            todayMinutes == 0 -> "今天还没开始"
            todayMinutes >= targetMinutes -> "今日目标已完成"
            else -> "还差 ${StudyStats.formatMinutes(targetMinutes - todayMinutes)}"
        }

    /** 有记录的日子才算「学过」。首页用它决定显示引导还是数据 */
    val hasAnyToday: Boolean get() = todayMinutes > 0
}

/**
 * 知行首页的 ViewModel。
 *
 * ⚠️ **一切从库里现算**：没有任何一个数字是存下来的汇总值。
 * 所以改一条记录、删一条记录、暂停一个计划，首页下一帧就是对的。
 */
class StudyViewModel(private val container: AppContainer) : ViewModel() {

    private val repo: StudyRepository = container.study

    private val today: String = DateUtils.today()

    private val plansFlow = repo.plans
    private val todayFlow = repo.recordsByDate(today)
    private val recentFlow = repo.recentRecords(RECENT_LIMIT)
    private val weekFlow = repo.recordsByRange(DateUtils.addDays(today, -6), today)
    /**
     * 连续天数用的窗口。**不能用「最近 N 条」去凑**：连了 40 天的人，
     * 最近 5 条记录可能全落在同一天里，那样算出来的连续天数是 1。
     * 取一年多的窗口，够任何现实里的连击，又不必扫全表。
     */
    private val streakFlow = repo.recordsByRange(DateUtils.addDays(today, -STREAK_WINDOW_DAYS), today)
    private val timerFlow = repo.timer

    /**
     * 计时器**正在走**的那一段，每秒推一次（单位：秒）。
     *
     * ## 为什么非要有这条流
     *
     * 「今日已学」以前只求和 `study_record`，而**正在跑的计时器还没有记录** ——
     * 于是秒表走到 41:36，下面的「今日已学」还是 0 分钟、0%。
     * 这条流把那一段补进来，而且**只在这一处算**：首页每一个时长/百分比都从
     * [StudyHomeState.todayMinutes] 或 [StudyHomeState.minutesOf] 取，
     * 不会出现「卡片补了、进度条没补」这种各算一遍的岔子。
     *
     * ⚠️ **只在真的在走时才挂循环**。没计时、暂停中，都只推一次就结束 ——
     * 每秒醒一次是 60 倍的省（不是逐帧动画），但白挂一个循环仍然是白耗电。
     *
     * ⚠️ 暂停中推的是**冻结值**而不是 0：学了 30 分钟再暂停，那 30 分钟依然是今天学掉的。
     */
    private val liveSecondsFlow: Flow<Int> = timerFlow.flatMapLatest { raw ->
        val timer = raw?.takeIf { it.saved == 0 && it.startedAt > 0 }
        when {
            timer == null -> flowOf(0)
            timer.paused == 1 -> flowOf(effectiveSecondsOf(timer).toInt())
            else -> flow {
                while (true) {
                    emit(effectiveSecondsOf(timer).toInt())
                    delay(1000)
                }
            }
        }
    }

    private fun effectiveSecondsOf(timer: StudyTimerEntity): Long =
        repo.effectiveSeconds(timer, System.currentTimeMillis())

    /** 全部可选分类 = 内置九类 + 用户自定义。去重保序 */
    val categories: StateFlow<List<String>> =
        container.settingsStore.studyCategories
            .map { custom -> (StudyCategory.presets + custom).distinct() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyCategory.presets)

    /**
     * **全部**计划（含暂停的、已结束的）。
     *
     * 和 [state] 里的 `todayPlans` 不是一回事：那个是「今天该做的」。
     * 首页结束计时时弹出的记录表单要按名字列出所有计划，用 todayPlans 会漏掉今天不排期的那些。
     */
    val plans: StateFlow<List<StudyPlanEntity>> =
        repo.plans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val state: StateFlow<StudyHomeState> = combine(
        // combine 最多接 5 个：把两对相关性强的流各自先合成一个
        plansFlow,
        todayFlow,
        recentFlow,
        combine(weekFlow, streakFlow) { w, s -> w to s },
        combine(timerFlow, liveSecondsFlow) { t, live -> t to live }
    ) { plans, todayRecords, recent, weekAndStreak, timerAndLive ->
        val (week, streakWindow) = weekAndStreak
        val (rawTimer, liveSeconds) = timerAndLive
        val progress = StudyStats.todayProgress(plans, todayRecords, today)
        StudyHomeState(
            loading = false,
            targetMinutes = progress.sumOf { it.targetMinutes },
            // ⚠️ 这里只放**已落库**的那部分。今日到手多少由 todayMinutes 现算，
            // 它会把 liveSeconds 加上 —— 两个数分开放，历史视图才能只认前者
            actualMinutes = StudyStats.totalMinutes(todayRecords),
            liveSeconds = liveSeconds,
            activePlans = progress.size,
            streak = StudyStats.streakDays(streakWindow, today),
            todayPlans = progress,
            recent = recent,
            week = StudyStats.dailySeries(week, DateUtils.addDays(today, -6), 7),
            timer = rawTimer?.takeIf { it.saved == 0 && it.startedAt > 0 }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyHomeState())

    // ------------------------------------------------------------------
    // 计时
    // ------------------------------------------------------------------

    /**
     * 结束计时时给记录表单预填的分钟数。
     *
     * 秒数的口径统一在 [StudyRepository.effectiveSeconds]，这里只做换算 ——
     * 首页不自己算秒表（那由 `liveSecondsFlow` 推），所以这个 VM 上不再有 effectiveSeconds。
     */
    fun effectiveMinutes(timer: StudyTimerEntity?, now: Long): Int =
        (repo.effectiveSeconds(timer, now) / 60L).toInt()

    /**
     * 结束并保存这次计时。
     *
     * 转给 [finishStudyTimer] —— 计时页那本是同一个实现，
     * 「只允许保存一次」（`StudyTimerEntity.saved`）和跨日拆分都在 `finishTimer` 里。
     */
    fun finish(content: String, chapter: String, note: String, onResult: (Boolean, String?) -> Unit) =
        finishStudyTimer(repo, viewModelScope, content, chapter, note, onResult)

    // ------------------------------------------------------------------
    // 快捷操作
    // ------------------------------------------------------------------

    /**
     * 开始计时。
     *
     * ⚠️ 已有的计时**不会被覆盖**（`startTimer` 会把它原样返回）：
     * 用户从「自由学习」进去、又点了一次「关联计划 A 开始」，界面必须回到原来那次计时，
     * 而不是把已经学掉的 25 分钟清零重来。
     */
    fun startTimer(planId: Long, title: String, onReady: () -> Unit) {
        viewModelScope.launch {
            try {
                repo.startTimer(planId, title)
                onReady()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                // ⚠️ 原来是 `runCatching { ... }` 把结果整个丢掉：写库失败也照样 onReady()，
                // 用户被带到一个空白计时页，完全不知道发生了什么。
                // 现在只有真开起来才跳转，失败留在原地并说明原因。
                EaseToast.showError(t.message ?: "计时启动失败 · 请重试")
            }
        }
    }

    fun discardTimer() = timerWrite { repo.discardTimer() }

    /** 暂停 / 继续。**写库**，不是只改界面状态——切页面回来必须还是暂停中 */
    fun pauseTimer() = timerWrite { repo.pauseTimer() }

    fun resumeTimer() = timerWrite { repo.resumeTimer() }

    /**
     * 计时类写入的统一出口：**失败才说话**。
     *
     * 暂停/继续/丢弃成功时不必提示——界面上的状态本身就是反馈；
     * 但失败必须说：这几处原先都是 `runCatching {}` 丢弃结果，
     * 用户看到的是「点了暂停、图标好像变了、其实库里没变」。
     * 因为 `paused` 是从数据库读的，写失败时界面本来就不会翻转，所以不存在需要回滚的乐观状态。
     */
    private fun timerWrite(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                EaseToast.showError(t.message ?: "操作失败 · 请重试")
            }
        }
    }

    // ------------------------------------------------------------------
    // 分类
    // ------------------------------------------------------------------

    fun addCategory(name: String) {
        val n = name.trim()
        if (n.isBlank()) return
        viewModelScope.launch {
            val cur = runCatching { container.settingsStore.studyCategories.first() }
                .getOrDefault(emptyList())
            container.settingsStore.setStudyCategories(cur + n)
        }
    }

    /**
     * 删一个自定义分类。
     *
     * **只删分类本身，历史记录一条不动**：记录里存的是分类名字符串，
     * 所以删完之后那些记录仍然显示着「英语」，统计里也仍然按它归组。
     * 这正是「删除分类不得导致旧记录丢失」的落点。
     */
    fun removeCategory(name: String) {
        viewModelScope.launch {
            val cur = runCatching { container.settingsStore.studyCategories.first() }
                .getOrDefault(emptyList())
            container.settingsStore.setStudyCategories(cur.filterNot { it == name })
        }
    }

    fun renameCategory(old: String, new: String) {
        val n = new.trim()
        if (n.isBlank() || n == old) return
        viewModelScope.launch {
            val cur = runCatching { container.settingsStore.studyCategories.first() }
                .getOrDefault(emptyList())
            container.settingsStore.setStudyCategories(cur.map { if (it == old) n else it })
        }
    }

    private companion object {
        /** 首页只放最近 5 条。再多就该去「学习记录」页了 —— 首页不是第二个历史页 */
        const val RECENT_LIMIT = 5

        /** 连续天数的回溯窗口（天）。一年多，够任何现实里的连击 */
        const val STREAK_WINDOW_DAYS = 400
    }
}

/**
 * 结束一次计时并保存。**首页的计时面板和计时页共用这一个实现。**
 *
 * 两处各写一遍的话，迟早有一处会漏掉 `finishTimer` 里的东西 ——
 * 「一条记录只允许保存一次」（`StudyTimerEntity.saved`）和跨午夜按区间比例拆分
 * 都在那个方法里，漏一处的表现是「记了两遍」或者「跨午夜的那次少算一半」。
 */
internal fun finishStudyTimer(
    repo: StudyRepository,
    scope: CoroutineScope,
    content: String,
    chapter: String,
    note: String,
    onResult: (Boolean, String?) -> Unit
) {
    scope.launch {
        repo.finishTimer(
            now = System.currentTimeMillis(),
            content = content,
            chapter = chapter,
            note = note
        ).fold(
            onSuccess = { saved ->
                val total = saved.sumOf { it.minutes }
                EaseToast.showSuccess("本次学习已记录 · ${StudyStats.formatMinutes(total)}")
                onResult(true, null)
            },
            // 失败原因回给表单：**不关表单、不清计时**，让用户改完还能再存一次
            onFailure = { onResult(false, it.message ?: "保存失败 · 请重试") }
        )
    }
}

/** 今日计划里被暂停/已结束的那些不进首页，但计划页要看得到 */
internal fun StudyPlanEntity.isVisibleOnHome(today: String): Boolean =
    StudyStats.planActiveOn(this, today)
