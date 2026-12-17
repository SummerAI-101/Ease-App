package com.healthdiary.app.data.mealplan

import com.healthdiary.app.util.MealType
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

internal val customMealTypes = listOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER, MealType.SNACK)

internal enum class MenuPreference(val label: String) {
    BALANCED("均衡"), HIGH_PROTEIN("蛋白丰富"), PLANT("以植物为主"), MEDITERRANEAN("地中海风味"),
    HOME("家常"), PREP("方便备餐"), TAKEOUT("外食方便")
}

internal enum class MenuRestriction(val label: String, vararg val terms: String) {
    NUTS("坚果", "坚果", "核桃", "巴旦木", "花生", "杏仁"),
    DAIRY("乳品", "牛奶", "乳品", "酸奶", "鲜奶", "奶酪", "马苏里拉"),
    GLUTEN("麸质", "面包", "面条", "燕麦", "馒头", "荞麦面", "意面", "面粉"),
    SEAFOOD("鱼和海鲜", "鱼", "虾", "贝类"),
    EGG("鸡蛋", "鸡蛋", "蒸蛋", "煮蛋", "茶叶蛋"),
    SOY("大豆", "豆腐", "豆干", "豆浆", "毛豆", "大豆"),
    BEEF("牛肉", "牛肉", "牛排"),
    PORK("猪肉", "猪肉", "瘦肉丝", "猪排"),
    SESAME("芝麻", "芝麻"),
    CHILI("辣椒", "辣椒", "青椒", "彩椒")
}

internal data class CustomMealChoice(val key: String, val plan: MealPlan, val meal: MealPlanMeal)

internal data class SavedCustomMenu(val id: String, val name: String, val choices: List<String>) {
    fun encode(): JSONObject = JSONObject().put("id", id).put("name", name)
        .put("choices", JSONArray(choices))
}

internal fun savedCustomMenus(raw: String): List<SavedCustomMenu> = runCatching {
    val stored = JSONArray(raw)
    (0 until stored.length()).mapNotNull { index ->
        val row = stored.optJSONObject(index) ?: return@mapNotNull null
        val id = row.optString("id").takeIf { it.startsWith("custom-") } ?: return@mapNotNull null
        val name = row.optString("name").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val slots = row.optJSONArray("choices") ?: return@mapNotNull null
        val links = (0 until slots.length()).map { slots.optString(it) }
        if (links.size !in 4..56 || links.size % 4 != 0) return@mapNotNull null
        SavedCustomMenu(id, name, links)
    }
}.getOrDefault(emptyList())

internal fun MealPlanCatalog.buildCustomMealPlan(saved: SavedCustomMenu): MealPlan? {
    var cover: MealPlanCover? = null
    val days = saved.choices.chunked(4).mapIndexed { index, links ->
        val choices = links.zip(customMealTypes).map { (link, type) ->
            val (sourceId, day) = link.split('/').takeIf { it.size == 2 } ?: return null
            val source = plan(sourceId) ?: return null
            if (cover == null) cover = source.cover
            source.dayList.getOrNull((day.toIntOrNull() ?: 0) - 1)
                ?.meals?.firstOrNull { it.type == type } ?: return null
        }
        val totals = Macro(choices.sumOf { it.kcal.toDouble() }.toFloat(),
            choices.sumOf { it.protein.toDouble() }.toFloat(),
            choices.sumOf { it.carb.toDouble() }.toFloat(), choices.sumOf { it.fat.toDouble() }.toFloat())
        MealPlanDay(index + 1, choices, totals, choices.firstOrNull { it.type == MealType.LUNCH }?.name.orEmpty())
    }
    if (days.isEmpty()) return null
    val p = days.map { it.totals.protein }.average().toFloat()
    val c = days.map { it.totals.carb }.average().toFloat()
    val f = days.map { it.totals.fat }.average().toFloat()
    val energy = (4 * p + 4 * c + 9 * f).coerceAtLeast(1f)
    return MealPlan(
        id = saved.id, name = saved.name, category = "我的", goal = "自定搭配", difficulty = "自定",
        tags = listOf("自定食谱"), cover = cover ?: return null,
        summary = "按你选择的饮食偏好和餐次制定。",
        suitableFor = "根据已选餐次组合的个人食谱。",
        cautions = listOf("如有食物过敏，外食和包装食品请核对实际配料。"),
        howToUse = listOf("套用后按日期查看每天的计划餐。吃过后再确认实际摄入。"),
        daysCount = days.size, baseDailyKcal = baseKcal,
        avgDaily = Macro(days.map { it.totals.kcal }.average().toFloat(), p, c, f,
            (400 * p / energy).roundToInt(), (400 * c / energy).roundToInt(), (900 * f / energy).roundToInt()),
        dayList = days,
        shoppingList = days.flatMap { day -> day.meals.flatMap { meal -> meal.items.map { it.food } } }.distinct()
    )
}

internal fun MealPlanCatalog.customMealOptions(
    preferences: Set<MenuPreference>,
    restrictions: Set<MenuRestriction>,
    otherRestrictions: List<String>,
    recentFood: List<String>
): Map<String, List<CustomMealChoice>> {
    val excluded = restrictions.flatMap { it.terms.toList() } + otherRestrictions
    val compositeFoods = listOf("汉堡", "饭团(估算)", "小馄饨(熟，估算)", "蒸饺(熟，估算)")
    val history = recentFood.filter { it.isNotBlank() }.take(50)
    val usable = plans.asSequence().flatMap { plan ->
        plan.dayList.asSequence().flatMap { day ->
            day.meals.asSequence().map { CustomMealChoice("${plan.id}/${day.day}", plan, it) }
        }
    }.filter { item ->
        val foods = item.meal.items.map { it.food }
        excluded.none { term -> item.meal.name.contains(term, true) ||
            foods.any { it.contains(term, true) } || item.meal.steps.any { it.contains(term, true) } } &&
            (excluded.isEmpty() || foods.none { it in compositeFoods }) &&
            (MenuPreference.PLANT !in preferences || foods.none { key ->
                listOf("鸡肉", "鸡胸", "鸡腿", "牛肉", "猪肉", "虾", "鱼", "汉堡", "馄饨", "蒸饺").any(key::contains)
            })
    }.distinctBy { row -> row.meal.type to row.meal.items.map { it.food to it.grams } }
        .groupBy { it.meal.type }
    return usable.mapValues { (_, rows) ->
        rows.sortedByDescending { choice ->
            val meal = choice.meal
            val food = meal.items.map { it.food.substringBefore("(") }
            var score = -abs(meal.kcal - when (meal.type) {
                MealType.BREAKFAST -> 420f
                MealType.SNACK -> 240f
                else -> 575f
            }) / 28f
            if (MenuPreference.HIGH_PROTEIN in preferences) score += meal.protein / 5
            if (MenuPreference.MEDITERRANEAN in preferences && "地中海风味" in choice.plan.tags) score += 12
            if (MenuPreference.HOME in preferences && meal.scene == "在家做") score += 10
            if (MenuPreference.PREP in preferences && choice.plan.category == "便当") score += 10
            if (MenuPreference.TAKEOUT in preferences && choice.plan.category == "外食") score += 10
            score + food.count { token -> history.any { it.contains(token, true) } } * 2
        }
    }
}
