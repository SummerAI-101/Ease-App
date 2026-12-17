package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 运动模板：名称 + MET 值（用于估算热量消耗） */
@Entity(tableName = "exercise_template")
data class ExerciseTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val met: Float,
    val isCustom: Boolean = false
)
