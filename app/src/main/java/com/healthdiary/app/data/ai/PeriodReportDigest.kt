package com.healthdiary.app.data.ai

import com.healthdiary.app.data.nutrition.ReportFoodNames

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.energy.EnergyService
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.Format
import com.healthdiary.app.util.MealType
import com.healthdiary.app.util.isDailyActivity
import com.healthdiary.app.util.isWorkout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * 解析用户在小易对话中询问的「某时间段报告 / 复盘 / 阶段分析」，
 * 并在本地算好该区间的完整聚合统计（过去走势 + 当前状态 + 距离目标），供小易生成深度报告。
 */
internal object PeriodReportDigest {

    data class RequestedWindow(
        val from: LocalDate,
        val to: LocalDate,
        val label: String
    )

    private val reportIntentRegex = Regex(
        "报告|周报|月报|复盘|阶段总结|汇总|总结一下|分析一下|深度分析|全面分析|评估一下|这段时间|最近怎么样|接下来怎么|未来怎么|之后怎么|过去.{0,4}现在"
    )

    private val isoRangeRegex = Regex("(20\\d{2}-\\d{1,2}-\\d{1,2})\\s*(?:到|至|~|～|—|-)\\s*(20\\d{2}-\\d{1,2}-\\d{1,2})")
    private val mdRangeRegex = Regex("(\\d{1,2})\\s*[月./-]\\s*(\\d{1,2})\\s*[日号]?\\s*(?:到|至|~|～|—|-)\\s*(?:(\\d{1,2})\\s*[月./-]\\s*)?(\\d{1,2})\\s*[日号]?")
    private val recentDaysRegex = Regex("(?:最近|近|过去)\\s*(\\d{1,2})\\s*天")
    private val recentWeeksRegex = Regex("(?:最近|近|过去)\\s*([一二两三四1-4])\\s*(?:周|星期|礼拜)")
    private val monthOnlyRegex = Regex("(?:去年)?(\\d{1,2})\\s*月份?")

    fun isReportQuery(question: String): Boolean = reportIntentRegex.containsMatchIn(question)

