package com.healthdiary.app.util.period

import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** 一段连续的经期（由若干 `period_record` 的日期分组推导出来，不是存出来的） */
data class PeriodSpan(val start: String, val end: String, val days: Int)

/**
 * 周期统计。
 *
 * @param cycleLengths 全部测得的周期长（**含**被剔除的异常值），按时间升序
 * @param retainedCycles 参与平均的周期数
 * @param excludedCycles 被当作异常值剔除的周期数
 * @param irregular true = 确实剔掉了至少一个异常周期（统计页据此提示「已排除 N 个」）
 * @param insufficient 样本太少（不足 [PeriodPredictor.MIN_INTERVALS] 个周期），此时
 *   [avgCycleDays] 为 0，统计页应显示「再记录几次」
 */
data class CycleStats(
    val spans: List<PeriodSpan>,
    val cycleLengths: List<Int>,
    val avgCycleDays: Int,
    val avgPeriodDays: Int,
    val retainedCycles: Int,
    val excludedCycles: Int,
    val irregular: Boolean,
    val insufficient: Boolean
)

/** 一个预测出来的周期 */
data class PredictedCycle(
    val periodStart: String,
    val periodEnd: String,
    /** 逐日展开，日历直接查 */
    val periodDays: List<String>,
    val ovulation: String,
    val fertileFrom: String,
    val fertileTo: String
)

/** 最近几个周期的走向 */
enum class PeriodTrend { UNKNOWN, STABLE, LENGTHENING, SHORTENING }

sealed interface PeriodPrediction {
    /**
     * 数据不足，**不给预测结果**。
     *
     * 刻意设计成「宁可什么都不显示，也不给一个可能误导人的日期」——
     * 依此安排行程/避孕会是很实际的后果。
     *
     * @param needMoreSpans 还差几段（一段 = 一次记录下来的经期）
     */
    data class InsufficientData(val recordedSpans: Int, val needMoreSpans: Int) : PeriodPrediction

    /**
     * 够预测了。
     *
     * @param cycles 按时间升序，`cycles[0]` 是下一个周期
     * @param stale true = 距上次记录太久（超过 2 个周期），[cycles] 为空。
     *   不这么办的话，半年没记录的用户会在今天看到一条纯噪声的「经期预测」
     * @param fromManual true = 这轮用的是**用户在设置页自己填的**周期/经期天数
     *   （记录还不足 [MIN_INTERVALS] 个周期）。界面必须据此换一套说法：
     *   它反映的是用户的自我认知，不是我们从数据里推出来的结论
     */
    data class Ready(
        val cycles: List<PredictedCycle>,
        val stats: CycleStats,
        val stale: Boolean,
        val fromManual: Boolean = false
    ) : PeriodPrediction
}

/**
 * 日历要标记的三类日期。
 *
 * ⚠️ 这里返回**纯日期集合**，而不是 `MonthCalendar` 的 `DayMark`——
 * 本文件是纯 Kotlin（不 import 任何 `android.*` / `androidx.*`），
 * 才能直接在 JVM 上跑单测（同 `util/recommend` 的定位）。
 * `DayMark` 是 Compose 侧的呈现模型，由 ViewModel 负责把这份集合转过去。
 * 「实际记录的日子」不在这里——那来自数据库，不属于预测的职责。
 */
data class PeriodDaySets(
    val predictedPeriodDays: Set<String> = emptySet(),
    val fertileDays: Set<String> = emptySet(),
    val ovulationDays: Set<String> = emptySet()
)

/**
 * 周期预测。**纯函数**：输入一串日期字符串，输出统计与预测，不碰数据库、不碰 Android。
 *
 * ## 建模
 *
 * 「经期」不是存出来的，是把 `period_record` 的日期**按连续性分组**推导出来的：
 * 一段连续日期 = 一次经期，段的第一天 = 经期开始日，
 * 相邻两次开始日的差 = 一个周期长度。
 *
 * ## ⚠️ 日期天数差一律用 [LocalDate.toEpochDay]，**不要**用 `DateUtils.daysBetween`
 *
 * 后者的语义是「含首尾的天数」，实现里有个 `+ 1`：`daysBetween("01-01","01-29")` 返回
 * **29**，而周期长度是 **28**。用它算平均周期会**系统性偏大一天且不报任何错**，
 * 是最难发现的那类错误。`PeriodPredictorTest` 里专门有一条用例守着这件事。
 */
