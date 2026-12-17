package com.healthdiary.app.ui.diet

import com.healthdiary.app.data.foodscan.Per100g
import com.healthdiary.app.util.completeMealName

internal data class PhotoMealSave(val items: List<ScanItem>, val usePhotoOnRecord: Boolean)

/** Aggregate only when saving: enrichment and per-dish edits retain their original IDs. */
internal fun planPhotoMealSave(items: List<ScanItem>, hasPhoto: Boolean, combine: Boolean): PhotoMealSave {
    require(items.all { it.hasNutrition }) { "部分食物缺少营养数据 · 请补充后保存" }
    if (!hasPhoto || !combine || items.size <= 1) return PhotoMealSave(items, items.size == 1)
    require(items.all { it.grams > 0f && it.grams.isFinite() && it.name.isNotBlank() })
    val grams = items.sumOf { it.grams.toDouble() }.toFloat()
    require(grams.isFinite() && grams > 0f)
    fun density(value: (ScanItem) -> Float) = (items.sumOf { value(it).toDouble() } * 100.0 / grams).toFloat()
    val combined = ScanItem(
        id = items.first().id,
        name = completeMealName(items.map { it.name }),
        grams = grams,
        portionReferenceGrams = items.sumOf { it.portionReferenceGrams.toDouble() }.toFloat(),
        aiPer100 = Per100g(density { it.kcal }, density { it.protein }, density { it.carb }, density { it.fat }),
        macrosEdited = true,
        servingGrams = grams,
        servingLabel = "份",
        favorite = items.any { it.favorite },
        price = items.mapNotNull { it.price }.takeIf { it.isNotEmpty() }?.sum()
    )
    return PhotoMealSave(listOf(combined), true)
}
