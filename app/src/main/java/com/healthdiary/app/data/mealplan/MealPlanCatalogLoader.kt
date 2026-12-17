package com.healthdiary.app.data.mealplan

import android.content.Context
import android.util.Log
import com.healthdiary.app.util.MealType
import org.json.JSONObject

/**
 * Reads the current menu library and resolves historical plans kept by existing calendars.
 *
 * ## 解析和 Android 分开，是为了单测
 *
 * [parse] 是纯函数（只吃一个 JSON 字符串），所以 JVM 单测能拿**真实的 assets 文件**
 * 跑一遍三级对账（见 `MealPlanCatalogTest`）—— 数据文件的错只有跑真数据才拦得住。
 * 项目已经给单测配了 `org.json:json`，所以 org.json 在 JVM 里是真能解析的。
 *
 * ## 解析失败不抛
 *
 * 返回 null 并记日志。食谱页拿不到数据就显示空态，不该让整个 App 起不来 ——
 * 这份文件是**内置只读**的，坏了属于打包事故，不是用户数据问题。
 */
object MealPlanCatalogLoader {

    private const val ASSET = "meal_plans_current.json"
    private const val PREVIOUS_ASSET = "meal_plans.json"
    private const val TAG = "EaseMealPlan"

    @Volatile
    private var cached: MealPlanCatalog? = null
    @Volatile
    private var previous: MealPlanCatalog? = null

    /** 懒加载 + 缓存。文件是只读的，读一次够了 */
    fun load(context: Context): MealPlanCatalog? {
        cached?.let { return it }
        return synchronized(this) {
            cached?.let { return it }
            read(context, ASSET).also { cached = it }
        }
    }

    fun findPlan(context: Context, id: String): MealPlan? {
        load(context)?.plan(id)?.let { return it }
        previous?.let { return it.plan(id) }
        return synchronized(this) {
            (previous ?: read(context, PREVIOUS_ASSET).also { previous = it })?.plan(id)
        }
    }

    private fun read(context: Context, asset: String): MealPlanCatalog? = try {
        context.assets.open(asset).bufferedReader().use { parse(it.readText()) }
    } catch (error: Exception) {
        Log.e(TAG, "食谱数据读取失败", error)
        null
    }

    fun parse(json: String): MealPlanCatalog {
        val root = JSONObject(json)

        val foods = mutableMapOf<String, PlanFood>()
        val foodsObj = root.optJSONObject("foods") ?: JSONObject()
        foodsObj.keys().forEach { name ->
            val o = foodsObj.optJSONObject(name) ?: return@forEach
            foods[name] = PlanFood(
                name = name,
                kcal = o.num("kcal"),
                protein = o.num("protein"),
                carb = o.num("carb"),
                fat = o.num("fat"),
                // 缺省是 JSONObject.NULL，optDouble 会给 NaN，得先判 isNull
                pieceGrams = if (o.isNull("piece")) null else o.optDouble("piece").toFloat()
            )
        }

        val plans = mutableListOf<MealPlan>()
        val arr = root.optJSONArray("plans") ?: return emptyCatalog(root, foods)
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            plans += parsePlan(p)
        }

