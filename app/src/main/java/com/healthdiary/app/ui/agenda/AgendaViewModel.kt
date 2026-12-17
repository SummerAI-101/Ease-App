package com.healthdiary.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.AgendaAutoPrefs
import com.healthdiary.app.data.AgendaDaySummary
import com.healthdiary.app.data.AgendaSeeder
import com.healthdiary.app.data.entity.AgendaReminderEntity
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.agendaFlow
import com.healthdiary.app.data.agendaWeekFlow
import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaKind
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.MealPlan
import com.healthdiary.app.util.TodayExercisePlan
import com.healthdiary.app.util.TodayPlanEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 今日行程。
 *
 * ## 数据怎么来的
 *
 * 表里存的只是「有哪些条、几点、是什么类型、被改过没有」，**完成状态全是现算的**：
 * 运动看计划打卡、体重看 `body_record`、打卡看 `checkin_record`，
 * 自建项才读它自己那一列。所以「去运动页勾一下 → 行程上那条自己变已完成」
 * 不需要任何额外代码，它只是同一个 Room 查询的另一种呈现。
 *
 * ## 性能
 *
 * 一条 [entries]（五个 Room Flow 合成，只在数据真变了才重发）+ 一条 [nowHhmm]
 * （每分钟一跳、**不碰数据库**）。「正在进行」那枚小标签要跟着时间走，
 * 但它不该让整页重新查一遍库。
 */
