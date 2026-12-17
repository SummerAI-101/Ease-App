package com.healthdiary.app.ui.diet

import com.healthdiary.app.data.entity.FoodRecordEntity
import com.healthdiary.app.util.MealType
import com.healthdiary.app.ui.components.ScrollingDateItemKey

/** One key per actual record, so deleting or loading a different row cannot reset its meal. */
data class DietScrollAnchor(val key: String,val index: Int,val offset: Int)
internal fun dietListKeys(records: List<FoodRecordEntity>): List<String> = buildList {
    addAll(listOf(ScrollingDateItemKey, "summary", "duplicate"))
    MealType.all.forEach { meal ->
        add("meal:$meal")
        records.filter { it.mealType==meal }.forEach { add("food:${it.id}") }
        add("footer:$meal")
    }
    add("outside")
}
internal fun DietScrollAnchor.resolve(keys: List<String>): Int = keys.indexOf(key).takeIf { it>=0 }
    ?: index.coerceIn(0,(keys.size-1).coerceAtLeast(0))
