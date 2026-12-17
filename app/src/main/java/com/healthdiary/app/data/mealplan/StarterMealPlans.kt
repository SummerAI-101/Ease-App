package com.healthdiary.app.data.mealplan

internal enum class MealPlanScene(val label: String, val balanced: String, val weightLoss: String) {
    HOME("在家做饭", "ease-three-meals", "ease-week-start"),
    CANTEEN("常吃食堂", "ease-campus", "ease-canteen"),
    TAKEOUT("常点外卖", "ease-takeout", "ease-takeout-fortnight")
}

internal fun MealPlanCatalog.starterPlan(weightLoss: Boolean, scene: MealPlanScene = MealPlanScene.HOME): MealPlan? =
    plan(if (weightLoss) scene.weightLoss else scene.balanced)
        ?: plans.firstOrNull()
