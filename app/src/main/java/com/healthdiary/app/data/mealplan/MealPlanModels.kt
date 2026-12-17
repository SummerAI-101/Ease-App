package com.healthdiary.app.data.mealplan

/**
 * 食谱推荐方案的数据模型（对应 `assets/meal_plans.json`）。
 *
 * ## 为什么叫 MealPlan 而不是 Recipe
 *
 * 项目里 `recipe` / `RecipeEntity` / `RecipesScreen` **已经被占用**了 ——
 * 那是「用户自己收藏的菜谱」，和这里的「内置推荐方案」不是一回事。
 * 代码里一律用 MealPlan，只有**界面文案**才叫「食谱」。
 *
 * ## 单位
 *
 * [PlanFood] 是**每 100g** 的数值（和 `FoodEntity` / `NutritionDb` 同一口径）；
 * [MealPlanItem] 与 [MealPlanMeal] 上的营养值是**这一份的绝对值**，
 * 和 `FoodRecordEntity` 同一口径 —— 点「已吃」时可以直接搬过去。
 */

/** 每 100g 的营养。[pieceGrams] 非空表示这东西按「个」算（鸡蛋、面包片…），缩放时要取整 */
data class PlanFood(
    val name: String,
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    val pieceGrams: Float? = null
)

/** 一餐里的一条食物 */
data class MealPlanItem(
    val food: String,
    val grams: Float,
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float
)

/** 一餐（早/午/晚/加餐） */
data class MealPlanMeal(
    /** `MealType` 的取值：breakfast / lunch / dinner / snack */
    val type: String,
    val name: String,
    val note: String,
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    val items: List<MealPlanItem>,
    val steps: List<String> = emptyList(),
    val swaps: List<String> = emptyList(),
    val timeMinutes: Int = 0,
    val scene: String = ""
)

/** 一天的合计。百分比只在方案的 `avgDaily` 上用得到，日合计里是 0 */
data class Macro(
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    val proteinPct: Int = 0,
    val carbPct: Int = 0,
    val fatPct: Int = 0
)

data class MealPlanDay(
    val day: Int,
    val meals: List<MealPlanMeal>,
    val totals: Macro,
    val title: String = "",
    val focus: String = "",
    val prep: String = ""
)

/** 封面：一组渐变色 + 一个 Material 图标名。**纯色块，不加载任何图片** */
data class MealPlanCover(
    val colors: List<String>,
    val icon: String,
    val imagePath: String = ""
)

data class MealPlan(
    val id: String,
    val name: String,
    /** 分类标签：入门 / 通勤外食 / 高蛋白 / 短期 / 维持 */
    val category: String,
    val goal: String,
    val difficulty: String,
    val tags: List<String>,
    val cover: MealPlanCover,
    val summary: String,
    val suitableFor: String,
    val cautions: List<String>,
    val howToUse: List<String>,
    val daysCount: Int,
    val baseDailyKcal: Int,
    val avgDaily: Macro,
    val dayList: List<MealPlanDay>,
    val stages: List<MealPlanStage> = emptyList(),
    val shoppingList: List<String> = emptyList(),
    val sources: List<MealPlanSource> = emptyList()
) {
    /** 列表卡片上「7 天 · 减脂 · 入门」那一行 */
    val metaLine: String get() = "$daysCount 天 · $goal · $difficulty"
}

/**
 * 整份数据文件。把 [baseKcal] / [scaleRange] / [roundStepGrams] 也读进来，
 * 而不是在代码里写死 —— 份量规则是**数据的一部分**，改了数据就该跟着变。
 */
data class MealPlanCatalog(
    val baseKcal: Int,
    /** `[下限, 上限]`，缩放系数夹在这个区间里 */
    val scaleRange: List<Float>,
    /** 缩放后的每日热量不得低于它 */
    val minDailyKcal: Int,
    /** 克数取整步长 */
    val roundStepGrams: Int,
    val plans: List<MealPlan>,
    val foods: Map<String, PlanFood>
) {
    /** 分类标签（「全部」由 UI 自己加在最前面） */
    val categories: List<String> = plans.map { it.category }.distinct()

    fun plan(id: String): MealPlan? = plans.firstOrNull { it.id == id }
}

data class MealPlanStage(val start: Int, val end: Int, val title: String, val description: String)
data class MealPlanSource(val title: String, val url: String)
