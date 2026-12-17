package com.healthdiary.app.data.foodscan

import com.healthdiary.app.data.nutrition.NutritionEntry
import com.healthdiary.app.data.nutrition.NutritionNormalizer
import com.healthdiary.app.data.nutrition.SOURCE_HOMEMADE_ESTIMATE
import com.healthdiary.app.data.nutrition.source.SOURCE_BOOHEE

private fun usualCooking(name: String): CookingAdditions? = when {
    name.contains("无油") || name.contains("空气炸") || name.contains("气炸") -> CookingAdditions(0f, 0f)
    listOf("油炸", "炸鸡", "炸鱼", "炸虾", "炸猪排", "香酥", "天妇罗").any(name::contains) -> CookingAdditions(11f, 6f)
    listOf("糖醋", "甜辣", "蜜汁").any(name::contains) -> CookingAdditions(5f, 7f)
    listOf("红烧", "照烧", "酱烧", "蚝油", "勾芡").any(name::contains) -> CookingAdditions(4f, 3f)
    listOf("干煸", "爆炒", "油焖", "油泼").any(name::contains) -> CookingAdditions(8f, 1f)
    listOf("炒", "煎", "油拌").any(name::contains) -> CookingAdditions(4f, 0f)
    else -> null
}

internal data class ScanCookingNutrition(val nutrition: Per100g, val added: CookingAdditions?)

/**
 * Add cooking only when the lookup describes a base food. A prepared dish or brand nutrition
 * already includes its recipe. Base food and additions together make up 100 g of the dish.
 */
internal fun scanCookingNutrition(entry: NutritionEntry, recognized: String, cooking: CookingAdditions?): ScanCookingNutrition {
    val base = Per100g(entry.kcalPer100g, entry.proteinPer100g, entry.carbPer100g, entry.fatPer100g)
    val normalized = NutritionNormalizer.normalize(recognized)
    val exactRecipe = entry.source == SOURCE_HOMEMADE_ESTIMATE &&
        (sequenceOf(entry.name) + entry.aliases.asSequence()).any { NutritionNormalizer.normalize(it) == normalized }
    val readyToEat = entry.brand.isNotBlank() || entry.estimatedFromBrand || entry.byServing || exactRecipe ||
        entry.source == "成分表录入" || entry.source == SOURCE_BOOHEE ||
        usualCooking(entry.name) != null
    if (readyToEat || entry.category in setOf("水果", "饮品", "坚果", "调味")) {
        return ScanCookingNutrition(base, null)
    }
    val added = cooking ?: usualCooking(recognized)
    if (added == null || added.oil + added.seasoningCarb <= 0f) return ScanCookingNutrition(base, null)
    val fraction = (100f - added.oil - added.seasoningCarb) / 100f
    return ScanCookingNutrition(
        Per100g(base.kcal * fraction + 9f * added.oil + 4f * added.seasoningCarb,
            base.protein * fraction, base.carb * fraction + added.seasoningCarb, base.fat * fraction + added.oil),
        added
    )
}
