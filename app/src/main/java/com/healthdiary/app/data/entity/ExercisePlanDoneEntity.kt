package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * 计划条目完成记录（按日期）：首页勾选后同时写入 exercise_record 计入当日运动热量。
 * 主键 (planItemId, date)，同一天重复勾选自动忽略。
 */
@Entity(
    tableName = "exercise_plan_done",
    primaryKeys = ["planItemId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = ExercisePlanItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["planItemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ExercisePlanDoneEntity(
    val planItemId: Long,
    val date: String
)
