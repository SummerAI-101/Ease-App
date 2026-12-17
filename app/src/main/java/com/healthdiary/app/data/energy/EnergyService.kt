package com.healthdiary.app.data.energy

import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.BodyMetrics
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.data.entity.ProfileEntity
import com.healthdiary.app.util.Calculations
import com.healthdiary.app.util.DailyEnergy
import com.healthdiary.app.util.DateUtils
import com.healthdiary.app.util.DayEnergy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * 热量账的唯一入口。**全天总消耗、摄入、缺口、目标摄入、还可吃、日常活动、专项运动、步数**
 * 这八个数都只从这里出，首页 / 运动页 / 热量详情页 / 报告不再各算各的。
 *
 * 口径本体在 [DailyEnergy]（纯计算，无 Android 依赖）；这一层只负责**读写数据**：
 * 档案、身高体重、当天的饮食记录、当天的运动记录、以及生效的每日目标缺口。
 *
 * **全天总消耗 = 基础代谢 + 全天活动消耗**。其中「全天活动消耗」有「日常」记录时
 * 就是记录里的那个数（已含专项运动，**不再叠加**），没有记录时才用活动水平估算
 * 并加上当天的专项运动。所以 `observe(date)` 必须**把当天的全部运动记录原样交给
 * [DailyEnergy.fromRecords]**，不要在这里预先 filter 成只有锻炼——
 * 「日常」那条实测值正是靠它才没被丢掉。
 *
 * ## 响应式
 *
 * [observe] 直接拼 Room 的 `Flow`，所以新增 / 修改 / 删除饮食或运动记录、改身高体重、
 * 改活动水平、改计划缺口，都会自动重发一帧——**不需要谁去手动触发「重新计算」**。
 * 日期也是参数而不是内部状态，切日期就是换一个 `Flow`，不会串味。
 *
 * ## 每日目标缺口只有一个来源
 *
 * 「专属减肥计划 → 调整计划」里设过的 `planDeficitKcal` 优先，没设过才回落档案的
 * `dailyDeficit`。以前首页只读档案、计划页/详情页读 plan 优先，同一个 TDEE 下两个页面
 * 能差出 200 kcal；现在统一到这一处。**缺口目标本身没有被改动**，只是不再有两个来源。
 */
