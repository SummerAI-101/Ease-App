package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 食谱：结构化配料（recipe_ingredient）自动计算整体热量与三大营养素。
 * ingredients 为展示用文本（每行一个食材，保存时由配料自动生成）。
 *
 * ⚠️ 同步单元是**一整份菜谱**（含配料子表），同运动计划：单据小、子行又靠本地自增 id
 * 关联，整份重建比逐条对齐简单得多。
 */
@Entity(tableName = "recipe")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val ingredients: String,           // 每行一个食材（展示用）
    val steps: String,                 // 每行一步骤
    val kcal: Int = 0,                 // 整体热量（自动计算）
    @ColumnInfo(defaultValue = "0") val protein: Float = 0f,
    @ColumnInfo(defaultValue = "0") val carb: Float = 0f,
    @ColumnInfo(defaultValue = "0") val fat: Float = 0f,
    val isFavorite: Boolean = false,
    val createdAt: Long = 0L,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
