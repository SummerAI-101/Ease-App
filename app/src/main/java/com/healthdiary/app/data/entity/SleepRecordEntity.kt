package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 睡眠记录：入睡/起床时间 + 质量，时长自动计算。仅作减脂参考，不参与热量计算 */
@Entity(tableName = "sleep_record")
data class SleepRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,              // yyyy-MM-dd（起床日）
    val sleepTime: String,         // HH:mm 入睡
    val wakeTime: String,          // HH:mm 起床
    val quality: Int,              // 1..5 很好/较好/一般/较差/很差
    val durationMinutes: Int,      // 自动计算
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见 [WaterLogEntity] */
fun SleepRecordEntity.asNewRecord(): SleepRecordEntity = copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())

