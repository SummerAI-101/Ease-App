package com.healthdiary.app.util.recommend

import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.util.isWorkout

/**
 * 「这一天到底算不算锻炼过」的口径，**全模块唯一一处**。
 *
 * ⚠️ 步数记录（[ExerciseRecordEntity.steps] `> 0`）代表「一整天的走路步数」而不是一次锻炼——
 * 它的 `minutes` 恒为 0，运动页也是按「N 步」而不是时长展示的。
 * 把它算成锻炼的话，一个人只要在教室里走上 9000 步，
 * 计划里的「今天该练的」就会被判成已完成、运动待办直接清零；
 * 「近 7 天运动达标」也会变成一个人人满分的假指标。
 *
 * 抽成一个函数、而不是在 `WeightLossPlanViewModel` 和 `PlanHistoryViewModel` 里各写一遍
 * filter：那两处的口径**必须一致**（首页和第三页会把同一周的达标天数并排显示，
 * 不一致用户一眼就能看出来），而「靠注释提醒大家保持一致」是不牢靠的。
 */
data class WorkoutStats(
    /** 只算真锻炼的热量。注意全天总消耗（含步数）另有其值，热量账那边用总消耗 */
    val kcal: Float,
    val minutes: Int,
    val count: Int
) {
    val hasWorkout: Boolean get() = count > 0
}

fun workoutStatsOf(records: List<ExerciseRecordEntity>): WorkoutStats {
    // 判据走 `isWorkout` 而不是 `steps <= 0`：后者会漏掉「只填了消耗、没填步数」的日常记录
    // （那种记录 steps 是 0，会被当成一次锻炼）。对现存数据两者等价，对未来数据不等价
    val w = records.filter { it.isWorkout }
    return WorkoutStats(
        kcal = w.sumOf { it.kcal.toDouble() }.toFloat(),
        minutes = w.sumOf { it.minutes.toDouble() }.toInt(),
        count = w.size
    )
}

/**
 * 这批运动记录覆盖了哪几天（去重）。
 *
 * 口径与 [workoutStatsOf] 完全一致：**只认真锻炼**，步数记录（`steps > 0`）不算，
 * 理由见文件顶部那段说明。
 *
 * ## 这个函数以前叫 `workoutDatesWithMinimumActions`，有第二个参数
 *
 * 它曾经把「完成过最小行动」也算成「动过」，于是同一个星期有**两个口径**：
 * 算账用严的（[workoutStatsOf]）、鼓励文案和打卡天数用宽的（本函数）。
 * 「最小行动」功能下线之后，宽口径的那个额外输入没有了 —— **两个口径塌成了一个**，
 * 所以这里只剩一个参数。
 *
 * ⚠️ 留下这一条要注意的结果：以前「只做了最小行动」也算动过的那几天，
 * 现在不算了。首页周报的「运动达标天数」因此会变小，而那张卡**只在没达标时才显示**，
 * 所以它会比以前更常出现（可能把原本达标的一周翻成「运动 1 天，目标 3 天」）。
 * 这是功能下线的必然代价，不是 bug。
 */
fun workoutDates(exerciseRecords: List<ExerciseRecordEntity>): Set<String> =
    exerciseRecords.filter { it.isWorkout }.mapTo(mutableSetOf()) { it.date }