object PeriodPredictor {

    /** 分组容差：漏记一天不把一段经期劈成两段 */
    const val GAP_TOLERANCE_DAYS = 1

    /**
     * 单段硬上限。
     *
     * 只有缺口容差而没有这道护栏的话，「最近 60 天每隔一天标一次」会被合并成
     * 一段 60 天的「经期」，然后平均经期天数变成 60、周期数变成 0 ——
     * 垃圾输入产出垃圾结论，而且界面上没有任何提示。
     */
    const val MAX_SPAN_DAYS = 10

    /** 门禁：至少 3 个完整周期（= 4 段）才给预测 */
    const val MIN_INTERVALS = 3

    /** 样本达到 6 个周期后才开始剔除异常值——样本太少时，误剔一个比留一个温和异常值更糟 */
    const val OUTLIER_MIN_SAMPLES = 6

    /** ACOG / WHO 对「正常月经周期」的定义区间 */
    const val NORMAL_CYCLE_MIN = 21
    const val NORMAL_CYCLE_MAX = 35

    /** 黄体期长度（个体差异小，用它从下次经期倒推排卵日） */
    const val LUTEAL_DAYS = 14

    /** 精子在生殖道内存活约 5 天 */
    const val FERTILE_BEFORE = 5

    /** 卵子排出后存活约 24 小时 */
    const val FERTILE_AFTER = 1

    /** 往后预测几个周期。日历能左右翻月，只算一个的话翻到下月是空白，用户会以为坏了 */
    const val HORIZON_CYCLES = 3

    /** 距上次记录超过这么多个周期就停止预测（见 [PeriodPrediction.Ready.stale]） */
    const val STALE_AFTER_CYCLES = 2

    /** 算出来的平均周期落在这个区间之外，说明数据本身是退化的，不给预测 */
    private val SANE_CYCLE_RANGE = 15..60

    /** 最近三个周期的均值相对更早的均值差这么多天以上，才算「在变长/变短」 */
    const val TREND_THRESHOLD_DAYS = 2.0

    /** 至少要有 4 个周期长度才谈得上「趋势」（3 个近期 + 至少 1 个用来做基线） */
    const val TREND_MIN_CYCLES = 4

    // ------------------------------------------------------------------
    // 日期工具（本文件是纯 Kotlin，只能用 java.time，不能用 DateUtils）
    // ------------------------------------------------------------------

    private fun epochDayOrNull(date: String): Long? = try {
        LocalDate.parse(date).toEpochDay()
    } catch (_: DateTimeParseException) {
        null
    }

