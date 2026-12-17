package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.newSyncId
import com.healthdiary.app.data.sync.nowMs

/** 运动记录：source 标记来源（manual 手动 / health 系统健康导入，用于导入去重） */
@Entity(tableName = "exercise_record")
data class ExerciseRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val date: String,                  // yyyy-MM-dd
    val exerciseName: String,
    val minutes: Float,
    val kcal: Float,
    @ColumnInfo(defaultValue = "manual") val source: String = "manual",
    /**
     * 截图/手动导入进来的**当日步数**。
     * `> 0` 表示这条记录代表「一整天的走路步数」而不是一次运动——这种记录 [minutes] 恒为 0，
     * 界面要显示「N 步」而不是时长，否则就会冒出「0 分钟」。
     */
    @ColumnInfo(defaultValue = "0") val steps: Int = 0,
    /**
     * 用户点「记录」那一刻的时间戳（epoch millis，本地时区解释）。语义同 `FoodRecordEntity.createdAt`：
     * [date] 是算在哪一天，这个是操作实际发生的时间。
     * 0 = 老数据/旧备份没有这个值，界面不显示时间。
     */
    @ColumnInfo(defaultValue = "0") val createdAt: Long = 0L,
    /** 跨设备稳定标识。见 [newSyncId] 里为什么不能用自增 id */
    @ColumnInfo(defaultValue = "''") val uid: String = newSyncId(),

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs(),
    val distanceKm: Float? = null
)

/** 复制成一条**新记录**：换 uid、盖新时间戳。别用裸 `copy(id = 0)`，理由见 [WaterLogEntity] */
fun ExerciseRecordEntity.asNewRecord(): ExerciseRecordEntity = copy(id = 0L, uid = newSyncId(), updatedAt = nowMs())

