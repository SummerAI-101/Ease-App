package com.healthdiary.app.data

import com.healthdiary.app.util.AgendaAutoSpec
import com.healthdiary.app.util.AgendaEntry
import com.healthdiary.app.util.AgendaExercise
import com.healthdiary.app.util.AgendaPlan
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.TodayExercisePlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 「今日行程」的数据接入：**读**（[agendaFlow]）、**自动项规格**（[autoSpecFor]）、
 * **补插**（[AgendaSeeder]）。
 *
 * 首页那张卡和行程页必须看到同一份东西，所以两边都只能走这几个函数。
 * 各自拼一套 `combine` 的话，迟早出现「首页说 2 条、点进去 3 条」，
 * 而且不会有任何编译错误提醒。
 */

/**
 * **固定某一天**的自动项规格（要补哪些行 + 哪些 refKey 算活跃）。
 *
 * ⚠️ 刻意做成「一天的」而不是「跟着 dateFlow 走」：调用方是
 * `dateFlow.flatMapLatest { autoSpecFor(..., it) }`。若把它写成接受一个 Flow<日期>
 * 再与日期 `combine`，切日期的那一瞬间会**配对错位**——新的日期配上一份还没重算的旧规格，
 * 于是有一帧按昨天的 refKey 过滤：按周几生效的运动项会闪一下。
 *
 * ⚠️ 传进 [TodayExercisePlan.entries] 的 `done` 是**空列表**：这里只要「今天该做哪几项」
 * 这个**身份**，不要它做完没有——带上完成状态的话，勾一下就会触发一次补插，
 * 而补插是「只补不改」，除了白跑一趟没有任何作用。`weightKg` 同理传 0
 * （`entries` 内部的兜底是 60）。
 */
internal fun autoSpecFor(
    repo: HealthRepository,
    store: SettingsStore,
    date: String
): Flow<AgendaAutoSpec> = combine(
    repo.exercisePlanDao.observePlans(),
    repo.exercisePlanDao.observeAllItems(),
    store.agendaAutoPrefs,
    repo.agendaTaskDao.observeTasks()
) { plans, items, prefs, tasks ->
    val exercises = TodayExercisePlan.entries(plans, items, emptyList(), date, 0f)
        .map { e ->
            AgendaExercise(
                planItemId = e.planItemId,
                name = e.exerciseName,
                note = listOf(e.planName, "${Format.num(e.minutes, 0)} 分钟")
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
            )
        }
    val system = AgendaPlan.autoSpec(
        date = date,
        exerciseTime = prefs.exerciseTime,
        exercises = exercises,
        weightEnabled = prefs.weightEnabled,
        checkinEnabled = prefs.checkinEnabled
    )
    val seeds = system.seeds + tasks.mapNotNull { it.seed(date) }
    AgendaAutoSpec(seeds, seeds.mapTo(HashSet()) { it.refKey })
}

/** 跟着日期走的自动项规格（补插用；渲染走 [agendaFlow]，理由见 [autoSpecFor]） */
internal fun agendaAutoSpecFlow(
    repo: HealthRepository,
    store: SettingsStore,
    dateFlow: Flow<String>
): Flow<AgendaAutoSpec> = dateFlow.flatMapLatest { autoSpecFor(repo, store, it) }

/**
 * 某一天的行程清单（已排序、已算好完成状态、已滤掉不活跃的自动项）。
 *
 * 完成状态的来源：运动计划打卡、体重记录、打卡记录——都是**已有的表**，
 * 行程不另存一份勾选状态（理由见 `AgendaItemEntity` 的类注释）。
 *
 * `bodyDao.observeAll()` 是整表 Flow（没有按日期的重载）：体重记录一年也就百来条，
 * 而它同时要回答「初始体重是哪条」，本来就得全量。这里只是顺带 `any { it.date == date }`。
 */
