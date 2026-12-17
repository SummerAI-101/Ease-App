package com.healthdiary.app.data.nutrition

/**
 * 搜索框用的名称检索（对照 [NutritionSuggest] 那套「未命中时的相近推荐」，
 * 两者服务的是不同场景：那个是 AI 认出个库里没有的名字后找替代品，这个是用户自己打字找食物）。
 *
 * ⚠️ **不要**改成调用 [NutritionNormalizer.resolve]。它的「被包含的键须占查询一半以上」门槛
 * 是为了防止长描述名被塌缩成基础食材（「麻酱拌菠菜」→「菠菜」会静默给错热量），
 * 但搜索框里用户打的本来就是长名——「麦当劳巨无霸套餐」会被那个门槛整个拒掉。
 * 这里只做包含匹配 + 排序，**不设任何长度门槛**。
 */
object NutritionSearch {

    /**
     * @param q          已归一化的查询串
     * @param candidates 全部「归一化名 / 别名 → 条目」的平铺表
     *                   （一个条目的主名与它的每个别名各占一行，所以同一 [NutritionEntry] 会重复出现）
     */
    fun byQuery(
        q: String,
        candidates: List<Pair<String, NutritionEntry>>,
        limit: Int
    ): List<NutritionEntry> {
        if (q.isEmpty()) return emptyList()
        return candidates.asSequence()
            .mapNotNull { (key, entry) -> rank(key, q)?.let { Triple(it, key.length, entry) } }
            // 主名和别名会各命中一次：先按条目归并，取它**最贴近的那个键**来定档，
            // 否则「麦当劳巨无霸」这种主名精确命中会被它自己那几个别名（如「1号套餐」）拖到后面
            .groupBy { it.third }
            .map { (_, hits) ->
                hits.minWith(compareBy({ it.first }, { it.second }))
            }
            .sortedWith(compareBy({ it.first }, { it.second }, { it.third.name }))
            .map { it.third }
            .take(limit)
            .toList()
    }

    /** 0 = 完全相同，1 = 前缀，2 = 中间包含——越小越靠前 */
    private fun rank(key: String, q: String): Int? = when {
        key == q -> 0
        key.startsWith(q) -> 1
        key.contains(q) -> 2
        q.length >= 4 && key.length <= q.length + 5 && containsOrdered(key, q) -> 3
        else -> null
    }

    private fun containsOrdered(key: String, query: String): Boolean {
        var matched = 0
        for (char in key) {
            if (char == query[matched] && ++matched == query.length) return true
        }
        return false
    }
}
