package com.healthdiary.app.util

import com.healthdiary.app.data.entity.AgendaItemEntity
import com.healthdiary.app.data.entity.AgendaTaskEntity

/**
 * 行程条目的类型。
 *
 * [id] 是落库的那个字符串（**不要改**，改了等于把已有数据变成未知类型）。
 *
 * ## 系统类型与用户类型是两个不相交的命名空间
 *
 * `EXERCISE` / `WEIGHT` / `CHECKIN` 是**系统生成**的（分别由运动计划、两个开关决定去留），
 * 它们的 `refKey` 决定完成状态怎么算、勾选要写哪张表。
 * 用户在添加弹层里选的「运动」是 [FITNESS]——**刻意不叫 `exercise`**：
 * 两者一旦共用 id，一条自建的运动项就会被路由进「写运动计划打卡」那条分支，
 * 而它的 `planItemId` 解析出来是 0，表现是**点了没反应且不报错**。
 */
enum class AgendaKind(val id: String, val label: String) {
    // ---- 系统生成（不由用户挑选）----
    EXERCISE("exercise", "今日运动"),
    WEIGHT("weight", "记录体重"),
    CHECKIN("checkin", "今日打卡"),

    // ---- 用户在弹层里选 ----
    FITNESS("fitness", "运动"),
    HEALTH("health", "健康"),
    STUDY("study", "学习"),
    LIFE("life", "生活"),
    CUSTOM("custom", "自定义"),
    MEDICINE("medicine", "用药");

    /** 系统生成项：完成状态从记录推导，勾选要么写别的表、要么是跳转 */
    val isSystem: Boolean get() = this == EXERCISE || this == WEIGHT || this == CHECKIN

    companion object {
        /** 认不出的类型当自建项处理，**不要**抛异常——旧备份/旧版本的新类型不该崩 */
        fun of(id: String?): AgendaKind = entries.firstOrNull { it.id == id } ?: CUSTOM

        /**
         * 添加/编辑弹层能选的那几项。
         *
         * ⚠️ 刻意**不含** [EXERCISE]：用户自建的「运动」是 [FITNESS]。
         * 这不是文案问题——[EXERCISE] 的勾选要拿 `planItemId` 去写计划打卡，
         * 让用户选到它就会出现「选了个运动、点勾没反应」。
         */
        val pickable: List<AgendaKind> = listOf(FITNESS, HEALTH, STUDY, LIFE, CUSTOM)
    }
}

/** 一条**自动项**的生成规格。落库前先在内存里拼好，由仓库一次性补插 */
data class AgendaSeed(
    val date: String,
    val type: String,
    val timeHhmm: String,
    val title: String,
    val note: String,
    val refKey: String
)

/**
 * 运动计划里今天该做的一项——[AgendaPlan.autoSpec] 的输入。
 *
 * 刻意用这个精简结构收口，而不是直接吃 `TodayPlanEntry`：那个类住在
 * `TodayExercisePlan.kt` 里，而那个文件引用了 `HealthRepository`，
 * 拉进来会让 `AgendaPlan` 的纯逻辑单测需要一整套 Room/Android 类。
 * 转换（一行 map）放在 `AgendaData` 里。
 */
data class AgendaExercise(
    val planItemId: Long,
    val name: String,
    val note: String
)

/** 界面直接渲染的一条行程。[done] 是**算出来的**，不是存在库里的那个值 */
data class AgendaEntry(
    val id: Long,
    val kind: AgendaKind,
    val timeHhmm: String,
    val title: String,
    val note: String,
    val source: String,
    val done: Boolean,
    val refKey: String,
    val completedByTime: Boolean = false
) {
    val isCustom: Boolean get() = source == AgendaPlan.SOURCE_CUSTOM
    val isAuto: Boolean get() = !isCustom
    val isRecurring: Boolean get() = refKey.startsWith(AgendaTaskEntity.PREFIX)

    /** 运动项才有值；勾选时拿它去写运动记录 + 计划打卡 */
    val planItemId: Long get() = AgendaPlan.planItemIdOf(refKey)
}

