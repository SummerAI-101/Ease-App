package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 用户「营养成分表」拍照校正：以归一化食物名为键，覆盖内置/系统识别用的每100g营养。
 * 仅覆盖不破坏内置数据；识别与文本录入查到该名时优先用它。
 */
@Entity(tableName = "food_override")
data class FoodOverrideEntity(
    @PrimaryKey val name: String,            // 归一化后的食物名（唯一键）
    val displayName: String,                 // 原始显示名
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val source: String = "成分表录入"          // 数据来源说明
)
