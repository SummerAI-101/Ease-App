package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 餐食日记：每天一张“识别生成的餐卡”（同天覆盖为最新） */
@Entity(tableName = "day_card")
data class DayCardEntity(
    @PrimaryKey val date: String,          // yyyy-MM-dd
    val imagePath: String,
    val createdAt: Long
)
