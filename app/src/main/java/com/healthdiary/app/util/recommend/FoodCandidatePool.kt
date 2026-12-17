package com.healthdiary.app.util.recommend

import com.healthdiary.app.data.dao.FoodPriceRow
import com.healthdiary.app.data.entity.FavoriteFoodEntity
import com.healthdiary.app.data.entity.FoodBookEntity
import com.healthdiary.app.data.entity.FoodEntity
import com.healthdiary.app.data.nutrition.NutritionDb
import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer

/** 用户真实记账过的价位样本（同一道菜多次记账的中位价 + 中位克数） */
data class PriceSample(val priceYuan: Float, val grams: Float)

/**
 * 候选池：把五个来源合并成一份带元数据的候选清单。
 *
 * **合并顺序 = 优先级**（先到者胜，键是归一化食物名）：
 * 1. 用户自定义食物 —— 他手输的必须能被推出来，否则那个输入框就是骗人的
 * 2. 内置食物库（`food` 表，117 条）
 * 3. 内置营养库（assets，约 1181 条，含品牌单品与外卖套餐）
 * 4. 食物本（用户自己存的）
 * 5. 我的常吃（收藏）
 *
 * 冲突时保留高优先级源的**营养值**，但份量/价格这类信息各源互补。
 */
object FoodCandidatePool {

    /** 这些分类不进候选池：调味料（盐/酱油）不是一道菜 */
    private const val EXCLUDE_CATEGORY = "调味"

    /** 纯水/茶/咖啡也不是一道菜——它们的「每100g 0 kcal」会让营养打分拿到满分 */
    private val NOT_A_MEAL_KEYS = listOf(
        "白开水", "矿泉水", "纯净水", "茶水", "黑咖啡", "苏打水", "气泡水", "饮用水", "凉白开"
    )

