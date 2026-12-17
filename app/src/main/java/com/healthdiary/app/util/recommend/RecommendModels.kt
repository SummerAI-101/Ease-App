package com.healthdiary.app.util.recommend

/**
 * 「AI 推荐设置」的数据模型与推荐结果模型。
 *
 * 这一层刻意**不含任何 Android 依赖**（除了无），好让整套推荐逻辑能脱离 UI 单测。
 * 候选池的组装在 [FoodCandidatePool]，规则表在 [FoodRules]，打分在 [FoodRanker]。
 */

// ---------------------------------------------------------------------------
// 偏好选项的 id 与文案
// ---------------------------------------------------------------------------

/** 你平时主要在哪里吃 */
object DiningMethod {
    const val CANTEEN = "canteen"   // 食堂
    const val TAKEOUT = "takeout"   // 外卖
    const val SELF = "self"         // 自己做
    const val OUTSIDE = "outside"   // 外面吃

    val all = listOf(CANTEEN, TAKEOUT, SELF, OUTSIDE)

    fun label(id: String): String = when (id) {
        CANTEEN -> "食堂"
        TAKEOUT -> "外卖"
        SELF -> "自己做"
        OUTSIDE -> "外面吃"
        else -> id
    }
}

/**
 * 每天愿意花多少钱吃饭。**这不是精确消费记录，是给推荐用的预算约束**。
 *
 * 档位 id 用短字符串而不是序号：以后插档不用重排，也能直接看懂存的是什么。
 */
object FoodBudget {
    const val B15 = "b15"     // 15 元以内
    const val B25 = "b25"     // 15–25 元
    const val B40 = "b40"     // 25–40 元
    const val B60P = "b60p"   // 40 元以上
    const val ANY = "any"     // 不限制

    val all = listOf(B15, B25, B40, B60P, ANY)

    fun label(id: String): String = when (id) {
        B15 -> "15 元以内"
        B25 -> "15–25 元"
        B40 -> "25–40 元"
        B60P -> "40 元以上"
        else -> "不限制"
    }

    /**
     * 折算成**单餐**预算上限（元）。null = 不限制。
     *
     * 系数 0.6 是**刻意保守**的经验值，不是营养学或消费统计结论：
     * 一天三顿里早餐通常比午晚餐便宜，取上限的六成能让「15 元/天」的用户
     * 三顿加起来仍落在预算内。宁可推便宜一点，也不要让用户看到推荐合计 40 元。
     * 「40 元以上」没有上限，取 60 元当名义值。
     */
    fun mealCap(id: String): Float? = when (id) {
        B15 -> 10f
        B25 -> 15f
        B40 -> 24f
        B60P -> 36f
        else -> null
    }
}

/**
 * 「AI 尽量避开」的六条。**不是绝对禁止**——用户的原话是「尽量不要安排」，
 * 所以它们驱动的是硬过滤（[FoodRanker] 的 H2–H6），而不是「命中就报错」。
 */
object AvoidRule {
    const val PRICEY = "pricey"         // 太贵的食材
    const val HARD_TO_BUY = "hard"      // 不容易买到的食材
    const val COMPLEX = "complex"       // 需要复杂烹饪
    const val TOOLS = "tools"           // 需要特殊厨具
    const val DISLIKE = "dislike"       // 不喜欢的食物
    const val NOT_LONGTERM = "notlong"  // 不方便长期购买

    val all = listOf(PRICEY, HARD_TO_BUY, COMPLEX, TOOLS, DISLIKE, NOT_LONGTERM)

    fun label(id: String): String = when (id) {
        PRICEY -> "太贵的食材"
        HARD_TO_BUY -> "不容易买到的食材"
        COMPLEX -> "需要复杂烹饪"
        TOOLS -> "需要特殊厨具"
        DISLIKE -> "不喜欢的食物"
        NOT_LONGTERM -> "不方便长期购买"
        else -> id
    }
}

/**
 * 一次运动通常能安排多久。
 *
 * [targetMinutes] 取档位**中位数而不是上限**：选「30–45 分钟」是想落在这个区间里，
 * 给 45 是压线、给 38 是稳妥。减脂计划失败绝大多数是因为「计划比现实重」而不是太轻。
 */
object ExerciseDuration {
    const val M10_20 = "m10_20"
    const val M20_30 = "m20_30"
    const val M30_45 = "m30_45"
    const val M45_60 = "m45_60"
    const val M60P = "m60p"

    val all = listOf(M10_20, M20_30, M30_45, M45_60, M60P)

    fun label(id: String): String = when (id) {
        M10_20 -> "10–20 分钟"
        M20_30 -> "20–30 分钟"
        M30_45 -> "30–45 分钟"
        M45_60 -> "45–60 分钟"
        else -> "60 分钟以上"
    }

