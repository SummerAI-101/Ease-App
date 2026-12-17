package com.healthdiary.app.data.nutrition

/**
 * 食物营养数据库接口：名称（或别名/近似名）→ 每100g营养。
 * 独立可替换：现在用内置 assets JSON（[AssetNutritionDb]），
 * 以后可换成更大的云端库/用户食物本等，只换实现、不改业务逻辑。
 */
interface NutritionDb {
    /** 按名称查询；命中不到返回 null（由调用方决定是否用 AI 估值兜底） */
    suspend fun lookup(name: String): NutritionEntry?

    /**
     * 搜索框用的关键词检索：名称或别名**包含**关键词即命中，不做任何长度门槛。
     *
     * 与 [lookup] 的分工是刻意的，别把两者合并：
     * - [lookup] 是「已经知道要什么，帮我定到库里那一条」——宁可返回 null 也不给错值，
     *   所以 `NutritionNormalizer.resolve` 有「被包含的键须占查询一半以上」的门槛；
     * - 这里是「用户在打字，给他一批候选」——宁可多给让他自己挑，
     *   那个门槛正好会把「麦当劳巨无霸套餐」这类长名查询全拒掉。
     *
     * @return 按「完全相同 → 前缀命中 → 中间包含」排序，同档内短名优先；最多 [limit] 条
     */
    suspend fun search(query: String, limit: Int = 50): List<NutritionEntry>

    /**
     * 按分类浏览。[search] 只覆盖「用户能打出关键词」的场景，
     * 搜索框为空只点分类标签时得靠它，否则「食堂外卖」这类分类点进去是空的。
     */
    suspend fun byCategory(category: String, limit: Int = 60): List<NutritionEntry>

    /**
     * 取全量（按主名去重，顺序 = 文件顺序即优先级）。
     *
     * 给**推荐引擎**用的：它需要一个完整的候选池去筛「用户买得到什么」，
     * 而不是「用户搜了什么」。
     *
     * ⚠️ 不能靠对 11 个分类各调一次 [byCategory] 来替代：那样「每个分类取多少」
     * 会散在调用点，而 `byCategory` 的默认 `limit = 60` 是「浏览」语义，
     * 对着 1181 条全量会**静默截断**掉大部分，且不会有任何报错。
     */
    suspend fun all(limit: Int = Int.MAX_VALUE): List<NutritionEntry>

    /**
     * [lookup] 未命中时的相近推荐：从库里找「名字相近 + 热量相近」的条目。
     * 只推荐、不自动替换——静默换成一个近似条目会悄悄污染用户的热量统计。
     *
     * @param kcalPer100g 上游（AI）给的每100g热量估值，用作「热量相近」的依据；null 则只按名字排
     * @param category    上游给的分类，相同则加分
     */
    suspend fun suggest(
        name: String,
        kcalPer100g: Float? = null,
        category: String? = null,
        limit: Int = 3
    ): List<NutritionEntry>
}