class AgendaViewModel(
    private val container: AppContainer,
    startDate: String = DateUtils.today()
) : ViewModel() {

    private val repo = container.repository

    /**
     * 提醒键。**自建项按 id、自动项按 refKey** —— 两种语义：
     * 自建项是「这一天这一条」，自动项是「这个习惯以后天天提醒」。
     * 见 `AgendaReminderEntity` 的类注释。
     */
    fun reminderKeyOf(e: AgendaEntry): String =
        if (e.source == "custom") "c:${e.id}" else "d:${e.refKey}"

    suspend fun reminderOf(e: AgendaEntry): Int? =
        repo.agendaReminderDao.find(reminderKeyOf(e))?.offsetMin

    /**
     * 统一的写入包装：成功回调 `true`，抛异常回调 `false` + 原因。
     *
     * ⚠️ [CancellationException] 必须**原样抛出**：它表示这次写入被取消了
     * （页面关了、VM 清了），不是「保存失败」。把它当失败去弹错误提示会误导用户，
     * 更糟的是会吞掉协程取消信号，让 `viewModelScope` 无法正常收尾。
     */
    private fun write(
        onResult: ((Boolean, String?) -> Unit)?,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                check(!container.readOnly.value) { "当前为只读状态" }
                block()
                onResult?.invoke(true, null)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                onResult?.invoke(false, t.message ?: "写入失败 · 请重试")
            }
        }
    }

    /**
     * 传 null = 关掉这条的提醒。**删掉而不是存 0** —— 0 是「准时提醒」，不是「不提醒」。
     *
     * 这是编辑面板里「改一下立刻落库」的那条路，所以失败必须能回告：调用方拿到
     * `false` 会把开关拨回原值，而不是留一个「看着开了、其实没存」的假状态。
     */
    fun setReminder(
        e: AgendaEntry,
        offsetMin: Int?,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) = write(onResult) {
        val key = reminderKeyOf(e)
        if (offsetMin == null) repo.agendaReminderDao.delete(key)
        else repo.agendaReminderDao.upsert(AgendaReminderEntity(key, offsetMin))
    }
    private val settingsStore = container.settingsStore

    private val _date = MutableStateFlow(startDate)
    val date: StateFlow<String> = _date.asStateFlow()

    private val metrics: StateFlow<BodyMetrics> = repo.currentMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyMetrics(0f, 0f))

    /**
     * 当天该做的运动（含勾选状态）。
     *
     * ⚠️ 走 [TodayExercisePlan]，和首页那张卡、专属计划页**同一份**——
     * 行程上勾一下，那两处的状态必须同时变；各算各的就会出现「行程勾了、首页没勾」。
     */
    private val dayPlan: StateFlow<List<TodayPlanEntry>> = combine(
        repo.exercisePlanDao.observePlans(),
        repo.exercisePlanDao.observeAllItems(),
        _date.flatMapLatest { repo.exercisePlanDao.observeDoneForDate(it) },
        metrics
    ) { plans, items, done, m ->
        TodayExercisePlan.entries(plans, items, done, _date.value, m.weightKg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 界面直接渲染的清单：已排序、已算好完成状态、已滤掉不活跃的自动项 */
    val entries: StateFlow<List<AgendaEntry>> = agendaFlow(repo, settingsStore, _date)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 两个系统任务的开关状态（「自动任务」弹层用） */
    val autoPrefs: StateFlow<AgendaAutoPrefs> = settingsStore.agendaAutoPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AgendaAutoPrefs())

    /**
     * 以**当前查看的日期**为锚的未来 7 天概况。页面只用它回答两个问题：
     * 明天还空着吗（底部那条规划提示）、本周还有几天没安排。
     */
    val week: StateFlow<List<AgendaDaySummary>> = agendaWeekFlow(repo, settingsStore, _date)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * 「现在」的 `HH:mm`，**对齐到整分**跳一次。
     *
     * 不用「每秒一跳」：卡片上那枚「正在进行」标签和顶部的时间提示都只精确到分，
     * 每秒发一个新值只会白白重组一次。对齐到分界也让标签不会慢半拍。
     * 订阅者一停（离开这一页）整个循环就取消。
     */
    val nowHhmm: StateFlow<String> = flow {
        while (true) {
            emit(DateUtils.hhmm(System.currentTimeMillis()))
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DateUtils.hhmm(System.currentTimeMillis())
    )

    init {
        // 补插自动项（运动/体重/打卡）。首页那个 VM 也各持有一个，两边都幂等。
        AgendaSeeder(repo, settingsStore).watch(viewModelScope, _date)
    }

    fun setDate(d: String) {
        _date.value = d
    }

    fun setWeightEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAgendaWeightEnabled(enabled) }
    }

    fun setCheckinEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAgendaCheckinEnabled(enabled) }
    }

    /**
     * 勾选 / 取消一条。
     *
     * 真正的分派在 [setAgendaChecked] —— 首页「今日计划」也要改同一个状态，
     * 两处各写一份迟早会分岔（而且不报错）。这里只负责把当前日期、运动清单、
     * 体重这些上下文递过去。
     */
    fun toggle(entry: AgendaEntry, checked: Boolean) {
        if (!repo.canEditRecords()) return
        write({ ok, message ->
            if (!ok) com.healthdiary.app.ui.components.EaseToast.showError(message ?: "更新行程失败")
        }) {
            setAgendaChecked(repo, _date.value, dayPlan.value, metrics.value.weightKg, entry, checked)
        }
    }

    /** 「今日打卡」那一条：写打卡记录，写完它自己就变成已完成（完成状态是推导的） */
    fun checkIn() {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.checkInToday() }
    }

    /**
     * 新建一条行程。[reminderOffset] 非空就顺手把提醒也设上。
     *
     * ⚠️ **必须在这里设，不能在弹窗里设** —— 新建的条目在点保存之前根本没有 id，
     * 而提醒键是 `"c:<id>"`。所以弹窗里只能先攒着，等 `insert` 回来拿到 id 再写。
     * 这正是「新增行程设不了提醒」那个缺口的成因。
     */
    fun add(
        title: String,
        timeHhmm: String,
        note: String,
        kind: AgendaKind,
        reminderOffset: Int? = null,
        repeatWeekly: Boolean? = null,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!repo.canEditRecords()) return
        if (!MealPlan.isValidTime(timeHhmm)) {
            onResult?.invoke(false, "时间格式像 20:30 这样")
            return
        }
        write(onResult) {
            repo.addAgendaPlan(_date.value, title, timeHhmm, note, kind, reminderOffset, repeatWeekly)
        }
    }

    fun update(
        id: Long,
        title: String,
        timeHhmm: String,
        note: String,
        kind: AgendaKind,
        targetDate: String = _date.value,
        onResult: ((Boolean, String?) -> Unit)? = null
    ) {
        if (!repo.canEditRecords()) return
        if (!MealPlan.isValidTime(timeHhmm)) {
            onResult?.invoke(false, "时间格式像 20:30 这样")
            return
        }
        write(onResult) {
            val item = checkNotNull(rowOf(id)) { "行程已变更，请重新打开" }
            repo.moveAgendaItem(item, targetDate, title, timeHhmm, note, kind)
            if (targetDate != item.date) _date.value = targetDate
        }
    }

    fun remove(id: Long, onResult: ((Boolean, String?) -> Unit)? = null) =
        write(onResult) { rowOf(id)?.let { repo.deleteAgendaItem(it) } }

    /**
     * 按 id 取出那一行再动它。查询限定在**当前查看的那一天**，避免碰到别的日期的同 id 行。
     *
     * 取不到 = 这一行已经不在这一天了（别处删了、或日期切走）。对「改/删」来说这不算失败：
     * 目标状态已经达成，回告成功即可，不必去猜一个错的错误原因。
     */
    private suspend fun rowOf(id: Long): AgendaItemEntity? =
        repo.agendaItemDao.byDate(_date.value).firstOrNull { it.id == id }
}