class EnergyService(
    private val repo: HealthRepository,
    private val store: SettingsStore
) {

    /** 生效的每日目标缺口（kcal）。0 表示用户没设过，调用方按 0 处理即可 */
    suspend fun deficitTargetOnce(): Int =
        store.planDeficitKcal.first().takeIf { it > 0 } ?: (repo.profileDao.get()?.dailyDeficit ?: 0)

    /**
     * 生效的每日目标缺口（跟着设置变）。**全 App 只有这一处解析这个优先级**——
     * 「专属减肥计划 → 调整计划」设过就用设的，没设过才回落档案。
     * 以前首页读档案、计划页读 plan，同一个 TDEE 下两个页面能差 200 kcal。
     */
    val deficitTarget: Flow<Int> =
        combine(store.planDeficitKcal, repo.profileDao.observe()) { plan, profile ->
            if (plan > 0) plan else (profile?.dailyDeficit ?: 0)
        }

    /** 指定日期的完整热量账（读一次）。日期没数据时各项为 0，但 `ready` 只看档案是否齐全 */
    suspend fun once(date: String): DayEnergy {
        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        if (profile == null || !metrics.isComplete) return DayEnergy(date = date)
        val bmr = Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender)
        val foodKcal = repo.foodRecordDao.byRange(date, date).sumOf { it.kcal.toDouble() }.toFloat()
        val records = repo.exerciseDao.byRange(date, date)
        return DailyEnergy.fromRecords(
            date = date,
            bmr = bmr,
            activityLevel = profile.activityLevel,
            deficitTarget = deficitTargetOnce(),
            intakeKcal = foodKcal,
            records = records
        )
    }

    /**
     * 指定日期的完整热量账（跟着数据变）。界面用它，不要用 [once] 再自己拉一堆流去拼。
     */
    fun observe(date: String): Flow<DayEnergy> = combine(
        repo.profileDao.observe(),
        repo.currentMetrics,
        repo.foodRecordDao.observeByDate(date),
        repo.exerciseDao.observeByDate(date),
        deficitTarget
    ) { profile, metrics, foods, exercises, deficit ->
        if (profile == null || !metrics.isComplete) {
            DayEnergy(date = date, deficitTarget = deficit)
        } else {
            val bmr = Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender)
            DailyEnergy.fromRecords(
                date = date,
                bmr = bmr,
                activityLevel = profile.activityLevel,
                deficitTarget = deficit,
                intakeKcal = foods.sumOf { it.kcal.toDouble() }.toFloat(),
                records = exercises
            )
        }
    }

    /** Observe daily intake and targets for a date strip with two bounded record queries. */
    fun observeRange(from: String, to: String): Flow<Map<String, DayEnergy>> = combine(
        repo.profileDao.observe(),
        repo.currentMetrics,
        repo.foodRecordDao.observeByRange(from, to),
        repo.exerciseDao.observeByRange(from, to),
        deficitTarget
    ) { profile, metrics, foods, exercises, deficit ->
        summarizeDays(from, to, profile, metrics, deficit, foods, exercises, includeIncomplete = true)
    }

    /**
     * 区间内**逐日**的热量账（含没有记录的日期）。周报 / 月报 / 报表用。
     *
     * ⚠️ 每一天都只按**那一天自己的记录**算：昨天的运动不会漏到今天，今天饮食也不会算到昨天。
     * 目标缺口取的是**当前**设置值（历史日没有留档），这与改动前一致。
     */
    suspend fun byDate(from: String, to: String): Map<String, DayEnergy> {
        val profile = repo.profileDao.get()
        val metrics = repo.currentMetricsOnce()
        if (profile == null || !metrics.isComplete) return emptyMap()
        return summarizeDays(from, to, profile, metrics, deficitTargetOnce(),
            repo.foodRecordDao.byRange(from, to), repo.exerciseDao.byRange(from, to))
    }

    /** Reuse already-loaded period records to avoid duplicating Room queries in reports. */
    internal suspend fun byDateFromLoaded(
        from: String,
        to: String,
        profile: ProfileEntity?,
        metrics: BodyMetrics,
        foods: List<FoodRecordEntity>,
        exercises: List<ExerciseRecordEntity>
    ): Map<String, DayEnergy> {
        if (profile == null || !metrics.isComplete) return emptyMap()
        val deficit = store.planDeficitKcal.first().takeIf { it > 0 } ?: profile.dailyDeficit
        return summarizeDays(from, to, profile, metrics, deficit, foods, exercises)
    }

    private fun summarizeDays(
        from: String, to: String, profile: ProfileEntity?, metrics: BodyMetrics,
        deficit: Int, foods: List<FoodRecordEntity>, exercises: List<ExerciseRecordEntity>,
        includeIncomplete: Boolean = false
    ): Map<String, DayEnergy> {
        val ready = profile != null && metrics.isComplete
        if (!ready && !includeIncomplete) return emptyMap()
        val bmr = if (ready && profile != null) Calculations.bmr(metrics.weightKg, metrics.heightCm, profile.age, profile.gender) else 0f
        val foodsByDate = foods.groupBy { it.date }
        val recordsByDate = exercises.groupBy { it.date }
        // daysBetween 是「含首尾的天数」，这里要的是日期清单本身
        val days = (0 until DateUtils.daysBetween(from, to)).map { DateUtils.addDays(from, it) }
        return days.associateWith { day ->
            DailyEnergy.fromRecords(
                date = day,
                bmr = bmr,
                activityLevel = profile?.activityLevel ?: 1,
                deficitTarget = deficit,
                intakeKcal = foodsByDate[day].orEmpty().sumOf { it.kcal.toDouble() }.toFloat(),
                records = recordsByDate[day].orEmpty()
            ).copy(ready = ready)
        }
    }
}
