package com.healthdiary.app.util

import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 知行模块的**全部计算口径**，纯函数、不碰数据库。
 *
 * 首页概览、统计页、日历、计划进度、提醒判断全部调这里 —— 任何地方另写一遍
 * 「今天学了多久」，迟早会出现「首页说 45 分钟、统计页说 50 分钟」。
 *
 * ## 三条口径（这三条是整个模块的地基）
 *
 * 1. **时长只来自学习记录**（`study_record.minutes`）。计划的 `dailyMinutes` 是目标，
 *    不是成绩；两者在所有界面里必须分开写（「目标 60 分 · 已学 25 分」）。
 * 2. **一条记录只算一次**。手动记的和计时器记的在统计里完全等价（都只是记录），
 *    不因为来源不同而加权或去重 —— 重复计算的防线在**保存**那一端
 *    （计时器只允许保存一次，见 `StudyTimerEntity.saved`），不在统计这边。
 * 3. **连续天数按「有记录的日期」算**：同一天记了三条也只算一个学习日。
 */
object StudyStats {

    /** 一天算几分钟。低于它的记录仍然算一次学习、算一个学习日，只是不进时长统计 */
    const val MINUTE = 1

    // ------------------------------------------------------------------
    // 时长换算与显示
    // ------------------------------------------------------------------

    /** 分钟 → 「1 小时 20 分」/「45 分钟」/「0 分钟」。**空数据就是 0，不编** */
    fun formatMinutes(minutes: Int): String {
        val m = minutes.coerceAtLeast(0)
        return when {
            m == 0 -> "0 分钟"
            m < 60 -> "$m 分钟"
            m % 60 == 0 -> "${m / 60} 小时"
            else -> "${m / 60} 小时 ${m % 60} 分"
        }
    }

    /** 完成率（0f..1f）。目标 <= 0 时返回 0，不做除零，也不显示成 100% */
    fun completion(actual: Int, target: Int): Float =
        if (target <= 0) 0f else (actual.toFloat() / target).coerceIn(0f, 1f)

    /**
     * 完成率文案。**超过目标不显示 120%**，一律封顶 100%（上面那个 `coerceIn`）：
     * 「120%」读起来像还有一个没达成的量，而它其实早就完成了。
     * 超额了多少是另一件事，由调用方另外显示实际分钟数。
     */
    fun completionPercent(actual: Int, target: Int): Int = (completion(actual, target) * 100).roundToInt()

    // ------------------------------------------------------------------
    // 计划排期
    // ------------------------------------------------------------------

    /** 重复周期，存进 `study_plan.repeat` 的就是这几个字面量 */
    object Repeat {
        const val DAILY = "daily"
        const val WEEKLY = "weekly"
        const val CUSTOM = "custom"

        val all = listOf(DAILY, WEEKLY, CUSTOM)

        fun label(repeat: String): String = when (repeat) {
            WEEKLY -> "每周指定日"
            CUSTOM -> "自定义日期"
            else -> "每天"
        }
    }

    /** 逗号分隔的 1..7（1 = 周一）。坏值直接丢掉，不猜 */
    fun parseWeekdays(raw: String): Set<Int> =
        raw.split(',').mapNotNull { it.trim().toIntOrNull()?.takeIf { d -> d in 1..7 } }.toSet()

    /** 逗号分隔的 yyyy-MM-dd。只看格式，不校验存在性（`2026-02-30` 由日期比较自然排除） */
    fun parseDates(raw: String): Set<String> =
        raw.split(',').map { it.trim() }.filter { it.length == 10 && it[4] == '-' }.toSet()

    /**
     * 这个计划**今天该不该出现在待学清单里**。
     *
     * 四道关，顺序不能换：暂停 > 还没开始 > 已经结束 > 重复周期。
     * 「计划结束后不再生成待学任务」就是第二、三道关——注意它**只影响生成**，
     * 历史记录和统计一概不动（计划详情里仍然看得到它学过的那些天）。
     */
    fun planActiveOn(plan: StudyPlanEntity, date: String): Boolean {
        if (plan.paused == 1) return false
        if (date < plan.startDate) return false
        if (plan.endDate.isNotBlank() && date > plan.endDate) return false
        return when (plan.repeat) {
            Repeat.WEEKLY -> {
                val days = parseWeekdays(plan.repeatDays)
                days.isEmpty() || DateUtils.dayOfWeek(date) in days
            }
            Repeat.CUSTOM -> date in parseDates(plan.customDates)
            else -> true
        }
    }

