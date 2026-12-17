package com.healthdiary.app.data.nutrition

import com.healthdiary.app.data.entity.FoodRecordEntity

internal data class RecordedNutrition(val kcal: Float, val protein: Float, val carb: Float, val fat: Float) {
    companion object {
        fun total(records: List<FoodRecordEntity>) = RecordedNutrition(
            records.sumOf { it.kcal.toDouble() }.toFloat(),
            records.sumOf { it.protein.toDouble() }.toFloat(),
            records.sumOf { it.carb.toDouble() }.toFloat(),
            records.sumOf { it.fat.toDouble() }.toFloat()
        )
    }
}

internal enum class NutritionFocus(val mealAdvice: String, val periodAdvice: String) {
    CARB("这餐的能量中，碳水占比最高。搭配主食时，可以轮换杂粮和豆类，再看看蔬菜和蛋白质食物是否都有。",
        "已记录饮食的能量中，碳水占比最高。下一餐可试着将一部分精制主食换成杂粮或豆类，并搭配蔬菜与蛋白质食物。"),
    PROTEIN("当前估算中，蛋白质提供的能量最多。搭配时也可以留出主食和蔬菜，让食物种类更丰富。",
        "已记录饮食中，蛋白质提供的能量最多。下一餐可以同时安排主食和蔬菜，蛋白质来源也可以在鱼、蛋和豆类之间轮换。"),
    FAT("当前估算中，脂肪提供的能量最多。搭配其他菜时可优先蒸煮或白灼，酱汁分开放，按口味加。",
        "已记录饮食中，脂肪提供的能量最多。可以比较各餐的烹调方式，下次将一道油炸或重油菜换成蒸煮菜。"),
    VARIETY("这餐可以一起看主食、蔬菜和蛋白质食物的搭配。份量或做法有出入时，可先核对记录再看建议。",
        "可以回看已记录的各餐中是否有主食、蔬菜和蛋白质食物，下一餐从最容易补充的一类开始。")
}

internal fun RecordedNutrition.focus(): NutritionFocus {
    val fromCarb = carb * 4f
    val fromProtein = protein * 4f
    val fromFat = fat * 9f
    return when {
        kcal <= 0f || fromCarb + fromProtein + fromFat <= 0f -> NutritionFocus.VARIETY
        fromCarb > fromProtein && fromCarb > fromFat -> NutritionFocus.CARB
        fromProtein > fromCarb && fromProtein > fromFat -> NutritionFocus.PROTEIN
        fromFat > fromCarb && fromFat > fromProtein -> NutritionFocus.FAT
        else -> NutritionFocus.VARIETY
    }
}
