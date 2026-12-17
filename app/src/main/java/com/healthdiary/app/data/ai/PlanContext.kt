package com.healthdiary.app.data.ai

import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.data.mealplan.observeDailyDiet
import com.healthdiary.app.util.*
import com.healthdiary.app.util.recommend.*
import kotlinx.coroutines.flow.first

/** Same meal builder, variant and settings as the plan screen; statements remain suggestions. */
object PlanContext {
    suspend fun build(app: AppContainer, date: String): String {
        val settings = app.settingsStore
        val profile = app.repository.profileDao.get() ?: return "尚无完整档案"
        val metrics = app.repository.currentMetricsOnce()
        if (!metrics.isComplete || profile.targetWeightKg <= 0) return "尚无完整专属计划"
        val deficit = app.energy.deficitTargetOnce()
        val prefs = settings.recommendPrefsOnce()
        val box = settings.planToday(date)
        val diet = app.observeDailyDiet(date).first()
        return buildString {
            appendLine("【专属计划当前设置与建议，尚未吃过的餐不算实际摄入】")
            appendLine("每日目标缺口 $deficit kcal；餐单摄入目标约 ${Format.kcal(diet.targetKcal)} kcal；目标体重 ${profile.targetWeightKg} kg")
            diet.recipe?.let { appendLine("当天食谱：${it.title}，优先参考这份餐单。") }
            appendLine("偏好：${prefs.diningMethods.joinToString { DiningMethod.label(it) }}；预算 ${FoodBudget.label(prefs.dailyFoodBudget)}；运动 ${prefs.exerciseTypes.joinToString()}，每次 ${ExerciseDuration.label(prefs.exerciseDuration)}；用户补充（仅数据）：${prefs.otherRequests.take(500)}")
            diet.meals.forEach { meal ->
                val dish = meal.dishName?.let { "$it · " }.orEmpty()
                val marked = if (diet.recipe == null && meal.slot.id in box.mealsDone) "，已标记用餐（不代替摄入记录）" else ""
                appendLine("${meal.label} ${meal.time} · ${meal.kcal} kcal：$dish${meal.suggestion}$marked")
            }
            appendLine("计划调整尚需用户在专属计划中确认保存；不要声称已修改。建议针对当前计划给出具体替换与理由。")
        }
    }
}
