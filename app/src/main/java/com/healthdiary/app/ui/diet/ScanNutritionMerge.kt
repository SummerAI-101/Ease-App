package com.healthdiary.app.ui.diet

/** A delayed nutrition lookup must never replace user edits or resurrect a removed row. */
internal fun mergeScanNutrition(current: ScanItem, enriched: ScanItem): ScanItem {
    if (current.id != enriched.id || current.name != enriched.name || current.macrosEdited) return current
    return current.copy(
        dbPer100 = enriched.dbPer100,
        aiPer100 = enriched.aiPer100,
        servingGrams = enriched.servingGrams,
        servingLabel = enriched.servingLabel,
        brandEstimate = enriched.brandEstimate,
        matchedVia = enriched.matchedVia,
        entrySource = enriched.entrySource,
        booheeCode = enriched.booheeCode,
        suggestions = enriched.suggestions,
        estimateTried = enriched.estimateTried,
        appliedCooking = enriched.appliedCooking
    )
}