/**
 * 今天**生效的**自动项规格：要补哪些行、哪些 refKey 算「活跃」。
 *
 * ⚠️ [activeRefKeys] 由 [seeds] 直接推出来（见 [AgendaPlan.autoSpec] 的 `also`），
 * **不是**各算各的。这两者一旦能分别构造，seeder 与渲染就会漂移：
 * 补了行却不显示、或者显示了却没补行——两种都不报错，只在真机上看得出来。
 */
data class AgendaAutoSpec(
    val seeds: List<AgendaSeed>,
    val activeRefKeys: Set<String>
)

/**
 * 「今日行程」的全部纯逻辑：**生成什么、什么算做完了、当前这条是哪一条**。
 *
 * ## 三条不变量
 *
 * 1. **只生成「用户真的开了的功能」对应的任务。** 运动来自启用的计划，
 *    体重/打卡来自两个开关。四餐**不在其中**——饮食记录属于饮食模块，
 *    把当天吃了什么镜像到行程里，会让这一页变成第二份饮食列表。
 * 2. **完成状态一律从真实记录推导**（运动看计划打卡、体重看 `body_record`、
 *    打卡看 `checkin_record`），只有自建项才读它自己那一列。
 *    独立存一份的后果是迟早对不上，而且**没有任何一处代码会去修它**。
 * 3. **时间一律是本机时区的 `yyyy-MM-dd` 字符串**（同 `food_record.date`，
 *    见 `DateUtils.today()`）。拿 UTC 时间戳换算会让「晚上 11 点记的」跑到第二天。
 */
object AgendaPlan {

    const val SOURCE_AUTO = "auto"
    const val SOURCE_CUSTOM = "custom"
    internal const val ROUTINE_PREFIX = "routine:end:"

    internal fun rescheduleRoutine(row: AgendaItemEntity, time: String): String {
        val end = routineEnd(row) ?: return row.refKey
        val start = minutesOf(row.timeHhmm) ?: return row.refKey
        val newStart = minutesOf(time) ?: return row.refKey
        val shifted = (newStart + Math.floorMod(end - start, 1440)) % 1440
        return ROUTINE_PREFIX + (shifted / 60).toString().padStart(2, '0') + ":" +
            (shifted % 60).toString().padStart(2, '0')
    }

    private fun routineEnd(row: AgendaItemEntity): Int? =
        if (row.source == SOURCE_CUSTOM && row.refKey.startsWith(ROUTINE_PREFIX)) {
            minutesOf(row.refKey.removePrefix(ROUTINE_PREFIX))
        } else null

    internal fun routineFinished(row: AgendaItemEntity, now: java.time.LocalDateTime): Boolean {
        val end = routineEnd(row) ?: return false
        val day = runCatching { java.time.LocalDate.parse(row.date) }.getOrNull() ?: return false
        val endDay = if (end < (minutesOf(row.timeHhmm) ?: end)) day.plusDays(1) else day
        return now >= endDay.atTime(end / 60, end % 60)
    }

    /** 自动项的稳定键。`ex:` 后面挂着 `exercise_plan_item.id` */
    private const val PREFIX_EXERCISE = "ex:"
    const val REF_WEIGHT = "weight"
    const val REF_CHECKIN = "checkin"

    fun exerciseRef(planItemId: Long): String = "$PREFIX_EXERCISE$planItemId"

    /**
     * 从 refKey 里取回计划条目 id。
     *
     * 为什么不给 `AgendaItemEntity` 加一列：自动项的键本来就写死在 refKey 里，
     * 再加一列就有两个来源，迟早不一致。取不到就返回 0。
     */
    fun planItemIdOf(refKey: String): Long =
        if (refKey.startsWith(PREFIX_EXERCISE)) {
            refKey.removePrefix(PREFIX_EXERCISE).toLongOrNull() ?: 0L
        } else 0L

    // ---- 文案 ----

    const val NOTE_WEIGHT = "记下体重 · 趋势才连得上"
    const val NOTE_CHECKIN = "打个卡 · 记下今天"

    /**
     * 称体重/打卡没有对应的用户配置，给两个固定的钟点。
     *
     * 放在**早上**而不是晚上：体重本来就该起床后称（饭后称的数字没有可比性），
     * 打卡排在它后面，正好是「早起两件事」。
     *
     * ⚠️ 只影响**新补进去的行**。已经存在的那一行保留用户改过的时间——
     * 改这两行文案不会、也不该去动老数据（见 `MIGRATION_35_36` 的说明）。
     */
    const val DEFAULT_WEIGHT_TIME = "07:00"
    const val DEFAULT_CHECKIN_TIME = "07:10"

