package com.healthdiary.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.healthdiary.app.data.entity.RecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipe ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<RecipeEntity>>

    @Insert
    suspend fun insert(recipe: RecipeEntity): Long

    @Update
    suspend fun update(recipe: RecipeEntity)

    @Delete
    suspend fun delete(recipe: RecipeEntity)

    @Query("DELETE FROM recipe")
    suspend fun clearAll()

    @Query("SELECT * FROM recipe")
    suspend fun getAll(): List<RecipeEntity>

    @Insert
    suspend fun insertAll(recipes: List<RecipeEntity>)
}
