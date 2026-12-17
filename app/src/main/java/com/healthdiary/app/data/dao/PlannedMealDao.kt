package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.PlannedMealEntity
import kotlinx.coroutines.flow.Flow

/**
 * 计划餐（见 [PlannedMealEntity]）。**表里只有没吃的**，点「已吃」会把它搬成正式饮食记录。
 */
@Dao
interface PlannedMealDao {

    /** 某天的全部计划餐。饮食页每餐下方就靠它 */
    @Query("SELECT * FROM planned_meal WHERE date = :date ORDER BY id")
    fun observeByDate(date: String): Flow<List<PlannedMealEntity>>

    /** 某天的全部计划餐，一次取完（「已吃」「改克数」这类一次性动作用） */
    @Query("SELECT * FROM planned_meal WHERE date = :date ORDER BY id")
    suspend fun byDate(date: String): List<PlannedMealEntity>

    /**
     * 当前进行中的方案 —— 取**最早的一行**就够：`planId` / `startDate` 冗余在每一行上，
     * 所以随便哪一行都能反推出「是哪套、从哪天开始」。
     *
     * 返回 null = 没有进行中的食谱（全吃完了，或者从没套用过）。
     */
    @Query("SELECT * FROM planned_meal ORDER BY date ASC, id ASC LIMIT 1")
    fun observeActive(): Flow<PlannedMealEntity?>

    /** 某一餐的计划餐（判断"这餐有没有安排"用） */
    @Query("SELECT * FROM planned_meal WHERE date = :date AND mealType = :mealType ORDER BY id")
    suspend fun byDateAndMeal(date: String, mealType: String): List<PlannedMealEntity>

    @Insert
    suspend fun insert(row: PlannedMealEntity): Long

    @Insert
    suspend fun insertAll(rows: List<PlannedMealEntity>)

    @Update
    suspend fun update(row: PlannedMealEntity)

    @Delete
    suspend fun delete(row: PlannedMealEntity): Int

    /**
     * 清掉某套方案**还没吃**的。表里本来就只剩没吃的，所以这一句就是
     * 「替换方案时清掉未吃的、保留已吃的」的全部实现。
     */
    @Query("DELETE FROM planned_meal WHERE planId = :planId")
    suspend fun clearPlan(planId: String)

    @Query("DELETE FROM planned_meal")
    suspend fun clearAll()
}