    // ------------------------------------------------------------------
    // ① 自动项规格
    // ------------------------------------------------------------------

    /**
     * 今天**本来就有**的安排：运动计划条目 + 记录体重 + 今日打卡。
     *
     * 只负责生成规格，不写库也不判断去重——补插由 `HealthRepository.ensureAgendaSeeded`
     * 在一个事务里按 refKey 完成（已存在的行一律不动，所以用户改过的时间/标题留得住）。
     *
     * ⚠️ 开关关着时**不生成种子**（也不写行）。这和「用户删掉某条自动项」是两回事：
     * 删掉是软删（`hidden=1`，永久生效），开关关是**根本没这一条**，
     * 打开开关后会按当前文案重新补一行。
     */
    fun autoSpec(
        date: String,
        exerciseTime: String,
        exercises: List<AgendaExercise>,
        weightEnabled: Boolean,
        checkinEnabled: Boolean
    ): AgendaAutoSpec {
        val seeds = ArrayList<AgendaSeed>(exercises.size + 2)

        // 运动：一条计划条目 = 一条行程，粒度与运动页/首页那张卡完全一致。
        // 没有启用的计划（或今天没有条目）就一条都不生成——「不要凭空生成运动行程」。
        exercises.forEach { e ->
            seeds += AgendaSeed(
                date = date,
                type = AgendaKind.EXERCISE.id,
                timeHhmm = exerciseTime,
                title = e.name,
                note = e.note,
                refKey = exerciseRef(e.planItemId)
            )
        }

        if (weightEnabled) {
            seeds += AgendaSeed(
                date = date,
                type = AgendaKind.WEIGHT.id,
                timeHhmm = DEFAULT_WEIGHT_TIME,
                title = AgendaKind.WEIGHT.label,
                note = NOTE_WEIGHT,
                refKey = REF_WEIGHT
            )
        }
        if (checkinEnabled) {
            seeds += AgendaSeed(
                date = date,
                type = AgendaKind.CHECKIN.id,
                timeHhmm = DEFAULT_CHECKIN_TIME,
                title = AgendaKind.CHECKIN.label,
                note = NOTE_CHECKIN,
                refKey = REF_CHECKIN
            )
        }

        // activeRefKeys 从 seeds 推出来，**不要**另写一份判断
        return AgendaAutoSpec(seeds = seeds, activeRefKeys = seeds.mapTo(HashSet()) { it.refKey })
    }

    // ------------------------------------------------------------------
    // ② 完成状态
    // ------------------------------------------------------------------

    /**
     * 今天已经「做完」的那些自动项 refKey。
     *
     * 注意「今日打卡」也被记饮食的副作用点亮（`HealthRepository.recordFood` 会维护
     * `checkin_record`）——这是刻意的：打卡的含义就是「今天有记录 / 主动点过」。
     */
    fun doneKeys(
        donePlanItemIds: Set<Long>,
        hasWeight: Boolean,
        hasCheckin: Boolean
    ): Set<String> {
        val keys = HashSet<String>(donePlanItemIds.size + 2)
        donePlanItemIds.forEach { keys += exerciseRef(it) }
        if (hasWeight) keys += REF_WEIGHT
        if (hasCheckin) keys += REF_CHECKIN
        return keys
    }

    // ------------------------------------------------------------------
    // ③ 落库行 → 界面条目
    // ------------------------------------------------------------------