fun agendaFlow(
    repo: HealthRepository,
    store: SettingsStore,
    dateFlow: Flow<String>
): Flow<List<AgendaEntry>> = dateFlow.flatMapLatest { date ->
    val day = LocalDate.parse(date)
    val tableRows = store.localOwner.flatMapLatest { owner ->
        RoutineContext.observe(store.routinePreferences(), owner.orEmpty())
    }.map { tables ->
        tables.flatMap { table -> table.agendaEntriesIn(table.weekOf(day)) }
            .filter { it.date == date }.associate { it.routineIdentity() to it.refKey }
    }
    val rowsWithOrigin = combine(repo.agendaItemDao.observeByDate(date), tableRows) { rows, imported ->
        // Older copies had an empty refKey. Match the saved table's original fields.
        rows.map { row ->
            if (row.source == AgendaPlan.SOURCE_CUSTOM && row.refKey.isEmpty()) {
                imported[row.routineIdentity()]?.let { row.copy(refKey = it) } ?: row
            } else row
        }
    }
    val entries = combine(
        rowsWithOrigin,
        repo.exercisePlanDao.observeDoneForDate(date),
        repo.checkinDao.observeByDate(date),
        repo.bodyDao.observeAll(),
        autoSpecFor(repo, store, date)
    ) { rows, doneList, checkin, bodies, spec ->
        Triple(rows, AgendaPlan.doneKeys(
                donePlanItemIds = doneList.mapTo(HashSet()) { it.planItemId },
                hasWeight = bodies.any { it.date == date },
                hasCheckin = checkin != null
            ), spec.activeRefKeys)
    }
    combine(entries, agendaClock()) { (rows, doneKeys, activeRefs), now ->
        AgendaPlan.entriesFor(rows, doneKeys, activeRefs, now)
    }.distinctUntilChanged()
}

private fun com.healthdiary.app.data.entity.AgendaItemEntity.routineIdentity() =
    listOf(timeHhmm, title, type, note)

internal fun agendaClock(): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now())
        delay(60_000L - System.currentTimeMillis() % 60_000L)
    }
}

/**
 * 某一天在「未来一周」里的概况。
 *
 * [planned] 是**用户自己安排**的条数（`source = custom`），[routine] 是当天会有的
 * 自动任务条数。两个分开给，是因为这一页要回答的是「哪一天需要我提前想一下」——
 * 把每天都有的常规任务算进去的话，天天都是「2 件事」，这个视图就没有信息量了。
 */
data class AgendaDaySummary(
    val date: String,
    /** 周一 / 周二… */
    val weekday: String,
    val planned: Int,
    val routine: Int
) {
    val total: Int get() = planned + routine

    /** 这一天没有任何用户安排，只有天天都在的常规任务 */
    val routineOnly: Boolean get() = planned == 0 && routine > 0
    val empty: Boolean get() = total == 0
}

/** 「未来一周」的天数：今天 + 接下来 6 天。**不是自然周**——按周一切会让周日那天只剩一行 */
const val AGENDA_WEEK_DAYS = 7

/**
 * 晚上几点之后开始提示「规划明天」。
 *
 * 20 点：这时候今天的安排基本尘埃落定，而人还没睡，正好是想一下明天的时候。
 * 白天弹这个是打扰——今天的事都还没做完。
 */
const val AGENDA_PLAN_PROMPT_HOUR = 20

/** 明天还空着吗（只算用户自己安排的）。[days] 是以今天为锚的未来 7 天 */
fun tomorrowNeedsPlan(days: List<AgendaDaySummary>): Boolean =
    days.size > 1 && days[1].planned == 0

/** 未来 7 天里有几天是空着的——首页那句「本周还有 N 天没有安排」用 */
fun daysWithoutPlan(days: List<AgendaDaySummary>): Int = days.count { it.planned == 0 }

/**
 * 从 [anchorFlow] 那天起的 7 天概况，给「本周安排」和两处主动提醒用。
 *
 * ⚠️ 计数**不能只查表**：未来那些天还没有被打开过，自动项也就还没补插
 * （补插是「某天的行程被看到时」才发生的）。所以常规任务按 `autoSpecFor` **现算**，
 * 只有用户自建项才是从表里读的。写成「查一下那几天有几行」的话，
 * 未来一周会全是 0，这一页就永远是空的——而且不报错。
 */
