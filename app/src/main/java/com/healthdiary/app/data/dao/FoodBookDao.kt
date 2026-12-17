package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.FoodBookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodBookDao {
    @Query("SELECT * FROM food_book ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<FoodBookEntity>>

    @Query("SELECT * FROM food_book WHERE name LIKE '%' || :query || '%' ORDER BY createdAt DESC, id DESC")
    fun observeSearch(query: String): Flow<List<FoodBookEntity>>

    @Query("SELECT DISTINCT category FROM food_book ORDER BY category")
    fun observeCategories(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM food_book")
    suspend fun count(): Int

    @Insert
    suspend fun insert(entry: FoodBookEntity): Long

    @Update
    suspend fun update(entry: FoodBookEntity)

    @Delete
    suspend fun delete(entry: FoodBookEntity)

    @Query("DELETE FROM food_book")
    suspend fun clearAll()

    @Query("SELECT * FROM food_book")
    suspend fun getAll(): List<FoodBookEntity>

    @Insert
    suspend fun insertAll(entries: List<FoodBookEntity>)
}
