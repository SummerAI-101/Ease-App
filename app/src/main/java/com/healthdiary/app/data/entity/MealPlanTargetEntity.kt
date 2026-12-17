package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Daily calorie and macro targets saved when a recipe is selected. */
@Entity(tableName = "meal_plan_target")
data class MealPlanTargetEntity(
    @PrimaryKey val date: String,
    val planId: String,
    val startDate: String,
    val kcal: Float,
    val protein: Float,
    val carb: Float,
    val fat: Float
)