fun agendaWeekFlow(
    repo: HealthRepository,
    store: SettingsStore,
    anchorFlow: Flow<String>
): Flow<List<AgendaDaySummary>> = anchorFlow.flatMapLatest { anchor ->
    val dates = (0 until AGENDA_WEEK_DAYS).map { DateUtils.addDays(anchor, it) }
    combine(
        repo.agendaItemDao.observeByRange(dates.first(), dates.last()),
        repo.exercisePlanDao.observePlans(),
        repo.exercisePlanDao.observeAllItems(),
        store.agendaAutoPrefs,
        repo.agendaTaskDao.observeTasks()
    ) { rows, plans, items, prefs, tasks ->
        dates.map { date ->
            val exercises = TodayExercisePlan.entries(plans, items, emptyList(), date, 0f)
                .map { e ->
                    AgendaExercise(
                        planItemId = e.planItemId,
                        name = e.exerciseName,
                        note = listOf(e.planName, "${Format.num(e.minutes, 0)} 分钟")
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                    )
                }
            val spec = AgendaPlan.autoSpec(
                date = date,
                exerciseTime = prefs.exerciseTime,
                exercises = exercises,
                weightEnabled = prefs.weightEnabled,
                checkinEnabled = prefs.checkinEnabled
            )
            val dayRows = rows.filter { it.date == date }
            // 用户删掉的自动项留了墓碑，那一天不该再把它算进来
            val deletedRefs = dayRows.asSequence()
                .filter { it.hidden == 1 }
                .mapTo(HashSet()) { it.refKey }
            AgendaDaySummary(
                date = date,
                weekday = DateUtils.weekdayName(DateUtils.dayOfWeek(date)),
                planned = dayRows.count {
                    it.source == AgendaPlan.SOURCE_CUSTOM && it.hidden == 0
                },
                // ⚠️ 常规任务**按规格现算**，不从行里数。
                // 未来那些天还没被打开过，`agenda_item` 里根本没有它们的行——
                // 用 `entriesFor(rows.filter{...})` 去数的话，未来一周全是 0，
                // 表现是「今天/明天：仅常规任务，后天起：暂无安排」，明明情况完全一样。
                routine = (spec.activeRefKeys + tasks.mapNotNull { it.seed(date)?.refKey }).count { it !in deletedRefs }
            )
        }
    }
}

/**
 * 把「今天本来就有哪些安排」补进 `agenda_item` 表。
 *
 * ## 为什么要有这么一个类
 *
 * 自动项（运动计划条目 / 记录体重 / 今日打卡）**必须落库**才能支持「改时间、删掉」，
 * 而落库就要有人负责补插。首页和行程页各需要一个观察者，逻辑一模一样——
 * 各写一份的话，两边对「今天该有哪几条」的理解迟早漂移。
 *
 * ⚠️ **补插用的规格与渲染用的是同一份**（[autoSpecFor]）。这两者一旦分开算，
 * 就会出现「补了行却不显示」或者「显示了却查不到那一行」——两种都不报错。
 *
 * ## 触发条件
 *
 * 只有日期或「输入本身」（运动计划、两个开关、运动时间）变了才跑，且
 * [distinctUntilChanged] 把重复值挡掉——`combine` 上游任何一条 Flow 发新值都会重算，
 * 而运动计划的 `observeAllItems()` 会随每一次勾选发出新列表，
 * 不挡的话每勾一次都要跑一趟事务。
 */
class AgendaSeeder(
    private val repo: HealthRepository,
    private val store: SettingsStore
) {
    /**
     * 在 [scope] 里常驻观察。**同一个 ViewModel 只调一次**——调两次就是两个观察者，
     * 补插本身幂等（同一个事务里查过再插），但没必要。
     */
    fun watch(scope: CoroutineScope, dateFlow: Flow<String>) {
        scope.launch {
            agendaAutoSpecFlow(repo, store, dateFlow)
                .map { it.seeds }
                .distinctUntilChanged()
                .collect { seeds -> repo.ensureAgendaSeeded(seeds) }
        }
    }
}
