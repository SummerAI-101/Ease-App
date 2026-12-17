package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 运动计划条目：运动名称 + MET + 建议时长；一周计划带星期（1=周一 .. 7=周日） */
@Entity(
    tableName = "exercise_plan_item",
    foreignKeys = [
        ForeignKey(
            entity = ExercisePlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId")]
)
data class ExercisePlanItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val planId: Long,
    val dayOfWeek: Int? = null,
    val exerciseName: String,
    val met: Float,
    val minutes: Float
)
