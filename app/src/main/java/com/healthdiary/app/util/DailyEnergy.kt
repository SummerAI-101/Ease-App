package com.healthdiary.app.util

import com.healthdiary.app.data.entity.ExerciseRecordEntity

/**
 * 一整天热量账的**唯一口径**。首页、运动页、热量详情页、周报月报、报表、AI 摘要
 * 全部从这里取值，任何页面都不许再自己写一套公式。
 *
 * ## 核心公式（2026-10-08 用户最终确认）
 *
 * ```
 * 全天总消耗 = 基础代谢 BMR + 全天活动消耗
 * 实际热量缺口 = 全天总消耗 − 今日摄入
 * 目标摄入   = 全天总消耗 − 每日目标热量缺口
 * 今日还可吃 = 目标摄入 − 今日已摄入（**可为负**，界面如实显示「超出 X kcal」）
 * ```
 *
 * ## 「全天活动消耗」这一项怎么来
 *
 * 「日常」记录填的是**全天活动消耗**：不含基础代谢，但**已经包含当天专项运动期间**的活动消耗。
 * 所以它和专项运动记录**不是两份可以相加的数据，是同一份数据的两种来源**：
 *
 * 1. **当天有「日常」记录（消耗 > 0）** → 直接用它。
 *    **专项运动不再叠加进全天总消耗**（例：BMR 2270 + 全天活动 896 = 3166，
 *    那 307 kcal 的爬坡已经在 896 里了），它只用于运动记录展示与运动目标统计。
 * 2. **当天没有「日常」记录** → 用活动水平估算 `BMR × (活动系数 − 1)`，
 *    再加上当天的专项运动。这种日子没有任何「全天活动」的实测值，
 *    专项运动是那唯一一份实测数据，不加上去等于白记。
 *
 * **零回归**：没记「日常」也没记运动的日子，第 2 条算出来是
 * `BMR + BMR × (系数 − 1) = BMR × 系数`，与旧的 TDEE 完全相等。
 *
 * ## 为什么不再写成「BMR × 系数」一个数
 *
 * 老口径把全天消耗算成 `BMR × 系数` 就完事，系数里同时折算了日常活动和「每周运动 N 天」
 * 的习惯性运动。结果是**运动记录与热量账彻底脱钩**：删掉一条运动，数字纹丝不动。
 * 现在专项运动走真实记录（有实测活动数据时按实测、不叠加），活动水平只负责
 * 「没有任何实测的那一层」。
 *
 * ## 步数
 *
 * 步数只统计、只展示，**永远不做扣减、也不反推热量**。那条日常记录只填了步数没填消耗
 * （`kcal = 0`）时，按第 2 条走估算——拿步数乘一个系数去编一个数，只会让
 * 「记了步数的日子」和「什么都没记的日子」口径对不上。
 */
