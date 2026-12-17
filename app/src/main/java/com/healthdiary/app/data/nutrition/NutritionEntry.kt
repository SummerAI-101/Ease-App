package com.healthdiary.app.data.nutrition

/** 数据来源标记：品牌营养数据来自公开营养信息整理，与国标成分表区分开，界面上会据实提示。 */
const val SOURCE_BRAND_ESTIMATE = "品牌公开营养信息（估算）"
const val SOURCE_HOMEMADE_ESTIMATE = "参考常见做法估算"
const val SOURCE_CN_PLATFORM = "中国疾控食物成分查询平台"

/**
 * 营养库条目：营养值一律为每 100 克（与现有 FoodEntity 语义一致）。
 * 供「拍照识别」按食物名匹配后，用 克数 × 每100g营养 / 100 计算最终营养。
 *
 * 份量（[servingGrams] / [servingLabel]）**只是元数据，不参与计算**——
 * 品牌单品与套餐按「份」录入和展示（1 份 = servingGrams 克，热量由每100g 自动算对），
 * 家常菜/食材不填这两个字段即保持按 100g 的语义。因此全库仍只有一条计算链路。
 */
data class NutritionEntry(
    val name: String,
    val aliases: List<String>,
    val category: String,          // 主食 / 肉蛋奶 / 蔬菜 / 水果 / 豆制品 / 饮品 / 零食 / 坚果 / 调味 / 其他
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val source: String,            // 数据来源（中国食物成分表 / 品牌公开营养信息（估算）…）
    val servingGrams: Float = 0f,  // >0 表示这条按「份」计量，值为 1 份的克数
    val servingLabel: String = "", // 「份」「杯」「个」；空 = 按 100g，UI 不显示份数
    val brand: String = "",        // 品牌名，用于展示与来源提示
    val booheeCode: String? = null
) {
    /** true = 按份计量（品牌单品/套餐），UI 应给「份数」快捷选项而不是克数预设 */
    val byServing: Boolean get() = servingGrams > 0f && servingLabel.isNotBlank()

    /** 1 份的热量（仅展示用，实际计算仍走 克数 × 每100g） */
    val servingKcal: Float get() = if (byServing) kcalPer100g * servingGrams / 100f else 0f

    /** 品牌数据是公开信息整理的，有误差，界面要据实标注 */
    val estimatedFromBrand: Boolean get() = source == SOURCE_BRAND_ESTIMATE
}
