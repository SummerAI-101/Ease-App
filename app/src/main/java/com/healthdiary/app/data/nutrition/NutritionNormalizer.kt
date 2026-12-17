package com.healthdiary.app.data.nutrition

/**
 * 食物名称归一化与匹配。
 * 归一化：去空白/括号/分隔符、统一全半角数字。
 * 匹配顺序：名称精确 → 别名精确 → 名称/别名被查询包含（取最长 = 最具体，**且须占查询一半以上**）→
 * 查询被名称/别名包含（取最短）→ null。null 由调用方决定兜底（退回 AI 估算 + 给相近推荐）。
 */
object NutritionNormalizer {

    private val SKIP = "（）()[]【】、·/,，。．.‘’'\"“”:：～~-–—"

    /** 归一化一个名称：trim + 全角数字→半角 + 小写 + 去除括号/空白等 */
    fun normalize(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            val c = if (ch.code in 0xFF01..0xFF5E) (ch.code - 0xFEE0).toChar() else ch
            if (c.isWhitespace() || c in SKIP) continue
            out.append(c.lowercaseChar())
        }
        return out.toString()
    }

    /**
     * 在 candidates 里解析与 q 最接近的食物。
     * @param exact     归一化名/别名 → 条目（精确命中）
     * @param candidates 所有归一化名与别名 → 条目 的平铺列表（含重复，供包含匹配）
     */
    fun resolve(
        query: String,
        exact: Map<String, NutritionEntry>,
        candidates: List<Pair<String, NutritionEntry>>
    ): NutritionEntry? {
        val q = normalize(query)
        if (q.isEmpty()) return null
        exact[q]?.let { return it }
        if (q.length < 2) return null

        var bestSub: Pair<Int, NutritionEntry>? = null   // 键是查询的子串：键越长越具体
        var bestSuper: Pair<Int, NutritionEntry>? = null // 键包含查询：键越短越贴近
        for ((key, entry) in candidates) {
            // Official raw-food entries must not silently replace a cooked dish by
            // substring similarity. They remain searchable for explicit selection.
            if (entry.source.startsWith(SOURCE_CN_PLATFORM)) continue
            if (key.length < 2) continue
            if (q.contains(key)) {
                if (entry.brand.isNotEmpty() && key == normalize(entry.brand)) continue
                // ⚠️ 门槛：被包含的键至少要占查询的一半。
                // 没有它，长描述名会被塌缩成基础食材——「墨西哥牛肉卷」→「牛肉」、
                // 「麻酱拌菠菜」→「菠菜」、「芝士焗红薯」→「红薯」，
                // 多出来那些词（卷/芝麻酱/芝士）的热量全丢，而且是**静默给错值**，
                // 比未命中更糟（未命中会退回 AI 估算并标出来，用户看得见）。
                // 0.5 这个阈值是拿 tools/verify_lookup.py 在真实库上比出来的：
                // 它修掉上述三个错值且**零回归**；0.6 起开始误伤（大份薯条/清蒸鲈鱼/番茄炒蛋盖饭全丢）。
                if (key.length * 2 < q.length) continue
                if (bestSub == null || key.length > bestSub.first) bestSub = key.length to entry
            } else if (key.contains(q)) {
                // 反方向不设门槛：能包含整个查询的键必然 ≥ 查询长度，比例天然 ≥ 1
                if (bestSuper == null || key.length < bestSuper.first) bestSuper = key.length to entry
            }
        }
        return bestSub?.second ?: bestSuper?.second
    }
}