data class DayEnergy(
    val date: String = "",
    /** 档案 / 身高体重齐全、算得出 BMR。false 时其它字段无意义，界面走空态 */
    val ready: Boolean = false,
    val bmr: Float = 0f,
    val activityLevel: Int = 1,
    /**
     * **全天活动消耗**（BMR 之外的全部活动量，[expenditure] 里加的就是它）。
     * - [dailyFromRecord] 为真：就是「日常」记录里的那个数，**已含专项运动**
     * - 为假：活动水平估算 + 当天专项运动
     */
    val dailyActivityKcal: Float = 0f,
    /** 上面那个数是不是来自「日常」记录。为真时**不要**再把 [workoutKcal] 加进总消耗 */
    val dailyFromRecord: Boolean = false,
    /**
     * 当天专项运动合计。**只用于运动记录展示与运动目标统计**。
     * [dailyFromRecord] 为真时它已经含在 [dailyActivityKcal] 里，不能再计入全天总消耗。
     */
    val workoutKcal: Float = 0f,
    /** 当天累计步数。**原样统计，不做任何扣减**（步数口径与热量口径是两件事） */
    val steps: Int = 0,
    /** 当天摄入 = 当天全部饮食记录之和 */
    val intakeKcal: Float = 0f,
    /** 生效的每日目标缺口（用户当前设置值） */
    val deficitTarget: Int = 0
) {
    /** 全天总消耗 = 基础代谢 + 全天活动消耗。等式在 [DailyEnergy] 的类注释里 */
    val expenditure: Float get() = bmr + dailyActivityKcal

    /**
     * 没记「日常」时，等式里要分两行显示的那部分：
     * 「按活动水平估算的日常活动」= [dailyActivityKcal] − 专项运动。
     * [dailyFromRecord] 为真时返回 0（那种情况下等式里只有一行「全天活动消耗」）。
     */
    val activityEstimateKcal: Float
        get() = if (dailyFromRecord) 0f else (dailyActivityKcal - workoutKcal).coerceAtLeast(0f)

    /** 实际热量缺口 = 全天总消耗 − 当天摄入。**可以为负**（吃超了），不夹到 0 */
    val gap: Float get() = expenditure - intakeKcal

    /** 目标摄入 = 全天总消耗 − 每日目标缺口（沿用 [Calculations.dailyTargetKcal] 的 1000 下限） */
    val targetIntake: Float get() = Calculations.dailyTargetKcal(expenditure, deficitTarget)

    /** 今日还可吃 = 目标摄入 − 已经吃下。**可能为负**，界面要如实显示，不许夹到 0 */
    val remaining: Float get() = targetIntake - intakeKcal
}

object DailyEnergy {

    /**
     * **没有实测活动数据时**的日常活动估算：活动系数里刨掉 BMR 那一层。
     *
     * 活动系数 1.2 ~ 1.9 的含义是「全天总消耗 ÷ BMR」，所以 `系数 − 1` 正好是
     * BMR 之外那份活动的倍数。久坐档（1.2）是 `0.2 × BMR`，即纯日常走动的底噪。
     */
    fun estimateActivityKcal(bmr: Float, level: Int): Float =
        bmr * (Calculations.activityFactor(level) - 1f)

    /**
     * 全天活动消耗。**两条分支的分界就是「有没有实测的全天活动数据」**：
     *
     * - [measuredKcal] > 0（当天「日常」记录填了消耗）→ 用它，**专项运动不再叠加**；
     * - 否则 → 活动水平估算 + 专项运动。
     *
     * 判据是「填了消耗」而不是「有没有那条记录」：只填了步数、消耗留空（`kcal = 0`）
     * 等于没测到活动量，仍然走估算分支，否则「只记了步数」会让总消耗凭空掉一大截。
     */
    fun activityKcal(bmr: Float, level: Int, measuredKcal: Float, workoutKcal: Float): Float =
        if (measuredKcal > 0f) measuredKcal
        else estimateActivityKcal(bmr, level) + workoutKcal

    /** 这个数是不是来自实测的「全天活动消耗」 */
    fun activityFromRecord(measuredKcal: Float): Boolean = measuredKcal > 0f

    /**
     * 从**当天原始记录**算出一整天的热量账。所有页面都走这里，不要各自再写一遍。
     *
     * [records] 是那一天的**全部**运动记录（日常 + 专项混在一起，靠 [isDailyActivity] 分流）；
     * 传进来之前不要自己先 filter，否则「日常」那条实测的全天活动消耗会丢。
     */
    fun fromRecords(
        date: String,
        bmr: Float,
        activityLevel: Int,
        deficitTarget: Int,
        intakeKcal: Float,
        records: List<ExerciseRecordEntity>
    ): DayEnergy {
        val daily = records.filter { it.isDailyActivity }
        val measuredDaily = daily.sumOf { it.kcal.toDouble() }.toFloat()
        val workout = records.filter { it.isWorkout }.sumOf { it.kcal.toDouble() }.toFloat()
        return DayEnergy(
            date = date,
            ready = true,
            bmr = bmr,
            activityLevel = activityLevel,
            dailyActivityKcal = activityKcal(bmr, activityLevel, measuredDaily, workout),
            dailyFromRecord = activityFromRecord(measuredDaily),
            workoutKcal = workout,
            steps = daily.sumOf { it.steps },
            intakeKcal = intakeKcal,
            deficitTarget = deficitTarget
        )
    }
}