    fun parseWindow(question: String, today: LocalDate): RequestedWindow? {
        val q = question.trim()
        if (q.isEmpty()) return null

        // 1. 明确 yyyy-MM-dd ~ yyyy-MM-dd
        isoRangeRegex.find(q)?.let { m ->
            val a = parseIso(m.groupValues[1])
            val b = parseIso(m.groupValues[2])
            if (a != null && b != null) {
                val (s, e) = clampWindow(minOf(a, b), minOf(maxOf(a, b), today))
                return RequestedWindow(s, e, "$s ~ $e")
            }
        }

        // 2. 明确 M月D日到M月D日 / M.D-M.D
        mdRangeRegex.find(q)?.let { m ->
            val m1 = m.groupValues[1].toIntOrNull()
            val d1 = m.groupValues[2].toIntOrNull()
            val m2 = m.groupValues[3].toIntOrNull() ?: m1
            val d2 = m.groupValues[4].toIntOrNull()
            if (m1 != null && d1 != null && m2 != null && d2 != null) {
                val a = resolveMonthDay(m1, d1, today)
                val b = resolveMonthDay(m2, d2, today)
                if (a != null && b != null) {
                    val (s, e) = clampWindow(minOf(a, b), minOf(maxOf(a, b), today))
                    return RequestedWindow(s, e, "${s.monthValue}月${s.dayOfMonth}日~${e.monthValue}月${e.dayOfMonth}日")
                }
            }
        }

        // 3. 近 N 天
        recentDaysRegex.find(q)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: 7).coerceIn(2, 90)
            val from = today.minusDays((n - 1).toLong())
            return RequestedWindow(from, today, "近 $n 天")
        }

        // 4. 半个月 / 最近两周 / 近 N 周
        if (q.contains("半个月") || q.contains("半月")) {
            return RequestedWindow(today.minusDays(14), today, "近 15 天")
        }
        recentWeeksRegex.find(q)?.let { m ->
            val w = when (m.groupValues[1]) {
                "一", "1" -> 1
                "二", "两", "2" -> 2
                "三", "3" -> 3
                "四", "4" -> 4
                else -> 1
            }
            val days = (w * 7).coerceAtMost(90)
            return RequestedWindow(today.minusDays((days - 1).toLong()), today, "近 $days 天")
        }

        // 5. 最近一个月 / 近一月
        if (Regex("(?:最近|近|过去)\\s*(?:一个|一|1个?)\\s*月").containsMatchIn(q)) {
            return RequestedWindow(today.minusDays(29), today, "近 30 天")
        }

        // 6. 上个月 / 上月
        if (q.contains("上个月") || q.contains("上月")) {
            val ym = YearMonth.from(today).minusMonths(1)
            return RequestedWindow(ym.atDay(1), ym.atEndOfMonth(), "上个月（${ym.monthValue}月）")
        }

        // 7. 本月 / 这个月 / 月报
        if (q.contains("本月") || q.contains("这个月") || q.contains("月报")) {
            val ym = YearMonth.from(today)
            return RequestedWindow(ym.atDay(1), today, "本月（${ym.monthValue}月）")
        }

        // 8. 上周 / 上星期
        if (q.contains("上周") || q.contains("上星期") || q.contains("上礼拜")) {
            val thisMon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val lastMon = thisMon.minusWeeks(1)
            return RequestedWindow(lastMon, lastMon.plusDays(6), "上周")
        }

        // 9. 本周 / 这周 / 周报
        if (q.contains("本周") || q.contains("这周") || q.contains("这星期") || q.contains("周报")) {
            val thisMon = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return RequestedWindow(thisMon, today, "本周")
        }

        // 10. 指定 X 月（如「10月报告」「10月份怎么样」）
        if (isReportQuery(q)) {
            monthOnlyRegex.find(q)?.let { m ->
                val month = m.groupValues[1].toIntOrNull()
                if (month != null && month in 1..12) {
                    val year = if (m.value.startsWith("去年") || month > today.monthValue) today.year - 1 else today.year
                    val ym = YearMonth.of(year, month)
                    val end = minOf(ym.atEndOfMonth(), today)
                    if (!end.isBefore(ym.atDay(1))) {
                        return RequestedWindow(ym.atDay(1), end, "${year}年${month}月")
                    }
                }
            }
            // 用户要报告但没点名时间范围：默认按近 7 天提供完整时段汇总
            return RequestedWindow(today.minusDays(6), today, "近 7 天")
        }

        return null
    }

    private fun parseIso(raw: String): LocalDate? {
        val parts = raw.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(y, m, d) }.getOrNull()
    }

    private fun resolveMonthDay(month: Int, day: Int, today: LocalDate): LocalDate? {
        if (month !in 1..12 || day !in 1..31) return null
        val candidate = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
        return if (candidate.isAfter(today.plusDays(3))) {
            runCatching { LocalDate.of(today.year - 1, month, day) }.getOrNull()
        } else candidate
    }

    private fun clampWindow(start: LocalDate, end: LocalDate): Pair<LocalDate, LocalDate> {
        val span = ChronoUnit.DAYS.between(start, end)
        return if (span > 89) end.minusDays(89) to end else start to end
    }

    suspend fun buildIfRequested(
        repo: HealthRepository,
        energy: EnergyService,
        question: String,
        referenceDate: LocalDate
    ): String {
        val window = parseWindow(question, referenceDate) ?: return ""
        val from = window.from.toString()
        val to = window.to.toString()
        val days = DateUtils.daysBetween(from, to).coerceAtLeast(1)
        val dayList = (0 until days).map { DateUtils.addDays(from, it) }

        val foods = repo.foodRecordDao.byRange(from, to)
        val allEx = repo.exerciseDao.byRange(from, to)
        val workouts = allEx.filter { it.isWorkout }
        val dailyActivities = allEx.filter { it.isDailyActivity }
        val bodies = repo.bodyDao.getAllAsc().filter { it.date in from..to }
        val waters = runCatching { repo.waterDao.getAll().filter { it.date in from..to } }.getOrDefault(emptyList())
        val sleeps = runCatching { repo.sleepDao.byRange(from, to) }.getOrDefault(emptyList())
        val manualExpenses = runCatching { repo.expenseDao.byRange(from, to, 0) }.getOrDefault(emptyList())
        val incomeEntries = runCatching { repo.expenseDao.byRange(from, to, 1) }.getOrDefault(emptyList())

        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        val energyByDate = if (profile != null && metrics.isComplete) {
            runCatching { energy.byDate(from, to) }.getOrDefault(emptyMap())
        } else emptyMap()

        val intakeByDate = foods.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() }.toFloat() }
        val foodDays = intakeByDate.size
        val totalIntake = foods.sumOf { it.kcal.toDouble() }.toFloat()
        val calAvgIntake = totalIntake / days
        val recordedAvgIntake = if (foodDays > 0) totalIntake / foodDays else 0f
        val avgTarget = energyByDate.values.map { it.targetIntake }.takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 0f
        val overDays = dayList.count { d ->
            val target = energyByDate[d]?.targetIntake ?: avgTarget
            target > 0f && (intakeByDate[d] ?: 0f) > target
        }
        val gapAvg = if (energyByDate.isNotEmpty()) {
            dayList.map { d -> Calculations.dailyGap(energyByDate[d]?.expenditure ?: 0f, intakeByDate[d] ?: 0f) }
                .average().toFloat()
        } else 0f

        val totalProtein = foods.sumOf { it.protein.toDouble() }.toFloat()
        val totalCarb = foods.sumOf { it.carb.toDouble() }.toFloat()
        val totalFat = foods.sumOf { it.fat.toDouble() }.toFloat()
        val macroDiv = foodDays.coerceAtLeast(1)
        val pDay = totalProtein / macroDiv
        val cDay = totalCarb / macroDiv
        val fDay = totalFat / macroDiv
        val macroKcal = (pDay * 4f + cDay * 4f + fDay * 9f).coerceAtLeast(1f)
        val pPct = (pDay * 4f / macroKcal * 100f).roundToInt()
        val cPct = (cDay * 4f / macroKcal * 100f).roundToInt()
        val fPct = (fDay * 4f / macroKcal * 100f).roundToInt()

        val workoutDays = workouts.map { it.date }.distinct().size
        val workoutKcal = workouts.sumOf { it.kcal.toDouble() }.toFloat()
        val workoutMin = workouts.sumOf { it.minutes.toDouble() }.toFloat()
        val stepsByDate = dailyActivities.filter { it.steps > 0 }.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.steps } }
        val avgSteps = if (stepsByDate.isNotEmpty()) stepsByDate.values.average().roundToInt() else 0

        val waterByDate = waters.groupBy { it.date }.mapValues { (_, l) -> l.sumOf { it.amountMl } }
        val waterDays = waterByDate.count { it.value > 0 }
        val waterAvgL = if (waterDays > 0) waterByDate.values.sum() / 1000f / waterDays else 0f

        val sleepAvgMin = if (sleeps.isNotEmpty()) sleeps.map { it.durationMinutes }.average().roundToInt() else 0
        val sleepQualityAvg = if (sleeps.isNotEmpty()) sleeps.map { it.quality }.average().toFloat() else 0f

        val foodExpense = foods.mapNotNull { it.price }.sum()
        val manualExpense = manualExpenses.sumOf { it.amount }
        val totalExpense = foodExpense + manualExpense
        val totalIncome = incomeEntries.sumOf { it.amount }

        val sb = StringBuilder()
        sb.appendLine("【用户询问的时段报告数据（${window.label}：$from ~ $to，共 $days 天）】")
        sb.appendLine("记录覆盖：饮食 $foodDays/$days 天、专项运动 $workoutDays 天（共 ${workouts.size} 次）、体重 ${bodies.map { it.date }.distinct().size} 天、饮水 $waterDays 天、睡眠 ${sleeps.map { it.date }.distinct().size} 天")
        if (foodDays > 0) {
            sb.appendLine(
                "饮食热量：有记录日均摄入 ${Format.kcal(recordedAvgIntake)} kcal（按全时段日历折算 ${Format.kcal(calAvgIntake)} kcal），" +
                    "建议目标约 ${if (avgTarget > 0f) Format.kcal(avgTarget) + " kcal" else "未设置"}，超出目标 $overDays 天，" +
                    "日均预计缺口 ${Format.kcal(gapAvg)} kcal"
            )
            sb.appendLine(
                "营养结构（有记录日均）：蛋白质 ${Format.grams(pDay)}g（$pPct%）、碳水 ${Format.grams(cDay)}g（$cPct%）、脂肪 ${Format.grams(fDay)}g（$fPct%）"
            )
            val meals = foods.groupingBy { it.mealType }.eachCount()
                .entries.sortedByDescending { it.value }
                .joinToString("、") { "${MealType.label(it.key)}${it.value}条" }
            val topFoods = ReportFoodNames.counts(foods.map { it.foodName })
                .entries.sortedByDescending { it.value }.take(6)
                .joinToString("、") { "${it.key}(${it.value}次)" }
            sb.appendLine("餐次分布：$meals；高频食物：$topFoods")
        } else {
            sb.appendLine("饮食热量：本时段没有饮食记录")
        }

        // 前半段 vs 后半段走势对比（帮助小易区分「过去」到「现在」的变化）
        if (days >= 4) {
            val mid = days / 2
            val firstDates = dayList.take(mid).toSet()
            val secondDates = dayList.drop(mid).toSet()
            val firstIn = firstDates.mapNotNull { intakeByDate[it] }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
            val secondIn = secondDates.mapNotNull { intakeByDate[it] }.takeIf { it.isNotEmpty() }?.average()?.toFloat()
            val firstEx = workouts.count { it.date in firstDates }
            val secondEx = workouts.count { it.date in secondDates }
            val intakeTrend = if (firstIn != null && secondIn != null) {
                "有记录日均摄入 ${Format.kcal(firstIn)} → ${Format.kcal(secondIn)} kcal"
            } else "饮食对比样本不足"
            sb.appendLine("前后半段对比（过去→现在）：$intakeTrend；专项运动次数 $firstEx 次 → $secondEx 次")
        }

        // 体重与目标差距
        if (bodies.size >= 2) {
            val w0 = bodies.first().weightKg
            val w1 = bodies.last().weightKg
            val targetText = profile?.targetWeightKg?.takeIf { it > 0f }?.let { t ->
                "，距目标 ${Format.weight(t)}kg 还差 %+.1f kg".format(w1 - t)
            }.orEmpty()
            sb.appendLine("体重趋势：${Format.weight(w0)}kg → ${Format.weight(w1)}kg（变化 %+.1f kg，共 ${bodies.size} 次记录$targetText）".format(w1 - w0))
        } else if (bodies.size == 1) {
            sb.appendLine("体重趋势：本时段仅 1 次记录（${Format.weight(bodies.first().weightKg)}kg），不足以判断趋势")
        } else {
            sb.appendLine("体重趋势：本时段无体重记录")
        }

        // 运动与步数
        if (workouts.isNotEmpty()) {
            val topSports = workouts.groupingBy { it.exerciseName }.eachCount()
                .entries.sortedByDescending { it.value }.take(5)
                .joinToString("、") { "${it.key}(${it.value}次)" }
            sb.appendLine("专项运动：共 ${workouts.size} 次、合计 ${Format.kcal(workoutKcal)} kcal、总时长 ${workoutMin.roundToInt()} 分钟（主要项目：$topSports）")
        } else {
            sb.appendLine("专项运动：本时段无专项运动记录")
        }
        if (avgSteps > 0) sb.appendLine("日常步数：有记录 ${stepsByDate.size} 天，日均 $avgSteps 步")

        // 饮水、睡眠、开销
        sb.appendLine(
            "恢复与开销：" +
                (if (waterDays > 0) "喝水有记录日均 ${Format.num(waterAvgL, 2)} L；" else "无喝水记录；") +
                (if (sleeps.isNotEmpty()) "夜间睡眠日均 ${Format.hm(sleepAvgMin)}（质量 ${Format.num(sleepQualityAvg, 1)}/5）；" else "无睡眠记录；") +
                "总支出 ¥${Format.money(totalExpense)}（其中饮食 ¥${Format.money(foodExpense)}），收入 ¥${Format.money(totalIncome)}"
        )
        return sb.toString().trimEnd()
    }
}
