package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 零星小睡记录：开始/结束时间，时长自动计算。与夜间主睡眠分开记录，仅作减脂参考 */
@Entity(tableName = "sleep_nap")
data class SleepNapEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,              // yyyy-MM-dd
    val startTime: String,         // HH:mm 小睡开始
    val endTime: String,           // HH:mm 小睡结束
    val durationMinutes: Int,      // 自动计算
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
)

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见 [WaterLogEntity] */
fun SleepNapEntity.asNewRecord(): SleepNapEntity = copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())

