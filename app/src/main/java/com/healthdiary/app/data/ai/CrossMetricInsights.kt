package com.healthdiary.app.data.ai

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.BloodPressureLevel
import com.healthdiary.app.data.entity.BloodPressureRecordEntity
import com.healthdiary.app.data.entity.BloodSugarRecordEntity
import com.healthdiary.app.data.entity.BloodSugarSlot
import com.healthdiary.app.data.entity.BloodSugarStatus
import com.healthdiary.app.data.entity.BloodSugarTargets
import com.healthdiary.app.data.entity.BodyRecordEntity
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.PeriodRecordEntity
import com.healthdiary.app.data.entity.SleepRecordEntity
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.isWorkout
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 一条纯本地算出的跨维度关联发现。
 * 所有统计与比较都在本机完成，绝不让大模型口算或脑补因果。
 */
data class CrossMetricInsight(
    val id: String,
    val badge: String,
    val title: String,
    val detail: String,
    val severity: Severity = Severity.INFO
) {
    enum class Severity { POSITIVE, INFO, NOTICE }
}

object CrossMetricInsights {

    /** 从仓库拉取近 [lookbackDays] 天的数据并生成最多 4 条最显著的跨维度洞察。 */
    suspend fun computeFromRepo(
        repo: HealthRepository,
        targets: BloodSugarTargets = BloodSugarTargets(),
        includePeriod: Boolean = true,
        referenceDate: String = DateUtils.today(),
        lookbackDays: Int = 30
    ): List<CrossMetricInsight> = coroutineScope {
        val from = DateUtils.addDays(referenceDate, -(lookbackDays - 1).coerceAtLeast(6))
        val foodsDeferred = async { repo.foodRecordDao.byRange(from, referenceDate) }
        val sugarsDeferred = async { repo.bloodSugarDao.getAll().filter { it.date in from..referenceDate } }
        val sleepsDeferred = async { repo.sleepDao.byRange(from, referenceDate) }
        val bodiesDeferred = async { repo.bodyDao.getAllAsc().filter { it.date in from..referenceDate } }
        val exercisesDeferred = async { repo.exerciseDao.byRange(from, referenceDate) }
        val bpsDeferred = async { repo.bloodPressureDao.byRange(from, referenceDate) }
        val periodsDeferred = async {
            if (includePeriod) {
                repo.periodRecordDao.getAll().filter { it.date in DateUtils.addDays(from, -7)..referenceDate }
            } else emptyList()
        }

        compute(
            foods = foodsDeferred.await(),
            sugars = sugarsDeferred.await(),
            sleeps = sleepsDeferred.await(),
            bodies = bodiesDeferred.await(),
            exercises = exercisesDeferred.await(),
            bps = bpsDeferred.await(),
            periods = periodsDeferred.await(),
            targets = targets
        )
    }

    /** 纯函数版本，便于 JVM 单测直接覆盖各种组合边界。 */
    fun compute(
        foods: List<FoodRecordEntity>,
        sugars: List<BloodSugarRecordEntity>,
        sleeps: List<SleepRecordEntity>,
        bodies: List<BodyRecordEntity>,
        exercises: List<ExerciseRecordEntity>,
        bps: List<BloodPressureRecordEntity>,
        periods: List<PeriodRecordEntity>,
        targets: BloodSugarTargets = BloodSugarTargets()
    ): List<CrossMetricInsight> = buildList {
        analyzeDietVsGlucose(foods, sugars, targets)?.let(::add)
        analyzePeriodVsWeight(periods, bodies)?.let(::add)
        analyzeSleepVsDietAndExercise(sleeps, foods, exercises)?.let(::add)
        analyzeFoodSpendVsCalories(foods)?.let(::add)
        analyzeBloodPressureVsActivity(bps, exercises, sleeps)?.let(::add)
    }.take(4)

