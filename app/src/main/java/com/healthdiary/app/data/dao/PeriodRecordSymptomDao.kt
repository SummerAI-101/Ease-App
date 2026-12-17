package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.PeriodRecordSymptomEntity
import kotlinx.coroutines.flow.Flow

/**
 * 关联行 + 所属记录的日期。
 *
 * 日历/统计都要「某段日期里出现过哪些症状」，一次 JOIN 拿全，
 * 避免对着每条记录再查一遍（N+1）。投影写法同 `IntimacyDayCount` / `ProtectionShare`。
 */
data class PeriodSymptomRow(val recordId: Long, val symptomId: Long, val date: String)

/** 记录 ↔ 症状标签 的关联表 */
@Dao
interface PeriodRecordSymptomDao {

    @Query("SELECT * FROM period_record_symptom WHERE recordId = :recordId")
    suspend fun getByRecord(recordId: Long): List<PeriodRecordSymptomEntity>

    @Query(
        "SELECT s.recordId AS recordId, s.symptomId AS symptomId, r.date AS date " +
            "FROM period_record_symptom s JOIN period_record r ON r.id = s.recordId " +
            "WHERE r.date BETWEEN :from AND :to"
    )
    fun observeInRange(from: String, to: String): Flow<List<PeriodSymptomRow>>

    /**
     * 全量（跨年）。统计页算「80% 的周期里出现痛经」需要**所有历史**：
     * 周期的分组是纯函数算的，SQL 里做不了，所以这里只负责把原始行取出来。
     */
    @Query(
        "SELECT s.recordId AS recordId, s.symptomId AS symptomId, r.date AS date " +
            "FROM period_record_symptom s JOIN period_record r ON r.id = s.recordId"
    )
    fun observeAllRows(): Flow<List<PeriodSymptomRow>>

    /**
     * 写入某天的症状集合（调用方先 [deleteByRecord] 再插）。
     *
     * 用 `IGNORE`：复合主键冲突时静默跳过，而不是 ABORT 抛异常——
     * 用户界面上「勾了重复的两下」不该让保存整个失败。
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<PeriodRecordSymptomEntity>)

    @Query("DELETE FROM period_record_symptom WHERE recordId = :recordId")
    suspend fun deleteByRecord(recordId: Long)

    @Query("DELETE FROM period_record_symptom")
    suspend fun clearAll()

    /** 备份导出用 */
    @Query("SELECT * FROM period_record_symptom")
    suspend fun getAll(): List<PeriodRecordSymptomEntity>
}
