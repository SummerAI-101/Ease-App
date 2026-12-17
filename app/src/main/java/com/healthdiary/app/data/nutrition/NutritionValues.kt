package com.healthdiary.app.data.nutrition

/** 每100g的基础量纲守卫。纤维、酒精会影响能量换算，不能用4/4/9强行改写热量。 */
internal fun plausiblePer100g(kcal: Float, protein: Float, carb: Float, fat: Float): Boolean =
    listOf(kcal, protein, carb, fat).all { it.isFinite() && it >= 0f } &&
        kcal <= 900f && protein <= 100f && carb <= 100f && fat <= 100f &&
        protein + carb + fat <= 102f // 容许标签取整的少量误差