    /**
     * 过滤、算完成状态、按时间排序。
     *
     * ## 两道过滤，缺一不可
     *
     * 1. `hidden == 0` —— 用户删掉的自动项留的墓碑，永久生效。
     * 2. 自动项必须**仍然活跃**（`refKey in activeRefKeys`）—— 开关关掉、计划停用之后，
     *    数据库里那一行还在（那是「用户改过的时间」的载体），但不该再出现在页面上。
     *
     * ⚠️ 第二条**只对自动项生效**。写成朴素的 `it.refKey in activeRefKeys` 会把
     * **所有自建项一起滤掉**——自建项的 `refKey` 是空串，永远不在活跃集里。
     * 结果是「加了一条行程，它不显示」，而且不会有任何报错。这是这一段最容易犯的错。
     *
     * 排序**按分钟数**而不是字符串：`"8:20" > "19:23"` 在字典序下成立。
     * 读不出来的时间排到最后（`MAX_VALUE`），不抛异常。
     */
    fun entriesFor(
        rows: List<AgendaItemEntity>,
        doneKeys: Set<String>,
        activeRefKeys: Set<String>,
        now: java.time.LocalDateTime = java.time.LocalDateTime.now()
    ): List<AgendaEntry> =
        rows.asSequence()
            .filter { it.hidden == 0 }
            .filter { it.source != SOURCE_AUTO || it.refKey in activeRefKeys ||
                (it.refKey.startsWith(AgendaTaskEntity.PREFIX) && it.done == 1) }
            .map { r ->
                val kind = AgendaKind.of(r.type)
                val timedCompletion = routineFinished(r, now)
                AgendaEntry(
                    id = r.id,
                    kind = kind,
                    timeHhmm = r.timeHhmm,
                    title = r.title.trim().ifBlank { kind.label },
                    note = r.note,
                    source = r.source,
                    // 自建项读它自己那一列；自动项一律看记录
                    done = if (r.source == SOURCE_CUSTOM || r.refKey.startsWith(AgendaTaskEntity.PREFIX))
                        r.done == 1 || timedCompletion else r.refKey in doneKeys,
                    refKey = r.refKey,
                    completedByTime = timedCompletion
                )
            }
            .sortedWith(compareBy<AgendaEntry> { minutesOf(it.timeHhmm) ?: Int.MAX_VALUE }.thenBy { it.id })
            .toList()

    // ------------------------------------------------------------------
    // ④ 时间
    // ------------------------------------------------------------------

    /**
     * `HH:mm` → 当天第几分钟。**坏值返回 null**，绝不抛异常（数据可能来自旧备份）。
     *
     * 格式要求与 `MealPlan.isValidTime` 一致：小时必须**补零**（`08:20` 合法、`8:20` 不合法）。
     * [entriesFor] 的排序建立在这个前提上，放宽了就会出现 `"8:20"` 被排到 `"19:23"` 后面。
     * 写入侧全部保证了这一点（系统项来自常量与偏好，自建项由 TimePicker 格式化）。
     */
    fun minutesOf(hhmm: String): Int? {
        val s = hhmm.trim()
        if (s.length != 5 || s[2] != ':') return null
        val h = s.substring(0, 2).toIntOrNull() ?: return null
        val m = s.substring(3, 5).toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    /**
     * 这一条是不是「正在进行」——到点之后 [_ONGOING_WINDOW_MINUTES] 分钟内、且还没做完。
     *
     * 为什么要窗口而不是「时间 <= now 的最后一条」：早上八点打开 App 时，
     * 早上七点那条早就过点了，把它标成「正在进行」是错的。
     */
    fun isOngoing(entry: AgendaEntry, nowHhmm: String): Boolean {
        if (entry.done) return false
        val now = minutesOf(nowHhmm) ?: return false
        val m = minutesOf(entry.timeHhmm) ?: return false
        return m <= now && now - m <= _ONGOING_WINDOW_MINUTES
    }

    /** 够覆盖一顿饭 / 一次训练，又不至于把整个上午都点亮 */
    private const val _ONGOING_WINDOW_MINUTES = 90

    /** 进度：已完成 / 总数。空清单返回 `0 to 0`（界面上表现为不显示进度条） */
    fun progress(entries: List<AgendaEntry>): Pair<Int, Int> =
        entries.count { it.done } to entries.size

    /**
     * 顶部那句状态文案。
     *
     * 「慢慢来」只出现在**一件都还没做**的时候——那是唯一需要这句话的时刻；
     * 做了一半再说「慢慢来」是空话，用户要的是「还差几件」。
     */
    fun statusLine(done: Int, total: Int, isToday: Boolean): String = when {
        total == 0 -> ""
        // 看历史日期时不要用「今天」两个字：那一天早就过去了
        !isToday -> "共 $total 件，完成 $done 件"
        done == total -> "今天的安排都完成了"
        done == 0 -> "慢慢来 · 今天有 $total 件事"
        else -> "今天还有 ${total - done} 件事"
    }
}