    /** 计划是不是已经结束了（用于「历史计划」分区和结束提醒） */
    fun planEnded(plan: StudyPlanEntity, today: String): Boolean =
        plan.endDate.isNotBlank() && today > plan.endDate

    // ------------------------------------------------------------------
    // 汇总
    // ------------------------------------------------------------------

    /** 一组记录的总时长 */
    fun totalMinutes(records: List<StudyRecordEntity>): Int = records.sumOf { it.minutes }

    /** 逐日时长。日历、趋势图、连续天数都从这里出发 */
    fun minutesByDate(records: List<StudyRecordEntity>): Map<String, Int> =
        records.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.minutes } }

    /** 某个计划在一组记录里的时长。**按 planId 精确匹配**，不按名字 */
    fun minutesOfPlan(records: List<StudyRecordEntity>, planId: Long): Int =
        if (planId == 0L) 0 else records.filter { it.planId == planId }.sumOf { it.minutes }

    /** 按分类汇总，降序。分类名空串归到「未分类」 */
    fun minutesByCategory(records: List<StudyRecordEntity>): List<Pair<String, Int>> =
        records.groupBy { it.category.ifBlank { UNCategorized } }
            .map { (k, v) -> k to v.sumOf { it.minutes } }
            .sortedByDescending { it.second }

    const val UNCategorized = "未分类"

    /**
     * 连续学习天数（**到 today 为止**，或到昨天为止）。
     *
     * 规则：
     * - 今天有记录 → 从今天往回数；今天没有 → 从昨天往回数（今天还没学不该把连击清零，
     *   否则每天凌晨都会看到连续天数归零、晚上学了再跳回来）。
     * - 昨天也没有 → 0。
     * - 同一天多条记录**只算一天**（传进来的是日期集合，天然如此）。
     */
    fun streakDays(dates: Set<String>, today: String): Int {
        var cursor = when {
            today in dates -> today
            DateUtils.addDays(today, -1) in dates -> DateUtils.addDays(today, -1)
            else -> return 0
        }
        var n = 0
        while (cursor in dates) {
            n++
            cursor = DateUtils.addDays(cursor, -1)
        }
        return n
    }

    fun streakDays(records: List<StudyRecordEntity>, today: String): Int =
        streakDays(records.map { it.date }.toSet(), today)

    /** 今日 / 本周 / 本月 / 累计。四处统计共用一个入口，口径不会分叉 */
    data class Totals(
        val today: Int,
        val week: Int,
        val month: Int,
        val all: Int
    )

    fun totals(records: List<StudyRecordEntity>, today: String): Totals {
        val weekFrom = DateUtils.startOfWeek(today)
        val weekTo = DateUtils.endOfWeek(today)
        val monthFrom = DateUtils.startOfMonth(today)
        val monthTo = DateUtils.endOfMonth(today)
        return Totals(
            today = records.filter { it.date == today }.sumOf { it.minutes },
            week = records.filter { it.date in weekFrom..weekTo }.sumOf { it.minutes },
            month = records.filter { it.date in monthFrom..monthTo }.sumOf { it.minutes },
            all = totalMinutes(records)
        )
    }

    /**
     * 某个计划今天的进度：目标、已学、完成率。
     * 目标是 [StudyPlanEntity.dailyMinutes]，已学只数**这个计划**今天的记录。
     */
    data class PlanProgress(
        val plan: StudyPlanEntity,
        val targetMinutes: Int,
        val actualMinutes: Int,
        val done: Boolean
    ) {
        val percent: Int get() = completionPercent(actualMinutes, targetMinutes)
    }

    fun todayProgress(plans: List<StudyPlanEntity>, todayRecords: List<StudyRecordEntity>, today: String): List<PlanProgress> =
        plans.filter { planActiveOn(it, today) }
            .map { p ->
                val actual = minutesOfPlan(todayRecords, p.id)
                PlanProgress(p, p.dailyMinutes, actual, p.dailyMinutes > 0 && actual >= p.dailyMinutes)
            }

    // ------------------------------------------------------------------
    // 趋势
    // ------------------------------------------------------------------

    /**
     * 近 N 天逐日时长的连续序列（缺的日子补 0）。
     * 趋势图要的是「每天都有一根柱子」，中间断一天会让 X 轴错位。
     */
    fun dailySeries(records: List<StudyRecordEntity>, from: String, days: Int): List<Pair<String, Int>> {
        val byDate = minutesByDate(records)
        return (0 until days).map { i ->
            val d = DateUtils.addDays(from, i)
            d to (byDate[d] ?: 0)
        }
    }

    // ------------------------------------------------------------------
    // 跨日拆分
    // ------------------------------------------------------------------

    /**
     * 一次跨午夜的学习，按**实际时间区间**拆到各天。
     *
     * ## 为什么是「按比例」而不是精确切段
     *
     * 计时器只记了「整段开始时刻 + 有效总时长」（见 `StudyTimerEntity`），
     * 没有记每一段的区间。要精确到每一秒归哪一天，就得在暂停/继续的每一步都落一条区间行
     * ——为一年里可能出现几次的跨午夜学习加一张表，不划算。
     *
     * 所以这里按**墙钟区间跨越各天的比例**分配有效时长：凌晨 0 点前占区间的 30%，
     * 那 30% 的有效时长就归前一天。误差来源只有一个——暂停时间被按同样比例分摊了，
     * 而暂停通常不会精确落在午夜。这个误差是分钟级的，且**总量恒定**：
     * 拆出来的各天之和永远等于 [effectiveMinutes]。
     *
     * 同一天内结束（99% 的情况）直接返回一条，连比例都不算。
     */
    fun splitAcrossDays(
        startMs: Long,
        endMs: Long,
        effectiveMinutes: Int
    ): List<Pair<String, Int>> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val startDate = fmt.format(Date(startMs))
        val endDate = fmt.format(Date(endMs))
        if (startDate == endDate) return listOf(startDate to effectiveMinutes)
        if (effectiveMinutes <= 0) return listOf(startDate to 0)
        if (endMs <= startMs) return listOf(startDate to effectiveMinutes)

        // 从起始日逐天推进：每一天占 [start, end) 的比例 = 该天与区间的重叠 / 总区间
        val total = (endMs - startMs).toDouble()
        val out = mutableListOf<Pair<String, Int>>()
        var dayStart = startOfDay(startMs)
        var allocated = 0
        while (dayStart < endMs) {
            val dayEnd = dayStart + DAY_MS
            val from = maxOf(dayStart, startMs)
            val to = minOf(dayEnd, endMs)
            if (to > from) {
                val share = (to - from) / total
                val date = fmt.format(Date(dayStart))
                val minutes = (effectiveMinutes * share).roundToInt()
                if (minutes > 0) {
                    out += date to minutes
                    allocated += minutes
                }
            }
            dayStart = dayEnd
        }
        // 取整会让总和差一两分钟：**补回最后一天**，保证「拆出来的和 = 实际总时长」
        val diff = effectiveMinutes - allocated
        if (diff != 0 && out.isNotEmpty()) {
            val last = out.last()
            out[out.lastIndex] = last.first to (last.second + diff).coerceAtLeast(0)
        }
        return out.ifEmpty { listOf(startDate to effectiveMinutes) }
    }

    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun startOfDay(ms: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}