    /** 1. 饮食 ↔ 餐后血糖 */
    private fun analyzeDietVsGlucose(
        foods: List<FoodRecordEntity>,
        sugars: List<BloodSugarRecordEntity>,
        targets: BloodSugarTargets
    ): CrossMetricInsight? {
        if (sugars.size < 2 || foods.isEmpty()) return null
        val foodsByDateMeal = foods.groupBy { it.date to it.mealType }
        val postMealSlots = mapOf(
            BloodSugarSlot.BREAKFAST_AFTER.code to "breakfast",
            BloodSugarSlot.LUNCH_AFTER.code to "lunch",
            BloodSugarSlot.DINNER_AFTER.code to "dinner"
        )

        val highFoodCounts = linkedMapOf<String, Int>()
        val highCarbPostValues = mutableListOf<Float>()
        val normalCarbPostValues = mutableListOf<Float>()
        var highCount = 0
        var totalPaired = 0

        sugars.forEach { s ->
            val meal = postMealSlots[s.slotCode] ?: return@forEach
            val mealFoods = foodsByDateMeal[s.date to meal].orEmpty()
            if (mealFoods.isEmpty()) return@forEach
            totalPaired++
            val totalCarb = mealFoods.sumOf { it.carb.toDouble() }.toFloat()
            if (totalCarb >= 60f) highCarbPostValues.add(s.valueMmol) else normalCarbPostValues.add(s.valueMmol)
            if (targets.evaluate(s.valueMmol, BloodSugarSlot.of(s.slotCode)) == BloodSugarStatus.HIGH) {
                highCount++
                mealFoods.forEach { f ->
                    val name = f.foodName.trim()
                    if (name.isNotEmpty()) highFoodCounts[name] = (highFoodCounts[name] ?: 0) + 1
                }
            }
        }
        if (totalPaired < 2) return null

        if (highCount > 0 && highFoodCounts.isNotEmpty()) {
            val topFoods = highFoodCounts.entries
                .sortedByDescending { it.value }
                .take(3)
                .joinToString("、") { it.key }
            val carbHint = if (highCarbPostValues.isNotEmpty() && normalCarbPostValues.isNotEmpty()) {
                val hiAvg = highCarbPostValues.average()
                val loAvg = normalCarbPostValues.average()
                if (hiAvg - loAvg >= 0.6) {
                    String.format(Locale.CHINA, "；高碳水餐（≥60g）后均值 %.1f vs 普通餐 %.1f mmol/L", hiAvg, loAvg)
                } else ""
            } else ""
            return CrossMetricInsight(
                id = "diet_glucose_high",
                badge = "饮食 × 血糖",
                title = "餐后血糖偏高常出现在「$topFoods」后",
                detail = "近期待配对的 $totalPaired 次餐后测糖中有 $highCount 次超出目标$carbHint，下次可尝试先吃蔬菜蛋白、主食减量 1/4。",
                severity = CrossMetricInsight.Severity.NOTICE
            )
        }

        val avgPost = sugars.filter { it.slotCode in postMealSlots }.map { it.valueMmol }.average()
        return CrossMetricInsight(
            id = "diet_glucose_good",
            badge = "饮食 × 血糖",
            title = "餐后血糖控制平稳（均值 ${String.format(Locale.CHINA, "%.1f", avgPost)} mmol/L）",
            detail = "已与 $totalPaired 顿餐食配对，全部落在目标区间内，当前主食与蛋白搭配节奏适合你。",
            severity = CrossMetricInsight.Severity.POSITIVE
        )
    }

