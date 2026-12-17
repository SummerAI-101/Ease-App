package com.healthdiary.app.data

import com.healthdiary.app.data.dao.FoodPortionRow
import com.healthdiary.app.data.nutrition.NutritionNormalizer

/**
 * 「你平时吃多少」——从历史饮食记录里学出来的常用份量。
 *
 * 为什么值得做：识别准确率的最大误差源**不是名字，是份量**。
 * 名字认错了用户看得见（有来源徽标和相近推荐），份量给错了没人知道。
 * 而人吃同一道菜的份量其实很稳定（米饭就那半碗），所以历史中位数是很好的默认值。
 *
 * 设计取舍：
 * - **用中位数不用平均数**：一次 500g 的聚餐会永久带偏平均数，中位数不会。
 * - **只取最近 [RECENT_LIMIT] 条**：口味会变，两年前的份量不该主导今天的默认值。
 * - **至少 [MIN_SAMPLES] 次才认**：只吃过一次不算「习惯」，否则等于把偶然当规律。
 * - **只做默认值和快捷项，不覆盖本次 AI 的克数估计**——AI 看的是这张照片，
 *   比历史平均值更贴近当下这一餐；拿习惯去改它反而会错。
 */
object PortionHabit {

    /** 统计窗口：只看最近这么多条带克数的记录 */
    private const val RECENT_LIMIT = 400

    /** 至少观察到几次才认作「习惯」 */
    private const val MIN_SAMPLES = 2

    /** 取整到 5g，避免出现「187g」这种假精确 */
    private const val ROUND_TO = 5f

    /**
     * @return 归一化食物名 → 常用克数（已按 5g 取整）
     */
    fun learn(rows: List<FoodPortionRow>): Map<String, Float> {
        if (rows.isEmpty()) return emptyMap()
        return rows.groupBy { NutritionNormalizer.normalize(it.foodName) }
            .mapNotNull { (key, list) ->
                if (key.isEmpty() || list.size < MIN_SAMPLES) return@mapNotNull null
                val grams = list.map { it.grams }.sorted()
                // 真中位数：偶数个样本取中间两个的均值。
                // 直接取 grams[size/2] 是「上中位数」，样本少时会系统性偏高。
                val median = if (grams.size % 2 == 1) {
                    grams[grams.size / 2]
                } else {
                    (grams[grams.size / 2 - 1] + grams[grams.size / 2]) / 2f
                }
                if (median <= 0f) return@mapNotNull null
                key to roundTo5(median)
            }
            .toMap()
    }

    private fun roundTo5(v: Float): Float {
        val r = Math.round(v / ROUND_TO) * ROUND_TO
        return if (r <= 0f) ROUND_TO else r
    }

    /** 按食物名查常用份量（查不到返回 null） */
    fun gramsFor(habits: Map<String, Float>, name: String): Float? =
        habits[NutritionNormalizer.normalize(name)]

    const val PORTION_LIMIT = RECENT_LIMIT
}
