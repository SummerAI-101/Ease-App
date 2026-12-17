package com.healthdiary.app.ui.posters

import com.healthdiary.app.ui.profile.ReportData
import com.healthdiary.app.ui.assessment.WeeklyReport

internal enum class ReportMood { ACTIVITY, FOOD, CONSISTENCY, REST }
internal enum class EnergyFood(val label: String, val portion: String, val kcal: Float) {
    RICE("米饭", "100 g", 116f), TEA("奶茶", "500 ml", 350f),
    CAKE("蛋糕", "100 g", 350f), CHICKEN("炸鸡", "100 g", 260f)
}

internal data class ExercisePosterEntry(
    val name: String,
    val minutes: Float,
    val kcal: Float,
    val steps: Int = 0
)

internal data class ExercisePosterDaySummary(
    val date: String,
    val kcal: Float,
    val minutes: Float,
    val names: List<String>,
    val entries: List<ExercisePosterEntry> = emptyList()
)

internal data class ReportArtwork(
    val title: String,
    val from: String,
    val to: String,
    val days: Int,
    val weights: List<Pair<String, Float>>,
    val calories: List<Pair<String, Float>>,
    val intakeAvg: Float,
    val exerciseTotal: Float,
    val exerciseDays: Int,
    val exerciseCount: Int,
    val exerciseMinutes: Float?,
    val foodDays: Int,
    val waterMl: Int,
    val sleepMinutes: Float,
    val protein: Float,
    val carbs: Float?,
    val fat: Float?,
    val expense: Double,
    val income: Double,
    val tag: String? = null,
    val note: String? = null,
    val advice: List<String> = emptyList(),
    val adviceIsAi: Boolean = false,
    val targetIntake: Float = 0f,
    val onTargetDays: Int = 0,
    val traitTags: List<String> = emptyList(),
    val exerciseByDay: Map<String, ExercisePosterDaySummary> = emptyMap(),
    val gapAvg: Float = 0f
)

internal fun reportMood(tag: String?, exerciseDays: Int, foodDays: Int, sleepMinutes: Float): ReportMood {
    val t = tag.orEmpty()
    return when {
        listOf("睡", "好眠", "休息", "恢复", "夜", "早睡", "晚安", "充电").any { it in t } -> ReportMood.REST
        listOf("运动", "汗", "跑", "活力", "健身", "燃", "动", "步", "坡", "节拍", "舒展", "力量", "骑", "单车", "游", "山野").any { it in t } -> ReportMood.ACTIVITY
        listOf("食", "餐", "三餐", "吃", "营养", "厨", "饭", "奶茶", "蛋糕", "甜", "炸鸡").any { it in t } -> ReportMood.FOOD
        t.isNotBlank() -> ReportMood.CONSISTENCY
        exerciseDays >= 3 -> ReportMood.ACTIVITY
        foodDays >= 3 -> ReportMood.FOOD
        sleepMinutes > 0 && foodDays == 0 && exerciseDays == 0 -> ReportMood.REST
        else -> ReportMood.CONSISTENCY
    }
}

internal fun energyPortions(kcal: Float, food: EnergyFood): Float =
    if (kcal.isFinite() && kcal > 0) kcal / food.kcal else 0f

internal fun ReportData.artwork(
    title: String,
    tag: String? = null,
    note: String? = null,
    advice: List<String> = emptyList(),
    isAi: Boolean = false
): ReportArtwork {
    val byDay = exerciseItems.groupBy { it.date }.mapValues { (d, list) ->
        ExercisePosterDaySummary(
            date = d,
            kcal = list.sumOf { it.kcal.toDouble() }.toFloat(),
            minutes = list.sumOf { it.minutes.toDouble() }.toFloat(),
            names = list.map { it.name }.distinct().take(3),
            entries = list.map { ExercisePosterEntry(it.name, it.minutes, it.kcal, it.steps) }
        )
    }
    val traitTags = buildList {
        persona.traits.filter { !it.private && it.kind != "stool" }.take(4).forEach { add(it.title) }
        if (size < 4 && exerciseDays >= 3) add("坚持运动")
        if (size < 4 && onTargetDays >= 3) add("热量达标")
        if (size < 4 && rows.count { it.intake > 0f } >= 3) add("认真记录")
        if (size < 4 && waterTotal >= days * 1500) add("清润补水")
    }.distinct().take(4)

    return ReportArtwork(
        title = title,
        from = from,
        to = to,
        days = days,
        weights = rows.mapNotNull { row -> row.weightKg?.let { row.date to it } },
        calories = rows.map { it.date to it.intake },
        intakeAvg = intakeAvg,
        exerciseTotal = exerciseTotal,
        exerciseDays = exerciseDays,
        exerciseCount = workoutCount,
        exerciseMinutes = exerciseTotalMinutes.takeIf { it > 0f },
        foodDays = rows.count { it.intake > 0f },
        waterMl = waterTotal,
        sleepMinutes = combinedSleepAvgMinutes,
        protein = proteinAvg,
        carbs = carbAvg,
        fat = fatAvg,
        expense = expenseTotal,
        income = incomeTotal,
        tag = tag,
        note = note,
        advice = advice,
        adviceIsAi = isAi,
        targetIntake = targetIntake,
        onTargetDays = onTargetDays,
        traitTags = traitTags,
        exerciseByDay = byDay,
        gapAvg = gapAvg
    )
}

internal fun WeeklyReport.artwork(title: String, tag: String?, note: String?, advice: List<String>, isAi: Boolean): ReportArtwork {
    val byDay = exerciseItems.groupBy { it.date }.mapValues { (d, list) ->
        ExercisePosterDaySummary(
            date = d,
            kcal = list.sumOf { it.kcal.toDouble() }.toFloat(),
            minutes = list.sumOf { it.minutes.toDouble() }.toFloat(),
            names = list.map { it.name }.distinct().take(3),
            entries = list.map { ExercisePosterEntry(it.name, it.minutes, it.kcal, it.steps) }
        )
    }
    val onTarget = dailyKcal.count { (_, kcal) -> kcal > 0f && (targetIntake <= 0f || kcal <= targetIntake) }
    val traitTags = persona.traits.filter { !it.private && it.kind != "stool" }.map { it.title }.distinct().take(4)
    return ReportArtwork(
        title = title,
        from = from,
        to = to,
        days = days,
        weights = weightPoints,
        calories = dailyKcal,
        intakeAvg = intakeAvg,
        exerciseTotal = exerciseTotal,
        exerciseDays = exerciseDays,
        exerciseCount = exerciseItems.size,
        exerciseMinutes = exerciseItems.sumOf { it.minutes.toDouble() }.toFloat(),
        foodDays = persona.foodDays,
        waterMl = waterTotalMl,
        sleepMinutes = sleepAvgMinutes,
        protein = proteinAvg,
        carbs = carbAvg,
        fat = fatAvg,
        expense = expenseTotal,
        income = incomeTotal,
        tag = tag,
        note = note,
        advice = advice,
        adviceIsAi = isAi,
        targetIntake = targetIntake,
        onTargetDays = onTarget,
        traitTags = traitTags,
        exerciseByDay = byDay
    )
}