        val range = root.optJSONArray("scaleRange")
        return MealPlanCatalog(
            baseKcal = root.optInt("baseKcal", 1800),
            scaleRange = if (range != null && range.length() >= 2) {
                listOf(range.optDouble(0).toFloat(), range.optDouble(1).toFloat())
            } else listOf(0.7f, 1.8f),
            minDailyKcal = root.optInt("minDailyKcal", 1200),
            roundStepGrams = root.optInt("roundStepGrams", 5),
            plans = plans,
            foods = foods
        )
    }

    private fun emptyCatalog(root: JSONObject, foods: Map<String, PlanFood>) = MealPlanCatalog(
        baseKcal = root.optInt("baseKcal", 1800),
        scaleRange = listOf(0.7f, 1.8f),
        minDailyKcal = root.optInt("minDailyKcal", 1200),
        roundStepGrams = root.optInt("roundStepGrams", 5),
        plans = emptyList(),
        foods = foods
    )

    private fun parsePlan(p: JSONObject): MealPlan {
        val cover = p.optJSONObject("cover")
        val colors = mutableListOf<String>()
        cover?.optJSONArray("colors")?.let { a ->
            for (i in 0 until a.length()) colors += a.optString(i)
        }
        val days = mutableListOf<MealPlanDay>()
        p.optJSONArray("dayList")?.let { a ->
            for (i in 0 until a.length()) {
                a.optJSONObject(i)?.let { days += parseDay(it) }
            }
        }
        return MealPlan(
            id = p.optString("id"),
            name = p.optString("name"),
            category = p.optString("category"),
            goal = p.optString("goal"),
            difficulty = p.optString("difficulty"),
            tags = p.strList("tags"),
            cover = MealPlanCover(
                colors = if (colors.isEmpty()) listOf("#8FC8F7", "#4C6FE0") else colors,
                icon = cover?.optString("icon").orEmpty().ifBlank { "restaurant" },
                imagePath = cover?.optString("imagePath").orEmpty()
            ),
            summary = p.optString("summary"),
            suitableFor = p.optString("suitableFor"),
            cautions = p.strList("cautions"),
            howToUse = p.strList("howToUse"),
            daysCount = p.optInt("daysCount", days.size),
            baseDailyKcal = p.optInt("baseDailyKcal", 1800),
            avgDaily = parseMacro(p.optJSONObject("avgDaily")),
            dayList = days,
            stages = p.optJSONArray("stages")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let {
                MealPlanStage(it.optInt("start"), it.optInt("end"), it.optString("title"), it.optString("description"))
            } } }.orEmpty(),
            shoppingList = p.strList("shoppingList"),
            sources = p.optJSONArray("sources")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let {
                MealPlanSource(it.optString("title"), it.optString("url"))
            } } }.orEmpty()
        )
    }

    private fun parseDay(d: JSONObject): MealPlanDay {
        val meals = mutableListOf<MealPlanMeal>()
        d.optJSONArray("meals")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.optJSONObject(i) ?: continue
                val items = mutableListOf<MealPlanItem>()
                m.optJSONArray("items")?.let { ia ->
                    for (k in 0 until ia.length()) {
                        val it = ia.optJSONObject(k) ?: continue
                        items += MealPlanItem(
                            food = it.optString("food"),
                            grams = it.num("grams"),
                            kcal = it.num("kcal"),
                            protein = it.num("protein"),
                            carb = it.num("carb"),
                            fat = it.num("fat")
                        )
                    }
                }
                meals += MealPlanMeal(
                    type = mealTypeOf(m.optString("type")),
                    name = m.optString("name"),
                    note = m.optString("note"),
                    kcal = m.num("kcal"),
                    protein = m.num("protein"),
                    carb = m.num("carb"),
                    fat = m.num("fat"),
                    items = items,
                    steps = m.strList("steps"), swaps = m.strList("swaps"),
                    timeMinutes = m.optInt("timeMinutes"), scene = m.optString("scene")
                )
            }
        }
        return MealPlanDay(day = d.optInt("day"), meals = meals, totals = parseMacro(d.optJSONObject("totals")),
            title = d.optString("title"), focus = d.optString("focus"), prep = d.optString("prep"))
    }

    /**
     * 数据文件里的餐次是**中文**（早餐/午餐/晚餐/加餐），这里统一换成
     * `MealType` 的取值（breakfast/lunch/dinner/snack）。
     *
     * ⚠️ **必须在解析时换，不能留到界面**：计划餐要按 `mealType` 和真实饮食记录
     * 分到同一餐下面（`records.filter { it.mealType == meal }`）。两边存的值不一样，
     * 就永远对不上 —— 而且不会报错，只是那一餐下面空空如也，最难查。
     *
     * 认不出来的值回落到加餐，并在测试里钉住「四餐全都能认出来」。
     */
    private fun mealTypeOf(raw: String): String = when (raw.trim()) {
        "早餐", MealType.BREAKFAST -> MealType.BREAKFAST
        "午餐", MealType.LUNCH -> MealType.LUNCH
        "晚餐", MealType.DINNER -> MealType.DINNER
        "加餐", "零食", MealType.SNACK -> MealType.SNACK
        else -> {
            Log.w(TAG, "认不出的餐次：$raw · 按加餐处理")
            MealType.SNACK
        }
    }

    private fun parseMacro(o: JSONObject?): Macro = if (o == null) Macro(0f, 0f, 0f, 0f) else Macro(
        kcal = o.num("kcal"),
        protein = o.num("protein"),
        carb = o.num("carb"),
        fat = o.num("fat"),
        proteinPct = o.optInt("proteinPct"),
        carbPct = o.optInt("carbPct"),
        fatPct = o.optInt("fatPct")
    )

    private fun JSONObject.strList(key: String): List<String> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }

    /** 数值字段统一这么取：缺键或写成 null 都当 0，不让 NaN 漏进模型 */
    private fun JSONObject.num(key: String): Float {
        if (isNull(key)) return 0f
        val v = optDouble(key, 0.0)
        return if (v.isNaN()) 0f else v.toFloat()
    }
}
