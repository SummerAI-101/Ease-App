package com.healthdiary.app.util

import kotlin.math.roundToInt

/**
 * 每日评估与周报：纯参考建议，不参与任何热量/减脂计算逻辑。
 * 饮食/运动推荐按目标摄入与体重给出，评估仅反馈当日执行情况。
 */
object DailyAdvice {

    // ---- 饮食推荐 ----

    /**
     * [time] 和 [kcal] 是四餐制加上来的：只有「吃什么」而没有「几点吃、吃多少」，
     * 用户还是得自己把它翻译成一天的行动。
     */
    data class MealSuggestion(
        val meal: String,
        val suggestion: String,
        val time: String = "",
        val kcal: Int = 0
    )

    /**
     * 四餐建议（几点吃 + 吃多少 + 吃什么），内容全部来自 [MealPlan]——
     * 比例、额度夹取、档位文案只有一份实现，计划页与每日评估不会各说各话。
     *
     * 每一项都是食堂 / 外卖 / 超市 / 便利店能直接买到的成品或简单组合。
     */
    fun dietRecommendation(
        targetKcal: Float,
        times: Map<String, String> = emptyMap(),
        /** 四餐套餐文案取第几套（`plan_today.mealVariant`）。不传就是第 0 套 */
        variant: Int = 0
    ): List<MealSuggestion> =
        MealPlan.slots(targetKcal, times, variant).map {
            MealSuggestion(it.slot.label, it.suggestion, it.time, it.kcal)
        }

    /** 全天分配说明 */
    fun dietBreakdownNote(targetKcal: Float): String = MealPlan.breakdownNote(targetKcal)

    // ---- 运动推荐 ----

    data class ExerciseSuggestion(val exercise: String, val minutes: Int, val kcal: Float)

    /**
     * 按目标运动量给出推荐：体重越大越推荐低冲击项目。
     * 已完成目标时返回 null。
     */
    fun exerciseRecommendation(
        weightKg: Float,
        exerciseTargetKcal: Float,
        alreadyKcal: Float
    ): ExerciseSuggestion? {
        val remaining = exerciseTargetKcal - alreadyKcal
        if (remaining <= 20f) return null
        val (name, met) = pickExercise(weightKg)
        val minutes = (remaining * 60f / (met * weightKg)).coerceIn(10f, 120f).roundToInt()
        return ExerciseSuggestion(name, minutes, Calculations.exerciseKcal(met, weightKg, minutes.toFloat()))
    }

    /** 日常运动参考量（约占缺口 6 成，覆盖更合理的运动量） */
    fun exerciseTargetKcal(deficit: Int): Float = (deficit * 0.6f).coerceIn(200f, 500f)

    /** 运动建议的“为什么”：给用户一段依据缺口与体重的解释 */
    fun exerciseReason(weightKg: Float, deficit: Int, targetKcal: Float): String {
        val share = if (deficit > 0) (targetKcal / deficit * 100).roundToInt() else 0
        val base = when {
            weightKg >= 90f -> "大体重优先低冲击有氧（快走/骑行） · 保护关节"
            weightKg >= 70f -> "中高强度有氧（如慢跑） · 减脂效率较高"
            else -> "可上中高强度（如跳绳/间歇） · 快速提升心率"
        }
        return "运动目标约 ${Format.kcal(targetKcal)} kcal/天 · 约占每日缺口 $share% · $base。建议以“运动+饮食”双管齐下"
    }

    private fun pickExercise(weightKg: Float): Pair<String, Float> = when {
        weightKg >= 90f -> "快走" to 4.3f
        weightKg >= 70f -> "慢跑" to 8.0f
        else -> "跳绳" to 11.0f
    }

    // ---- 当日执行评估 ----

    data class DailyEvaluation(
        val dietProgress: Float,          // 0..1 实际/目标
        val dietFeedback: String,
        val exerciseKcal: Float,
        val exerciseTargetKcal: Float,
        val exerciseFeedback: String,
        val proteinFeedback: String?,
        val overall: String
    )

