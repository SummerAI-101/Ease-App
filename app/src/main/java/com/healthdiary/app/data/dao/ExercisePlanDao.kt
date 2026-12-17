package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.ExercisePlanDoneEntity
import com.healthdiary.app.data.entity.ExercisePlanEntity
import com.healthdiary.app.data.entity.ExercisePlanItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExercisePlanDao {

    // ---- 计划 ----
    @Query("SELECT * FROM exercise_plan ORDER BY isSystem DESC, id")
    fun observePlans(): Flow<List<ExercisePlanEntity>>

    @Insert
    suspend fun insertPlan(plan: ExercisePlanEntity): Long

    @Update
    suspend fun updatePlan(plan: ExercisePlanEntity)

    @Delete
    suspend fun deletePlan(plan: ExercisePlanEntity)

    @Query("DELETE FROM exercise_plan")
    suspend fun clearPlans()

    @Query("SELECT * FROM exercise_plan")
    suspend fun getAllPlans(): List<ExercisePlanEntity>

    @Insert
    suspend fun insertAllPlans(plans: List<ExercisePlanEntity>)

    // ---- 计划条目 ----
    @Query("SELECT * FROM exercise_plan_item")
    fun observeAllItems(): Flow<List<ExercisePlanItemEntity>>

    @Query("SELECT * FROM exercise_plan_item WHERE planId = :planId")
    fun observeItems(planId: Long): Flow<List<ExercisePlanItemEntity>>

    @Insert
    suspend fun insertItem(item: ExercisePlanItemEntity): Long

    @Update
    suspend fun updateItem(item: ExercisePlanItemEntity)

    @Delete
    suspend fun deleteItem(item: ExercisePlanItemEntity)

    @Query("SELECT * FROM exercise_plan_item")
    suspend fun getAllItems(): List<ExercisePlanItemEntity>

    @Insert
    suspend fun insertAllItems(items: List<ExercisePlanItemEntity>)

    /**
     * 清空全部计划条目。
     *
     * 平时不需要单独调——`DELETE FROM exercise_plan` 会经由
     * `exercise_plan_item -> exercise_plan` 的 `ON DELETE CASCADE` 把它们带走。
     * 显式留一个是为了换账号重建：那边的清空清单（`HealthRepository.accountScopedClearers`）
     * 要求每张表都有自己的清空方法，这样 `tools/verify_sync_scope.py` 才能断言
     * 「清单 = SyncScope.accountScoped」严格一一对应，而不是靠人记住哪几个是靠级联的。
     */
    @Query("DELETE FROM exercise_plan_item")
    suspend fun clearItems()

    // ---- 完成记录 ----
    @Query("SELECT * FROM exercise_plan_done")
    fun observeAllDone(): Flow<List<ExercisePlanDoneEntity>>

    @Query("SELECT * FROM exercise_plan_done WHERE date = :date")
    fun observeDoneForDate(date: String): Flow<List<ExercisePlanDoneEntity>>

    @Query("SELECT * FROM exercise_plan_done WHERE date = :date")
    suspend fun doneForDate(date: String): List<ExercisePlanDoneEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDone(done: ExercisePlanDoneEntity)

    @Delete
    suspend fun deleteDone(done: ExercisePlanDoneEntity)

    @Query("DELETE FROM exercise_plan_done")
    suspend fun clearDone()

    @Query("SELECT * FROM exercise_plan_done")
    suspend fun getAllDone(): List<ExercisePlanDoneEntity>

    @Insert
    suspend fun insertAllDone(done: List<ExercisePlanDoneEntity>)
}
