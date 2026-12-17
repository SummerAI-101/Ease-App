package com.healthdiary.app.data.mealplan

import kotlin.math.roundToInt

/**
 * 份量缩放：把方案里「按基准 1800 kcal/天」设计的克数，折算成**用户自己**那份。
 *
 * 全是纯函数 —— 缩放错了会直接变成用户吃多吃少，必须能单测。
 *
 * ## 三条规则（都来自数据文件，不在这里写死）
 *
 * 1. 系数 = 目标摄入 ÷ [MealPlanCatalog.baseKcal]，夹在 [MealPlanCatalog.scaleRange] 里
 * 2. 克数取整到 [MealPlanCatalog.roundStepGrams]；**带 `piece` 的食物按整个取整**
 *    （鸡蛋 50g/个，缩成 37g 是没有意义的）
 * 3. 缩放后的每日热量不得低于 [MealPlanCatalog.minDailyKcal]
 *
 * ## 为什么营养值要**重算**而不是乘系数
 *
 * 克数取过整（还会被 `coerceAtLeast(1)` 兜底），乘系数的值会和克数对不上 ——
 * 界面上显示「50g · 131 kcal」，用户拿 50÷100×262 一算不是这个数，就是穿帮。
 * 所以一律 `克数 ÷ 100 × 每100g` 重算。
 */
object MealPlanScaler {

    /** 套用前的判定结果 */
    sealed interface Check {
        /** 可以套用。[factor] 是缩放系数 */
        data class Ok(val factor: Float) : Check

        /** 档案没填全，算不出每日目标摄入 —— 先去完善身高体重，**不要拿默认值凑** */
        data object NoTarget : Check

        /** 目标摄入低于安全下限 —— 这套方案不适合当前目标，不让套 */
        data object TooLow : Check
    }

    /**
     * 判定能不能套用，并给出缩放系数。
     *
     * ⚠️ 下限 0.7 × 1800 = 1260 ≥ 1200，所以「系数夹紧」和「每日热量不低于 1200」
     * 这两条是**自洽的** —— 真正需要拦的只有「用户目标本身就低于 1200」这一种。
     * 别把这里的判断换成「先缩放再看结果」，那会在夹紧之后永远判不出超限。
     */
    fun check(targetKcal: Float, catalog: MealPlanCatalog): Check = when {
        targetKcal <= 0f -> Check.NoTarget
        targetKcal < catalog.minDailyKcal -> Check.TooLow
        else -> {
            val lo = catalog.scaleRange.getOrNull(0) ?: 0.7f
            val hi = catalog.scaleRange.getOrNull(1) ?: 1.8f
            Check.Ok((targetKcal / catalog.baseKcal).coerceIn(lo, hi))
        }
    }

    /**
     * 克数取整。
     *
     * 取整后**至少保一档**：小份食物（5g 的油、10g 的坚果）乘 0.7 再取整会变成 0，
     * 那不是「少吃一点」，是「这道菜没了」。
     */
    fun scaledGrams(
        grams: Float,
        factor: Float,
        catalog: MealPlanCatalog,
        pieceGrams: Float?
    ): Float {
        val raw = grams * factor
        val step = if (pieceGrams != null && pieceGrams > 0f) pieceGrams else catalog.roundStepGrams.toFloat()
        if (step <= 0f) return raw
        val units = (raw / step).roundToInt().coerceAtLeast(1)
        return units * step
    }

    fun scaleItem(item: MealPlanItem, factor: Float, catalog: MealPlanCatalog): MealPlanItem {
        val pf = catalog.foods[item.food]
        val g = scaledGrams(item.grams, factor, catalog, pf?.pieceGrams)
        // 查不到每100g 就只改克数、营养值原样留着 —— 宁可数不准，也不要凭空清零
        if (pf == null) return item.copy(grams = g)
        val k = g / 100f
        return MealPlanItem(
            food = item.food,
            grams = g,
            kcal = k * pf.kcal,
            protein = k * pf.protein,
            carb = k * pf.carb,
            fat = k * pf.fat
        )
    }

    fun scaleMeal(meal: MealPlanMeal, factor: Float, catalog: MealPlanCatalog): MealPlanMeal {
        val items = meal.items.map { scaleItem(it, factor, catalog) }
        return meal.copy(
            items = items,
            kcal = items.sumOf { it.kcal.toDouble() }.toFloat(),
            protein = items.sumOf { it.protein.toDouble() }.toFloat(),
            carb = items.sumOf { it.carb.toDouble() }.toFloat(),
            fat = items.sumOf { it.fat.toDouble() }.toFloat()
        )
    }

    fun scaleDay(day: MealPlanDay, factor: Float, catalog: MealPlanCatalog): MealPlanDay {
        fun at(value: Float): MealPlanDay {
            val meals = day.meals.map { scaleMeal(it, value, catalog) }
            return day.copy(meals = meals, totals = macroOf(meals.map { it.kcal }, meals.map { it.protein }, meals.map { it.carb }, meals.map { it.fat }))
        }
        val scaled = at(factor)
        // Whole eggs and 5g rounding can take an otherwise valid daily plan below its floor.
        // Do not apply a daily floor to a partial-day input or an originally incomplete template.
        if (factor >= 1f || day.totals.kcal < catalog.minDailyKcal || scaled.totals.kcal >= catalog.minDailyKcal) return scaled
        var low = factor
        var high = 1f
        repeat(24) {
            val middle = (low + high) / 2f
            if (at(middle).totals.kcal < catalog.minDailyKcal) low = middle else high = middle
        }
        return at(high)
    }

    /**
     * 列表卡片上那个「约 xxxx kcal/天」。
     *
     * **按真实缩放后的各天取平均**，不是拿 `avgDaily × 系数` 糊一下 ——
     * 那样算出来的数和点进详情页看到的对不上（差在 5g 取整上），
     * 而这两个数就在同一个功能的两个页面上，对不上比不准更糟。
     */
    fun scaledAvgDailyKcal(plan: MealPlan, factor: Float, catalog: MealPlanCatalog): Float {
        if (plan.dayList.isEmpty()) return plan.avgDaily.kcal * factor
        val sum = plan.dayList.sumOf { scaleDay(it, factor, catalog).totals.kcal.toDouble() }
        return (sum / plan.dayList.size).toFloat()
    }

    /** 把一堆数相加成 [Macro]，并按 4/4/9 kcal·g 算占比 */
    private fun macroOf(kcal: List<Float>, p: List<Float>, c: List<Float>, f: List<Float>): Macro {
        val k = kcal.sum()
        val pro = p.sum()
        val carb = c.sum()
        val fat = f.sum()
        val pk = pro * 4f
        val ck = carb * 4f
        val fk = fat * 9f
        val total = pk + ck + fk
        fun pct(v: Float) = if (total > 0f) (v / total * 100f).roundToInt() else 0
        return Macro(k, pro, carb, fat, pct(pk), pct(ck), pct(fk))
    }
}