    fun evaluate(
        intake: Float,
        target: Float,
        proteinG: Float,
        proteinTarget: Float,
        exerciseKcal: Float,
        exerciseTargetKcal: Float
    ): DailyEvaluation {
        val progress = if (target > 0f) (intake / target).coerceIn(0f, 1f) else 0f
        val ratio = if (target > 0f) intake / target else 0f
        val dietFeedback = when {
            intake <= 0f -> "今天还没有饮食记录"
            ratio < 0.85f -> "今日摄入约为建议的 ${(ratio * 100).toInt()}% · 偏低 · 注意不要过度节食"
            ratio > 1.15f -> "今日摄入约为建议的 ${(ratio * 100).toInt()}% · 偏高 · 建议下一餐适当控制"
            else -> "摄入量与建议基本吻合 · 继续保持"
        }
        val proteinFeedback = if (proteinTarget > 0f && proteinG < proteinTarget * 0.8f) {
            "蛋白质摄入偏低 · 建议补充瘦肉、鸡蛋、豆制品"
        } else null
        val exerciseFeedback = when {
            exerciseTargetKcal <= 0f -> "今日未记录运动 · 建议安排适度有氧"
            exerciseKcal >= exerciseTargetKcal -> "运动量达标 · 做得很好"
            exerciseKcal > 0f -> "运动量约为目标的 ${(exerciseKcal / exerciseTargetKcal * 100).toInt()}% · 可再安排适度活动"
            else -> "今日未记录运动 · 建议安排适度有氧"
        }
        val overall = buildList {
            add(
                when {
                    intake <= 0f -> "记得记录饮食"
                    ratio < 0.85f -> "注意保证充足营养摄入"
                    ratio > 1.15f -> "注意控制总摄入"
                    else -> "饮食节奏良好"
                }
            )
            add(
                when {
                    exerciseKcal >= exerciseTargetKcal -> "运动达标"
                    exerciseKcal > 0f -> "运动还可加强"
                    else -> "缺少运动"
                }
            )
        }.joinToString(" · ")
        return DailyEvaluation(progress, dietFeedback, exerciseKcal, exerciseTargetKcal, exerciseFeedback, proteinFeedback, overall)
    }

    /** 首页入口卡的简短摘要 */
    fun homeSummary(intake: Float, target: Float, exerciseKcal: Float, exerciseTargetKcal: Float, proteinLow: Boolean): String {
        val dietPct = if (target > 0f) (intake / target * 100).toInt().coerceIn(0, 999) else 0
        val parts = mutableListOf("饮食 $dietPct%")
        parts += when {
            exerciseKcal >= exerciseTargetKcal -> "运动达标"
            exerciseKcal > 0f -> "运动未达标"
            else -> "运动未记录"
        }
        if (proteinLow) parts += "蛋白质偏少"
        return parts.joinToString(" · ")
    }

    // ---- 周报总结建议 ----

    /**
     * [label] 是这段时间的说法（「近 7 天」/「近 30 天」）。
     * 原先写死「本周」——报表窗口改成相对周期后，30 天档再显示「本周体重下降」就是在骗人。
     */
    fun weeklySummary(
        weightChange: Float?,
        gapAvg: Float,
        exerciseTotal: Float,
        exerciseDays: Int,
        planDone: Int,
        sleepAvgMinutes: Float,
        sleepQualityAvg: Float,
        label: String = "本周"
    ): List<String> {
        val lines = mutableListOf<String>()
        weightChange?.let { ch ->
            lines += when {
                ch < -0.05f -> "${label}体重下降 ${Format.weight(-ch)} kg · 减脂趋势良好"
                ch > 0.05f -> "${label}体重上升 ${Format.weight(ch)} kg · 建议加强饮食与运动控制"
                else -> "${label}体重基本持平"
            }
        }
        lines += if (gapAvg >= 200f) {
            "日均热量缺口约 ${Format.kcal(gapAvg)} kcal · 处于减脂区间"
        } else {
            "日均热量缺口 ${Format.kcal(gapAvg)} kcal · 偏小 · 注意控制总摄入"
        }
        lines += if (exerciseTotal > 0f) {
            "${label}运动共消耗 ${Format.kcal(exerciseTotal)} kcal · 共运动 $exerciseDays 天"
        } else {
            "${label}未记录运动 · 建议安排规律锻炼"
        }
        if (planDone > 0) lines += "${label}完成计划运动 $planDone 项"
        if (sleepAvgMinutes > 0f) {
            val q = SleepQuality.label(sleepQualityAvg.roundToInt())
            lines += "平均睡眠 ${Format.hm(sleepAvgMinutes.roundToInt())} · 质量$q"
        }
        if (lines.isEmpty()) lines += "${label}暂无记录 · 坚持记录即可获得总结建议"
        return lines
    }
}
