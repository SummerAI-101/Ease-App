package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.ExerciseRecordEntity
import com.healthdiary.app.data.entity.ExerciseTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    @Query("SELECT DISTINCT date FROM exercise_record WHERE exerciseName IN ('健身房', '健身房打卡', '健身打卡', 'Gym check-in')")
    fun observeLegacyGymDates(): Flow<List<String>>

    @Query("SELECT DISTINCT date FROM exercise_record WHERE exerciseName IN ('健身房', '健身房打卡', '健身打卡', 'Gym check-in')")
    suspend fun legacyGymDates(): List<String>

    @Query("SELECT * FROM exercise_record WHERE uid = :uid LIMIT 1")
    suspend fun recordByUid(uid: String): ExerciseRecordEntity?

    // ---- 运动模板 ----
    @Query("SELECT * FROM exercise_template ORDER BY isCustom, name")
    fun observeTemplates(): Flow<List<ExerciseTemplateEntity>>

    @Query("SELECT COUNT(*) FROM exercise_template")
    suspend fun templateCount(): Int

    @Insert
    suspend fun insertTemplate(template: ExerciseTemplateEntity): Long

    @Delete
    suspend fun deleteTemplate(template: ExerciseTemplateEntity)

    @Query("SELECT * FROM exercise_template")
    suspend fun getAllTemplates(): List<ExerciseTemplateEntity>

    @Insert
    suspend fun insertAllTemplates(templates: List<ExerciseTemplateEntity>)

    @Query("DELETE FROM exercise_template")
    suspend fun clearTemplates()

    // ---- 运动记录 ----
    @Query("SELECT * FROM exercise_record WHERE date = :date ORDER BY id")
    fun observeByDate(date: String): Flow<List<ExerciseRecordEntity>>

    @Insert
    suspend fun insertRecord(record: ExerciseRecordEntity): Long

    /**
     * 覆盖式更新。给「日常」用——那一天只有一条日常记录，改了就是改这一条，
     * 而不是删了重插（删+插会烧掉 uid 并留下一条同步墓碑）。
     *
     * 删重插和原地更新在这张表上都合法，选后者是因为**编辑语义**：
     * 用户改的是同一条记录，同步层看到的也该是一次 update 而不是一删一增。
     */
    @Update
    suspend fun updateRecord(record: ExerciseRecordEntity)

    @Delete
    suspend fun deleteRecord(record: ExerciseRecordEntity)

    @Query("SELECT * FROM exercise_record WHERE date BETWEEN :from AND :to ORDER BY date, id")
    suspend fun byRange(from: String, to: String): List<ExerciseRecordEntity>

    /** 同 [byRange] 的观察版：报表要跟着数据变，不能只在切区间时读一次 */
    @Query("SELECT * FROM exercise_record WHERE date BETWEEN :from AND :to ORDER BY date, id")
    fun observeByRange(from: String, to: String): Flow<List<ExerciseRecordEntity>>

    /** 按日期+名称+时长查找记录（用于取消勾选计划项时移除对应记录） */
    @Query("SELECT * FROM exercise_record WHERE date = :date AND exerciseName = :name AND minutes = :minutes LIMIT 1")
    suspend fun findRecord(date: String, name: String, minutes: Float): ExerciseRecordEntity?

    /** 删除某日期范围内系统健康导入的运动记录（重新导入前去重） */
    @Query("DELETE FROM exercise_record WHERE date BETWEEN :from AND :to AND source = 'health'")
    suspend fun deleteHealthForRange(from: String, to: String)

    // ⚠️ 「按来源删除某日期范围内的记录」这个批量删除**故意不放在这里**。
    //
    // 拍照记数据的覆盖式写入确实需要它，但那条路径必须逐条留同步墓碑，
    // 否则删掉的记录下次同步会从云端原样回来。批量 DELETE 绕过了墓碑，
    // 所以入口在 `HealthRepository.deleteExercisesBySource()`。

    @Query("DELETE FROM exercise_record")
    suspend fun clearRecords()

    @Query("SELECT * FROM exercise_record")
    suspend fun getAllRecords(): List<ExerciseRecordEntity>

    @Insert
    suspend fun insertAllRecords(records: List<ExerciseRecordEntity>)
}