    fun targetMinutes(id: String): Int = when (id) {
        M10_20 -> 15
        M20_30 -> 25
        M30_45 -> 38
        M45_60 -> 52
        else -> 65
    }

}

/** 「容易获得的食物」里系统预置的标签。用户可再添加自定义项，但**这 14 个删不掉** */
val DEFAULT_FOOD_TAGS = listOf(
    "米饭", "面条", "鸡蛋", "鸡肉", "猪肉", "牛肉", "鱼",
    "豆腐", "青菜", "西红柿", "土豆", "玉米", "菌菇", "水果"
)

/** 「运动条件」里系统预置的标签。同样删不掉 */
val DEFAULT_EXERCISE_TAGS = listOf("快走", "跑步", "骑车", "爬楼", "健身房", "游泳", "其他")

// ---------------------------------------------------------------------------
// 偏好
// ---------------------------------------------------------------------------

/**
 * 「AI 推荐设置」的全部偏好。
 *
 * ⚠️ **三条语义必须记住，含糊就会实现错**：
 * 1. [availableFoods] / [exerciseTypes] **空 = 不限制**，不是「全部排除」。
 *    一个都没勾的合理语义就是「都行」。
 * 2. [availableFoods] 是**加分项不是白名单**——它参与 [FoodRanker] 的 `preferenceFit`，
 *    不参与硬过滤。当成白名单会让推荐池塌缩到只剩十几条。
 * 3. [customFoods] 是**自定义全集**，[availableFoods] 是**选中子集**。
 *    这是「可再选 / 刷新后仍在 / 删除不误删系统项」三条需求同时成立的前提：
 *    UI 渲染的全集 = [DEFAULT_FOOD_TAGS] + [customFoods]，只有 customFoods 里的元素带删除按钮。
 *    ⚠️ 因此**删除自定义项必须同时从 customFoods 和 availableFoods 移除**，
 *    只做一半不会报错，只会表现为「删了但还选中」或「删除成功、重进又回来」。
 */
data class RecommendPrefs(
    val diningMethods: List<String> = emptyList(),
    val dailyFoodBudget: String = FoodBudget.ANY,
    val availableFoods: List<String> = emptyList(),
    val customFoods: List<String> = emptyList(),
    val avoidRules: List<String> = emptyList(),
    val otherRequests: String = "",
    val exerciseTypes: List<String> = emptyList(),
    val customExercises: List<String> = emptyList(),
    val exerciseDuration: String = ExerciseDuration.M20_30,
    /** 上次保存时刻。0 = 从未保存过（含「只做过惰性迁移还没点保存」） */
    val savedAt: Long = 0L
) {
    /** 用户至少点过一次「保存推荐设置」 */
    val isSet: Boolean get() = savedAt > 0L

    /** 渲染用的食物标签全集（系统标签在前，自定义在后，去重保序） */
    val allFoodTags: List<String> get() = (DEFAULT_FOOD_TAGS + customFoods).distinct()

    /** 渲染用的运动标签全集 */
    val allExerciseTags: List<String> get() = (DEFAULT_EXERCISE_TAGS + customExercises).distinct()
}

// ---------------------------------------------------------------------------
// 候选
// ---------------------------------------------------------------------------

/** 候选来自哪个数据源。顺序即合并优先级（见 [FoodCandidatePool]） */
enum class FoodSourceKind { CUSTOM, SEED, ASSET, FOOD_BOOK, FAVORITE }

/** 价格是怎么来的——用户看得见的可信度差别 */
enum class PriceSource { USER_HISTORY, HEURISTIC, UNKNOWN }

/**
 * 避让规则落在具体食物上的标签。关键词表见 [FoodRules.tagsOf]。
 *
 * ⚠️ [PERISHABLE] 最容易过度命中：按它一刀切的话绿叶菜/鸡蛋/牛奶全被排掉，
 * 而用户的合理意图是「别给我推要专门跑一趟的东西」。所以它**只对高价值生鲜
 * （三文鱼/鲜虾）和品牌现做品生效**，普通蔬菜/鸡蛋/牛奶不打这个标签。
 */
enum class FoodTag {
    PREMIUM,        // 贵
    SPECIALTY,      // 不容易买到（水产、小众）
    IMPORTED,       // 进口 / 洋气食材
    OVEN,           // 要烤箱 / 烘烤
    AIR_FRYER,      // 要空气炸锅
    STEAMER,        // 要蒸箱
    BLENDER,        // 要破壁机
    COOK,           // 要开火做（家常炒炖）
    MULTI_STEP,     // 多步骤、费时
    PERISHABLE,     // 生鲜易坏（**只给高价值生鲜与品牌现做品**）
    BRAND,          // 品牌 / 连锁 / 成品
    HIGH_FAT_SUGAR, // 高油高糖
    NUTRITION_UNKNOWN // 营养数据缺失（来自常吃收藏但查不到每100g值）
}