    /**
     * 组装候选池。
     *
     * @param assetEntries 内置营养库全量（`NutritionDb.all()`）
     * @param portionHabits 归一化名 → 用户常吃克数（[com.healthdiary.app.data.PortionHabit.learn]）
     * @param priceHistory 归一化名 → 用户真实记账价位
     */
    suspend fun build(
        prefs: RecommendPrefs,
        seedFoods: List<FoodEntity>,
        assetEntries: List<NutritionEntry>,
        foodBook: List<FoodBookEntity>,
        favorites: List<FavoriteFoodEntity>,
        portionHabits: Map<String, Float> = emptyMap(),
        priceHistory: Map<String, PriceSample> = emptyMap(),
        nutritionDb: NutritionDb? = null
    ): List<FoodCandidate> {
        // LinkedHashMap + putIfAbsent：手写循环而不是 groupBy，
        // 就是为了「先到者胜」这个顺序语义是显式的
        val out = LinkedHashMap<String, FoodCandidate>()
        fun add(name: String, build: () -> FoodCandidate) {
            val n = name.trim()
            if (n.isEmpty()) return
            val key = NutritionNormalizer.normalize(n)
            if (key.isEmpty() || key in out) return
            out[key] = build()
        }

        // ---- 1. 自定义食物（最高优先）----
        prefs.customFoods.forEach { raw ->
            val hit = nutritionDb?.lookup(raw)
            add(raw) { customCandidate(raw, hit) }
        }

        // ---- 2. 内置食物库 ----
        seedFoods.forEach { f ->
            if (f.category == EXCLUDE_CATEGORY) return@forEach
            add(f.name) {
                make(
                    name = f.name,
                    category = f.category,
                    kcal = f.kcalPer100g,
                    protein = f.proteinPer100g,
                    carb = f.carbPer100g,
                    fat = f.fatPer100g,
                    source = FoodSourceKind.SEED,
                    sourceGrams = null,
                    brand = "",
                    servingLabel = "",
                    portionHabits = portionHabits,
                    priceHistory = priceHistory
                )
            }
        }

        // ---- 3. 内置营养库 ----
        assetEntries.forEach { e ->
            if (e.category == EXCLUDE_CATEGORY) return@forEach
            if (NOT_A_MEAL_KEYS.any { e.name.contains(it) }) return@forEach
            add(e.name) {
                make(
                    name = e.name,
                    category = e.category,
                    kcal = e.kcalPer100g,
                    protein = e.proteinPer100g,
                    carb = e.carbPer100g,
                    fat = e.fatPer100g,
                    source = FoodSourceKind.ASSET,
                    // 按份计量的条目（品牌单品 / 外卖套餐）用它的份量，
                    // 其余按分类给参考份量
                    sourceGrams = e.servingGrams.takeIf { it > 0f }?.toInt(),
                    brand = e.brand,
                    servingLabel = e.servingLabel,
                    portionHabits = portionHabits,
                    priceHistory = priceHistory
                )
            }
        }

        // ---- 4. 食物本 ----
        foodBook.forEach { b ->
            if (b.category == EXCLUDE_CATEGORY) return@forEach
            add(b.name) {
                make(
                    name = b.name,
                    category = b.category,
                    kcal = b.kcalPer100g,
                    protein = b.proteinPer100g,
                    carb = b.carbPer100g,
                    fat = b.fatPer100g,
                    source = FoodSourceKind.FOOD_BOOK,
                    sourceGrams = b.defaultGrams.takeIf { it > 0f }?.toInt(),
                    brand = "",
                    servingLabel = "",
                    portionHabits = portionHabits,
                    priceHistory = priceHistory
                )
            }
        }

        // ---- 5. 我的常吃 ----
        favorites.forEach { f ->
            add(f.name) {
                // ⚠️⚠️ 单位陷阱：favorite_food 存的 calories/protein/carbs/fat 是
                // **defaultGrams 这一整份**的量，而其余四个源存的都是**每 100g**。
                // 直接拿过来当每100g 用，会得到「一份宫保鸡丁 = 每100g 400 kcal」这种
                // 错得离谱但**不崩不报错**的结果——这是整条链路里最危险的一处。
                val g = f.defaultGrams.takeIf { it > 0f }
                if (g == null) {
                    make(
                        name = f.name,
                        category = FoodRules.inferCategory(f.name),
                        kcal = 0f, protein = 0f, carb = 0f, fat = 0f,
                        source = FoodSourceKind.FAVORITE,
                        sourceGrams = null,
                        brand = "",
                        servingLabel = "",
                        portionHabits = portionHabits,
                        priceHistory = priceHistory,
                        forceUnknownNutrition = true
                    )
                } else {
                    val k = 100f / g
                    make(
                        name = f.name,
                        category = FoodRules.inferCategory(f.name),
                        kcal = f.calories * k,
                        protein = f.protein * k,
                        carb = f.carbs * k,
                        fat = f.fat * k,
                        source = FoodSourceKind.FAVORITE,
                        sourceGrams = g.toInt(),
                        brand = "",
                        servingLabel = "份",
                        portionHabits = portionHabits,
                        priceHistory = priceHistory
                    )
                }
            }
        }

        return out.values.toList()
    }

    /** 自定义食物：营养库里查得到就用真实的，查不到标记为未知而不是丢掉 */
    private fun customCandidate(name: String, hit: NutritionEntry?): FoodCandidate {
        val category = hit?.category ?: FoodRules.inferCategory(name)
        val tags = FoodRules.tagsOf(name, category, "").toMutableSet()
        if (hit == null) tags += FoodTag.NUTRITION_UNKNOWN
        return FoodCandidate(
            name = name,
            category = category,
            kcalPer100g = hit?.kcalPer100g ?: 0f,
            proteinPer100g = hit?.proteinPer100g ?: 0f,
            carbPer100g = hit?.carbPer100g ?: 0f,
            fatPer100g = hit?.fatPer100g ?: 0f,
            defaultGrams = FoodRules.sampleGrams(category),
            source = FoodSourceKind.CUSTOM,
            channels = FoodRules.channelsOf(name, category, "", FoodSourceKind.CUSTOM),
            complexity = FoodRules.complexityOf(name, tags),
            // 自定义食物的价格估不出就留 null：不参与预算硬过滤，只在软打分里扣一点分。
            // 估不出价就排除的话，用户亲手加的东西会全被灭掉——而那正是他最想要的
            priceYuan = FoodRules.estimatePrice(name, category, "", FoodSourceKind.CUSTOM),
            priceSource = PriceSource.HEURISTIC,
            brand = "",
            tags = tags
        )
    }

