package com.healthdiary.app.data.nutrition

/**
 * 库里查不到某个食物时，从库里找「名字相近 + 热量相近」的条目建议给用户。
 *
 * 设计取舍：**名字相近是门槛，热量相近是排序依据**。
 * 只按热量排会推出完全不相干的东西（巧克力慕斯和红烧肉热量都不低），
 * 只按名字排又可能推出一份热量差三倍的「替代品」——那比不推更糟。
 * 所以：名字重合度低于 [MIN_NAME_SCORE] 的直接淘汰，通过门槛的再按名字+热量综合排序。
 *
 * ⚠️ 这是**建议**不是自动替换。用户记的是自己吃的东西，静默换成一个近似的库内条目
 * 会悄悄污染他的热量统计，比留空（退回 AI 估算）更糟。
 */
object NutritionSuggest {

    /** 名字重合度门槛：低于它一律不推荐 */
    private const val MIN_NAME_SCORE = 0.2

    private const val NAME_WEIGHT = 2.0
    private const val KCAL_WEIGHT = 3.0

    /** 分类相同给的加分（两者都取自同一套分类：主食/肉蛋奶/蔬菜/…） */
    private const val CATEGORY_BONUS = 0.15

    /** 综合分门槛：低于它认为是噪声 */
    private const val MIN_TOTAL_SCORE = 0.35

    /**
     * @param queryName       AI 识别出、但库里没有的名字
     * @param queryKcalPer100g AI 给的每100g热量（可能为 null；为 null 时只用名字+分类排）
     * @param queryCategory   AI 给的分类（可能为 null）
     * @param pool            候选池（已预算好字集，避免每次重复算）
     */
    fun rank(
        queryName: String,
        queryKcalPer100g: Float?,
        queryCategory: String?,
        pool: List<Pair<Set<Char>, NutritionEntry>>,
        limit: Int = 3
    ): List<NutritionEntry> {
        val qChars = charsOf(queryName)
        if (qChars.size < 2) return emptyList()

        return pool.asSequence()
            .mapNotNull { (cChars, entry) ->
                val nameScore = overlap(qChars, cChars)
                if (nameScore < MIN_NAME_SCORE) return@mapNotNull null

                // 有热量才把热量计入，否则只用名字（权重按实际可用的信号归一）
                val hasKcal = queryKcalPer100g != null && queryKcalPer100g > 0f && entry.kcalPer100g > 0f
                val base = if (hasKcal) {
                    val k = kcalCloseness(queryKcalPer100g!!, entry.kcalPer100g)
                    (nameScore * NAME_WEIGHT + k * KCAL_WEIGHT) / (NAME_WEIGHT + KCAL_WEIGHT)
                } else {
                    nameScore
                }
                val total = base + if (queryCategory != null && queryCategory == entry.category) CATEGORY_BONUS else 0.0
                if (total < MIN_TOTAL_SCORE) return@mapNotNull null
                entry to total
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.name }
            .take(limit)
            .toList()
    }

    /** 名称的字符集合（复用营养库同一套归一化，保证「（烤）」之类的差异不影响比较） */
    fun charsOf(name: String): Set<Char> =
        NutritionNormalizer.normalize(name).toSet()

    /**
     * 字符重合度 = 交集 / 较长的那个。
     * 用较长的做分母，避免「鸡」「饭」这类单字把分数刷高。
     */
    private fun overlap(a: Set<Char>, b: Set<Char>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val common = a.count { it in b }
        return common.toDouble() / maxOf(a.size, b.size)
    }

    /** 热量接近度：完全相等 1.0，差一倍 0.0 */
    private fun kcalCloseness(a: Float, b: Float): Double =
        (1.0 - kotlin.math.abs(a - b) / maxOf(a, b)).coerceIn(0.0, 1.0)
}