/** 烹饪复杂度。只用来推导「可获取途径」——RAW/SIMPLE 才算「自己做」能做的 */
enum class CookComplexity { RAW, SIMPLE, COOK, OVEN }

/**
 * 一条候选食物。营养值一律是**每 100g**（来自常吃收藏的那条源在组装时已经折算过，
 * 见 [FoodCandidatePool] 里那段关于 `favorite_food` 整份语义的注释）。
 */
data class FoodCandidate(
    val name: String,
    val category: String,
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    /** 推荐时用的参考份量（g） */
    val defaultGrams: Int,
    val source: FoodSourceKind,
    /** 可获取途径：交集非空才通过 H1。[DiningMethod] 的 id 集合 */
    val channels: Set<String>,
    val complexity: CookComplexity,
    val tags: Set<FoodTag>,
    /** 一份的估价（元）。null = 估不出 */
    val priceYuan: Float?,
    val priceSource: PriceSource,
    val brand: String = "",
    /** 按份计量的条目（营养库里的 brands/combos） */
    val servingLabel: String = ""
) {
    /** 一份的热量 */
    val kcalPerServing: Float get() = kcalPer100g * defaultGrams / 100f
}

/** 命中一条候选后的结果：分数 + 给用户看的理由 */
data class ScoredFood(
    val candidate: FoodCandidate,
    val grams: Int,
    val score: Float,
    /** 「食堂常见 · 约 12 元 · 今天蛋白质还差 30g」这样的一句话解释 */
    val reasons: List<String>
)

/** 放宽了哪一类约束。非空时 UI **必须**如实告诉用户，不能静默放宽 */
enum class RelaxReason(val label: String) {
    PRICE("预算"),
    AVAILABILITY("可获得性"),
    COMPLEXITY("烹饪难度"),
    DINING("就餐方式")
}

/** 一次推荐的结果 */
data class RecommendResult(
    val foods: List<ScoredFood>,
    /** 空 = 条件内就有解；非空 = 放宽了这些约束才凑出结果 */
    val relaxed: List<RelaxReason> = emptyList(),
    /** 硬过滤后还剩多少条候选（用于诊断与 UI 提示） */
    val poolSize: Int = 0,
    /** 候选池被 excludeNames 耗尽、已清空重抽 */
    val recycled: Boolean = false
) {
    val isEmpty: Boolean get() = foods.isEmpty()
}

/**
 * 推荐的 12 项输入里，除偏好以外的那些。
 *
 * 这些全部由调用方（ViewModel）从真实数据里算好传进来——
 * 引擎本身不碰数据库、不碰 DataStore，才能单测。
 */
data class RecommendContext(
    val currentWeightKg: Float,
    val targetWeightKg: Float,
    val dailyDeficit: Int,
    /** 今天的目标摄入 */
    val targetIntakeKcal: Float,
    /** 今天已经吃掉的热量 */
    val intakeSoFarKcal: Float,
    val proteinSoFarG: Float,
    val proteinTargetG: Float,
    /** 归一化食物名 → 距今天数（0 = 今天）。用于「不要连续两天吃一样」 */
    val recentFoodNames: Map<String, Int> = emptyMap(),
    /** 今天已经排进清单的名字（归一化） */
    val todayPlannedNames: Set<String> = emptySet(),
    /** 今天已经消耗的运动热量 */
    val todayExerciseKcal: Float = 0f,
    /** 归一化食物名 → 用户常吃的克数（[com.healthdiary.app.data.PortionHabit] 学出来的） */
    val portionHabits: Map<String, Float> = emptyMap(),
    /**
     * 归一化食物名 → 用户真实记账过的中位价 + 中位克数。
     *
     * 带克数是为了 [FoodCandidatePool] 里的**量纲守卫**：用户记的是「那一餐这一笔」，
     * 候选是「一份」，两者克数差太远就不能拿这笔价当参考，
     * 否则「我记过一次 200 元聚餐」会永久污染同类菜的价格。
     */
    val priceHistory: Map<String, PriceSample> = emptyMap(),
    /** 运动强度档位（0=中 / 1=低 / 3=高），与 `SettingsStore.planExerciseLevel` 一致 */
    val exerciseLevel: Int = 0
) {
    /** 今天还能吃多少 kcal */
    val remainingKcal: Float get() = (targetIntakeKcal - intakeSoFarKcal).coerceAtLeast(0f)

    /** 还差多少蛋白质 */
    val proteinGapG: Float get() = (proteinTargetG - proteinSoFarG).coerceAtLeast(0f)
}
