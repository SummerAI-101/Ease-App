package com.healthdiary.app.ui.diet

/** Capture the whole portion when an initially unknown weight is first supplied. */
internal fun ScanItem.withPortionGrams(requested: Float): ScanItem {
    val next=requested.coerceIn(0f,30000f)
    val whole=portionReferenceGrams.takeIf { it.isFinite() && it>0f }
        ?: grams.takeIf { it.isFinite() && it>0f } ?: next
    return copy(grams=next,portionReferenceGrams=whole)
}