    /** 2. 生理期 ↔ 体重波动 */
    private fun analyzePeriodVsWeight(
        periods: List<PeriodRecordEntity>,
        bodies: List<BodyRecordEntity>
    ): CrossMetricInsight? {
        if (periods.isEmpty() || bodies.size < 4) return null
        val periodDates = periods.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()
        if (periodDates.isEmpty()) return null
        // 含经期前 3 天（黄体晚期常见水钠潴留期）
        val lutealOrPeriod = buildSet {
            periodDates.forEach { d ->
                add(d)
                add(d.minusDays(1))
                add(d.minusDays(2))
                add(d.minusDays(3))
            }
        }
        val inWindow = mutableListOf<Float>()
        val outside = mutableListOf<Float>()
        bodies.forEach { b ->
            val d = runCatching { LocalDate.parse(b.date) }.getOrNull() ?: return@forEach
            if (d in lutealOrPeriod) inWindow.add(b.weightKg) else outside.add(b.weightKg)
        }
        if (inWindow.size < 2 || outside.size < 2) return null
        val diff = inWindow.average() - outside.average()
        if (diff >= 0.35) {
            return CrossMetricInsight(
                id = "period_weight",
                badge = "生理期 × 体重",
                title = String.format(Locale.CHINA, "经期及前 3 天体重平均偏高 %.1f kg", diff),
                detail = "这属于激素变化引起的正常水分滞留，并非真胖；经期结束后通常会自然回落，不必因此过度节食。",
                severity = CrossMetricInsight.Severity.INFO
            )
        }
        return null
    }

