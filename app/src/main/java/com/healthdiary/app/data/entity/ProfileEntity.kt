package com.healthdiary.app.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.healthdiary.app.data.sync.SyncModule
import com.healthdiary.app.data.sync.nowMs

/**
 * 个人档案（单用户，固定 id = 1）。
 *
 * ⚠️ [uid] 是**固定常量**（[SyncModule.PROFILE_UID]）而不是随机值：全库只有这一条，
 * 两台设备都必须认成同一条，否则会各拉出一份档案来。
 */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val heightCm: Float = 0f,
    val weightKg: Float = 0f,
    val age: Int = 0,
    val gender: String = "男",          // 男 / 女
    val targetWeightKg: Float = 0f,
    val activityLevel: Int = 1,        // 1 久坐 ~ 5 高强度
    val dailyDeficit: Int = 500,       // 每日热量缺口 kcal
    val createdAt: Long = 0L,
    /** 同步标识：固定值，不能用 newSyncId()，理由见类注释 */
    @ColumnInfo(defaultValue = "''") val uid: String = SyncModule.PROFILE_UID,

    /** 最后修改时刻（epoch 毫秒）。同步按它做「新的覆盖旧的」 */
    @ColumnInfo(defaultValue = "0") val updatedAt: Long = nowMs()
) {
    val isComplete: Boolean
        get() = heightCm > 0 && weightKg > 0 && age > 0 && targetWeightKg > 0
}
