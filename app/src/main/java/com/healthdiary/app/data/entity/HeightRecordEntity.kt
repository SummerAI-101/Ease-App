package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 身高记录：身高随体重一样按次记录，档案自动读取最新一条 */
@Entity(tableName = "height_record")
data class HeightRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,             // yyyy-MM-dd
    val heightCm: Float
)
