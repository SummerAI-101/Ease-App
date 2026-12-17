package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.FoodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM food ORDER BY isCustom, category, name")
    fun observeAll(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE name LIKE '%' || :query || '%' ORDER BY isCustom, category, name")
    fun observeSearch(query: String): Flow<List<FoodEntity>>

    @Query("SELECT COUNT(*) FROM food")
    suspend fun count(): Int

    @Query("SELECT * FROM food WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): FoodEntity?

    @Insert
    suspend fun insert(food: FoodEntity): Long

    /**
     * 按 id 更新一条。**编辑自定义食物唯一的写入通道。**
     *
     * ⚠️ 别拿 `@Insert(onConflict = REPLACE)` 代替：那是先 DELETE 再 INSERT，
     * 主键虽然一样，但**行是被删了重建的** —— 将来若加了外键或触发器会静默断掉。
     */
    @Update
    suspend fun update(food: FoodEntity)

    @Delete
    suspend fun delete(food: FoodEntity)

    @Query("DELETE FROM food")
    suspend fun clearAll()

    @Query("SELECT * FROM food")
    suspend fun getAll(): List<FoodEntity>

    @Insert
    suspend fun insertAll(foods: List<FoodEntity>)
}
