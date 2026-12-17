package com.healthdiary.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 连续打卡记录：每天首次记录饮食时写入/更新。
 * streakDays 在写入时算好（昨天有记录则 +1，否则 1）；hasLogged 表示当天是否有饮食记录。
 */
@Entity(tableName = "checkin_record")
data class CheckinRecordEntity(
    @PrimaryKey val date: String,           // yyyy-MM-dd
    val hasLogged: Boolean,
    val streakDays: Int
)
