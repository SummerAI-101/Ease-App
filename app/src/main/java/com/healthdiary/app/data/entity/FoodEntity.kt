package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 食物库：内置 + 用户自定义，营养值均为每 100 克 */
@Entity(tableName = "food")
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,              // 主食 / 肉蛋奶 / 蔬菜 / 水果 / 豆制品 / 饮品 / 零食 / 坚果 / 调味 / 其他
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val isCustom: Boolean = false
)