    private fun make(
        name: String,
        category: String,
        kcal: Float,
        protein: Float,
        carb: Float,
        fat: Float,
        source: FoodSourceKind,
        sourceGrams: Int?,
        brand: String,
        servingLabel: String,
        portionHabits: Map<String, Float>,
        priceHistory: Map<String, PriceSample>,
        forceUnknownNutrition: Boolean = false
    ): FoodCandidate {
        val key = NutritionNormalizer.normalize(name)
        val tags = FoodRules.tagsOf(name, category, brand).toMutableSet()

        // 份量优先级：用户吃出来的习惯 > 来源自带的份量 > 分类参考份量
        val habit = portionHabits[key]
        val grams = (habit ?: sourceGrams?.toFloat() ?: FoodRules.sampleGrams(category).toFloat())
            .toInt().coerceAtLeast(30)

        // 价格优先级：用户真实记账价 > 关键词估算。
        // ⚠️ 量纲守卫：用户记的是「那一餐这一笔」的价格，候选是「一份」。
        // 只有历史克数与候选份量在同一个量级时才敢用——否则「我记过一次 200 元聚餐」
        // 会永久污染同类菜的价格，而且是静默污染。
        val sample = priceHistory[key]
        val useHistory = sample != null &&
            sample.grams > 0f &&
            kotlin.math.abs(sample.grams - grams) / grams < 0.5f
        val price = if (useHistory) sample!!.priceYuan
        else FoodRules.estimatePrice(name, category, brand, source)

        if (forceUnknownNutrition) tags += FoodTag.NUTRITION_UNKNOWN

        return FoodCandidate(
            name = name,
            category = category,
            kcalPer100g = kcal,
            proteinPer100g = protein,
            carbPer100g = carb,
            fatPer100g = fat,
            defaultGrams = grams,
            source = source,
            channels = FoodRules.channelsOf(name, category, brand, source),
            complexity = FoodRules.complexityOf(name, tags),
            tags = tags,
            priceYuan = price,
            priceSource = when {
                useHistory -> PriceSource.USER_HISTORY
                price != null -> PriceSource.HEURISTIC
                else -> PriceSource.UNKNOWN
            },
            brand = brand,
            servingLabel = servingLabel
        )
    }

    /**
     * 把 `FoodRecordDao.recentPrices()` 的原始行收敛成「归一化名 → 中位价 + 中位克数」。
     *
     * **用中位数不用平均数**：一次 500 元的聚餐会永久带偏平均数，中位数不会。
     * 理由与 [com.healthdiary.app.data.PortionHabit] 完全一致，那边已经为此写过一遍注释了。
     */
    fun priceHistoryOf(rows: List<FoodPriceRow>): Map<String, PriceSample> =
        rows.filter { it.price != null && it.price > 0.0 }
            .groupBy { NutritionNormalizer.normalize(it.foodName) }
            .mapNotNull { (key, list) ->
                if (key.isEmpty() || list.isEmpty()) return@mapNotNull null
                val prices = list.map { it.price!!.toFloat() }.sorted()
                val grams = list.map { it.grams }.sorted()
                key to PriceSample(median(prices), median(grams))
            }
            .toMap()

    private fun median(sorted: List<Float>): Float = when {
        sorted.isEmpty() -> 0f
        sorted.size % 2 == 1 -> sorted[sorted.size / 2]
        // 真中位数：偶数个样本取中间两个的均值。
        // 直接取 sorted[size/2] 是「上中位数」，样本少时会系统性偏高
        else -> (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2f
    }
}
