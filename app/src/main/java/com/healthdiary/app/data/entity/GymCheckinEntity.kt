package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 健身房打卡（轻量）：只记「今天去了」。
 *
 * 与 App 的「连续打卡」（记录饮食就算）**分开算**——那两个含义完全不同：
 * 一个是「我今天有记录」，一个是「我今天真的去练了」。混在一起会让两个数字都失去意义。
 */
@Entity(tableName = "gym_checkin")
data class GymCheckinEntity(
    /** yyyy-MM-dd，一天一条 */
    @PrimaryKey val date: String,
    val createdAt: Long = 0L
)
