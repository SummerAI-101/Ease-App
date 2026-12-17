package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.healthdiary.app.data.entity.FoodOverrideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodOverrideDao {

    @Query("SELECT * FROM food_override ORDER BY displayName")
    fun observeAll(): Flow<List<FoodOverrideEntity>>

    @Query("SELECT * FROM food_override")
    suspend fun getAll(): List<FoodOverrideEntity>

    @Query("SELECT * FROM food_override WHERE name = :key LIMIT 1")
    suspend fun getByKey(key: String): FoodOverrideEntity?

    /** 幂等覆盖写入（同键则更新） */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(override: FoodOverrideEntity)

    @Query("DELETE FROM food_override WHERE name = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM food_override")
    suspend fun clearAll()
}
