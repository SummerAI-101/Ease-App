package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/**
 * 贴纸日历放置：某日期的贴纸标记（贴纸图存于内部存储，path 指向）。
 *
 * ⚠️ [imagePath] **不参与同步**（它指向本机文件）。另一台设备拉下来的是
 * 「这条记录在、图不在」，日历格子显示占位图标——不是漏传，是图片本身没法走 JSON。
 */
@Entity(tableName = "sticker_placement")
data class StickerPlacementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,          // yyyy-MM-dd
    val imagePath: String,     // 内部存储贴纸图路径
    val name: String,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)
