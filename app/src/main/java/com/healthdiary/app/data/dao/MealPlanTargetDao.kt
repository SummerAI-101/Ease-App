package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.MealPlanTargetEntity
import kotlinx.coroutines.flow.Flow

data class ActiveMealPlan(val planId: String, val startDate: String)

@Dao
interface MealPlanTargetDao {
    @Query("SELECT planId, startDate FROM meal_plan_target WHERE date >= :today ORDER BY date LIMIT 1")
    fun observeReference(today: String): Flow<ActiveMealPlan?>

    @Query("SELECT * FROM meal_plan_target WHERE date = :date")
    fun observe(date: String): Flow<MealPlanTargetEntity?>

    @Query("SELECT * FROM meal_plan_target WHERE date = :date")
    suspend fun byDate(date: String): MealPlanTargetEntity?

    @Query("SELECT * FROM meal_plan_target WHERE date BETWEEN :from AND :to")
    fun observeRange(from: String, to: String): Flow<List<MealPlanTargetEntity>>

    @Query("SELECT * FROM meal_plan_target WHERE date BETWEEN :from AND :to")
    suspend fun range(from: String, to: String): List<MealPlanTargetEntity>

    @Query(
        "SELECT planId, startDate FROM (" +
            "SELECT planId, startDate, date, 0 AS priority FROM meal_plan_target WHERE date >= :today " +
            "UNION ALL SELECT planId, startDate, date, 1 AS priority FROM planned_meal" +
            ") ORDER BY priority, date LIMIT 1"
    )
    fun observeActive(today: String): Flow<ActiveMealPlan?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<MealPlanTargetEntity>)

    @Query("DELETE FROM meal_plan_target WHERE date >= :date")
    suspend fun clearFrom(date: String)

    @Query("DELETE FROM meal_plan_target WHERE planId = :planId AND date >= :date")
    suspend fun clearPlanFrom(planId: String, date: String)

    @Query("DELETE FROM meal_plan_target")
    suspend fun clearAll()
}
