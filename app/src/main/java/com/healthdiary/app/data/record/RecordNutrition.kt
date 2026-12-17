package com.healthdiary.app.data.record

import com.healthdiary.app.data.nutrition.NutritionEntry
import kotlinx.coroutines.CancellationException

/** 补齐小易的饮食草稿，不写入饮食表；所有数值仍需用户在卡片上确认。 */
object RecordNutrition {
    suspend fun enrich(
        drafts: List<RecordDraft>,
        lookup: suspend (String) -> NutritionEntry?,
        estimate: suspend (String) -> NutritionEntry?
    ): List<RecordDraft> {
        val resolved = mutableMapOf<String, NutritionEntry?>()
        return drafts.map { d ->
            if (d.kind != RecordKind.FOOD || d.foodName.isBlank() || d.grams <= 0f) return@map d
            val entry = try {
                resolved[d.foodName] ?: (lookup(d.foodName) ?: if (d.nutritionMissing) estimate(d.foodName) else null)
                    .also { resolved[d.foodName] = it }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { null }
            if (entry == null) return@map d
            val values = listOf(entry.kcalPer100g, entry.proteinPer100g, entry.carbPer100g, entry.fatPer100g)
            if (values.any { !it.isFinite() || it < 0f }) return@map d
            val ratio = d.grams / 100f
            d.copy(
                kcal = d.userKcal ?: (entry.kcalPer100g * ratio), protein = entry.proteinPer100g * ratio,
                carb = entry.carbPer100g * ratio, fat = entry.fatPer100g * ratio,
                nutritionMissing = false, nutritionSource = entry.source, selected = true
            ).withWarnings()
        }
    }
}
