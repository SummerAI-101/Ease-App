package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.CheckinRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckinDao {
    @Query("SELECT * FROM checkin_record WHERE date = :date LIMIT 1")
    fun observeByDate(date: String): Flow<CheckinRecordEntity?>

    /** 全部打卡记录（首页顶部要显示「累计/连续天数」，需要跟着数据变） */
    @Query("SELECT * FROM checkin_record ORDER BY date")
    fun observeAll(): Flow<List<CheckinRecordEntity>>

    @Query("SELECT * FROM checkin_record WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): CheckinRecordEntity?

    /** 历史最高连续天数：每打卡日一行、历史行保留，MAX 即终身最佳（徽章解锁用，不受中断影响） */
    @Query("SELECT COALESCE(MAX(streakDays), 0) FROM checkin_record")
    fun observeBestStreak(): Flow<Int>

    /** 首次达到某阈值（连续天数 ≥ threshold）的最早日期；用于展示「获得于 X」 */
    @Query("SELECT MIN(date) FROM checkin_record WHERE streakDays >= :threshold")
    suspend fun achievedOnDate(threshold: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: CheckinRecordEntity)

    /** 取消「今日打卡」时用：把某一天的打卡记录删掉（连续天数由 rebuildCheckins 重算） */
    @Query("DELETE FROM checkin_record WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("DELETE FROM checkin_record")
    suspend fun clearAll()

    @Query("SELECT * FROM checkin_record ORDER BY date")
    suspend fun getAll(): List<CheckinRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<CheckinRecordEntity>)
}