/**
 * 学习分类。
 *
 * 内置九类（需求列的那九个），用户可以自己加、自己删。**自定义分类存在 DataStore**、
 * 不和记录放同一张表：删掉一个自定义分类**不该动任何一条历史记录**
 * （记录里存的是分类名字符串，见 `StudyRecordEntity.category`），
 * 所以它天然不需要外键、不需要级联。
 */
object StudyCategory {
    val presets = listOf(
        "语文", "数学", "英语", "编程", "考试备考", "课程学习", "阅读", "技能提升", "其他"
    )

    /**
     * 没选分类的记录在界面上的显示名。**库层存的是空串**，这个常量只管显示与筛选：
     * 统计页分组、记录页按分类钻取都用它，免得一边写 `"未分类"`、另一边比空串，
     * 结果「统计页显示 7 条、点进去一条都没有」。
     */
    const val UNCATEGORIZED = "未分类"

    /** 颜色按分类稳定分配：同一个名字永远是同一支，不随列表顺序变 */
    fun colorOf(name: String): Long {
        val palette = listOf(
            0xFF4C6FE0L, // 蓝
            0xFF2FA58A, // 青绿
            0xFF8B6FD1, // 紫
            0xFFE79A3C, // 橙
            0xFFE08A93, // 珊瑚
            0xFF5B8DEF, // 浅蓝
            0xFF57A6A0  // 青
        )
        if (name.isBlank()) return 0xFF93A1B4
        val i = (name.hashCode() % palette.size + palette.size) % palette.size
        return palette[i]
    }
}
