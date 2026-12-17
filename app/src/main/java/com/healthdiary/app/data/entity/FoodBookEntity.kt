package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 食物本条目：用户收藏的常用食物 / 拍照贴纸生成的餐食。
 * 营养值均为每 100 克（贴纸来源按整份 100g 折算），defaultGrams 为点选默认份量。
 */
@Entity(tableName = "food_book")
data class FoodBookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String = "其他",          // 菜系 / 自定义标签（贴纸来源为「贴纸」）
    val kcalPer100g: Float,
    val proteinPer100g: Float,
    val carbPer100g: Float,
    val fatPer100g: Float,
    val imagePath: String? = null,          // 贴纸图（内部存储路径），手动收藏为 null
    val defaultGrams: Float = 100f,         // 点选默认份量
    val createdAt: Long = 0L,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