    /** 3. 睡眠 ↔ 热量摄入与运动 */
    private fun analyzeSleepVsDietAndExercise(
        sleeps: List<SleepRecordEntity>,
        foods: List<FoodRecordEntity>,
        exercises: List<ExerciseRecordEntity>
    ): CrossMetricInsight? {
        if (sleeps.size < 4 || foods.isEmpty()) return null
        val kcalByDate = foods.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.kcal.toDouble() } }
        val workoutDates = exercises.filter { it.isWorkout }.map { it.date }.toSet()

        val shortSleepKcal = mutableListOf<Double>()
        val goodSleepKcal = mutableListOf<Double>()
        var shortDays = 0
        var shortWorkoutDays = 0
        var goodDays = 0
        var goodWorkoutDays = 0

        sleeps.forEach { s ->
            val mins = s.durationMinutes
            if (mins <= 0) return@forEach
            val kcal = kcalByDate[s.date]
            if (mins < 390) { // < 6.5h
                shortDays++
                if (s.date in workoutDates) shortWorkoutDays++
                if (kcal != null && kcal > 300.0) shortSleepKcal.add(kcal)
            } else if (mins >= 420) { // >= 7h
                goodDays++
                if (s.date in workoutDates) goodWorkoutDays++
                if (kcal != null && kcal > 300.0) goodSleepKcal.add(kcal)
            }
        }
        if (shortSleepKcal.size >= 2 && goodSleepKcal.size >= 2) {
            val delta = (shortSleepKcal.average() - goodSleepKcal.average()).roundToInt()
            if (delta >= 150) {
                return CrossMetricInsight(
                    id = "sleep_diet",
                    badge = "睡眠 × 饮食",
                    title = "睡不够 6.5 小时时，当天平均多吃约 $delta kcal",
                    detail = "熬夜会抬升食欲素，优先稳住睡眠往往比硬扛饥饿更容易守住热量目标。",
                    severity = CrossMetricInsight.Severity.NOTICE
                )
            }
        }
        if (shortDays >= 2 && goodDays >= 2) {
            val goodRate = (goodWorkoutDays * 100 / goodDays)
            val shortRate = (shortWorkoutDays * 100 / shortDays)
            if (goodRate - shortRate >= 25) {
                return CrossMetricInsight(
                    id = "sleep_exercise",
                    badge = "睡眠 × 运动",
                    title = "睡满 7 小时后，运动打卡率高出 ${goodRate - shortRate}%",
                    detail = "睡眠充足日运动执行率 $goodRate%，短睡日仅 $shortRate%，精力恢复直接带动了训练完成度。",
                    severity = CrossMetricInsight.Severity.POSITIVE
                )
            }
        }
        return null
    }

    /** 4. 饮食花费 ↔ 热量摄入 */
    private fun analyzeFoodSpendVsCalories(foods: List<FoodRecordEntity>): CrossMetricInsight? {
        val pricedByDate = foods.groupBy { it.date }
            .mapValues { (_, list) ->
                val spend = list.sumOf { it.price ?: 0.0 }
                val kcal = list.sumOf { it.kcal.toDouble() }
                spend to kcal
            }
            .values
            .filter { it.first > 0.0 && it.second > 300.0 }
        if (pricedByDate.size < 6) return null
        val sortedBySpend = pricedByDate.sortedBy { it.first }
        val mid = sortedBySpend.size / 2
        val lowSpend = sortedBySpend.take(mid)
        val highSpend = sortedBySpend.drop(mid)
        val diff = (highSpend.map { it.second }.average() - lowSpend.map { it.second }.average()).roundToInt()
        if (abs(diff) >= 180) {
            val higher = diff > 0
            val avgHighSpend = highSpend.map { it.first }.average().roundToInt()
            return CrossMetricInsight(
                id = "spend_diet",
                badge = "开销 × 饮食",
                title = if (higher) "餐费偏高日（均值 ¥$avgHighSpend）平均多摄入约 $diff kcal"
                else "餐费偏高日热量反而更轻（少约 ${abs(diff)} kcal）",
                detail = if (higher) "高单价外卖或聚餐往往伴随隐形油脂与饮品热量，提前选好清淡主菜能同时省钱又控卡。"
                else "多花一点预算挑高蛋白/轻食反而帮你更好控制了总热量。",
                severity = if (higher) CrossMetricInsight.Severity.INFO else CrossMetricInsight.Severity.POSITIVE
            )
        }
        return null
    }

    /** 5. 血压 ↔ 运动/状态 */
    private fun analyzeBloodPressureVsActivity(
        bps: List<BloodPressureRecordEntity>,
        exercises: List<ExerciseRecordEntity>,
        sleeps: List<SleepRecordEntity>
    ): CrossMetricInsight? {
        if (bps.size < 3) return null
        val avgSys = bps.map { it.systolic }.average().roundToInt()
        val avgDia = bps.map { it.diastolic }.average().roundToInt()
        val level = BloodPressureLevel.classify(avgSys, avgDia)
        val workoutDates = exercises.filter { it.isWorkout }.map { it.date }.toSet()
        val activeBps = bps.filter { it.date in workoutDates }
        val restBps = bps.filter { it.date !in workoutDates }
        if (activeBps.size >= 2 && restBps.size >= 2) {
            val sysDiff = (restBps.map { it.systolic }.average() - activeBps.map { it.systolic }.average()).roundToInt()
            if (sysDiff >= 5) {
                return CrossMetricInsight(
                    id = "bp_exercise",
                    badge = "运动 × 血压",
                    title = "有运动的日子，收缩压平均低约 $sysDiff mmHg",
                    detail = "近期血压均值 $avgSys/$avgDia mmHg（${level.label}），规律有氧对血压平稳有正向帮助。",
                    severity = CrossMetricInsight.Severity.POSITIVE
                )
            }
        }
        val shortSleepDates = sleeps.filter { it.durationMinutes in 1..389 }.map { it.date }.toSet()
        val shortBps = bps.filter { it.date in shortSleepDates }
        if (shortBps.size >= 2 && bps.size - shortBps.size >= 2) {
            val normalBps = bps.filter { it.date !in shortSleepDates }
            val sysJump = (shortBps.map { it.systolic }.average() - normalBps.map { it.systolic }.average()).roundToInt()
            if (sysJump >= 5) {
                return CrossMetricInsight(
                    id = "bp_sleep",
                    badge = "睡眠 × 血压",
                    title = "短睡日收缩压平均偏高约 $sysJump mmHg",
                    detail = "睡眠不足容易引起交感神经兴奋导致晨压抬高，尽量保证 7 小时左右连续睡眠。",
                    severity = CrossMetricInsight.Severity.NOTICE
                )
            }
        }
        return null
    }
}
