package com.healthdiary.app.util

import com.healthdiary.app.util.recommend.DiningMethod
import com.healthdiary.app.util.recommend.FoodBudget
import com.healthdiary.app.util.recommend.RecommendPrefs

/** Practical combinations, filtered before selection; never infer exact nutrients from names. */
object PlanMealSuggestions {
    private fun restrictions(text: String): List<String> =
        Regex("(?:不吃|不喝|过敏[:：]?|忌口[:：]?)([^，。；;\\n]{1,30})").findAll(text)
            .flatMap { it.groupValues[1].split(Regex("[、,，/]|和|以及")).asSequence() }
            .map { it.trim().removeSuffix("过敏") }.filter { it.isNotBlank() }.toList()

    fun meals(target: Float, times: Map<String, String>, variant: Int, prefs: RecommendPrefs): List<MealSlotPlan> {
        val blocked = restrictions(prefs.otherRequests) +
            if (prefs.otherRequests.contains("素食")) listOf("鸡肉", "鱼肉", "牛肉", "猪肉", "虾") else emptyList()
        val cheap = prefs.dailyFoodBudget in listOf(FoodBudget.B15, FoodBudget.B25)
        fun choose(options: List<String>, shift: Int): String? {
            val allowed = options.filter { food -> blocked.none { food.contains(it) } }
                .let { if (cheap) it.filterNot { food -> food.contains("牛肉") || food.contains("鱼肉") } else it }
            if (allowed.isEmpty()) return null
            val preferred = allowed.filter { food -> prefs.availableFoods.any { food.contains(it) || it.contains(food) } }
            val pool = preferred.ifEmpty { allowed }
            return pool[Math.floorMod(variant + shift, pool.size)]
        }
        val scene = when {
            DiningMethod.CANTEEN in prefs.diningMethods -> "食堂可选"
            DiningMethod.TAKEOUT in prefs.diningMethods -> "外卖可选，酱汁分放"
            DiningMethod.SELF in prefs.diningMethods -> "简单准备"
            else -> "就近购买"
        }
        return MealPlan.slots(target, times, variant).mapIndexed { index, meal ->
            val breakfast = meal.slot == MealSlot.BREAKFAST
            val snack = meal.slot == MealSlot.BEDTIME
            val main = choose(if (breakfast || snack) listOf("全麦面包", "燕麦", "红薯", "玉米") else listOf("米饭", "杂粮饭", "面条", "土豆"), index)
            val protein = choose(if (breakfast || snack) listOf("鸡蛋", "无糖豆浆", "牛奶", "原味酸奶", "豆腐") else listOf("鸡肉", "豆腐", "鱼肉", "鸡蛋", "牛肉"), index + 1)
            val vegetable = choose(if (breakfast || snack) listOf("苹果", "橙子", "小番茄", "黄瓜") else listOf("青菜", "西兰花", "胡萝卜", "黄瓜"), index + 2)
            val suggestion = if (main == null || protein == null || vegetable == null) {
                "当前忌口条件下没有合适组合，请在推荐偏好中补充可吃的主食、蛋白质和蔬果。"
            } else {
                val portion = when {
                    snack -> "少量$main + 一小份$protein + 少量$vegetable"
                    breakfast -> "${main}一份 + ${protein}一份 + ${vegetable}一份"
                    else -> "${main}一拳量 + ${protein}一掌量 + ${vegetable}两拳量"
                }
                "$scene：$portion。按本餐目标调整实际份量，营养以实际记录为准。"
            }
            meal.copy(suggestion = suggestion)
        }
    }
}
