package com.healthdiary.app.data.foodscan

/**
 * 单道被识别食物的每 100g 营养（AI 兜底用）。
 * 仅当内置营养库未命中该食物时使用；命中库时以库值为准并丢弃 AI 数值。
 */
data class Per100g(
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float,
    val estimated: Boolean = true
)

/** Fat and digestible carbohydrate from cooking, in grams per 100 g of the finished dish. */
data class CookingAdditions(val oil: Float, val seasoningCarb: Float)

/** 一张图片里识别出的单道食物：份量估算 + 置信度 +（可选）AI 营养兜底 */
data class ScannedFood(
    val name: String,
    val category: String? = null,
    val gramsEstimate: Float,          // 可食部分估算克数（主值，参与计算）
    val gramsMin: Float? = null,       // 估算下限（仅展示，不参与计算）
    val gramsMax: Float? = null,       // 估算上限（仅展示，不参与计算）
    val confidence: Float = 0.5f,      // 0..1
    val per100g: Per100g? = null,      // AI 营养兜底；库命中时忽略
    val note: String? = null,
    /**
     * 模型**依据什么估的份量**（如「标准饭碗约一碗」）。
     * 份量是识别里最大的误差源，而绝对克数无法核对——把它的参照摊开给用户看，
     * 用户才能一眼判断「它按普通饭碗算的，但我这是大碗」。
     */
    val sizeHint: String? = null,
    // AI 若以「份」描述份量（如「1份」「1杯」）而非克数，带上这两个字段；
    // 库命中时以库里的份量为准（[NutritionEntry.servingGrams] 优先）
    val servingLabel: String? = null,
    val servingGrams: Float? = null,
    val photoRegion: FoodPhotoRegion? = null,
    val cooking: CookingAdditions? = null
)

/** Normalized coordinates on the oriented photo sent for recognition. */
data class FoodPhotoRegion(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX get() = (left + right) / 2f
    val centerY get() = (top + bottom) / 2f

    fun isValid(): Boolean = left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f &&
        right - left in .025f..1f && bottom - top in .025f..1f &&
        (right - left) * (bottom - top) < .9f
}
