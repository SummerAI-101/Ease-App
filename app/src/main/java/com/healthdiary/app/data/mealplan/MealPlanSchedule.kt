package com.healthdiary.app.data.mealplan

import com.healthdiary.app.data.entity.PlannedMealEntity
import com.healthdiary.app.data.entity.MealPlanTargetEntity
import com.healthdiary.app.util.DateUtils

/** The same complete schedule is used by apply and by persistence verification. */
object MealPlanSchedule {
    fun rows(plan: MealPlan, factor: Float, startDate: String, catalog: MealPlanCatalog): List<PlannedMealEntity> =
        buildRows(plan, startDate, plan.dayList.map { MealPlanScaler.scaleDay(it, factor, catalog) })

    fun originalRows(plan: MealPlan, startDate: String): List<PlannedMealEntity> =
        buildRows(plan, startDate, plan.dayList)

    fun targets(plan: MealPlan, startDate: String): List<MealPlanTargetEntity> =
        plan.dayList.map { day ->
            val totals = day.totals
            MealPlanTargetEntity(DateUtils.addDays(startDate, day.day - 1), plan.id, startDate,
                totals.kcal, totals.protein, totals.carb, totals.fat)
        }

    private fun buildRows(plan: MealPlan, startDate: String, days: List<MealPlanDay>): List<PlannedMealEntity> =
        days.flatMap { day ->
            val date = DateUtils.addDays(startDate, day.day - 1)
            day.meals.flatMap { meal -> meal.items.map { item ->
                PlannedMealEntity(date = date, dayIndex = day.day, planId = plan.id, startDate = startDate,
                    mealType = meal.type, foodName = item.food, grams = item.grams, kcal = item.kcal,
                    protein = item.protein, carb = item.carb, fat = item.fat)
            } }
        }
}
