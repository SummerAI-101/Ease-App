package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.StudyPlanEntity
import com.healthdiary.app.data.entity.StudyRecordEntity
import com.healthdiary.app.data.entity.StudyReminderEntity
import com.healthdiary.app.data.entity.StudyTimerEntity
import kotlinx.coroutines.flow.Flow

/**
 * 知行模块的全部数据访问。
 *
 * 四张表放一个 DAO（同 `ExerciseDao` 把记录/模板/计划放一起的做法）：
 * 它们是一条业务链上的东西，分开反而要互相 import。
 *
 * ⚠️ **查询一律带 `date` 或 `planId` 的过滤条件**（两张表的索引就是给它们建的），
 * 不要图省事 `getAll()` 回来在内存里 filter——学习记录是会长到几千行的表。
 */
@Dao
interface StudyDao {

    // ------------------------------------------------------------------
    // 学习计划
    // ------------------------------------------------------------------

    @Query("SELECT * FROM study_plan ORDER BY paused, createdAt DESC")
    fun observePlans(): Flow<List<StudyPlanEntity>>

    @Query("SELECT * FROM study_plan WHERE id = :id")
    fun observePlan(id: Long): Flow<StudyPlanEntity?>

    @Query("SELECT * FROM study_plan WHERE id = :id")
    suspend fun planById(id: Long): StudyPlanEntity?

    @Query("SELECT * FROM study_plan ORDER BY paused, createdAt DESC")
    suspend fun allPlans(): List<StudyPlanEntity>

    @Insert
    suspend fun insertPlan(plan: StudyPlanEntity): Long

    @Update
    suspend fun updatePlan(plan: StudyPlanEntity)

    @Query("DELETE FROM study_plan WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Query("DELETE FROM study_plan")
    suspend fun clearPlans()

    /** 暂停 / 恢复。改的是同一列，不用两个语句 */
    @Query("UPDATE study_plan SET paused = :paused, updatedAt = :at WHERE id = :id")
    suspend fun setPlanPaused(id: Long, paused: Int, at: Long)

    /**
     * 删计划之前先把关联记录的 `planId` 摘掉。
     *
     * ⚠️ **不是「删了计划就删记录」**：学习成果是用户的，计划只是归属。
     * 摘掉关联之后记录仍然在库里、仍然进统计，界面上靠 `planName` 快照显示
     * 「当时学的是哪门」。需求那条「删除计划不得意外丢失学习成果」就落在这里。
     */
    @Query("UPDATE study_record SET planId = 0, updatedAt = :at WHERE planId = :planId")
    suspend fun detachRecordsOfPlan(planId: Long, at: Long)

    // ------------------------------------------------------------------
    // 学习记录
    // ------------------------------------------------------------------

    @Query("SELECT * FROM study_record WHERE date = :date ORDER BY startHhmm, id")
    fun observeByDate(date: String): Flow<List<StudyRecordEntity>>

    @Query("SELECT * FROM study_record WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    fun observeByRange(from: String, to: String): Flow<List<StudyRecordEntity>>

    @Query("SELECT * FROM study_record WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    suspend fun byRange(from: String, to: String): List<StudyRecordEntity>

    /** 全部历史，倒序。历史页用它，条数不多时够用；筛选在内存里做（见 `StudyStats`） */
    @Query("SELECT * FROM study_record ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<StudyRecordEntity>>

    @Query("SELECT * FROM study_record WHERE planId = :planId ORDER BY date DESC, id DESC")
    fun observeByPlan(planId: Long): Flow<List<StudyRecordEntity>>

    @Query("SELECT * FROM study_record ORDER BY date DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<StudyRecordEntity>>

    @Query("SELECT * FROM study_record WHERE id = :id")
    suspend fun recordById(id: Long): StudyRecordEntity?

    @Insert
    suspend fun insertRecord(record: StudyRecordEntity): Long

    /** 一次插入多条（计时器跨日拆分时会一次写两条） */
    @Insert
    suspend fun insertRecords(records: List<StudyRecordEntity>)

    @Update
    suspend fun updateRecord(record: StudyRecordEntity)

    @Delete
    suspend fun deleteRecord(record: StudyRecordEntity)

    @Query("DELETE FROM study_record")
    suspend fun clearRecords()

    /** 最早一条记录的日期。连续天数/累计统计从它开始算，省得每次翻全表 */
    @Query("SELECT MIN(date) FROM study_record")
    suspend fun firstRecordDate(): String?

    // ------------------------------------------------------------------
    // 计时器（全表最多一行）
    // ------------------------------------------------------------------

    @Query("SELECT * FROM study_timer WHERE id = 1")
    fun observeTimer(): Flow<StudyTimerEntity?>

    @Query("SELECT * FROM study_timer WHERE id = 1")
    suspend fun timer(): StudyTimerEntity?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsertTimer(timer: StudyTimerEntity)

    @Query("DELETE FROM study_timer")
    suspend fun clearTimer()

    // ------------------------------------------------------------------
    // 提醒
    // ------------------------------------------------------------------

    @Query("SELECT * FROM study_reminder ORDER BY type, id")
    fun observeReminders(): Flow<List<StudyReminderEntity>>

    @Query("SELECT * FROM study_reminder WHERE enabled = 1")
    suspend fun enabledReminders(): List<StudyReminderEntity>

    @Insert
    suspend fun insertReminder(reminder: StudyReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: StudyReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: StudyReminderEntity)

    /** 计划被删时，它的「结束提醒」也一起走 —— 否则那条提醒永远等不到那天 */
    @Query("DELETE FROM study_reminder WHERE planId = :planId AND planId != 0")
    suspend fun deleteRemindersOfPlan(planId: Long)

    @Query("DELETE FROM study_reminder")
    suspend fun clearReminders()
}