    private fun dateOf(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).toString()

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val s = values.sorted()
        val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2.0
    }

    // ------------------------------------------------------------------
    // ① 连续日期分组
    // ------------------------------------------------------------------

    /**
     * 把日期集合按连续性分组。
     *
     * 容差 [GAP_TOLERANCE_DAYS] = 1（漏记一天仍算同一段），
     * 并且合并后不得超过 [MAX_SPAN_DAYS]。
     *
     * 1 天容差不会把相邻两次经期误合并：那需要「周期长 − 段长 ≤ 2」，
     * 即 28 天周期时经期连续 26 天，不可能。
     */
    fun groupIntoSpans(dates: Collection<String>): List<PeriodSpan> {
        val days = dates.mapNotNull { epochDayOrNull(it) }.distinct().sorted()
        if (days.isEmpty()) return emptyList()

        val spans = mutableListOf<PeriodSpan>()
        var start = days.first()
        var last = days.first()

        for (i in 1 until days.size) {
            val d = days[i]
            val gap = d - last
            val withinTolerance = gap <= GAP_TOLERANCE_DAYS + 1L
            val withinMaxLength = (d - start + 1L) <= MAX_SPAN_DAYS
            if (withinTolerance && withinMaxLength) {
                last = d
            } else {
                spans += PeriodSpan(dateOf(start), dateOf(last), (last - start + 1).toInt())
                start = d
                last = d
            }
        }
        spans += PeriodSpan(dateOf(start), dateOf(last), (last - start + 1).toInt())
        return spans
    }

    // ------------------------------------------------------------------
    // ② 统计
    // ------------------------------------------------------------------

    fun cycleStats(spans: List<PeriodSpan>): CycleStats {
        if (spans.isEmpty()) {
            return CycleStats(emptyList(), emptyList(), 0, 0, 0, 0, false, insufficient = true)
        }
        val avgPeriodDays = spans.map { it.days }.average().roundToInt()

        // ⚠️ 直接相减 epochDay，**不要** daysBetween（那个 +1 会让周期系统性偏大一天）
        val cycleLengths = spans.zipWithNext { a, b ->
            (epochDayOrNull(b.start)!! - epochDayOrNull(a.start)!!).toInt()
        }

        if (cycleLengths.size < MIN_INTERVALS) {
            return CycleStats(
                spans, cycleLengths, 0, avgPeriodDays, 0, 0,
                irregular = false, insufficient = true
            )
        }

        var retained = cycleLengths
        var excluded = 0

        if (cycleLengths.size >= OUTLIER_MIN_SAMPLES) {
            val med = median(cycleLengths.map { it.toDouble() })
            val mad = median(cycleLengths.map { abs(it - med) })
            // 缩放 MAD（×1.4826）是 σ 的一致估计。这里取 3× 而不是 2×：
            // 2σ 在正态下会误剔约 5% 的**正常**样本，而样本只有 6 个时，
            // 误剔一个的代价远大于多留一个温和的异常值。3σ 只剔掉约 0.3%。
            val tolerance = max(3.0 * 1.4826 * mad, 2.0)

            val filtered = cycleLengths.filter { c ->
                // 判据一：稳健离群（≈3σ）
                abs(c - med) <= tolerance &&
                    // 判据二：医学常态区间。用户的「正常」不等于医学的「正常」，
                    // 但也不能只用这一条——见下面的保底
                    c in NORMAL_CYCLE_MIN..NORMAL_CYCLE_MAX
            }

            // ⚠️ 保底：剔完不足 3 个就**一个都别剔**。
            // 没有这一行，PCOS / 围绝经期用户（周期常年 40+ 天）的样本会被剔到 0，
            // 预测直接消失——最需要这个功能的人反而拿不到。
            if (filtered.size >= MIN_INTERVALS) {
                retained = filtered
                excluded = cycleLengths.size - filtered.size
            }
        }

        return CycleStats(
            spans = spans,
            cycleLengths = cycleLengths,
            avgCycleDays = retained.average().roundToInt(),
            avgPeriodDays = avgPeriodDays,
            retainedCycles = retained.size,
            excludedCycles = excluded,
            irregular = excluded > 0,
            insufficient = false
        )
    }

    /**
     * 最近几个周期的走向：拿**最后 3 个**周期的均值跟更早的那些比。
     *
     * 阈值取 2 天：周期本身就有 ±2 天左右的正常波动，不设阈值的话
     * 每次都会报「在变长」或「在变短」，这条信息就废了。
     *
     * @param cycleLengths 按时间升序，来自 [CycleStats.cycleLengths]（**含异常值**——
     *   这里刻意用原始序列：趋势看的就是原始走向，先剔异常值反而会把信号也剔掉）
     */
    fun trendOf(cycleLengths: List<Int>): PeriodTrend {
        if (cycleLengths.size < TREND_MIN_CYCLES) return PeriodTrend.UNKNOWN
        val recent = cycleLengths.takeLast(3).average()
        val baseline = cycleLengths.dropLast(3).average()
        val diff = recent - baseline
        return when {
            diff > TREND_THRESHOLD_DAYS -> PeriodTrend.LENGTHENING
            diff < -TREND_THRESHOLD_DAYS -> PeriodTrend.SHORTENING
            else -> PeriodTrend.STABLE
        }
    }

    // ------------------------------------------------------------------
    // ③ 预测
    // ------------------------------------------------------------------

    /**
     * @param fallbackCycleDays 用户在设置页自报的周期天数（null = 没填 / 跳过了）
     * @param fallbackPeriodDays 同上，经期天数
     *
     * ## 记录不够时为什么可以用自报值
     *
     * 原始需求写的是「不足 3 个周期不给预测，免得误导」。那条针对的是
     * **我们从零散记录里硬凑出来的数字**。而这里的值有两个本质区别：
     * ① 它是用户**自己填的**，反映的是她的自我认知，不是我们的推测；
     * ② 界面会明确标注「按你设置的 28 天推算」，并说明记录满 3 个周期后自动改用实际数据。
     *
     * 反过来，如果不准用，那两个滚轮就纯属摆设——设置页也就没有存在的意义了。
     */
    fun predict(
        dates: Collection<String>,
        today: String,
        fallbackCycleDays: Int? = null,
        fallbackPeriodDays: Int? = null
    ): PeriodPrediction {
        val spans = groupIntoSpans(dates)
        val need = MIN_INTERVALS + 1   // 3 个周期长度需要 4 个起点
        if (spans.size < need) {
            val manual = manualPrediction(
                spans = spans,
                today = today,
                cycleDays = fallbackCycleDays,
                periodDays = fallbackPeriodDays
            )
            return manual ?: PeriodPrediction.InsufficientData(spans.size, need - spans.size)
        }

        val stats = cycleStats(spans)
        // 段数够了但算出来的周期是退化的（例如 4 段全挤在两周内）
        if (stats.insufficient || stats.avgCycleDays !in SANE_CYCLE_RANGE) {
            return PeriodPrediction.InsufficientData(spans.size, 1)
        }

        val todayEpoch = epochDayOrNull(today) ?: return PeriodPrediction.InsufficientData(spans.size, 1)
        val lastStart = epochDayOrNull(spans.last().start)
            ?: return PeriodPrediction.InsufficientData(spans.size, 1)

        return forward(
            lastStart = lastStart,
            todayEpoch = todayEpoch,
            cycleDays = stats.avgCycleDays,
            periodDays = stats.avgPeriodDays,
            stats = stats,
            fromManual = false
        )
    }

    /**
     * 记录不足时，用用户自报的周期/经期天数给一份**标注清楚的**预估。
     *
     * 返回 null 表示给不出：一个开始日都没有（连锚点都没有）、用户跳过了设置、
     * 或者填的值本身不合理。这些情况一律回到 [PeriodPrediction.InsufficientData]。
     */
    private fun manualPrediction(
        spans: List<PeriodSpan>,
        today: String,
        cycleDays: Int?,
        periodDays: Int?
    ): PeriodPrediction.Ready? {
        val anchor = spans.lastOrNull() ?: return null
        val cycle = cycleDays?.takeIf { it in SANE_CYCLE_RANGE } ?: return null
        val periodLen = periodDays?.takeIf { it in 1..MAX_SPAN_DAYS } ?: return null
        val todayEpoch = epochDayOrNull(today) ?: return null
        val lastStart = epochDayOrNull(anchor.start) ?: return null

        val cycleLengths = spans.zipWithNext { a, b ->
            (epochDayOrNull(b.start)!! - epochDayOrNull(a.start)!!).toInt()
        }
        val stats = CycleStats(
            spans = spans,
            cycleLengths = cycleLengths,
            avgCycleDays = cycle,
            avgPeriodDays = periodLen,
            retainedCycles = cycleLengths.size,
            excludedCycles = 0,
            irregular = false,
            // 关键标记：这些平均值**不是**从记录推出来的，界面据此换一套说法
            insufficient = true
        )
        return forward(lastStart, todayEpoch, cycle, periodLen, stats, fromManual = true)
    }

    /**
     * 从「最后一次经期开始日」往后推 [HORIZON_CYCLES] 个周期。
     *
     * 记录推导与自报值两条路共用这一段，保证「什么算过期」「往后推几个」
     * 的口径完全一致——两处各写一遍迟早会分叉。
     */
    private fun forward(
        lastStart: Long,
        todayEpoch: Long,
        cycleDays: Int,
        periodDays: Int,
        stats: CycleStats,
        fromManual: Boolean
    ): PeriodPrediction.Ready {
        if (todayEpoch - lastStart > STALE_AFTER_CYCLES.toLong() * cycleDays) {
            return PeriodPrediction.Ready(emptyList(), stats, stale = true, fromManual = fromManual)
        }
        // ⚠️ 起点必须是 `lastStart + cycleDays`（**下一次**经期），不是 `lastStart` 本身。
        //
        // 写成 `start = lastStart` 再往后推的话，当用户今天刚标记了「经期开始」时
        // `start == today`、循环条件 `start < today` 不成立，于是把**今天**当成了
        // 「下次经期」——真机实测撞到过这个（预测卡显示「预计开始 9月21日」，而今天就是 9月21日）。
        //
        // 之后的 while 只是「跳过已经过去的预测周期」：用户要的是「下次大概哪天」，
        // 不是「上个月本该哪天」。上面的 stale 判断保证这里最多推 2 次
        var start = lastStart + cycleDays
        while (start < todayEpoch) start += cycleDays

        val cycles = (0 until HORIZON_CYCLES).map { i ->
            cycleAt(start + i.toLong() * cycleDays, periodDays)
        }
        return PeriodPrediction.Ready(cycles, stats, stale = false, fromManual = fromManual)
    }

    private fun cycleAt(startEpoch: Long, avgPeriodDays: Int): PredictedCycle {
        val safePeriodDays = avgPeriodDays.coerceAtLeast(1)
        val endEpoch = startEpoch + safePeriodDays - 1
        // 排卵 = 下次经期开始 − 14 天。黄体期个体差异小、卵泡期差异大，
        // 所以从下次经期**倒推**比从上次经期正推稳
        val ovulationEpoch = startEpoch - LUTEAL_DAYS
        return PredictedCycle(
            periodStart = dateOf(startEpoch),
            periodEnd = dateOf(endEpoch),
            periodDays = (startEpoch..endEpoch).map { dateOf(it) },
            ovulation = dateOf(ovulationEpoch),
            fertileFrom = dateOf(ovulationEpoch - FERTILE_BEFORE),
            fertileTo = dateOf(ovulationEpoch + FERTILE_AFTER)
        )
    }

    // ------------------------------------------------------------------
    // ④ 铺平成日历查询用的日期集合
    // ------------------------------------------------------------------

    /**
     * 把预测结果展开成三类日期集合。
     *
     * **易孕期会减掉预测经期那几天**：短周期（如 21 天）下两者数学上会重叠，
     * 而日历上一个格子只能显示一种主色，重叠时让「预测经期」的虚线框胜出
     * （那才是用户真正关心的信息），比让紫色盖住它更有用。
     */
    fun daySets(prediction: PeriodPrediction): PeriodDaySets {
        if (prediction !is PeriodPrediction.Ready) return PeriodDaySets()

        val period = mutableSetOf<String>()
        val fertile = mutableSetOf<String>()
        val ovulation = mutableSetOf<String>()

        prediction.cycles.forEach { cycle ->
            period += cycle.periodDays
            ovulation += cycle.ovulation
            val from = epochDayOrNull(cycle.fertileFrom) ?: return@forEach
            val to = epochDayOrNull(cycle.fertileTo) ?: return@forEach
            for (d in from..to) fertile += dateOf(d)
        }

        return PeriodDaySets(
            predictedPeriodDays = period,
            fertileDays = fertile - period,
            ovulationDays = ovulation - period
        )
    }
}
